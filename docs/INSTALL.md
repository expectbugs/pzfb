# Installing Video Framebuffer (PZFB) — step by step

PZFB is a **library**. On its own it draws nothing. You install it because another mod needs it:
**Zomboid Video Player (PZVP)**, **REAL Zomboid Console Emulation (PZEMU)**, **Zomboid DOOM (PZDOOM)**, or a third-party mod that lists PZFB as a requirement.

The install has one step more than a normal mod: **you run an installer once.** It copies PZFB's small loader into your Project Zomboid folder and tells PZ's launcher to start it. The loader loads PZFB, then starts the game normally. Steam Workshop refuses to distribute the files needed for this, and a mod cannot do it from inside the game, so PZFB writes the installer for you and you run it. Every screen below tells you exactly what you should see.

You need to do this **once**. You do it again **only** when the PZFB panel asks you to: usually after a Project Zomboid update (or Steam's "Verify integrity of game files") has reset PZ's launcher settings. PZFB updates on the Workshop take effect without reinstalling.

---

## 0. Coming from PZFB 1.8 or older? / "Project Zomboid won't start since the 42.22 update"

Project Zomboid 42.22.2 stopped accepting the way PZFB 1.8 and older were installed. Their class files make the game stop during startup, **even if the mod is disabled**.

- **If PZ does not start at all:** delete the old files first. Go to your **PZ install folder** (Steam → right-click Project Zomboid → Manage → Browse local files) → `zombie` → `core`, and delete `Color.class` and every `Color$….class` file there (`Color$1.class` … `Color$9.class`, sometimes `Color$10.class`). Then start PZ and continue with §1. (GitHub users can run `uninstall.bat` / `bash uninstall.sh` instead.)
- **If you used the "delete PROJECTZ.SF and PROJECTZ.EC from projectzomboid.jar" workaround:** PZ starts, and PZFB shows an **orange "Update Required"** panel saying PZFB now installs differently. Run the installer it points to (§3) and restart. That's it. If you want the original game jar back afterwards: Steam → Verify integrity of game files, start PZ, and run the installer from the panel once more (Verify also resets PZ's launcher settings).
- **If PZ starts and you see the orange panel:** just run the installer (§3).

---

## 1. Before you start — the two folders

| | Windows | Linux |
|---|---|---|
| **PZ install folder** (where `projectzomboid.jar` is) | `C:\Program Files (x86)\Steam\steamapps\common\ProjectZomboid\` | `~/.local/share/Steam/steamapps/common/ProjectZomboid/projectzomboid/` (note the **inner** `projectzomboid` folder) |
| **Your Zomboid user folder** (saves, `console.txt`) | `C:\Users\<you>\Zomboid\` — in Explorer's address bar type `%USERPROFILE%\Zomboid` and press Enter | `~/Zomboid/` |

The user folder is **not** the `media` folder inside the game install. If you don't know which Steam library PZ is in: Steam → right-click Project Zomboid → Manage → Browse local files.

---

## 2. Subscribe and enable

1. Subscribe to **Video Framebuffer** on the Workshop (and to the mod that needs it, e.g. PZVP/PZEMU/PZDOOM).
2. Start Project Zomboid.
3. Main menu → **MODS** → tick **Video Framebuffer** (and the mod that needs it) → Accept / back.

**What you should see:** right after the mod list is applied, a dark panel with a **red border** appears over the main menu:

> **Video Framebuffer - Setup Required**
> PZFB is not set up yet.
> An install script has been created for you:
> `<a green path>`
> *(instructions for your OS)*
> Then restart Project Zomboid.

with an **OK** button and a **Copy Path** button. The panel also appears the first time you load into a game (once per context). If it does **not** appear, go to §8.

> **Important: mods are per save in Build 42.** The main menu's **MODS** list is used for *new* games. **Each save has its own list** (Load Game → select the save → **MORE...** → **Choose Mods...**). If you continue a save whose list doesn't include PZFB, PZFB never runs and the mod that needs it does nothing. Enable PZFB (and PZVP/PZEMU/PZDOOM) for the save itself. On a multiplayer server, the **server's** mod list decides.

---

## 3. Run the install script

The panel shows the exact path — use **Copy Path** so you don't have to type it.

### PZ 42.20 and newer (current stable — this is you unless you deliberately run an old build)

The script is written **inside the mod folder itself**, in its `common` subfolder:

- Windows: `...\Steam\steamapps\workshop\content\108600\3698742271\mods\PZFB\common\pzfb_install.bat`
- Linux: `.../Steam/steamapps/workshop/content/108600/3698742271/mods/PZFB/common/pzfb_install.sh`

(`3698742271` is PZFB's Workshop ID. If you copied the mod into `Zomboid/mods/PZFB` instead, the script is in *that* folder's `common`.)

**Windows**
1. Click **Copy Path** on the panel (the button changes to "Copied!").
2. Open File Explorer, click in the **address bar**, press Ctrl+V to paste the path, press **Enter**. A black console window runs the script. (You can leave Project Zomboid open; restart it afterwards.)
3. **What you should see:**
   ```
   PZ install: C:\Program Files (x86)\Steam\steamapps\common\ProjectZomboid
   PZFB 1.9.0 installer
   ...
   Self-test: starting Project Zomboid's Java once with PZFB's loader...
     PZFB-BOOT-DRYRUN OK version=1.9.0 ...
   Updated: ProjectZomboid64.json
   ...
   SUCCESS: PZFB is installed.
   Restart Project Zomboid to activate it.
   ```
   then "Press any key". If Windows shows a SmartScreen/antivirus warning: the script only copies one file into your Steam folder and runs Project Zomboid's own Java. Open it in Notepad (right-click → Edit) if you want to check.
4. Restart Project Zomboid.

**Linux**
1. Click **Copy Path**.
2. Open a terminal and run (keep the quotes):
   ```
   bash "<paste the path here>"
   ```
3. **What you should see:** the same lines as above, ending in `SUCCESS: PZFB is installed.` If auto-detection fails, pass the install folder yourself: `bash "<script>" ~/.local/share/Steam/steamapps/common/ProjectZomboid/projectzomboid`.
4. Restart Project Zomboid.

If the installer prints **`PZFB was NOT installed`**, it changed nothing. It runs a self-test first and stops before touching anything when the test fails. The line starting with `ERROR:` says why; see §8.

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

## 5. What the installer does (and how to do it by hand)

The script does two things:

1. It copies `pzfb-boot.dat` from the mod's `42\media\pzfb\` folder to `<PZ install>\pzfb\pzfb-setup.jar`.
2. In the PZ install folder it runs `jre64\bin\java.exe -cp pzfb\pzfb-setup.jar pzfb.Setup install` (Linux: `jre64/bin/java -cp pzfb/pzfb-setup.jar pzfb.Setup install`).

That setup step:

- tests PZFB's loader against your game first, and changes nothing if the test fails;
- saves the loader as `pzfb\pzfb-boot-<version>.jar`;
- changes two entries in `ProjectZomboid64.json`, keeping a backup as `ProjectZomboid64.json.pzfb-backup`, and does the same to the `ProjectZomboid64*.bat` alternate launchers on Windows;
- deletes old PZFB class files from `zombie\core\`.

To do it by hand: do step 1 in Explorer (rename the copy to `pzfb-setup.jar`). Then open a command prompt **in the PZ install folder** (Windows: click the Explorer address bar there, type `cmd`, press Enter) and run the command from step 2.

GitHub users: `install.bat` / `bash install.sh` in the repo do the same from `class_files/pzfb-boot.jar` (optionally pass the PZ install folder as the first argument).

---

## 6. Confirm it worked

1. Start Project Zomboid.
2. **No red/orange PZFB panel** appears on the main menu. That is the success signal.
3. Open `Zomboid\console.txt` (user folder) and look for:
   ```
   [PZFB] Video Framebuffer v1.9.0 loaded (class files v1.9.0 active; loader: 1.9.0 ok moddir 10 classes).
   ```
4. Now the dependent mod works: PZVP opens with **INSERT**, PZEMU/PZDOOM show their entries when you right-click a TV (PZEMU needs a console item nearby). PZFB alone shows nothing — there is no PZFB window to open.
5. Optional developer check: start PZ with the `-debug` launch option and no PZVP enabled; **HOME** opens a small test framebuffer window (green box), **END** closes it.

PZ's version line (main menu corner, `console.txt`) now ends in `classpath=1`. That is Project Zomboid's own integrity report listing PZFB's loader jar; it is expected.

---

## 7. When the panel comes back

- **"PZFB was set up before, but Project Zomboid's launcher settings were reset"** — a PZ update or Steam's "Verify integrity of game files" restored PZ's original launcher files. The game works normally, just without PZFB. Run the install script again (§3) and restart.
- **Orange "Update Required"** — your PZFB was installed the old way (1.8 or older), or the loader fell back to an older built-in copy. Run the install script again and restart.
- **"The last time PZFB's loader ran, it could not load PZFB:"** followed by a reason — the loader started but refused to load PZFB (for example, the mod's files are damaged, or this PZ build is older than PZFB needs). The game itself runs normally without PZFB. Unsubscribe and resubscribe PZFB to repair the mod files, run the install script again, and if it persists post the `[PZFB]` lines from `console.txt` on the Workshop page.

---

## 8. Troubleshooting

**Project Zomboid doesn't start since updating to 42.22.**
Old PZFB 1.8 files are still in the game folder (§0): delete `<PZ install>\zombie\core\Color*.class`. If PZ still doesn't start and you installed PZFB 1.9 before, the `pzfb` folder in the PZ install folder may have been deleted while PZ's launcher still points at it. Steam → right-click Project Zomboid → Properties → Installed Files → **Verify integrity of game files** fixes that; then run the PZFB installer again.

**No panel, no script, nothing in `console.txt` mentions `[PZFB]`.**
PZFB's code did not run. Causes, in order of likelihood:
- You continued a save whose own mod list doesn't include PZFB (§2). Fix the save's list via Load Game → MORE... → Choose Mods...
- Multiplayer: the server's mod list doesn't include PZFB. Only the server owner can fix that.
- The Workshop download is incomplete (`...\3698742271\mods\PZFB\42\mod.info` missing) — Steam → right-click PZ → Properties → Workshop, or unsubscribe/resubscribe.

**The installer says `PZFB was NOT installed`.**
Read the `ERROR:` line above it. Common ones:
- *"projectzomboid.jar is not in ..."* — the script found the wrong folder; pass the PZ install folder as an argument (Linux) or use §5.
- *"this Project Zomboid build runs Java 21"* (or older) — your PZ build is older than PZFB supports; update Project Zomboid.
- *"the self-test failed"* — nothing was changed. Post the self-test line on the Workshop page.
- *"cannot write ..."* — close Project Zomboid completely and run the script again; make sure the game folder isn't read-only.

**I start PZ with the "alternate" launcher (ProjectZomboid64.bat).**
The installer sets those up too, as long as their layout is the standard one. It lists any it left unchanged ("Left unchanged: ..."); starting PZ through those runs it without PZFB. The normal Play button is not affected.

**The script says it cannot find your PZ install.**
Pass the folder as an argument (§3 Linux) or do it by hand (§5). On Windows the folder is the one that contains `projectzomboid.jar` and `ProjectZomboid64.exe`.

**`console.txt` mentions `members PZFB does not know`.**
Another mod that replaces game classes provides its own `Color` class. Two mods can't replace the same class; remove that mod's class files.

**The mod that needs PZFB still does nothing.**
Make sure *that* mod is also enabled for the save, read its own Workshop page (PZVP needs ffmpeg installed; PZEMU needs your own ROM files), and check `console.txt` for its lines (`[PZVP]`, `[PZEMU]`, `[PZDOOM]`).

**Windows version of PZ running under Proton on Linux.**
The panel offers a `.bat` script. Run it from a terminal with Wine/Proton's `cmd` in the folder that holds it, or use the native Linux build of PZ (recommended).

**Still stuck?** Post on the PZFB Workshop page with the `[PZFB]` lines from `console.txt` and, if you ran it, the installer's output. Those contain everything needed to help.

---

## 9. Uninstall

Unsubscribing or disabling the mod removes the Lua part. To remove the loader as well, use either option:

- **Steam (easiest):** Steam → right-click Project Zomboid → Properties → Installed Files → **Verify integrity of game files**. That restores PZ's original launcher files. Then delete the folder `<PZ install>\pzfb`. Delete it only **after** the Verify step: if the folder is gone while the launcher still points at it, PZ won't start until you run Verify.
- **Uninstaller:** in the PZ install folder run `jre64\bin\java.exe -cp pzfb\pzfb-setup.jar pzfb.Setup uninstall` (Linux: `jre64/bin/java -cp pzfb/pzfb-setup.jar pzfb.Setup uninstall`). GitHub users: `uninstall.bat` / `bash uninstall.sh` in the repo. It puts the launcher files back exactly as they were and deletes PZFB's files; delete the leftover `pzfb` folder after closing PZ if it says so.

Old PZFB 1.8 class files (`<PZ install>\zombie\core\Color*.class`) are not part of the game, so Steam's Verify ignores them. Delete them by hand (the uninstaller does it too).

PZFB itself stores nothing else in your user folder except the small `Zomboid\Lua\pzfb_*.txt` files (safe to delete). Dependent mods have their own folders (`Zomboid\PZVP`, `Zomboid\PZEMU`, `Zomboid\PZDOOM`) with your videos / ROMs / saves — delete those only if you want them gone.
