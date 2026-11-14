# PZFB — Video Framebuffer for Project Zomboid

The first-ever pixel-level framebuffer for Project Zomboid. Draw anything — emulators, video playback, dynamic visualizations, mini-games — all rendered at GPU speed inside PZ's UI.

PZFB is a **library mod**. It provides the framebuffer API that other mods use as a dependency.

PZFB on its own shows nothing in game. Install it because a mod needs it: [Zomboid Video Player](https://steamcommunity.com/sharedfiles/filedetails/?id=3699048819), [REAL Zomboid Console Emulation](https://steamcommunity.com/sharedfiles/filedetails/?id=3705757669), [Zomboid DOOM](https://steamcommunity.com/sharedfiles/filedetails/?id=3701963123), or a third-party mod that requires it.

## Installation

**Full step-by-step guide with troubleshooting: [docs/INSTALL.md](docs/INSTALL.md).** Short version:

### From Steam Workshop

1. Subscribe to **Video Framebuffer** (and to the mod that needs it).
2. Main menu → **MODS** → enable "Video Framebuffer". A red **"Setup Required"** panel appears right there on the main menu (it also appears when a game starts). If you continue an existing save, enable PZFB in **that save's** mod list too (Load Game → MORE... → Choose Mods...) — B42 saves carry their own list, and PZFB's code only runs if it is in the list that loads.
3. Run the install script the panel points you to (one-time setup):
   - **PZ 42.20+:** the script is generated inside the mod's `common/` folder — click **Copy Path**, then paste the path into Explorer's address bar and press Enter (Windows) or run `bash "<path>"` in a terminal (Linux). A `pzfb_install.txt` fallback copy is also written to `Zomboid/Lua/` (Linux: `bash` it as-is; Windows: rename to `.bat` first).
   - **Older PZ builds:** the script lands in `Zomboid/Lua/` as `pzfb_install.bat` / `pzfb_install.sh`.
4. Restart Project Zomboid. No panel = installed; `Zomboid/console.txt` says `[PZFB] Video Framebuffer v1.9.0 loaded (class files v1.9.0 active; loader: 1.9.0 ok moddir 10 classes).`

The install script copies PZFB's small loader (`pzfb/pzfb-boot-<version>.jar`) into your PZ install folder and points PZ's launcher at it, using Project Zomboid's own Java. Before changing anything it tests the loader against your game; if the test fails it changes nothing. The loader loads PZFB's Java classes from the mod folder and then starts the game normally. This is needed because PZ's mod system doesn't load Java classes from mod folders, and since PZ 42.22 the old way (loose `.class` files in the game folder) stops the game from starting. **PZFB updates need no reinstall.** You run the script again only when the panel asks, usually after a PZ update or Steam's "Verify integrity of game files" reset PZ's launcher settings. Details: `docs/TECHNICAL.md`.

Notes:
- **Upgrading from PZFB 1.8 or older on PZ 42.22+:** if PZ doesn't start, delete `<PZ install>/zombie/core/Color*.class` first. Then follow the panel. See [docs/INSTALL.md](docs/INSTALL.md#0-coming-from-pzfb-18-or-older--project-zomboid-wont-start-since-the-4222-update).
- PZ's version line shows `classpath=1` while PZFB is installed. That is Project Zomboid's own integrity report listing PZFB's loader jar.

### From GitHub

```bash
git clone https://github.com/expectbugs/pzfb.git
cd pzfb
./build.sh                      # (optional) rebuild class_files/pzfb-boot.jar from source
bash install.sh                 # auto-detects PZ; or: bash install.sh /path/to/ProjectZomboid/projectzomboid
# Windows: install.bat  (or: install.bat "C:\path\to\steamapps\common\ProjectZomboid")
# Symlink (or copy) the mod into PZ's mod directory:
ln -s "$(pwd)/mod/PZFB" ~/Zomboid/mods/PZFB
```

### Uninstall

Disabling/unsubscribing removes the Lua part only. To remove the loader: Steam → Verify integrity of game files (restores PZ's launcher files), **then** delete `<PZ install>/pzfb`. Or run `bash uninstall.sh` / `uninstall.bat` from the repo (or `jre64/bin/java -cp pzfb/pzfb-setup.jar pzfb.Setup uninstall` in the PZ folder), which reverts the launcher files exactly. Old 1.8 class files (`<PZ install>/zombie/core/Color*.class`) are not touched by Steam's Verify; delete them by hand. Details in [docs/INSTALL.md](docs/INSTALL.md#9-uninstall).

## For Mod Authors

Add PZFB as a dependency in your `mod.info`:

```
require=PZFB
```

### Quick Start

```lua
require "PZFB/PZFBApi"

local fb = nil

Events.OnGameStart.Add(function()
    if PZFB.isAvailable() then
        fb = PZFB.create(256, 240)  -- NES resolution
    end
end)

-- In your UI panel's render():
function MyPanel:render()
    ISPanel.render(self)
    if fb and PZFB.isReady(fb) then
        self:drawTextureScaled(PZFB.getTexture(fb), 0, 0, 512, 480, 1, 1, 1, 1)
    end
end

-- Update pixels:
PZFB.fill(fb, 255, 0, 0, 255)              -- solid red
PZFB.loadRaw(fb, "/path/to/frame.raw")      -- raw RGBA file

-- Clean up when done:
PZFB.destroy(fb)
```

### Input Capture

For interactive content (emulators, games), `PZFBInputPanel` provides full keyboard, mouse, and gamepad capture with four modes:

```lua
require "PZFB/PZFBInput"

local panel = PZFBInputPanel:new(100, 100, 512, 512, {
    mode = PZFBInput.MODE_EXCLUSIVE,           -- block all game input
    captureToggleKey = Keyboard.KEY_SCROLL,    -- press Scroll Lock to toggle capture
})
panel:initialise()
panel:addToUIManager()
panel:grabInput()

-- Event-driven:
function panel:onPZFBKeyDown(key) print("Down: " .. key) end
function panel:onPZFBKeyRepeat(key) end  -- fires every frame while held
function panel:onPZFBKeyUp(key) end
function panel:onPZFBMouseDown(x, y, btn) end
function panel:onPZFBGamepadDown(slot, button) end

-- Polling:
if panel:isKeyDown(Keyboard.KEY_LEFT) then ... end
local lx = panel:getGamepadAxis(2, "leftX")  -- analog stick

-- Action mapping (one binding per call):
panel:mapAction("jump", { key = Keyboard.KEY_SPACE })
panel:mapAction("jump", { gamepad = Joypad.AButton })
if panel:isActionDown("jump") then ... end

-- Input is auto-released on close, hide, player death, or menu return.
-- If the panel is a child of a window you remove, call panel:cleanup() first (1.8.0).
```

Modes: `MODE_EXCLUSIVE` (all input), `MODE_SELECTIVE` (registered keys only), `MODE_PASSIVE` (read-only), `MODE_FOCUS` (exclusive when mouse over panel). See `docs/API_REFERENCE.md` for full documentation.

## API Reference

### Framebuffer

| Function | Returns | Description |
|----------|---------|-------------|
| `PZFB.isAvailable()` | `boolean` | Check if class files are deployed |
| `PZFB.getVersion()` | `string\|nil` | Get PZFB version string |
| `PZFB.create(w, h)` | `fb\|nil` | Create framebuffer (NEAREST filtering) |
| `PZFB.createLinear(w, h)` | `fb\|nil` | Create framebuffer (LINEAR filtering) |
| `PZFB.isReady(fb)` | `boolean` | Check if GL texture is allocated |
| `PZFB.fill(fb, r, g, b, a)` | — | Fill with solid color (0-255 each) |
| `PZFB.loadRaw(fb, path)` | `boolean` | Load raw RGBA file (w*h*4 bytes, no header) |
| `PZFB.loadRawFrame(fb, path, idx)` | `boolean` | Load frame from concatenated raw file |
| `PZFB.fileSize(path)` | `number` | Get file size in bytes (-1 if not found) |
| `PZFB.getTexture(fb)` | `Texture\|nil` | Get PZ Texture for `drawTextureScaled()` |
| `PZFB.destroy(fb)` | — | Free GL resources (safe before `isReady`) |

Uploads (1.8.0): pixels are copied into native memory and freed on the render thread right after the GL upload; at most 3 uploads per framebuffer are in flight (extra ones return `false` — retry), and any upload whose size ≠ w×h×4 is refused.

### Sessions (1.8.0 class files)

The game process and the video stream share **one** slot. 1.8 tags every start with a session id so one mod can't stop or read another mod's session.

| Function | Returns | Description |
|----------|---------|-------------|
| `PZFB.hasSessions()` | `boolean` | Class files support session ids (`fbApiLevel() >= 2`) |
| `PZFB.sessionId()` | `number\|nil` | Id owning the slot (0 = none); nil when unsupported |
| `PZFB.ownsSession(id)` | `boolean` | `id` still owns the slot; true for nil/unsupported (legacy) |
| `PZFB.gameStart(...)` / `gameStartArgs(...)` / `streamStart(...)` | `number\|nil` | Now return the session id (nil with 1.7.x class files) |
| `PZFB.gameStop(id)` / `streamStop(id)` | `boolean\|nil` | Scoped stop when `id` given + supported; legacy stop otherwise |
| `PZFB.streamFrame(fb, idx, id)` | `boolean` | Scoped upload; false = not this frame (retry) |

Status getters (`gameStatus()`, `streamStatus()`, …) stay global — check `ownsSession(id)` first. Legacy `gameStop()`/`streamStop()` without an id now only end a session of their own kind.

### Audio (Direct FMOD — bypasses sound bank system)

| Function | Returns | Description |
|----------|---------|-------------|
| `PZFB.audioLoad(path)` | `boolean` | Load audio file from any absolute path |
| `PZFB.audioPlay()` | `boolean` | Start playback from beginning |
| `PZFB.audioPause()` | — | True pause (freezes position) |
| `PZFB.audioResume()` | — | Resume from paused position |
| `PZFB.audioStop()` | — | Stop and release audio |
| `PZFB.audioSetVolume(vol)` | — | Set volume (0.0–1.0) |
| `PZFB.audioSeek(posMs)` | — | Seek to position in milliseconds |
| `PZFB.audioGetPosition()` | `number` | Current position in milliseconds |
| `PZFB.audioGetLength()` | `number` | Total length in milliseconds |
| `PZFB.audioIsPlaying()` | `boolean` | Check if audio is playing |

### Streaming Video/Audio (ffmpeg)

| Function | Returns | Description |
|----------|---------|-------------|
| `PZFB.streamStart(path, scale, bufFrames)` | `number\|nil` | Start streaming (scale=0.0-1.0 of source); returns session id (1.8) |
| `PZFB.streamFrame(fb, frameIndex[, id])` | `boolean` | Load frame from ring buffer to texture (false = retry) |
| `PZFB.streamSeek(timeSec)` | — | Seek video (restarts ffmpeg; no-op unless a stream owns the slot) |
| `PZFB.streamStop([id])` | `boolean\|nil` | Stop streaming, free resources (scoped with an id) |
| `PZFB.streamStatus()` | `number` | 0=idle 1=probing 2=buffering 3=ready 4=done 5=error |
| `PZFB.streamWidth/Height()` | `number` | Detected scaled dimensions |
| `PZFB.streamFps()` | `number` | Detected FPS |
| `PZFB.streamDuration()` | `number` | Total duration in seconds |
| `PZFB.streamTotalFrames()` | `number` | Estimated total frames |
| `PZFB.streamAudioPath()` | `string` | Path to temp WAV (empty if not ready) |
| `PZFB.streamAudioReady()` | `boolean` | Enough audio data for playback |
| `PZFB.streamAudioDone()` | `boolean` | Audio extraction fully complete |
| `PZFB.audioPlayFrom(posMs)` | `boolean` | Stop + play from position (reliable seek) |
| `PZFB.ffmpegAvailable()` | `boolean` | Check if ffmpeg is on PATH |

### Video Conversion (ffmpeg, legacy)

| Function | Returns | Description |
|----------|---------|-------------|
| `PZFB.convertStart(input, outDir, w, h)` | `boolean` | Start async ffmpeg conversion |
| `PZFB.convertStatus()` | `number` | 0=idle, 1=running, 2=done, 3=error |
| `PZFB.convertError()` | `string` | Error message if status==3 |
| `PZFB.convertReset()` | — | Reset status to idle |

### Utilities

| Function | Returns | Description |
|----------|---------|-------------|
| `PZFB.listDir(path)` | `string` | List files in directory (newline-separated) |
| `PZFB.readTextFile(path)` | `string` | Read text file from any absolute path |
| `PZFB.copyFile(src, dst)` | `boolean` | Copy file to any path (creates parent dirs) |

### Game Process (Interactive Applications)

| Function | Returns | Description |
|----------|---------|-------------|
| `PZFB.gameStart(path, w, h, extraArgs)` | `number\|nil` | Launch game binary (stdout=RGBA frames, stdin=key events); returns session id (1.8) |
| `PZFB.gameStartArgs(path, w, h, argv)` | `number\|nil` | Same with an argv table — use for any path with spaces/Unicode |
| `PZFB.gameSendInput(keycode, pressed)` | — | Send key event. **Wire order: [pressed, keycode]** (pressed byte first) |
| `PZFB.gameIsRunning()` | `boolean` | Game session active (false right after a stop) |
| `PZFB.gameStatus()` | `number` | 0=idle, 1=starting, 2=running, 3=exited, 4=error (global) |
| `PZFB.gameError()` | `string` | Error message if status==4 |
| `PZFB.gameStop([id])` | `boolean\|nil` | Graceful stop: stdin EOF → broken pipe → SIGTERM (Linux) → 1.5 s → kill; never blocks |

Frames are uploaded via `PZFB.streamFrame(fb, frameIndex[, id])` — the game API shares the stream ring buffer. Starting a game ends a running stream and vice versa (the other mod sees `ownsSession()` turn false). Children should treat stdin EOF / a failed frame write as "save and exit" so the graceful stop lets them keep their saves.

### Input System

| Feature | API | Description |
|---------|-----|-------------|
| Capture modes | `PZFBInput.MODE_EXCLUSIVE/SELECTIVE/PASSIVE/FOCUS` | Control what gets consumed |
| Toggle key | `captureToggleKey` option | Lock/unlock input to panel with one key |
| Keyboard | `onPZFBKeyDown/Repeat/Up`, `isKeyDown()` | Full press/hold/release + polling |
| Mouse | `onPZFBMouseDown/Up/Move/Wheel`, `isMouseButtonDown()` | Click, drag, scroll |
| Gamepad | `onPZFBGamepadDown/Up`, `getGamepadAxis()` | Buttons, D-pad, analog sticks, triggers |
| Actions | `mapAction()`, `isActionDown()`, `getActionValue()` | Named actions with multi-input bindings |
| Multi-controller | `setSlotDevice()`, `setSlotAutoAssign()` | Keyboard+mouse + multiple controllers |
| Selective capture | `captureKey()`, `captureBinding()` | Consume specific keys or game bindings |
| Config | `saveInputConfig()`, `loadInputConfig()` | Persist to `~/Zomboid/Lua/` |
| Auto-cleanup | Automatic | Released on close, hide, death, menu return |
| Teardown | `cleanup()` (1.8.0) | For panels inside windows that get removed: release + remove all listeners, idempotent |

See [docs/API_REFERENCE.md](docs/API_REFERENCE.md) for full documentation.

## How It Works

PZ's Lua VM (Kahlua) has a hardcoded whitelist of ~990 Java classes. We replace `zombie.core.Color` — an already-whitelisted class — with a patched version that adds framebuffer methods. All OpenGL calls are dispatched to PZ's render thread via `RenderThread.queueInvokeOnRenderContext()`.

See [docs/TECHNICAL.md](docs/TECHNICAL.md) for the complete technical deep-dive.

## Building from Source

Requires Java 25 JDK (PZ B42 uses class file version 69.0).

```bash
./build.sh            # Color (Java 25) + loader (--release 17) → class_files/, pzfb-boot.jar, mod .dat files
./build.sh --deploy   # + install into the local PZ through pzfb.Setup
```

`build.sh` also syncs `mod/PZFB/42/media/pzfb/` (`Color*.dat` + `pzfb-boot.dat`) and refuses to build unless `PZFB_VERSION` (Color.java) equals `modversion` (mod.info). The Lua compares major.minor.

## FAQ

**Q: I installed PZFB and nothing happens in game.**
A: Correct — PZFB is a library and has no window of its own. Install the mod you actually want (PZVP, PZEMU, PZDOOM, …). The only visible PZFB UI is the setup panel when PZFB is not set up.

**Q: The "Setup Required" panel never appeared.**
A: Since 1.8.0 it appears on the main menu as soon as PZFB is enabled there. If you still see nothing: (1) you continued a save whose own mod list doesn't include PZFB — fix it via Load Game → MORE... → Choose Mods...; (2) on a server, the server's mod list decides; (3) PZFB is already set up — then no panel is success. `Zomboid/console.txt` has `[PZFB]` lines explaining exactly what was found. Full guide: [docs/INSTALL.md](docs/INSTALL.md).

**Q: Project Zomboid won't start since the 42.22 update.**
A: PZ 42.22 signs its game jar, and the loose class files of PZFB 1.8 and older now stop it during startup, even with the mod disabled. Delete `<PZ install>/zombie/core/Color*.class`, start PZ, and run the PZFB 1.9 installer from the panel. [docs/INSTALL.md §0](docs/INSTALL.md#0-coming-from-pzfb-18-or-older--project-zomboid-wont-start-since-the-4222-update).

**Q: `console.txt` says PZFB is NOT active although I ran the script.**
A: Read the `[PZFB]` block: it says whether PZFB's loader ran and what it reported, and names the script path and fallback. Did the installer end with `SUCCESS`? If it printed `PZFB was NOT installed`, nothing was changed; the `ERROR:` line says why. If the console mentions `members PZFB does not know`, another class-replacing mod provides its own `Color` class, and two mods can't replace the same class.

**Q: After a PZ update the setup panel came back**
A: PZ updates (and Steam's "Verify integrity of game files") can restore PZ's original launcher files. The game then simply starts without PZFB, and the panel says "launcher settings were reset". Run the install script again and restart. PZFB updates themselves need no reinstall since 1.9.0.

**Q: The panel says a script was generated, but there's no .bat/.sh in Zomboid/Lua**
A: You're on PZ 42.20+ — its Lua sandbox refuses to write `.bat`/`.sh` files there. PZFB 1.7.3+ writes the script into the mod's `common/` folder instead (full path shown on the panel, with a Copy Path button) plus a `pzfb_install.txt` fallback in `Zomboid/Lua/`. On PZFB ≤ 1.7.2 no script is generated at all on 42.20 — update PZFB.

**Q: How do I uninstall?**
A: Disable/unsubscribe, then Steam → Verify integrity of game files and delete `<PZ install>/pzfb` — or run the uninstaller (see Uninstall above).

**Q: Windows PZ under Proton on Linux: "CreateProcess error=193"**
A: Fixed in 1.8.0's class files (PZFB wrongly used the Linux host linker there). Running the native Linux build of PZ is still the better choice.

**Q: Where did the HOME/END test window go?**
A: Since 1.8.0 it only exists in debug mode (`-debug` launch option). It was a developer aid that every user without PZVP had live.

**Q: Can I use multiple framebuffers?**
A: Yes. Each `PZFB.create()` call returns an independent framebuffer. Create as many as you need.

**Q: What pixel format does `loadRaw` expect?**
A: Raw RGBA bytes, 4 bytes per pixel (R, G, B, A), no header, no compression. File size must be exactly `width * height * 4` bytes.

**Q: Does this work in multiplayer?**
A: The framebuffer is client-side only. Each client needs PZFB set up (the installer). The Lua mod can be required like any other mod. Hosting from the in-game Host button is unaffected: PZ starts its server process directly, without PZFB's loader.

## License

MIT — see [LICENSE](LICENSE).
