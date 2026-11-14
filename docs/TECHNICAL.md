# PZFB — Project Zomboid FrameBuffer: Technical Documentation

## What This Is

A system for rendering arbitrary pixel data inside Project Zomboid's UI. This enables emulators, video playback, dynamic graphical content, and anything else that produces a framebuffer — all rendered at GPU speed inside PZ's own UI panels.

## How It Works

### The Core Problem

PZ's Lua VM (Kahlua) can create Texture objects and draw them, but cannot write pixel data to them. The `Texture.setData(ByteBuffer)` method exists but calls `glTexSubImage2D` directly — and PZ's Lua runs on the MainThread which does NOT have the OpenGL context. The GL context lives on a separate render thread. Any direct GL call from Lua/Kahlua crashes the JVM with "No context is current."

### The Solution

We replace `zombie.core.Color` (a whitelisted Java class exposed to Kahlua) with a patched version that adds static methods for framebuffer operations. These methods use `RenderThread.queueInvokeOnRenderContext(Runnable)` to dispatch all OpenGL calls to the correct thread.

### The Pipeline (v1.0)

```
1. Lua calls Color.fbCreate(width, height)
   → Java creates Texture(width, height, 3) — PZ allocates GL texture on render thread
   → Texture is registered in ConcurrentHashMap for tracking
   → Returns Texture to Lua immediately (GL init is async)

2. Lua polls Color.fbIsReady(texture)
   → Checks TextureID.getID() != -1 (render thread has allocated the GL texture)
   → No reflection needed — getID() is public

3. Lua calls Color.fbFill(texture, r, g, b, a) — OR — Color.fbLoadRaw(texture, path)
   → Java allocates a FRESH native buffer (copy-on-queue, thread-safe; since 1.8.0
     LWJGL MemoryUtil.memAlloc — see "Memory model" below)
   → Fills buffer with pixel data (solid color or from file)
   → Reads GL id via texture.getTextureId().getID()
   → Queues glBindTexture + glTexSubImage2D on render thread; the buffer is freed there

4. Lua draws in a UI panel's render() method:
   → self:drawTextureScaled(texture, x, y, w, h, 1, 1, 1, 1)
   → PZ queues this through its SpriteRenderer
   → Render thread draws the texture
```

### Key improvements over PoC
- **No reflection** — uses TextureID.getID() (public method) instead of reflective field access
- **No GL leak** — uses PZ's own GL texture instead of creating a second one via glGenTextures
- **Multi-framebuffer** — ConcurrentHashMap tracks per-texture state, not static globals
- **Thread-safe** — fresh buffer per update prevents race between MainThread writes and RenderThread reads (1.0–1.7: `ByteBuffer.allocateDirect`, freed by GC; 1.8.0: native memory freed deterministically on the render thread)
- **NEAREST by default** — flags=3 on Texture constructor for pixel-perfect rendering

### Why This Works

- `RenderThread.queueInvokeOnRenderContext(Runnable)` is PZ's own mechanism for dispatching GL work. It's what `reloadFromFile()` uses internally. It's a public static method on `zombie.core.opengl.RenderThread`.
- The `Runnable` executes on the render thread where the GL context is bound.
- PZ's `Texture` class is on Kahlua's exposure whitelist (hardcoded in `LuaManager$Exposer.exposeAll()`), so Lua can call methods on Texture objects and draw them.
- `Color` is also on the whitelist, so Lua can call our added static methods.

### The Class Replacement Mechanism

The patched `Color` is compiled from a decompiled version of the original (via the CFR decompiler) with PZFB's static methods appended. ALL original Color methods are preserved exactly, so the game functions normally. Kahlua's whitelist exposes `zombie.core.Color`, so its new public statics are callable from Lua.

**How the patched class gets in:**
- **1.0–1.8:** a loose `<PZ install>/zombie/core/Color.class` won over the copy inside `projectzomboid.jar` because `"."` comes first on the classpath. **Since PZ 42.22 that aborts the game**: the jar is signed, and an unsigned class in a signed package is a `SecurityException`.
- **1.9.0+:** PZFB's loader (`pzfb.Boot`, started by the launcher as `mainClass`) defines the classes next to the game jar's own `zombie.core.Core` with `Lookup.defineClass`, before any game code runs. See "The loader (1.9.0)" below.

Anonymous inner classes (Runnables and threads) compile to `Color$1.class` … `Color$N.class`, and ALL of them must be shipped with `Color.class`. The count changes whenever an anonymous class is added or removed. **1.8.0 and 1.9.0 ship 10 files**: `Color.class` + `Color$1`–`Color$9` (`$1` upload Runnable, `$2` destroy Runnable, `$3` convert thread, `$4` stop reaper, `$5` stream probe, `$6` audio extractor, `$7` video writer, `$8` shutdown hook, `$9` game reader). The loader picks up every `Color*.dat` it finds, and `build.sh` regenerates the `.dat` set and the jar's `index.txt`, so no list has to be maintained by hand any more. Inner classes reach Color's private members as Java 11+ nestmates (`NestHost`/`NestMembers`); the loader's self-test verifies that relationship.

## Memory model (1.8.0)

Every upload path (`fbFill`, `fbLoadRaw`, `fbLoadRawFrame`, `fbStreamFrame`/`fbStreamFrameSession`) goes through one function, `fbQueueUpload(tex, ByteBuffer)`:

- The buffer comes from LWJGL's `MemoryUtil.memAlloc(int)` (`fbAllocNative`), is filled on the caller thread (`fbFill` writes big-endian ints directly; the file loaders `FileChannel.read` straight into it; the stream path copies the ring-buffer `byte[]`), and is freed with `MemoryUtil.memFree` in a `finally` inside the render-thread Runnable (`Color$1`) right after `glTexSubImage2D`. `memAlloc` throws `OutOfMemoryError` on allocator failure — caught, returns false, nothing leaks.
- **Why this was needed:** 1.0–1.7 did `ByteBuffer.allocateDirect` per upload. Direct buffers are only released when the GC runs their Cleaner, and PZ's `-XX:+UseZGC -Xmx3072m` plus a 60 fps upload rate exhausted the off-heap pool in long sessions: `OutOfMemoryError: Unable to allocate 229376 bytes` at `Color.fbStreamFrame` (229376 = 256×224×4, a SNES frame). Reported May 31 in PZEMU's "Bug crashing reports -42.18 MP" thread.
- **Why freeing right after `glTexSubImage2D` is safe:** with no pixel-unpack buffer object bound, GL copies client memory before `glTexSubImage2D` returns. Checked by binary-grepping all 5193 `zombie/**` classes of the 42.21 jar for `glBindBuffer` callers (12 classes: VBO wrappers, RenderList, ShaderBuffer, InstancedBuffer, Particles, WorldMapRenderer, VisibilityPolygon2) and decompiling them — targets are only `GL_ARRAY_BUFFER`, `GL_ELEMENT_ARRAY_BUFFER`, `GL_SHADER_STORAGE_BUFFER`; the constant 35052 (`GL_PIXEL_UNPACK_BUFFER`) appears nowhere. Residual risk: a third-party class-replacing mod could bind one.
- **Bound on native memory:** `_fbState` is `ConcurrentHashMap<Texture, AtomicInteger>` counting queued-not-yet-run uploads per texture. `fbQueueUpload` refuses (and frees) when it would exceed `FB_MAX_PENDING_UPLOADS = 3`; the Lua call returns false and the consumer retries next frame. Worst case: 3 frames of native memory per framebuffer.
- **Size check:** `fbFrameSizeOk(w, h, len)` (long math, rejects overflow) is enforced in `fbQueueUpload` (`buf.remaining()`), in the stream path (`data.length` vs the texture's w×h×4) and by the file loaders (file length / frame extent). Before 1.8, a mod displaying another mod's frames into a differently sized texture made the render thread read past the end of the direct buffer.
- The ring buffer still holds one `byte[]` per frame (slots are handed to the Lua thread by reference and copied outside the lock; reusing them would race with the writer).
- `fbDestroy` always queues the GL delete (`Color$2`) and checks `getID() != -1` inside the Runnable. `RenderThread.queueInvokeOnRenderContext` is strict FIFO after the texture's own `createTexture` (verified in the 42.21 `RenderThread`/`TextureID` decompile: `flushInvokeQueue` runs items in order and leftovers stay at the front), so a destroy issued before `fbIsReady` no longer leaks the GL texture.

## Session model (1.8.0)

PZFB has **one** game/stream slot: one ring buffer, one set of status fields, shared by every PZFB mod (PZVP, PZEMU, PZDOOM, third parties). Verified hazards before 1.8: closing an unused PZDOOM window called `fbGameStop()` → killed a running PZEMU game and nulled the buffer under a playing PZVP video; closing PZVP called `fbStreamStop()` → nulled the buffer while a game reader thread wrote into it → NPE ("Game read error").

- `_fbSessionCounter`, `_fbSessionId` (0 = none) and `_fbSessionKind` (1 game / 2 stream) are written only under `_fbStreamLock`. `fbBeginSession` ends the current session (graceful stop, below) and claims the slot with a fresh id. `fbGameStart`, `fbGameStartArgv` and `fbStreamStart` return that `int` — **also when the launch fails**: the failed session owns the slot in status 4/5 with the error text until stopped or replaced. Kahlua's `MethodCaller` pushes a return value only for non-void methods, so legacy Lua callers simply ignore it (verified; no jar class references any `fb*` name).
- New statics: `fbApiLevel()` (= 2; absent in ≤ 1.7, which Lua treats as level 1), `fbSessionId()`, `fbGameStopSession(int)`, `fbStreamStopSession(int)` (both kind-agnostic: they end whatever session `id` owns), `fbStreamFrameSession(Texture, int, int)`.
- **Legacy `fbGameStop()` / `fbStreamStop()` are kind-scoped**: each ends the current session only if it is its own kind. Contract C1 called them "unconditional"; they stay id-unconditional, but a PZDOOM `gameStop()` can no longer nuke a PZVP stream. Strictly safer.
- Every background thread — probe (`Color$5`), audio extractor (`Color$6`), video writer (`Color$7`, plus a generation counter bumped on seek), game reader (`Color$9`) — captures its session id and re-checks `_fbSessionId == mine` **under the lock** before every buffer write and every status/error/dimension/audio-flag write. The harness reproduces the real race (reader blocked in `read()` receives a full frame after the next session started) and shows it rejected.
- **No joins anywhere.** 1.7 `join(2000)`'d reader/writer threads on the Lua thread. With session/generation gating a leftover thread is harmless by construction and exits on its own when its process dies (read → EOF/IOException). After a stop, `fbGameIsRunning()` is false immediately while the process may live ≤ 1.5 s.
- Lua (`PZFBApi.lua`): `PZFB.hasSessions()` (pcall-guarded, cached), `sessionId()`, `ownsSession(id)` (true for `nil` or unsupported), start calls return the id, `gameStop(id)`/`streamStop(id)`/`streamFrame(fb, idx, id)` are scoped when an id is given and supported. Consumers must degrade gracefully when the Lua is 1.8 but the class files are 1.7.0 (`hasSessions()` false) — PZVP 1.1, PZEMU 0.8 and PZDOOM 0.3 all do.

## Graceful stop (1.8.0)

Stopping a game session (explicit `fbGameStop()`, scoped stop, the implicit stop inside every new start, and the JVM shutdown hook) is two phases:

1. **On the caller, under the lock, ~0 ms:** `fbEndSessionLocked()` sets id → 0, detaches the ring buffer (so stale threads can't write), zeroes statuses, captures the process handles and returns an unstarted daemon `PZFB-Reaper` thread (`Color$4`). The Lua thread never blocks.
2. **On the reaper:** `fbStopGameProcess` closes the child's **stdin** (EOF) → closes PZFB's **read end of the child's stdout** (a child blocked in `write()` gets EPIPE; measured: `head` dies with 141 instantly) → Unix only: `Process.destroy()` = SIGTERM (on Windows `destroy()` is `TerminateProcess`, so it is skipped and the child must act on EOF/EPIPE) → `waitFor(FB_STOP_GRACE_MS = 1500)` → `destroyForcibly()` → bounded `waitFor(2000)`. ffmpeg helpers (probe/video/audio) are `destroyForcibly()`'d on the same thread.

Why the pipe closes are on the reaper and not the caller: `ProcessImpl.destroy(boolean)` itself closes the three pipe streams, `ProcessPipeInputStream.close()` takes `closeLock` and `ProcessPipeOutputStream.close()` flushes — any of them may block briefly (JDK 25 bytecode). `BufferedInputStream.close()` is a lock-free CAS, so it does not wait on a reader blocked in `read()`.

Children must treat **stdin EOF and a failed frame write as "save and exit"** — that is what lets emulators flush SRAM (PZEMU 0.8's bridge does; PZDOOM 0.3 exits on EOF). Linux subtlety: if PZFB's reader is blocked in `read()` at stop time, the child's *next* frame write still succeeds (the blocked read keeps the pipe alive) and only the following one fails — don't rely on the first post-stop write failing. A child stopped ~1 ms after launch can receive SIGTERM before it has installed handlers; inherent to signals.

The shutdown hook (`Color$8`) runs `fbEndSessionLocked()` and then `join`s the reaper synchronously (bounded ≤ `FB_STOP_GRACE_MS + 3000`). 1.7's hook only killed the game; 1.8 also stops stream ffmpeg children.

## Proton fix (1.8.0)

Windows PZ running under Proton on Linux got `Cannot run program "/run/host/lib64/ld-linux-x86-64.so.2" … CreateProcess error=193, Invalid EXE format` on every game/stream start (LordMode, May 22). Root cause: `useHostSpawn()` decided "we are inside pressure-vessel" from two signals only — `/usr/bin/flatpak-spawn` exists and env `PRESSURE_VESSEL_RUNTIME` is set. A Windows JVM under Proton inherits the container's environment, and Wine maps `/usr/bin/flatpak-spawn` onto its `Z:` drive, so both were true and 1.7 wrapped the Windows exe in the Linux host linker. Now `fbShouldUseHostSpawn(flatpakSpawnExists, pressureVesselEnv, osName, separatorChar)` additionally requires `fbIsUnixLike(osName, sep)` (`sep == '/'` and `os.name` not starting with "windows", case-insensitive; macOS stays unix-like). The same predicate gates `Process.destroy()` in the reaper.

## API Reference

### Low-level Java API (Color.fb* methods, class files 1.9.0):

```lua
Color.fbPing()                              -- "PZFB 1.9.0"  (deployment + version check)
Color.fbVersion()                           -- "1.9.0"
Color.fbApiLevel()                          -- 2 (absent in <= 1.7.x → Lua treats as level 1)
Color.fbBootInfo()                          -- 1.9.0: loader report, e.g. "1.9.0 ok moddir 10 classes"; "" = loose class files (pre-1.9 install)
Color.fbCreate(width, height)               -- Texture (NEAREST filtering)
Color.fbCreateLinear(width, height)         -- Texture (LINEAR filtering)
Color.fbIsReady(tex)                        -- boolean (per-texture)
Color.fbFill(tex, r, g, b, a)              -- void; dropped when 3 uploads already pending
Color.fbLoadRaw(tex, path)                  -- boolean (false: size != w*h*4, I/O error, 3 pending)
Color.fbLoadRawFrame(tex, path, frameIndex) -- boolean
Color.fbFileSize(path)                      -- long bytes, or -1
Color.fbDestroy(tex)                        -- queues the GL delete (safe before ready)

-- sessions / shared slot
Color.fbSessionId()                                      -- int, 0 = none
Color.fbGameStart(bin, w, h, argsString)                 -- int session id (was void)
Color.fbGameStartArgv(bin, w, h, argvTable)              -- int session id (was void)
Color.fbStreamStart(path, scale, bufFrames)              -- int session id (was void)
Color.fbGameStopSession(id) / fbStreamStopSession(id)    -- boolean; end whatever `id` owns
Color.fbStreamFrameSession(tex, frameIndex, id)          -- boolean; false if id not current
Color.fbGameStop() / fbStreamStop()                      -- legacy, kind-scoped (see Session model)
Color.fbStreamFrame(tex, frameIndex)                     -- legacy; false if bytes != w*h*4 or 3 pending
-- audio / convert / utilities / game I/O unchanged — see docs/API_REFERENCE.md
```

### High-level Lua API (recommended — see docs/API_REFERENCE.md):

```lua
require "PZFB/PZFBApi"
PZFB.isAvailable()                          -- Check if class files deployed
PZFB.create(width, height)                  -- Returns fb handle table
PZFB.createLinear(width, height)            -- Returns fb handle (LINEAR)
PZFB.isReady(fb)                            -- Check GL readiness
PZFB.fill(fb, r, g, b, a)                  -- Fill solid color
PZFB.loadRaw(fb, path)                      -- Load raw RGBA file
PZFB.loadRawFrame(fb, path, frameIndex)      -- Load frame from concatenated raw file
PZFB.fileSize(path)                          -- Get file size in bytes
PZFB.getTexture(fb)                          -- Get Texture for drawing
PZFB.destroy(fb)                             -- Clean up
```

### Timing:

- `fbCreate()` returns immediately. GL allocation happens on next render thread cycle (~16ms at 60fps).
- `fbFill()` and `fbLoadRaw()` queue pixel uploads. Visible on next frame.
- `fbIsReady()` returns true once GL init completes. Poll it before writing pixels.
- For continuous updates (emulator/video), call `fbLoadRaw()` every frame from a render() method or periodic tick.

### File Format for fbLoadRaw:

- Raw RGBA bytes, no header, no compression
- 4 bytes per pixel: R, G, B, A (each 0-255)
- Total file size must be exactly `width * height * 4` bytes
- Example: 64x64 texture = 16,384 bytes
- Example: 160x144 (Gameboy) = 92,160 bytes
- Example: 256x240 (NES) = 245,760 bytes

## Verified Working

### PoC (2026-04-03, single-buffer version)
- [x] `Color.fbPing()` — custom Java code executes from Lua
- [x] `Color.fbCreate(64, 64)` — creates texture, returns to Lua, no crash
- [x] `Color.fbIsReady()` — returns true after GL init completes
- [x] `Color.fbFill(tex, 255, 0, 0, 255)` — solid red fill, visible on screen
- [x] `Color.fbLoadRaw(tex, path)` — loads gradient from raw file, visible on screen
- [x] `drawTextureScaled()` — renders at any size in UI panel
- [x] Multiple updates (fill red, then load gradient, then fill red again)
- [x] No crashes across all tests
- [x] Game functions normally with patched Color class

### v1.0.0 (2026-04-03, multi-buffer refactor)
- [x] Compiles clean with Java 25, no warnings
- [x] No reflection used — TextureID.getID() is public
- [x] No manual glGenTextures — PZ's own Texture constructor handles GL allocation
- [x] ConcurrentHashMap for multi-framebuffer state
- [x] Fresh ByteBuffer per update (copy-on-queue thread safety)
- [x] Two independent framebuffers created and displayed simultaneously
- [x] fbFill: independent colors (red + blue) on separate framebuffers
- [x] fbLoadRaw: gradient loaded into one FB without affecting the other
- [x] fbDestroy: both framebuffers destroyed cleanly, no crash
- [x] Game functions normally with patched Color class

### 1.8.0 (2026-10-15, native memory + sessions + graceful stop)
Headless (no GL/FMOD) Java harness against the shipped `class_files/`: **123 pass / 0 fail** — API level/version; `fbFrameSizeOk` incl. overflow; `fbShouldUseHostSpawn` for Linux/Windows/macOS; ids shared across game→stream→game; a real ffprobe/ffmpeg stream of a generated 64×48 clip fills the ring (20 frames, status 4, WAV extracted); seek retires the writer by generation; legacy `fbGameStop()` no-op on a stream and vice versa; scoped stops true once then false; stop = 0 ms on the caller, buffer detached; `head -c` child → exactly N frames; full-pipe child blocked in `write()` dies with 141 on stop; stale reader receives a frame after a new session started and does not write it; TERM-trapping child exits in 15 ms with its marker; TERM-ignoring child exits on stdin EOF; child ignoring TERM+PIPE force-killed at ~1.5 s; shutdown hook mode exits the JVM in 323 ms with the child's handler having run; zero `PZFB-*` threads / temp files after settling.
- [ ] **Not testable headless, needs in-game verification:** `fbCreate/fbIsReady/fbFill/fbLoadRaw*/fbDestroy` and the GL half of `fbStreamFrame` (the GL sequence is 1.7's exactly — `glBindTexture` + `glTexSubImage2D(0x0DE1,0,0,0,w,h,0x1908,0x1401,buf)` — only the buffer's allocator and lifetime changed), FMOD audio, the 2-hour memory soak (native memory should stay flat), destroy-before-ready.

## What Does NOT Work

### Direct GL calls from Lua/Kahlua thread
Any `GL11.glGenTextures()`, `glBindTexture()`, `glTexImage2D()`, `glTexSubImage2D()` called from the MainThread (where Kahlua runs) crashes the JVM with:
```
FATAL ERROR in native method: Thread[#66,MainThread,5,Main]:
No context is current or a function that is not available in the
current context was called.
```
**Must use `RenderThread.queueInvokeOnRenderContext()`.**

### Texture.setData(ByteBuffer) from Lua
Crashes for the same reason — it calls `glTexSubImage2D` directly inside `TextureID.setData()`. Cannot be used from Lua.

### Texture.getData() from Lua
Crashes the game immediately when called on any texture (blank or loaded). Cause unknown but likely GL-thread related.

### New Java classes in new packages
A class at `zombie/rtzomboid/FrameBufferTest.class` on the classpath is NOT visible to Lua. Kahlua's `LuaManager$Exposer.exposeAll()` is a hardcoded whitelist of ~990 specific classes. New classes are invisible to Lua regardless of package.

### New Java classes in existing packages
A class at `zombie/core/textures/FrameBufferTexture.class` (same package as exposed Texture class) is also NOT visible to Lua. The whitelist is per-class, not per-package.

### Custom Java class loaded from mod directory
`.class` files placed in the mod's directory structure (`mod/RTZomboid/zombie/...`) are NOT loaded by PZ. The classpath does not include mod directories. Only the PZ install directory `"."` and `projectzomboid.jar` are on the classpath.

### Extending PZ classes with Java 21
PZ is compiled with Java 25 (class file version 69.0). Java 21 javac (class version 65.0) cannot compile against PZ's jar — "class file has wrong version" error. **Must use Java 25 javac.**

## Build Requirements

- **Java 25 JDK** — required to compile against PZ's classes
  - PZ ships Zulu JRE 25.0.1 (no javac)
  - System needs JDK 25: on Gentoo, `dev-java/openjdk-25.0.2`
  - Path on this system: `/usr/lib64/openjdk-25/bin/javac`

- **CFR Decompiler** — for decompiling Color.class to patch it
  - Downloaded to `/tmp/cfr.jar`
  - URL: `https://github.com/leibnitz27/cfr/releases/download/0.152/cfr-0.152.jar`

- **PZ install directory**: `/home/user/.local/share/Steam/steamapps/common/ProjectZomboid/projectzomboid/`

## Build Process

```bash
./build.sh            # everything below
./build.sh --deploy   # + install into the local PZ through pzfb.Setup (like a player)
```

What `build.sh` does:
1. Checks that `mod.info` `modversion` == `Color.java` `PZFB_VERSION` (the Lua compares major.minor).
2. Compiles `java/zombie/core/Color.java` with Java 25 against `projectzomboid.jar` → `class_files/Color*.class`. The vanilla part (lines 1–606) comes from a CFR decompile: re-diff it against a fresh `java -jar cfr.jar --outputdir build projectzomboid.jar zombie.core.Color` after every PZ update.
3. Compiles `java/pzfb/*.java` (Boot, Setup, Json) with `--release 17 -Xlint:all -Werror`. They have no PZ dependency.
4. Packages `class_files/pzfb-boot.jar`: the loader classes + `pzfb/classes/Color*.dat` + `index.txt`, `Main-Class: pzfb.Setup`, `Implementation-Version: <version>`, sorted entries, fixed timestamp.
5. Syncs `mod/PZFB/42/media/pzfb/`: `Color*.dat` (byte-identical to `class_files/*.class`; stale ones deleted) and `pzfb-boot.dat` (= the jar).

## Key Java Classes and Methods (Verified)

### Exposed to Lua (in LuaManager$Exposer whitelist):
- `zombie.core.textures.Texture` — the main texture class
- `zombie.core.textures.VideoTexture` — extends Texture, Bink video
- `zombie.core.textures.ColorInfo` — RGBA floats
- `zombie.core.Color` — RGBA floats (OUR REPLACEMENT TARGET)
- `zombie.core.textures.TextureID` — internal, holds GL id and dimensions
- `zombie.core.textures.TileDepthTexture` — has setPixel but only for depth maps

### Not exposed but accessible from Java:
- `zombie.core.opengl.RenderThread` — `queueInvokeOnRenderContext(Runnable)` dispatches GL work (strict FIFO; `RenderContextQueueItem.invoke()` catches `Throwable`, so a failing Runnable cannot kill the render thread)
- `org.lwjgl.opengl.GL11` — direct OpenGL calls (`glTexSubImage2D(int×8, ByteBuffer)` is the only one PZFB issues besides `glBindTexture`)
- `org.lwjgl.system.MemoryUtil` — `memAlloc(int)` / `memFree(ByteBuffer)` (LWJGL 3.4.1 in the 42.21 jar) for the 1.8 upload buffers
- `zombie.core.textures.TextureID` — `getID()` is public; no reflection needed (the PoC used reflection, 1.0.0+ does not)

### GL Constants Used:
- `0x0DE1` = GL_TEXTURE_2D
- `0x1908` = GL_RGBA
- `0x1401` = GL_UNSIGNED_BYTE
- `0x2801` = GL_TEXTURE_MIN_FILTER
- `0x2800` = GL_TEXTURE_MAG_FILTER
- `0x2600` = GL_NEAREST

### TextureID fields (historical — the PoC set these via reflection; since 1.0.0 PZ's own `Texture(width, height, flags)` constructor allocates the GL texture and PZFB only reads `getID()`):
- `id` (int) — OpenGL texture handle
- `width` / `height` (int) — logical size
- `widthHw` / `heightHw` (int) — hardware/GPU size

## Architecture Notes

### Thread Model
- **MainThread** — runs Kahlua Lua VM, game logic, events, UI logic (render/prerender Lua calls)
- **RenderThread** — owns the OpenGL context, processes SpriteRenderer queue, executes RenderContext queue
- UI's `render()` method runs on MainThread, NOT RenderThread. PZ's `drawTextureScaled` etc. queue draw commands to SpriteRenderer's ring buffer, which the RenderThread processes.

### Kahlua Exposure System
- `LuaManager$Exposer` extends `LuaJavaClassExposer`
- `exposeAll()` hardcodes ~990 classes via `setExposed(Class<?>)`
- `shouldExpose(Class<?>)` checks the `exposed` HashSet
- Only whitelisted classes have their methods/constructors accessible from Lua
- Methods of whitelisted classes that return non-whitelisted types: the returned Java object can be passed around in Lua but its methods cannot be called

### PZ Classpath
- Defined in `ProjectZomboid64.json`: `[".", "projectzomboid.jar"]`. With PZFB 1.9 installed: `[".", "projectzomboid.jar", "pzfb/pzfb-boot-<version>.jar"]` and `"mainClass": "pzfb/Boot"`.
- `"."` = PZ install directory. Before 42.22, class files here overrode jar contents. Since the jar is signed (42.22), a loose class in one of the jar's packages aborts the JVM. Loose classes in **new** packages still load (the jar has no such package).
- PZ does NOT add mod directories to the classpath.

## Performance Expectations

- `fbLoadRaw` reads a file and queues a GL upload. For a 256x240 NES frame (245KB), this should easily sustain 30fps.
- File I/O is the bottleneck, not GL upload. `glTexSubImage2D` for small textures is microseconds.
- For higher performance, `fbFill`-style direct ByteBuffer writes (no file I/O) could sustain 60fps easily.
- A future `fbSetPixels(texture, luaTable)` or similar could bypass file I/O entirely if Kahlua can pass arrays to Java efficiently.

## The loader (1.9.0) — why loose class files stopped working

**PZ 42.22.2 (2026-11-09) signs `projectzomboid.jar`.** It contains `META-INF/PROJECTZ.SF` and `PROJECTZ.EC`, signed with jarsigner using SHA256withECDSA and a self-signed "CN=Project Zomboid, O=The Indie Stone" certificate (created 2026-10-14). `java.lang.ClassLoader.checkCerts` requires every class of one package to carry the same signers. So an unsigned `zombie/core/Color.class` from `"."` next to TIS-signed `zombie.core.*` from the jar throws `SecurityException: class "zombie.core.Color"'s signer information does not match ...`. In the real game this aborts boot in `Model.<clinit>` ← `MainScreenState.main`, and PZ's crash handler then tries to delete `options2.bin`. The new `zombie.core.IntegrityReport` is **report-only**: it adds `jar=tampered`, `classpath=N` or `agents=N` to `Core.getVersion()` (logs, the version watermark, `version.txt`). MP login compares `getGameAndBuildVersion()`, which carries no tag.

**How 1.9.0 loads PZFB without touching the jar:**
- `pzfb.Setup` changes the launcher config. In `ProjectZomboid64.json` (and `.site.json` if present), `"mainClass"` becomes `"pzfb/Boot"` and `"classpath"` gains `"pzfb/pzfb-boot-<version>.jar"`. The jar name changes per version, so a running game that holds the old jar open never blocks an update on Windows. The three Windows alternate launchers (`ProjectZomboid64.bat`, `...ShowConsole.bat`, `...OpenGLDebug64.bat`) get the same two changes on their `SET PZ_CLASSPATH=` line and on the `-cp %PZ_CLASSPATH% zombie.gameStates.MainScreenState` java lines (both, including the fallback line), but only when that layout is recognised.
- `pzfb.Boot.main` runs first on the launcher's thread:
  - It reads `<Zomboid>/Lua/pzfb_boot.txt` (`classDir=`, written by `PZFBInit.lua` at every load; `<Zomboid>` is computed like `ZomboidFileSystem.getCacheDir`, honouring `-cachedir=`).
  - It reads the `Color*.dat` files there. If they are missing or invalid it uses the copy embedded in its jar (`pzfb/classes/`).
  - It validates them: magic, `major <= 44 + Runtime.version().feature()`, and that `this_class` matches the file name.
  - It defines them with `MethodHandles.privateLookupIn(zombie.core.Core, lookup()).defineClass(bytes)`: inner classes first, then `Color`. A Lookup-defined class gets the lookup class's protection domain, so no signer mismatch is possible.
  - It writes `pzfb_boot_status.txt` and the `pzfb.boot` system property (`Color.fbBootInfo()`), then `MethodHandles.publicLookup().findStatic(MainScreenState, "main").invokeExact(args)`. That is the same thread and the same arguments, and exceptions propagate unwrapped.
  - Every PZFB-side failure is caught: the game then starts with vanilla `Color`.
- **Why not a Java agent.** `-javaagent` under PZ's Windows exe launcher fails: `instrument.dll` cannot find `jli.dll` (ZombieBuddy and Minidoracat both ship native loader DLLs because of this), and an unsigned DLL is blocked by Windows 11 Smart App Control, so the game would not start. Verified in the Linux launcher (`ProjectZomboid64`, disassembled): config precedence is `-pzexeconfig` > `ProjectZomboid64.site.json` (replaces, does not merge) > `ProjectZomboid64.json`. Command-line args before a `--` are appended as JVM options. The only special-cased `mainClass` is `zombie/network/GameServer`, which selects Steam server init, so our `mainClass` gets client init like `MainScreenState`. The in-game Host button (`CoopMaster`) starts `java ... zombie.network.GameServer` with the client's `java.class.path` and fixed options, so hosting never runs `pzfb.Boot`.
- **Why not a custom system class loader** (`-Djava.system.class.loader`). With one in place, every `-javaagent` (ZombieBuddy on Linux, PZ_Optimization) aborts the JVM unless the loader implements `appendToClassPathForInstrumentation`.
- **Self-test.** Before writing anything, Setup runs `jre64/bin/java -Dpzfb.boot.dryrun=1 -cp <resulting classpath> pzfb.Boot` in the game folder. The dry run defines the classes, initialises `Color`, calls `fbApiLevel`/`fbVersion`, checks that every defined class has the game jar's protection domain, and checks that every inner class passes `getNestHost() == Color`. That is the JVM's own nestmate validation, which the render-thread upload Runnable relies on when it calls Color's private `fbFreeNative`. Any failure means no changes.
- **Failure modes.**
  - A PZ update or Steam "Verify integrity of game files" restores the stock JSON and `.bat` files. The game then starts vanilla and the panel says "launcher settings were reset".
  - If the `pzfb/` folder is deleted while the JSON still names `pzfb/Boot`, the launcher cannot find the main class and the game does not start. Steam "Verify" fixes it, and so does re-running the installer, which copies the jar again.
  - Stray loose `Color*.class` files (re-copied by another mod's installer) are harmless while Boot runs, because its classes are already defined when the class path would be searched.
- **PZ_Optimization** (its agent version, xD3I/PZ_Optimization on GitHub) edits only `classpath` and `vmArgs`, never `mainClass`. `AotCache.writeLauncher` keeps foreign classpath entries, and AOT mode stays off on a signed jar. ZombieBuddy edits only `vmArgs`.
- **Testing note (not a PZFB bug).** At the main menu, PZ's background video (`title_screen_background.bik`, a 1920×1080 `glTexImage2D` per frame through the render queue) can build a backlog that never drains. `RenderThread.flushInvokeQueue` runs at most ~10 ms of queued jobs per render iteration, and the render loop is vsync-bound (30 Hz on a 29.97 Hz display). New textures queued behind the backlog never get created. In tests this hit PZ with and without PZFB's loader equally, and never with `doVideoEffects=false`.

## Distribution / Installation (Solved — v1.6.0, revised v1.7.3, v1.8.0, v1.9.0)

Since 1.9.0 nothing goes into `<PZ>/zombie/core/`. The install puts `pzfb/pzfb-boot-<version>.jar` + `pzfb/boot.properties` into the PZ install folder and changes the launcher files (see "The loader" above). PZ does not load Java classes from mod directories, and a JVM restart is required. User-facing walkthrough: `docs/INSTALL.md`.

**How Workshop distribution works:**
1. Steam Workshop **blocks uploads** of `.class`, `.bat`, `.sh`, `.jar` and `.exe` files. The class files ship inside the mod as `42/media/pzfb/Color*.dat`, and the loader/installer jar as `42/media/pzfb/pzfb-boot.dat`.
2. When the mod's Lua **loads**, `PZFBInit.lua`:
   - writes `<Zomboid>/Lua/pzfb_boot.txt`;
   - checks `Color.fbPing()` / `Color.fbBootInfo()`;
   - reads `<Zomboid>/Lua/pzfb_boot_status.txt`.
   If PZFB is inactive, stale, or loaded the pre-1.9 way (loose files, `fbBootInfo()` missing or `""`), it generates a platform-specific install script. The script copies `pzfb-boot.dat` to `<PZ>/pzfb/pzfb-setup.jar` and runs `jre64/bin/java -cp pzfb/pzfb-setup.jar pzfb.Setup install` from the PZ folder. PZFBInit also prints a full `[PZFB]` report to console.txt and shows a panel pointing at the script, on the **main menu** (`OnMainMenuEnter`) and again when a game starts (`OnGameStart`), once per context per Lua environment.
3. The user runs the script and restarts PZ. Later PZFB updates take effect without reinstalling, because the loader reads the class files from the mod folder. A reinstall is only needed after a PZ update or file check resets the launcher, or when a PZFB update changes the loader itself.

**When PZFB's Lua runs at all (verified in the 42.21 Java + B42 Lua; this explains the Oct 2026 "panel never appears" reports):**
- `GameWindow.init` → `ZomboidFileSystem.loadMods("default")` → `LuaManager.init()` → `LuaManager.LoadDirBase()` loads `shared` then `client` Lua of the base game **and every mod in the main-menu list** → `OnGameBoot` → `MainScreenState.enter()` → `OnMainMenuEnter`. So a mod enabled in the main-menu list has its client Lua running at the main menu — which is why the panel can live there.
- `Core.ResetLua()` (mod list changed in the MODS screen, continuing a save whose mod list differs, options apply, "Force") does a full `UIManager.init()` + `LuaManager.init()` + reload and ends with `OnGameBoot` → `OnMainMenuEnter` → `OnResetLua`. Enabling PZFB in the MODS screen therefore shows the panel immediately.
- `IngameState.exit` (back to menu) re-inits UI + Lua and reloads all mods — **no Lua global survives a return to the menu**, so the panel re-shows each time the menu is entered while the files are missing (the files cannot have appeared without a restart anyway).
- **A new game copies the `default` list; continuing a save uses the save's own list** (`ModSelectorModel.lua: getSaveInfo(folder).activeMods`; UI: Load Game → MORE... → Choose Mods...). PZFB enabled in the main menu but not in the save → PZFB's Lua never runs in that game → no panel, no script. Most likely bulk cause of the Oct 4–7 reports.
- MP: `loadMods()` with `GameClient.client` loads `GameClient.instance.serverMods` (+ translation mods) only — a server list without PZFB means no PZFB on the client.
- Event handlers run through `caller.protectedCallVoid` (`Event.java`), so another mod's erroring handler cannot block ours.
- `getModFileWriter(modId, …)` returns null if `ChooseGameInfo.getModDetails(modId)` is null, or the name contains `..`, is empty or absolute; it writes `<commonDir>/<name>` creating dirs. `getAllModFolders` order is `workshop, steam, mods` — the first copy with the ID wins, so the script lands in the `common/` of **whichever PZFB copy PZ loaded** (the console names it).
- Kahlua exposes `Color` as a table of its public statics + `class` + `new` (`LuaJavaClassExposer.exposeStatics`): members outside the vanilla 42.21 set that are not `fb*` mean somebody else's `Color.class` is installed → "foreign Color" hint (never a hard error; a future PZ build adding a static would trip it too — update `VANILLA_COLOR_MEMBERS` when re-diffing the vanilla class).
- Other ways to end with no panel: class files already installed by another mod (LPVGC copies PZFB's `.dat` files from its own main-menu installer — then no panel is **success**), an incomplete Workshop download (no `42/mod.info`), another mod shipping a file at the same relative path, a non-writable `common/` or `<Zomboid>/Lua` (OneDrive, permissions — now reported per tier), Steam re-sync deleting files inside the Workshop folder (the `.txt` in `<Zomboid>/Lua` is the safe copy), panel hidden behind another mod's full-screen panel (we `bringToTop()`), PZ_Optimization's AOT classpath (below).

**PZ_Optimization interaction (Workshop 3805285544, static analysis of its classes — nothing executed):**
- It is 1193 loose class files copied into the game folder (same mechanism as PZFB) replacing ~190 game classes (`RenderThread`, `TextureID`, `SpriteRenderer`, `UIManager`, `UIElement`, `GameWindow`, `MainScreenState`, `LuaEventManager`, `KahluaTableImpl`, `LuaCompiler`, `MethodCaller`, `zombie/input/*` …) — but **not** `zombie/core/Color*`, so no file clash, and its "foreign file" logic only moves other mods' copies of classes *it* replaces.
- *(PZFB ≤ 1.8, loose class files only; PZ_Optimization's agent version keeps AOT off on a signed jar and never touches `mainClass`.)* Its `AotCache` (option "Warm-start cache (Java AOT)", on by default) rewrote `ProjectZomboid64.json`'s classpath to `[pzopt/aot/pzopt.jar, projectzomboid.jar]` **with `"."` removed**. Loose classes are only reachable if packed into `pzopt.jar`; it does include foreign loose classes, but the jar is rebuilt **one launch late** (fingerprint of each foreign file's size+mtime; a change triggers the build during that launch and takes effect on the next). So after installing/updating PZFB's class files the first launch still loads vanilla `Color` from the jar → "not installed" → user reinstalls → fingerprint changes → loop. Launching a second time without reinstalling works; turning the option off works. PZFB 1.8 detected it via the Lua global `PzoptUpdateDialog` and said so (removed in 1.9.0).
- Its `UiRetained` (option "UI: reuse windows that mods draw in", on by default) keeps a window's last draw commands and replays them while "nothing can have changed" (no mouse/key/wheel, and the element's Lua-table write counter `KahluaTableImpl.pzoptWrites` unchanged). A PZFB panel issues the identical `drawTextureScaled` every frame while only texture pixels change → stale frame replayed = "laggy video". `PZFBInputPanel:prerender` writes `self._pzfbFrame = (self._pzfbFrame or 0) + 1` every frame so the counter changes; all PZVP/PZEMU/PZDOOM video panels are PZFBInputPanels. Unverified in game.
- Its G1 tuning (`MaxTenuringThreshold=0` etc.) may also have aggravated 1.7's allocate-per-frame direct buffers; moot after the 1.8 memory model.

**PZ 42.20 Lua file-write allowlist (first stable B42, 2026-07-29):**
- `getFileWriter(name, createIfNull, append)` refuses any extension not in `LuaManager.ALLOWED_FILE_EXTENSIONS = Set.of("ini","cfg","txt","log","json")` (`json` added in 42.20.1) — it **silently returns nil**: no error, no console output. Extension match is case-sensitive lowercase (`getFileExtension` does not lowercase). It also rejects paths containing `..`.
- `getModFileWriter(modId, name, createIfNull, append)` has **no extension allowlist** (verified in 42.20.2 decompile) — writes into the mod's `common/` directory (`ChooseGameInfo.getModDetails(modId).getCommonDir()`), creating parent dirs. Rejects `..`, empty, and absolute filenames.
- `getFileReader` / `getFileInput` gained only the `..` check — no extension allowlist on reads.
- Script generation is therefore three-tier (v1.7.3): `getFileWriter` `.bat`/`.sh` (pre-42.20) → `getModFileWriter` into `common/` (42.20+) → `getFileWriter` `.txt` fallback (universal; bash runs it as-is on Linux, Windows users rename it).
- Risk note: `getModFileWriter`'s exemption looks like an oversight in TIS's hardening. If a future patch closes it, the `.txt` fallback tier still works.

**Shell gotchas learned the hard way (v1.7.3–1.7.4):**
- Java inner-class filenames contain `$`. In generated **bash** scripts they must be single-quoted: `"$SRC_DIR/Color$1.dat"` expands `$1` (script argument) and silently becomes `Color.dat`. This broke every runtime-generated Linux install from 1.6.0 to 1.7.2 — only `Color.class` was actually copied, `fbPing` still worked, and the crash surfaced later at first framebuffer use. In `.bat` files `$` is literal — Windows was never affected.
- In generated **.bat** scripts, never expand `%VAR%` unquoted inside a parenthesized `(...)` block. cmd expands `%VAR%` at PARSE time for the whole block, so a path containing `(x86)` closes the block at its `)` and real cmd aborts the entire script with `<rest of path> was unexpected at this time.` (v1.7.3 regression, hit every default `C:\Program Files (x86)` Steam install). Quoted expansions (`"%VAR%"`) inside blocks are parse-safe; goto-style flow avoids blocks entirely. Wine's cmd only warns and recovers — it is NOT a faithful parser oracle; test paren paths explicitly.
- Don't `setlocal enabledelayedexpansion` unless `!var!` is actually used — with it enabled, cmd eats `!` characters out of expanded paths at parse time.
- Under `set -e`, a `var=$(grep ...)` assignment aborts the script when grep finds nothing (non-zero exit). The libraryfolders.vdf scan uses `sed -n` instead.
- `ISButton` onclick handlers receive `(target, button, ...)` — target FIRST. Assuming button-first silently breaks handlers (a top-level panel has no `.parent`).
- In a `.bat` `FOR` set, a **quoted** wildcard is taken literally (`for %%F in ("%DIR%\Color*.class")` matches nothing); `pushd` into the folder and use a bare wildcard, doing per-file work through `call :label "%%~fF"` (found under wine while rebuilding the repo installers for 1.8.0).
- Wine's cmd only reaches a *pipe* with its output (not a file redirect) and `pause` hangs on `/dev/null` stdin — test runners use `echo | wine cmd /c call "<path>" 2>&1 | cat`.
- **Uninstall (1.9.0+):** `pzfb.Setup uninstall` (or the repo `uninstall.sh/.bat`) reverts the launcher changes and deletes `pzfb/`. Steam's "Verify integrity of game files" also restores the launcher files (they *are* in the game's manifest); after that, delete `<PZ>/pzfb`. Steam's Verify does **not** remove the loose `<PZ>/zombie/core/Color*.class` files of PZFB ≤ 1.8, which are not in the manifest. Remove those by hand or with the uninstaller: on PZ 42.22+ they stop the game from starting.

## Input Capture System (v2.0 — Solved)

### How PZ Keyboard Input Actually Works (Verified from Java Decompile)

The full pipeline, decompiled from `GameKeyboard.java` and `UIElement.java`:

```
KEY DOWN → GameKeyboard.update() → UIManager.onKeyPress(n)
  → iterates UI stack TOP-DOWN (last added = highest priority)
  → for each visible element with wantKeyEvents=true:
    → Java calls Lua onKeyPress(key)     [ALWAYS runs]
    → Java calls Lua isKeyConsumed(key)  [if true → consumed, stop walk]
  → if NOT consumed AND doLuaKeyPressed:
    → triggers Events.OnKeyStartPressed(key)
  → always: Events.OnCustomUIKeyPressed(key)

KEY HELD → UIManager.onKeyRepeat(n)  [same walk with onKeyRepeat]
KEY UP   → UIManager.onKeyRelease(n) [same walk with onKeyRelease]
  → if NOT consumed: Events.OnKeyPressed(key)  [NOTE: RELEASE triggers OnKeyPressed!]
```

Key insight: `onKeyPress(key)` runs BEFORE `isKeyConsumed(key)`. The handler always fires — consumption only controls whether the event propagates further.

### The Solution: PZFBInputPanel (ISPanelJoypad subclass)

`PZFBInput.lua` provides `PZFBInputPanel`, which uses three verified PZ mechanisms:

1. **`setWantKeyEvents(true)`** — opt into the UIManager key dispatch walk
2. **`isKeyConsumed(key)` returning true** — prevents key from reaching game bindings and lower UI elements
3. **`GameKeyboard.eatKeyPress(key)`** — belt-and-suspenders: sets per-key flag that suppresses the next release event entirely

For gamepad: raw polling via `isJoypadPressed(cid, n)` (≤ 42.16.3) / `JoypadButton.isButtonDown(cid, n)` (42.17+; PZFB 1.7.2+ shims both at load time), `isJoypadUp/Down/Left/Right(cid)`, and `getJoypadMovementAxisX/Y(cid)` provides frame-accurate input. `setJoypadFocus(playerNum, self)` is used as a best-effort for PZ-routed events but is **not required** — raw polling works independently of PZ's joypad focus system.

**Axis callbacks (1.8.0):** `onPZFBGamepadAxis` fires when `|value − lastReported| > 0.05`, where `lastReported` (`slot.reportedAxes[name]`) is the last value delivered to the callback — and once more when the stick returns into the ±0.05 center band (raw value, not snapped to 0). 1.4–1.7 compared against the *previous poll*, so a stick drifting back slowly (every step < 0.05) never fired and emulator D-pads stayed "stuck". `_seedControllerState` seeds `reportedAxes` from the hardware so the first poll after a grab fires nothing.

**Teardown (1.8.0):** `PZFBInputPanel:cleanup()` = `_safeRelease()` + `_removeEventListeners()` (idempotent). Needed because `ISUIElement:removeFromUIManager()` on a parent window does not notify children, and B42's `ISCollapsableWindow:close()` only hides. Listener registration lives in `_addEventListeners()` (no-op when registered) and `grabInput()` calls it, so a panel grabbed again after `cleanup()`/`close()` gets its death / main-menu / hot-plug listeners back.

**Controller auto-detection:** When `grabInput()` is called, all 16 GLFW controller slots are scanned via `isJoypadConnected(cid)`. Connected controllers are assigned to input slots (starting at slot 2) and immediately available for polling. Initial hardware state is seeded into each slot to prevent false press/axis events on the first polling frame. Hot-plug is supported via `Events.OnGamepadConnect` / `Events.OnGamepadDisconnect` listeners. Auto-detected slots are marked with `_autoDetected = true` and excluded from config persistence to avoid stale entries.

**Controller suppression:** When capturing, PZ's own gamepad processing is blocked via three mechanisms: (1) `JoypadState.controllers[cid].connected = false` stops PZ's Lua update loop, (2) `player:setJoypadBind(-1)` stops PZ's Java character movement from reading axes, (3) `JoypadState.controllerTest = true` prevents PZ's joypad activation from re-enabling the bind on button press. All three are enforced per-frame in prerender and restored on release.

**Key consumption:** All consumed keys use `GameKeyboard.eatKeyPress(key)` which skips the entire PZ release path (including `Events.OnKeyPressed` and Java-level debug handlers). Key releases are detected via raw `Keyboard.isKeyDown` polling in prerender.

**PlayStation button remapping:** On PS controllers (detected via `isPlaystationController()` + name/GUID checks for DualSense), face buttons are swapped (A↔B, X↔Y) in `_translateButton` so callbacks deliver position-correct constants matching physical layout.

For mouse: ISPanelJoypad's `onMouseDown/Up/Move/Wheel` handlers are overridden. `setCapture(true)` grabs mouse events even when cursor leaves the panel. `setWantExtraMouseEvents(true)` enables middle button and beyond.

### Known PZ Limitations (Verified)
- **`onMouseButtonUp` (inside panel) does not exist** — only `onMouseButtonUpOutside`. Extra mouse button (2+) releases are detected via raw `Mouse.isButtonDown(btn)` polling in prerender as a fallback.
- **`Events.OnKeyPressed` fires on key RELEASE**, not press. `OnKeyStartPressed` is the actual press event.
- **Two keyboards/mice on one machine are not distinguishable** — GLFW/LWJGL sees one keyboard state globally. Multiple controllers + keyboard is the realistic co-op path.

## Potential Future Enhancements

- **fbSetPixelData(Texture, byte[])** — accept pixel data directly from Lua/Java without file I/O (Kahlua array marshalling cost unknown).
- **Different pixel formats** — currently RGBA only. Could add RGB, grayscale, indexed color.
- **Texture resize** — recreate GL texture at different dimensions without creating a new Lua Texture.
- **Double buffering** — write to back buffer while front buffer displays, swap on vsync.
- **Ring-buffer `byte[]` reuse** — slots are fresh arrays per frame today (handed to Lua by reference, copied outside the lock); pooling would need a copy-under-lock protocol.
- **Startup orphan scan** — the shutdown hook can't run on SIGKILL / power loss / "End task"; a scan for leftover `pzemu-bridge`/`pzdoom` processes at PZFB load would clean those up.
- **`build.sh`** — regenerate the `.dat` copies and check `datFiles` automatically (manual today).
- **Multiple slots** — one game/stream slot is shared by every PZFB mod; sessions (1.8) make that safe but not concurrent. A second slot would let a video play on one TV while an emulator runs on another.

(Removed in 1.8.0: "Multiple framebuffers — current implementation uses static state" — framebuffers have been per-texture since 1.0.0.)
