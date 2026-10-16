# Installing Video Framebuffer (PZFB) — step by step

PZFB is a **library**. On its own it draws nothing. You install it because another mod needs it:
**Zomboid Video Player (PZVP)**, **REAL Zomboid Console Emulation (PZEMU)**, **Zomboid DOOM (PZDOOM)**, or a third-party mod that lists PZFB as a requirement.

The install has one step more than a normal mod: **10 small Java class files have to be copied into your Project Zomboid folder.** Steam Workshop refuses to distribute `.class`, `.bat` and `.sh` files, and Project Zomboid only loads Java classes from its own install folder, so a mod cannot do this for you. PZFB writes a script that does the copy; you run it once. Every screen below tells you exactly what you should see.

You need to do this **once**, and again **only** when a PZFB update changes the class files (the panel will tell you — "Update Required").

---

## 0. Before you start — the two folders

| | Windows | Linux |
|---|---|---|
| **PZ install folder** (where `projectzomboid.jar` is) | `C:\Program Files (x86)\Steam\steamapps\common\ProjectZomboid\` | `~/.local/share/Steam/steamapps/common/ProjectZomboid/projectzomboid/` (note the **inner** `projectzomboid` folder) |
| **Your Zomboid user folder** (saves, `console.txt`) | `C:\Users\<you>\Zomboid\` — in Explorer's address bar type `%USERPROFILE%\Zomboid` and press Enter | `~/Zomboid/` |

The user folder is **not** the `media` folder inside the game install. If you don't know which Steam library PZ is in: Steam → right-click Project Zomboid → Manage → Browse local files.

---

## 1. Subscribe and enable

1. Subscribe to **Video Framebuffer** on the Workshop (and to the mod that needs it, e.g. PZVP/PZEMU/PZDOOM).
2. Start Project Zomboid.
3. Main menu → **MODS** → tick **Video Framebuffer** (and the mod that needs it) → Accept / back.

**What you should see:** right after the mod list is applied (PZ reloads its Lua), a dark panel with a **red border** appears over the main menu:

> **Video Framebuffer - Setup Required**
> PZFB class files are not installed.
> An install script has been created for you:
> `<a green path>`
> *(instructions for your OS)*
> Then restart Project Zomboid.

with an **OK** button and a **Copy Path** button. The panel also appears the first time you load into a game (once per context). If it does **not** appear, go to §7.

> **Already running the "Literally Playable Video Game Consoles" mod?** It installs PZFB's class files itself from its own main-menu prompt. If PZFB shows **no** panel after that, PZFB is installed and working — check `console.txt` for `[PZFB] Video Framebuffer v1.8.0 loaded`. Problems with that mod's own menus and devices belong on its Workshop page, not PZFB's.

---

## 2. Important: mods are per save in Build 42

Build 42 keeps **two** mod lists:

- **Main menu → MODS** — used for *new* games.
- **Each save has its own list** — Load Game → select the save → **MORE...** → **Choose Mods...**

If you turn PZFB on in the main menu and then **continue an existing save**, that save's own list is what loads. If PZFB isn't in it, PZFB's code never runs, you never see the panel, and the mod that needs PZFB does nothing. **Enable PZFB (and PZVP/PZEMU/PZDOOM) for the save itself.** On a multiplayer server the **server's** mod list decides; the server owner has to add them.

---

## 3. Run the install script

Where the script is depends on your PZ version. The panel shows the exact path — use **Copy Path** so you don't have to type it.

### PZ 42.20 and newer (current stable — this is you unless you deliberately run an old build)

The script is written **inside the mod folder itself**, in its `common` subfolder:

- Windows: `...\Steam\steamapps\workshop\content\108600\3698742271\mods\PZFB\common\pzfb_install.bat`
- Linux: `.../Steam/steamapps/workshop/content/108600/3698742271/mods/PZFB/common/pzfb_install.sh`

(`3698742271` is PZFB's Workshop ID. If you copied the mod into `Zomboid/mods/PZFB` instead, the script is in *that* folder's `common`. The console tells you which PZFB folder PZ loaded.)

**Windows**
1. Click **Copy Path** on the panel (the button changes to "Copied!").
2. Close Project Zomboid (recommended — the class files are picked up on the next start anyway).
3. Open File Explorer, click in the **address bar**, press Ctrl+V to paste the path, press **Enter**. A black console window runs the script.
4. **What you should see:** `PZ install: C:\Program Files (x86)\Steam\steamapps\common\ProjectZomboid` (or wherever yours is), then `SUCCESS: PZFB class files installed.` and `Restart Project Zomboid to activate.`, then "Press any key". If Windows shows a SmartScreen/antivirus warning: the script only copies files into your Steam folder; open it in Notepad to read it (right-click → Edit) if you want to check.
5. If it says it **could not find** your PZ install, see §5 (manual) or §7.

**Linux**
1. Click **Copy Path**.
2. Open a terminal and run (keep the quotes):
   ```
   bash "<paste the path here>"
   ```
3. **What you should see:** `PZ install: /.../ProjectZomboid/projectzomboid`, then `SUCCESS: PZFB class files installed.` and `Restart Project Zomboid to activate.` If auto-detection fails, pass the install folder yourself: `bash "<script>" ~/.local/share/Steam/steamapps/common/ProjectZomboid/projectzomboid`.

### PZ builds older than 42.20

The script lands in your user folder: `Zomboid\Lua\pzfb_install.bat` (Windows — double-click it) or `~/Zomboid/Lua/pzfb_install.sh` (Linux — `bash ~/Zomboid/Lua/pzfb_install.sh`).

---

## 4. The fallback: `pzfb_install.txt`

On 42.20+ PZFB **also** writes the same script as a plain text file, because text files are allowed everywhere:

- Windows: `C:\Users\<you>\Zomboid\Lua\pzfb_install.txt`
- Linux: `~/Zomboid/Lua/pzfb_install.txt`

Use it if the `common` folder is empty, read-only, or got cleaned by Steam:

- **Windows:** in Explorer turn on *View → Show → File name extensions*, rename `pzfb_install.txt` to `pzfb_install.bat`, double-click it.
- **Linux:** `bash ~/Zomboid/Lua/pzfb_install.txt` (bash doesn't care about the extension).

---

## 5. Manual install (no script at all)

The scripts only rename and copy files. You can do it by hand:

1. Open the mod's `.dat` folder: `<PZFB mod folder>\42\media\pzfb\` (e.g. `...\workshop\content\108600\3698742271\mods\PZFB\42\media\pzfb\`). It contains `Color.dat`, `Color$1.dat` … `Color$9.dat` — **10 files**.
2. Copy all ten somewhere (Desktop), rename each `.dat` to `.class` (`Color$1.dat` → `Color$1.class`; the `$` stays). Windows: make sure file name extensions are shown first.
3. In your **PZ install folder** create the folder `zombie`, and inside it `core` (they don't exist by default — that's normal).
4. Put the ten `.class` files into `<PZ install>\zombie\core\`. On Windows that is `...\steamapps\common\ProjectZomboid\zombie\core\`; on Linux `.../ProjectZomboid/projectzomboid/zombie/core/`.
5. Delete any **other** `Color*.class` there from older PZFB versions (e.g. `Color$10.class`, `Color$6$1.class`). They're harmless but useless.

GitHub users: `install.bat` / `bash install.sh` in the repo do the same from `class_files/` (optionally pass the PZ install folder as the first argument).

---

## 6. Confirm it worked

1. Start Project Zomboid.
2. **No red/orange PZFB panel** appears on the main menu. That is the success signal.
3. Open `Zomboid\console.txt` (user folder) and look for:
   ```
   [PZFB] Video Framebuffer v1.8.0 loaded (class files v1.8.0 active).
   ```
4. Now the dependent mod works: PZVP opens with **INSERT**, PZEMU/PZDOOM show their entries when you right-click a TV (PZEMU needs a console item nearby). PZFB alone shows nothing — there is no PZFB window to open.
5. Optional developer check: start PZ with the `-debug` launch option; **HOME** opens a small test framebuffer window (green box), **END** closes it. Without `-debug` these keys do nothing (since 1.8.0).

If instead you see an **orange** "Update Required" panel: your class files are from an older PZFB. Run the script again (§3) and restart.

---

## 7. Troubleshooting

**No panel, no script, nothing in `console.txt` mentions `[PZFB]`.**
PZFB's code did not run. Causes, in order of likelihood:
- You continued a save whose own mod list doesn't include PZFB (§2). Fix the save's list via Load Game → MORE... → Choose Mods...
- Multiplayer: the server's mod list doesn't include PZFB. Only the server owner can fix that.
- The Workshop download is incomplete (`...\3698742271\mods\PZFB\42\mod.info` missing) — Steam → right-click PZ → Properties → Workshop, or unsubscribe/resubscribe.

**`console.txt` has `[PZFB]` lines but says the class files are NOT installed, even though you ran the script.**
- Read the `[PZFB]` block: it names the script path, the fallback, the `.dat` folder and every reason a file could not be written.
- **PZ_Optimization users** ("PZ_Optimization - FPS Boost & Performance Fix"): its *Warm-start cache (Java AOT)* option is on by default. It takes `.` off the Java classpath and packs loose class files into its own jar **one launch late**. So: install PZFB, start PZ (it says "not installed"), **start PZ a second time without reinstalling** — now it is detected. Reinstalling in between restarts the cycle. Alternatively turn the option off (Options → PZ Optimization → Boot). If video looks frozen or laggy with that mod, set its mod compatibility to maximum / disable "UI: reuse windows that mods draw in"; PZFB 1.8 also works around it.
- **Another class-replacing mod** has put its own `zombie/core/Color.class` in the PZ folder — the console says `NOTE: zombie.core.Color has members PZFB does not know`. Two mods can't replace the same class; remove that mod's class files first.
- You copied the files into the wrong place: it must be `<PZ install>\zombie\core\`, next to `projectzomboid.jar`'s folder — not into `media`, not into the mod folder.

**The script says it cannot find your PZ install.**
Pass the folder as an argument (§3 Linux) or do the manual install (§5). On Windows the folder is the one that contains `projectzomboid.jar` and `ProjectZomboid64.exe`.

**`... was unexpected at this time.` when running the `.bat`.**
That was a bug in PZFB 1.7.3's generated script with `Program Files (x86)` paths, fixed in 1.7.4. Update PZFB and let it regenerate the script.

**The mod that needs PZFB still does nothing.**
Make sure *that* mod is also enabled for the save, read its own Workshop page (PZVP needs ffmpeg installed; PZEMU needs your own ROM files), and check `console.txt` for its lines (`[PZVP]`, `[PZEMU]`, `[PZDOOM]`).

**Steam "Verify integrity of game files" did not remove PZFB.**
Correct — the class files are not part of the game's file list, so Steam ignores them. See §8.

**Windows version of PZ running under Proton on Linux** — "CreateProcess error=193" when starting a game/video: fixed in PZFB 1.8.0 (needs the 1.8.0 class files). Running the native Linux build of PZ is still the better option.

**Still stuck?** Post on the PZFB Workshop page with the `[PZFB]` lines from `console.txt`. Those lines contain everything needed to help.

---

## 8. Uninstall

Unsubscribing/disabling the mod removes the Lua part. The 10 class files stay until you remove them (Steam's Verify Integrity does **not**):

- **Delete by hand:** `<PZ install>\zombie\core\Color.class` and `Color$1.class` … `Color$9.class` (and any other `Color*.class` from older versions). Then delete the empty `core` and `zombie` folders.
- **GitHub repo:** `uninstall.bat` / `bash uninstall.sh` (optionally with the PZ install folder as argument) removes exactly those files and lists what it removed.

Without the class files the vanilla `zombie.core.Color` inside `projectzomboid.jar` is used again — nothing else changes. Mods that depend on PZFB will show their "PZFB not installed" messages until you reinstall.

PZFB itself stores nothing in your user folder. Dependent mods have their own folders (`Zomboid\PZVP`, `Zomboid\PZEMU`, `Zomboid\PZDOOM`) with your videos / ROMs / saves — delete those only if you want them gone.
