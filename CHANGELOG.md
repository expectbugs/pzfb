# Changelog

## 1.9.0 (2026-11-14)

**Project Zomboid 42.22.2 would not start with PZFB installed. PZFB 1.9 installs a different way: run the installer once more.** The player-facing steps are the same as before: the panel appears, you run the script it points to, and you restart. Nothing new is asked of players.

### What broke (PZ 42.22.2, Steam build 26486631, 2026-11-09)
- TIS now ships `projectzomboid.jar` **signed** (`META-INF/PROJECTZ.SF` + `PROJECTZ.EC`, self-signed "CN=Project Zomboid, O=The Indie Stone"). The JVM refuses an unsigned class in a package that also holds signed classes. So PZFB's loose `zombie/core/Color*.class` files made the game abort at boot: `SecurityException: class "zombie.core.Color"'s signer information does not match signer information of other classes in the same package`, from `Model.<clinit>` in `MainScreenState.main`. This happened whether or not the mod was enabled, because the files live in the game folder. Reproduced in the real game. The community workaround of deleting `PROJECTZ.SF/.EC` makes the jar unsigned again, at the cost of PZ's new `IntegrityReport` showing `jar=tampered`. The vanilla `Color` class itself is unchanged in 42.22.2 (first 605 lines byte-identical).

### New install mechanism: PZFB's loader (`java/pzfb/`, `class_files/pzfb-boot.jar`)
- **`pzfb.Boot`.** The game launcher starts it instead of the game. `pzfb.Setup` sets `ProjectZomboid64.json` `"mainClass"` to `pzfb/Boot` and adds `pzfb/pzfb-boot-<version>.jar` to `"classpath"`. Before any game code runs, Boot defines PZFB's `zombie.core.Color` classes through a full-privilege `MethodHandles.Lookup` on `zombie.core.Core` from the game jar. They get the game jar's protection domain, so the signed jar is never touched. Boot then calls `zombie.gameStates.MainScreenState.main` with the same arguments on the same thread, with exceptions unwrapped. It never throws and never exits because of PZFB: on any problem the game starts with its own `Color`. There are no Java agents and no native code (`-javaagent` does not work under PZ's Windows launcher, and unsigned DLLs are blocked by Windows 11 Smart App Control).
- **Class files come from the mod folder.** PZFB's Lua writes the mod's `media/pzfb` path to `<Zomboid>/Lua/pzfb_boot.txt` at every load, and Boot reads the `Color*.dat` files from there. **A Workshop update of PZFB no longer needs a reinstall.** The copy embedded in the loader jar is the fallback. Every class file is checked before anything is defined: magic, Java version, and that the class name matches the file name. Inner classes are defined before `Color`. Boot reports to `<Zomboid>/Lua/pzfb_boot_status.txt` and to the `pzfb.boot` system property.
- **`pzfb.Setup install|uninstall|status`** is a single installer for Windows and Linux. It is run with PZ's own Java (`jre64/bin/java`).
  - It reads and writes the launcher JSON with an order-preserving parser that keeps every other key, including the Windows `"windows"` per-OS `vmArgs` section, other mods' entries (PZ_Optimization's agent, ZombieBuddy's `-agentlib`) and CRLF line endings.
  - It also patches `ProjectZomboid64.site.json` if present.
  - It patches the Windows alternate launchers `ProjectZomboid64.bat`, `ProjectZomboid64ShowConsole.bat` and `ProjectZomboidOpenGLDebug64.bat`, but only if their layout is recognised (`SET PZ_CLASSPATH=` plus `-cp %PZ_CLASSPATH% zombie.gameStates.MainScreenState`).
  - **Self-test before writing:** it starts PZ's Java once against the real game jar with `pzfb.Boot` in dry-run mode. That checks Color is PZFB's, that the protection domain matches the game jar, and that every inner class passes nest-host validation. If the test fails, nothing is changed.
  - Writes are a transaction: a backup is taken once (`*.pzfb-backup`), and any failure restores the files already written. There is an in-place fallback when Windows refuses to rename over the JSON while PZ runs.
  - It deletes the loose `zombie/core/Color*.class` of PZFB 1.8 and older, and older loader jars.
  - The installer refuses a dedicated-server launcher, and chains to a non-standard `mainClass` (written to `pzfb/boot.properties`) instead of losing it.
  - `uninstall` reverts exactly these changes, byte for byte in tests.
- **If PZ's launcher gets reset** (a game update or Steam's "Verify integrity of game files"), the game simply starts without PZFB and the panel says why. There are no loose files left that could stop PZ from starting. With the loader installed, stray loose `Color*.class` files (for example re-copied by another mod's installer) are harmless, because Boot's classes are defined first.
- PZ's `IntegrityReport` honestly shows `classpath=1` (the loader jar). PZFB does not hide from it.

### Java (`Color.java`)
- `PZFB_VERSION` is `1.9.0`. New `Color.fbBootInfo()` returns the loader's one-line report (for example `1.9.0 ok moddir 10 classes`), or `""` when the classes came from loose files. Nothing else changed.

### Setup (`PZFBInit.lua`)
- The generated install scripts (`.bat` / `.sh` / `.txt`, same three tiers and locations) now copy `pzfb-boot.dat` to `<PZ>/pzfb/pzfb-setup.jar` and run `pzfb.Setup install` with PZ's Java. Only short relative ASCII paths reach `java.exe`, so the PZ folder may contain any characters.
- New panel and console reasons: not set up yet; **set up before but the launcher was reset** (decided without clock guesswork: a loader report saying "ok" while PZFB is inactive can only come from an earlier start); **the loader reported a problem** (its own messages are shown); **old loose-file install, migrate now** (works on an unsigned jar, but the next PZ update would stop the game); and stale class files.
- The success line shows the loader: `[PZFB] Video Framebuffer v1.9.0 loaded (class files v1.9.0 active; loader: 1.9.0 ok moddir 10 classes).`
- Removed the PZ_Optimization warm-start note, which applied to loose class files only.

### Build and repo installers
- `build.sh` builds Color (Java 25) and the loader (`--release 17`). It packages `class_files/pzfb-boot.jar` with sorted entries and a fixed timestamp, embeds the class files, and **syncs** `mod/PZFB/42/media/pzfb/Color*.dat` + `pzfb-boot.dat`; this manual step is gone. It checks that the `mod.info` and `Color.java` versions match. `--deploy` installs through `pzfb.Setup`.
- `install.sh/.bat` and `uninstall.sh/.bat` use `pzfb.Setup`. When Java or the jar is missing, the uninstallers fall back to removing loose files and point to Steam's "Verify integrity".

### Verified
- **Real game, PZ 42.22.2 on Linux with the signed jar:**
  - Boot failure with 1.8 files reproduced.
  - Panel → generated `pzfb_install.sh` → restart → PZFB active.
  - Framebuffer create + 10 render-thread uploads pass, the path that uses inner-class nestmate access.
  - Stray loose 1.8 files present with the loader → game still starts.
  - Launcher reset → "reset" panel → reinstall works.
  - Community-workaround state (unsigned jar + 1.8 loose files) → "migrate" panel → install → active.
- **Windows** (Wine 11, real Windows Zulu 25.0.5 JRE, `C:\Program Files (x86)` layout, real signed jar):
  - The generated `.bat` installs.
  - All three patched `.bat` launchers start the loader under cmd.
  - The repo `install.bat`/`uninstall.bat` work, and uninstall restores the JSON and the `.bat` files byte for byte.
  - The Windows exe launcher itself could not be run (`-javaagent` is known to fail there, which is why the loader uses `mainClass`).
- **Installer:** 48-check matrix covering the Linux JSON, Windows JSON with CRLF, the `.bat` files, refusals, a self-test failure, an unsigned jar, a PZ_Optimization-style JSON, and `site.json`.
- **Lua:** setup states run outside PZ with stubbed globals on both OSes.
- **Not a PZFB issue:** at the **main menu**, PZ's background video can build an endless render-queue backlog on a slow-refresh display (`RenderThread.flushInvokeQueue` runs only 10 ms of jobs per frame). Anything queued behind it waits, including new textures. This happened equally with and without the loader (same-jar A/B) and never with `doVideoEffects=false`. In game there is no menu video.

## 1.8.0 (2026-10-15)

**Class files rebuilt — re-run the installer once.** The set is now **10 files**: `Color.class` + `Color$1`…`Color$9` (`Color$10` and `Color$6$1` no longer exist). After the Workshop update the orange **"Update Required"** panel appears; run the regenerated install script and restart PZ. Stale `Color$10.class` / `Color$6$1.class` left in `zombie/core/` are harmless (nothing references them); the generated scripts and the repo installers delete old `Color*.class` before copying anyway. Vanilla `Color` base re-verified byte-identical to a fresh CFR decompile of the 42.21 jar (2026-09-28). `Color.fbPing()` → `"PZFB 1.8.0"`, `Color.fbApiLevel()` → `2`.

### Java (`Color.java`)
- **Fixed: out-of-memory crash in long sessions** — `OutOfMemoryError: Unable to allocate 229376 bytes` at `Color.fbStreamFrame` (PZEMU discussion "Bug crashing reports -42.18 MP", May 31; fix promised Jun 1). Every upload used to `ByteBuffer.allocateDirect` a fresh buffer that was only released when the GC eventually ran its Cleaner. Uploads (`fbFill`, `fbLoadRaw`, `fbLoadRawFrame`, `fbStreamFrame*`) now copy pixels into LWJGL native memory (`MemoryUtil.memAlloc`) on the caller thread and free it (`memFree`, in a `finally`) on the render thread right after `glTexSubImage2D`. At most **3 uploads in flight per framebuffer**; further ones return `false` until the render thread catches up — treat as "retry next frame". No `allocateDirect` remains. (PZ never binds a `GL_PIXEL_UNPACK_BUFFER`, verified across all 5193 `zombie/**` classes, so the immediate free after `glTexSubImage2D` is safe.)
- **Fixed: Windows PZ under Proton** failed to start any game/stream with `CreateProcess error=193, Invalid EXE format` (LordMode, May 22). A Windows JVM under Proton inherits `PRESSURE_VESSEL_RUNTIME` and sees `/usr/bin/flatpak-spawn` through Wine's `Z:` drive, so 1.7 took the Linux host-linker path. `useHostSpawn()` now also requires a Unix-like JVM (`'/'` separator and `os.name` not Windows).
- **Added: session ids for the shared game/stream slot** (`fbApiLevel() == 2`). `fbGameStart`, `fbGameStartArgv` and `fbStreamStart` return a session id (`int > 0`, one counter shared by games and streams). New `fbSessionId()`, `fbGameStopSession(id)`, `fbStreamStopSession(id)` (both end whatever session `id` owns — kind-agnostic) and `fbStreamFrameSession(tex, frameIndex, id)` (`false` if `id` is not current). Every background thread (ffprobe, audio extractor, video writer, game reader) carries its session id and re-checks ownership under the lock before every buffer write and every status/dimension write, so a stale reader can no longer write into a newer session's buffer or flip its status. A start returns its id even when the launch fails; the failed session then sits in status 4 (game) / 5 (stream) with the error set and owns the slot until stopped or replaced.
- **Changed: legacy `fbGameStop()` / `fbStreamStop()` are kind-scoped.** `fbGameStop()` ends the current session only if it is a game; `fbStreamStop()` only if it is a stream. Closing an idle PZDOOM window can no longer tear down a playing PZVP video, and closing PZVP can no longer null the buffer under a running PZEMU game ("Game read error" NPE). They remain id-unconditional for callers that pass none.
- **Added: graceful stop** (every explicit, scoped or implicit stop, and the JVM shutdown hook). The session ends immediately on the caller — id → 0, buffer detached, statuses 0, measured 0 ms, never blocks the Lua thread (the 2 s `join`s in `fbGameStop`/`fbStreamStop`/`startVideoStream` are gone). A daemon `PZFB-Reaper` thread then closes the child's stdin (EOF) → closes PZFB's read end of the child's stdout (EPIPE for a child blocked writing frames) → Unix: `Process.destroy()` (SIGTERM; skipped on Windows where it is `TerminateProcess`) → waits ≤ 1500 ms → `destroyForcibly()`. Emulators get time to write their saves. The shutdown hook runs the same sequence, now also kills stream ffmpeg helpers (1.7 only stopped the game), and waits (bounded, ≤ 4.5 s). Consequence: after a stop `fbGameIsRunning()` is `false` immediately although the process may live up to 1.5 s more.
- **Fixed: frame-size validation** — an upload whose byte length ≠ texture w×h×4 is refused (`fbFrameSizeOk`, long math, rejects overflow) instead of being over-read on the render thread. This is what happened when two mods shared the ring buffer at different dimensions.
- **Fixed: GL texture leak** when `fbDestroy` was called before the texture was ready: the delete is now always queued (strict FIFO after the texture's own `createTexture`) and checks `getID() != -1` inside the Runnable.
- `fbStreamSeek` is a no-op unless the current session is a stream; a seek retires the previous writer thread by generation instead of joining it.
- Built with Java 25 (`-Xlint:all`, zero warnings); 123-case headless harness (sessions, stop order, size checks, Proton predicate, real ffmpeg stream). GL/FMOD paths are unchanged apart from buffer lifetime and could only be verified in game.

### Lua API (`PZFBApi.lua`)
- **Added:** `PZFB.hasSessions()`, `PZFB.sessionId()`, `PZFB.ownsSession(id)`. `PZFB.gameStart()`, `PZFB.gameStartArgs()` and `PZFB.streamStart()` return the session id (nil with 1.7.x class files). `PZFB.gameStop(id)`, `PZFB.streamStop(id)` and `PZFB.streamFrame(fb, frameIndex, id)` are scoped when an id is given and the class files support it, and fall back to the legacy calls otherwise. Status getters stay global — check `PZFB.ownsSession(id)` first. See `docs/API_REFERENCE.md` → Sessions.

### Setup (`PZFBInit.lua`)
- **Fixed: "the Setup Required panel / install script never appears"** (five reports Oct 4–7). Detection and install-script generation now run when the mod's Lua loads (during PZ's Lua boot), and the panel is shown on the **main menu** — at boot, every time the menu is re-entered, and right after enabling PZFB in the MODS screen (`Core.ResetLua`) — as well as when a game starts; once per context. Root causes found in the PZ source: PZFB enabled in the main-menu list but not in the **save's own** mod list (B42 saves carry their own list: Load Game → MORE... → Choose Mods...), a server mod list without PZFB, or the class files already installed by another mod ("Literally Playable Video Game Consoles" copies PZFB's `.dat` files itself) — which is success, not failure.
- **Improved:** `console.txt` gets a full `[PZFB]` block: installed / stale / missing and why, which PZFB folder PZ actually loaded, the exact script path and command, the `.txt` fallback (always attempted on 42.20+, even when the `common/` copy succeeded), the reason for every tier that could not write, the `.dat` folder and the manual route. Success prints one line: `[PZFB] Video Framebuffer v1.8.0 loaded (class files v1.8.0 active).` The panel says where else it will appear and points at console.txt.
- **Added:** detection of a *foreign* `zombie/core/Color.class` (another class-replacing mod): console note + orange panel line explaining that two mods cannot replace the same class.
- **Added: PZ_Optimization awareness** (Workshop 3805285544, "PZ_Optimization - FPS Boost & Performance Fix"; LordMode, Sep 30). Its "Warm-start cache (Java AOT)" option (on by default) removes `"."` from the launcher classpath and packs loose class files into its own `pzopt/aot/pzopt.jar` one launch late, so PZFB is only detected on the **second** launch after installing; PZFB now says so (console + panel) instead of "not installed". Its retained-UI cache ("UI: reuse windows that mods draw in", on by default) replays a window's last draw commands while its Lua table is unchanged, which froze PZFB video at stale frames — `PZFBInputPanel:prerender` now writes one table field per frame so those panels are redrawn every frame. Both behaviours were found by static analysis of the mod's classes; in-game confirmation pending.
- **Changed:** `PZFB.AVAILABLE` / `PZFB.VERSION` are valid as soon as `PZFBInit.lua` has loaded, not only after `OnGameStart`.
- **Changed:** the HOME/END test window (`PZFBTest.lua`) is **debug-mode only** (`-debug` launch option; vanilla `getDebug()`). `PZFB.TEST_DISABLED` still turns it off. Before 1.8.0 every PZFB user without PZVP had those keys live in game.
- `datFiles` synced to the 10 shipped class files.

### Input (`PZFBInput.lua`)
- **Fixed:** analog-stick callbacks compare against the last value *reported* to `onPZFBGamepadAxis` (not the previous poll) and always report the final return into the center band once — a slow return no longer leaves consumers holding a stale deflection (PZEMU "stick → D-pad stuck").
- **Added:** `PZFBInputPanel:cleanup()` — public, idempotent teardown: releases capture (bindings, controller polling, joypad focus, cursor), destroys the invisible key proxy and removes all four event listeners. For panels that are children of a window being `removeFromUIManager()`'d (children are not notified). A panel shown and `grabInput()`'ed again after `cleanup()`/`close()` re-registers its safety listeners.

### Repo installers (GitHub installs)
- `install.sh/.bat`, `uninstall.sh/.bat` caught up with the 1.6–1.7.4 lessons: Windows layout (`ProjectZomboid\projectzomboid.jar`, no inner folder), explicit path argument checked first (Linux also accepts the outer `ProjectZomboid` folder), `sed` instead of `grep -oP` under `set -e`, parse-safe `.bat` (no `%VAR%` inside `(...)`, no delayed expansion, `chcp 65001`, goto-style), registry `InstallPath` + drive-letter sweep on Windows, Flatpak + `libraryfolders.vdf` on Linux, stale `Color*.class` removed before install, per-file listing. Uninstallers remove exactly the PZFB class files, list them, remove the empty `zombie/core` folders and say when there is nothing to remove. Tested against fake layouts and under wine (`Program Files (x86)`, `!` in paths, registry path).
- **Correction to earlier advice:** Steam's "Verify integrity of game files" does **not** remove the class files (they are not part of the game's manifest). Use the uninstaller or delete `<PZ>/zombie/core/Color*.class` by hand.

### Docs
- New `docs/INSTALL.md` — step-by-step install, uninstall and troubleshooting for Windows and Linux. `README.md`, `docs/API_REFERENCE.md`, `docs/TECHNICAL.md` updated for 1.8.0 (sessions, memory model, graceful stop, main-menu detection, PZ_Optimization, 10 class files).
- Removed `docs/test_framebuffer.lua` (PoC-era script with the pre-1.0 single-buffer API and a hardcoded RTZomboid path). `PZFBTest.lua` in the mod is the live test.

## 1.7.4 (2026-08-11)

Lua-only hotfix for a 1.7.3 regression. Class files unchanged.

- **Fixed:** The generated `pzfb_install.bat` aborted immediately with `<path> was unexpected at this time.` for anyone whose Steam lives under `C:\Program Files (x86)` — i.e. the default install, so most Windows users. The source-files check added in 1.7.3 expanded `%SRC_DIR%` unquoted inside a parenthesized `if (...)` block; cmd expands `%VAR%` at parse time, so the `)` in `(x86)` closed the block early and cmd aborted at parse — nothing was installed, regardless of whether the check would have passed. The check is now goto-style with the echoed path quoted; no `%VAR%` is expanded inside any `(...)` block anywhere in the script (the pre-42.20 `.bat` tier and the Windows `.txt` fallback carried the same block and are fixed by the same change; the Linux `.sh` was never affected).
- **Changed:** `setlocal enabledelayedexpansion` → plain `setlocal` in the generated `.bat`. Delayed expansion was never used (vestigial since 1.6.0), and leaving it on corrupts paths containing `!` at parse time.
- Test suite now runs the generated `.bat` under wine against a full default-install simulation (mod and PZ both under `Program Files (x86)`), both success and missing-source paths — the 1.7.3 suite only used parenthesis-free fake paths, which is how this slipped through.

## 1.7.3 (2026-08-10)

Lua-only release — class files are unchanged (still report 1.7.0; the 1.7.1+ patch-skew tolerance means existing installs are not prompted to re-run the installer).

- **Fixed:** Install-script generation on PZ **42.20+** (the first stable Build 42, released 2026-07-29). 42.20 added an extension allowlist to Lua's `getFileWriter` (`ini`/`cfg`/`txt`/`log`, `json` since 42.20.1) that **silently returns nil** for anything else — so `pzfb_install.bat`/`.sh` were never written and new subscribers got a setup panel pointing at a file that didn't exist. Generation is now three-tier: (1) `getFileWriter` `.bat`/`.sh` into `<Zomboid>/Lua/` on pre-42.20 builds, (2) `getModFileWriter` into the mod's `common/` folder on 42.20+ (it has no extension allowlist as of 42.20.2), (3) `pzfb_install.txt` into `<Zomboid>/Lua/` as a universal fallback (Linux: run with bash as-is; Windows: rename to `.bat`). The setup panel shows the full script path (wrapped), platform-specific instructions, the fallback location, and a **Copy Path** button (`Clipboard.setClipboard`).
- **Fixed:** The generated Linux `.sh` had silently broken installs since 1.6.0 — `$` in Java inner-class filenames was unquoted inside double quotes, so bash expanded `Color$1.dat` to `Color.dat` (positional arg): only `Color.class` was ever installed and the 11 inner classes were skipped, which passes the `fbPing` deployment check but crashes on first real use. Filenames are now single-quoted. The Windows `.bat` was never affected (`$` is literal in cmd).
- **Fixed:** The generated `.sh` could die mid-scan under `set -e` while parsing `libraryfolders.vdf` (grep's non-zero exit on non-matching lines aborted the script for custom-library users); the scan now uses `sed`. The explicit path argument (`$1`) was also only honored after auto-detection had already succeeded — it now takes top priority, so `bash pzfb_install.sh /path/to/pz` works when auto-detect fails.
- **Fixed:** The OK button on the Setup/Update panel had errored on click since 1.0.0 — PZ's `ISButton` calls `onclick(target, button)` with the target first, and the handler assumed it received the button. (Unnoticed because the flow ends in "restart PZ" anyway.)
- **Improved:** Generated installers now verify the `.dat` source files exist before copying; auto-detect a PZ install in the **same Steam library** as the Workshop mod folder via a relative path (covers custom library drives without any hardcoded letter); the `.bat` switches the console to UTF-8 (`chcp 65001`) so non-ASCII paths embedded in it survive cmd's codepage.
- **Internal:** Dead `findModFile` helper removed (its `getFileInput` absolute-path probes never worked — the global prepends the Lua cache dir). The `OnGameStart` handler is pcall-wrapped and reports errors to the console instead of dying silently. Verified against PZ 42.20.2: `ChooseGameInfo$Mod` moved to `zombie.gameStates` but remains Kahlua-exposed; vanilla `Color` is unchanged, so deployed 1.7.x class files keep working.

## 1.7.2 (2026-05-03)

- **Fixed:** Cross-version gamepad support. PZFB 1.7.1 only worked on PZ 42.17+ (the Apr 22 patch); 1.7.0 only worked on PZ 42.16.3 and earlier. Players who hadn't yet updated PZ to 42.17 saw the "nil function" gamepad crash if they were on PZFB 1.7.1, and players who HAD updated saw the same crash if they stayed on PZFB 1.7.0. PZFB now feature-detects the gamepad API at Lua load time and dispatches each call (`isJoypadPressed` vs `JoypadButton.isButtonDown`, the ten removed `getJoypad*Button` globals vs `JoypadButton.fromIndex`) to whichever surface the running PZ has. A single PZFB build now works on both sides of the Apr 22 PZ patch.
- **Internal:** All PZFB-internal call sites that touched the version-specific APIs (`_seedControllerState`, `_pollSingleGamepad`, `_translateButton`) now go through two load-time shims — `_isButtonDown(cid, n)` and `_translateRawButton(rawIndex, controllerId)` — defined once at the top of `PZFBInput.lua`. Console prints `[PZFB] Gamepad API: ...` on startup so users can confirm which path is active.

## 1.7.1 (2026-05-02)

- **Fixed:** Gamepad seeding crash on B42 build `22869276` (Apr 22 2026 patch and later). PZ removed the global `isJoypadPressed(cid, n)` and ten `getJoypad*Button(cid)` globals (`getJoypadAButton`, `BButton`, `XButton`, `YButton`, `LBumper`, `RBumper`, `BackButton`, `StartButton`, `LeftStickButton`, `RightStickButton`). PZFBInput.lua now uses `JoypadButton.isButtonDown(cid, n)` for raw button polling and `JoypadButton.fromIndex(rawIndex)` for raw-index → button-identifier translation. Without this fix, dismissing an emulator's welcome screen with a controller plugged in throws `Object tried to call nil in _seedControllerState`; pressing any face button afterwards would have thrown `Object tried to call nil in _translateButton`.
- **Changed:** Version-mismatch detector in PZFBInit.lua now tolerates patch-level skew between mod.info and the deployed class files. A 1.7.0 class file satisfies any 1.7.x mod release, so Lua-only patch updates ship through Workshop without forcing every subscriber to re-run the install script. Minor (`1.7 → 1.8`) and major version differences still surface the "Update Required" prompt.
- **Compatibility:** This release requires PZ Build 42 patch `22869276` (Apr 22 2026) or newer. The new gamepad APIs do not exist on earlier B42 builds; PZFB 1.7.0 supports only earlier builds. There is no PZFB version that works on both sides of the patch — pick the one matching your PZ install.

## 1.7.0 (2026-04-22)

- **Added:** `PZFB.gameStartArgs(binaryPath, width, height, argv)` — array-based launch that bypasses the argument splitter. Use this for any path that may contain spaces, quotes, backslashes, or non-ASCII characters (Windows usernames like `Adam Marzello`, OneDrive-redirected Documents folders, apostrophes, Cyrillic/CJK/accented-Latin usernames). Each element of `argv` is passed verbatim to the child process — no escaping, no quoting, no parsing. Legacy `PZFB.gameStart(...)` continues to work unchanged.
- **Added:** `Color.fbGameStartArgv(String, int, int, String[])` Java method (distinct name, not an overload, to avoid any Kahlua dispatch ambiguity). Kahlua auto-marshals a Lua table with 1-based numeric keys into the `String[]` parameter.
- **Fixed:** Child game processes now terminate cleanly on JVM exit via a registered shutdown hook — prevents orphaned emulator/bridge processes from piling up across PZ sessions when a consumer mod forgets to call `PZFB.gameStop()` in some exit path, or when PZ exits via the normal Quit button without closing the emulator window. Limitation: the hook does **not** run on SIGKILL, power loss, or Windows Task Manager "End task" — a startup-time orphan scan is deferred to a future release.
- **Added:** Upgrade-detection prompt — when Steam Workshop ships new Lua + `.dat` files but the user hasn't re-run the install script, `PZFBInit.lua` compares `Color.fbPing()`'s reported version against `mod.info` and, on mismatch, shows a visible on-screen "Update Required" panel with the path to a freshly regenerated `pzfb_install.bat` / `pzfb_install.sh`. This ensures no one is silently stuck with Lua-new / bytecode-old state where new Java methods (`fbGameStartArgv`, the shutdown hook, etc.) aren't available to the running game.
- **Documented:** Explicit quoting rules for the legacy `gameStart`; multiplayer limitations of the Game Process API (per-player client-local, no frame sync); shutdown-hook behaviour and caveats.
- Internal: bumped Java-side `PZFB_VERSION` constant to `"1.7.0"` (previously stale at `"1.5.0"`) so `fbPing()` reports the correct installed version for the mismatch check above.

## 1.6.0 (2026-04-22)

- **Fixed:** Windows argument parsing — `fbGameStart` now supports quote-aware splitting so paths containing spaces (e.g. `C:\Users\Adam Marzello\...`) work when wrapped in double quotes. Stderr is captured to a temp file and the first five lines surface in `gameError()` when a process exits before producing any frames — no more opaque "exited immediately" reports.
- **Fixed:** `ProcessBuilder` working directory is now set to the binary's parent, so co-located DLLs resolve on Windows and config-file writes land next to the binary rather than in PZ's working directory.
- **Fixed:** Install-script generation — Windows path detection corrected (`ProjectZomboid/projectzomboid.jar` on Windows, no inner `projectzomboid/` subdirectory as on Linux).
- **Changed:** Workshop distribution now ships class files as `.dat` (inside `42/media/pzfb/`) and auto-generates a platform-specific install script at runtime (`~/Zomboid/Lua/pzfb_install.bat` or `.sh`) with the correct mod directory path embedded. Workshop blocks `.class`, `.bat`, and `.sh` from being uploaded directly.
- **Changed:** `PZFB.VERSION` is now read from `mod.info` via `getModInfoByID("PZFB"):getModVersion()` (authoritative — covers Lua-only updates where the Java class files weren't rebuilt). `Color.fbPing()` remains the deployment check; its version string became a fallback.

## 1.5.2 (2026-04-12)

- **Gamepad suppression** — PZ character no longer responds to captured gamepad input
  - Three-layer suppression: Lua `connected = false`, Java `setJoypadBind(-1)`, `JoypadState.controllerTest = true`
  - Per-frame enforcement in prerender prevents PZ's joypad re-activation from overriding suppression
  - All modes (EXCLUSIVE, SELECTIVE, FOCUS) correctly suppress; PASSIVE correctly does not
- **Key press consumption via `eatKeyPress`** — ALL captured keys now use `GameKeyboard.eatKeyPress(key)` to prevent any PZ release handling, including `Events.OnKeyPressed` and Java-level debug key handlers (e.g., F7 vehicle texture editor). Key releases detected via raw `Keyboard.isKeyDown` polling in prerender.
- **PlayStation controller position-based button remapping** — on PS controllers (DualSense, DualShock, etc.), A↔B and X↔Y are swapped in `_translateButton` so `onPZFBGamepadDown` delivers physical-position-correct button constants. Detection via PZ's `isPlaystationController()` plus name/GUID checks for DualSense.
- **Mouse no longer captured globally in toggle mode** — removed `setCapture(true)` from `_toggleCapture()`, allowing parent window UI (title bar, close button) to remain functional during exclusive capture
- **SELECTIVE mode gamepad enforcement** — per-frame controller suppression now includes SELECTIVE mode

## 1.5.1 (2026-04-12)

- **Gamepad auto-detection** — controllers are now automatically detected and assigned to input slots when `grabInput()` is called. Zero configuration required from mod authors.
  - Scans all 16 GLFW controller slots for connected devices
  - Seeds initial hardware state to prevent phantom button/axis events
  - Respects manually-assigned slots (`setSlotDevice`) and auto-assign slots (`setSlotAutoAssign`)
- **Hot-plug support** — controllers connected/disconnected mid-session are handled automatically via `Events.OnGamepadConnect` / `Events.OnGamepadDisconnect`
- **New public API: `getConnectedControllers()`** — returns `{id, name}` table for building controller selection UIs
- **Fix: `_slotForController` fallback** — no longer incorrectly returns keyboard slot (1) when no controller matches; returns nil
- **Fix: `saveInputConfig` no longer persists auto-detected slots** — only manually-assigned controller slots are saved

## 1.5.0 (2026-04-07)

- **`fbCopyFile(src, dst)`** — copy any file to any path, creating parent directories. Useful for deploying binaries from Workshop mods (which block `.exe` uploads — bundle as `.bin`/`.dat`, copy at runtime).
- **Game process API** — bidirectional process I/O for interactive applications (emulators, games)
  - `fbGameStart(binaryPath, width, height, extraArgs)` — launch a game binary with stdin/stdout I/O
  - `fbGameSendInput(keycode, pressed)` — send key events to the game via stdin
  - `fbGameIsRunning()` — check if game process is alive
  - `fbGameStatus()` — 0=idle, 1=starting, 2=running, 3=exited, 4=error
  - `fbGameError()` / `fbGameStop()` — error handling and cleanup
  - Reuses stream ring buffer — game stdout frames uploaded via `fbStreamFrame()`
  - **Wire protocol note:** `fbGameSendInput(keycode, pressed)` sends bytes in order `[pressed, keycode]` on the wire (pressed byte first, then keycode byte), despite the Lua parameter order being keycode first
- **Pressure-vessel fix** — `buildHostProcess` now passes absolute paths through unchanged (previously all paths were prefixed with `/run/host/usr/bin/`, breaking game binaries at absolute paths)
- **Stream/game mutual exclusion** — `fbStreamStart` now stops any running game process, and `fbGameStart` stops any running stream (shared ring buffer)
- Lua wrappers: `PZFB.gameStart()`, `gameSendInput()`, `gameIsRunning()`, `gameStatus()`, `gameError()`, `gameStop()`
- Class file count: 11 (was 10 in v1.3.0)

## 1.4.0 (2026-04-05)

- **Input system v2.0** — complete rewrite of `PZFBInput.lua`
  - Base class changed from ISPanel to ISPanelJoypad for full gamepad support
  - Four capture modes: EXCLUSIVE, SELECTIVE, PASSIVE, FOCUS
  - **Capture toggle key** — user-definable key to lock/unlock input to framebuffer panel
  - **Keyboard**: `onPZFBKeyDown`, `onPZFBKeyRepeat` (held keys), `onPZFBKeyUp` callbacks + polling
  - **Mouse**: click, release, move, wheel callbacks with panel-relative coordinates
  - **Gamepad**: button press/release, analog stick axes, trigger callbacks + polling
  - **Multi-controller input slots** — keyboard+mouse as slot 1, controllers as slot 2+
  - **Auto-assign** — controller auto-detection on button press
  - **Action mapping** — named actions with multiple bindings (keyboard + gamepad + analog axes)
  - **Selective capture** — consume keys by keycode or game binding name (follows user rebinds)
  - **Automatic cleanup** — input released on close, hide, remove, player death, or menu return
  - **Config persistence** — save/load action mappings and settings to `~/Zomboid/Lua/`
  - Modifier key polling (`isModifierDown("shift"/"ctrl"/"alt")`)
  - Configurable escape handling (close panel, release capture, or treat as regular key)

## 1.3.0 (2026-04-03)

- **Streaming video playback** — zero disk usage for video
  - `fbStreamStart(path, qualityScale, bufferFrames)` — quality as fraction of source resolution (0.0-1.0)
  - `fbStreamFrame/Seek/Stop` — ring buffer with correct slot mapping
  - Auto-detects source dimensions, FPS, duration via ffprobe
  - Configurable buffer size (default 120 frames)
  - Writer thread throttles to playback speed (waits when buffer full)
  - Separate stderr handling — binary stdout stays clean for raw RGBA data
- **Streaming audio** — near-instant start (~2 sec), no OGG encoding
  - ffmpeg decodes audio to raw PCM, Java writes WAV with streaming header
  - FMOD loads with CREATESTREAM + ACCURATETIME for stream seeking
  - `fbAudioPlayFrom(posMs)` — reliable seek via stop/play-paused/seek/unpause
  - `fbStreamAudioDone()` — signals when WAV extraction is complete
  - Audio auto-reloads after extraction completes for full-duration seek support
  - Temp WAV auto-deleted on stop
- **Pressure-vessel container support** (Steam Linux Runtime)
  - Uses host's ld-linux with LD_LIBRARY_PATH from host's ld.so.conf
  - Reads host's /etc/ld.so.conf + includes for complete library path discovery
  - Clears JVM's LD_PRELOAD for child processes
  - Separate stderr handling for binary vs text process output
- `fbFFmpegDiag()` / `fbAudioSeekDiag()` — troubleshooting helpers
- Lua API wrappers for all stream methods
- Class file count: 10 (was 6 in v1.2.0)

## 1.2.0 (2026-04-03)

- **Audio playback via FMOD direct** — bypasses PZ's sound bank system entirely
  - `fbAudioLoad(path)` — load any audio file from any absolute path (OGG, WAV, MP3, etc.)
  - `fbAudioPlay()` / `fbAudioStop()` — start/stop playback
  - `fbAudioPause()` / `fbAudioResume()` — true pause/resume (freezes position)
  - `fbAudioSeek(posMs)` — seek to position in milliseconds
  - `fbAudioGetPosition()` / `fbAudioGetLength()` — query playback state
  - `fbAudioSetVolume(vol)` — volume control (0.0–1.0)
  - `fbAudioIsPlaying()` — check if audio is playing
- **Video conversion via ffmpeg** — runs ffmpeg in a background thread via ProcessBuilder
  - `fbConvertStart(input, outputDir, w, h)` — start async conversion
  - `fbConvertStatus()` — poll: 0=idle, 1=running, 2=done, 3=error
  - `fbConvertError()` / `fbConvertReset()` — error handling
  - `fbFFmpegAvailable()` — detect if ffmpeg is on PATH
- **Utility methods**
  - `fbListDir(path)` — list files in a directory (newline-separated)
  - `fbReadTextFile(path)` — read a small text file from any absolute path
- **Test script:** `PZFB.TEST_DISABLED` flag allows dependent mods to reclaim test keybindings. Test keys remapped from INSERT/END to HOME/END.
- Lua API wrappers for all new methods added to PZFBApi.lua
- Class file count: 6 (was 5 in v1.1.0)

## 1.1.0 (2026-04-03)

- Added `fbLoadRawFrame(tex, path, frameIndex)` — load a single frame from a concatenated raw RGBA file (for video playback, animations, etc.)
- Added `fbFileSize(path)` — get file size in bytes from Lua (needed to calculate total frame count since Lua sandbox has no io.*)
- Lua API wrappers: `PZFB.loadRawFrame()` and `PZFB.fileSize()`
- Class file count: 5 (was 4 in v1.0.0)

## 1.0.0 (2026-04-03)

Initial release.

- Multi-framebuffer support (create unlimited independent framebuffers)
- Thread-safe pixel updates (copy-on-queue, no shared buffer races)
- No reflection required (uses PZ's own GL texture allocation)
- Clean Lua API (`PZFB` module) with wrapper table handles
- Input capture module (`PZFBInputPanel`) for stealing keyboard from game
- NEAREST filtering by default (pixel-perfect for emulators)
- Optional LINEAR filtering for video playback (`PZFB.createLinear()`)
- Cross-platform install scripts (Linux + Windows)
- Deployment detection with user-friendly error UI on game start
- Resource cleanup via `PZFB.destroy()`
