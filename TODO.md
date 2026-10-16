# Next Major Release — TODO

Covers all four mods: **PZFB 1.8.0**, **PZEMU 0.8.0**, **PZDOOM 0.3.0**, **PZVP 1.1.0**.
Sources: full code audit (2026-10-15) + every Workshop comment/discussion on all four mods + GitHub issues.
Out of scope by decision: ZombieBuddy/Leaf-loader integration, CRT filters, new emulation engines/systems (no Sega CD, 32X, GBA, PSX, MAME, N64…).

Status legend: `[ ]` todo · `[~]` partial · `[x]` done · `[A]` needs Adam (in-game test, hardware, upload, decision)

Item numbers (#N) match the original list so nothing gets lost.

**Status as of 2026-10-15 (end of agent work):** Sections 1–6 done in the working trees (nothing committed, deployed or uploaded). Evidence: `/home/user/pz-release-next/agent_summaries/S1…S5`, the audits in the same folder, and the files named per item. Release artifacts: `/home/user/pz-release-next/{WORKSHOP_DESCRIPTIONS,CHANGE_NOTES,COMMUNITY_REPLIES.md,TEST_PLAN.md,RELEASE_CHECKLIST.md,DECISIONS_FOR_ADAM.md}`. Everything in-game, on Windows, on real hardware and every upload/post is Section 7 (`[A]`).

---

## Section 1 — PZFB core runtime: Java + Lua API  *(one class-file rebuild → users re-run the installer once)*

- [x] **#1 Out-of-memory crash fix** — `fbQueueUpload`: `MemoryUtil.memAlloc` on the caller, `memFree` in a `finally` on the render thread after `glTexSubImage2D`; cap 3 pending uploads per texture; no `allocateDirect` left; PBO-safety verified across all 5193 `zombie/**` classes (S1 §2 #1; `Color.java` 607–856). `[A]` GL path only verifiable in game (TEST_PLAN §1, §4 soak).
- [x] **#2 Frame-size check in `fbStreamFrame`** — `fbFrameSizeOk` (long math) in `fbQueueUpload`, `fbUploadBytes`, `fbStreamFrameImpl`, `fbLoadRaw*` (S1 §2 #2).
- [x] **#3 Session IDs** — C1 as built: starts return `int` id (also on failure), `fbSessionId/fbGameStopSession/fbStreamStopSession/fbStreamFrameSession`, `fbApiLevel()=2`, every background thread session-gated under the lock; Lua `hasSessions/sessionId/ownsSession` + id params (S1 §2 #3, §7 deviations; `PZFBApi.lua` 27–70, 335–498). Deviation: legacy `fbGameStop/fbStreamStop` are kind-scoped (DECISIONS #2).
- [x] **#4 Proton fix** — `fbShouldUseHostSpawn(...)` requires `fbIsUnixLike(os.name, sep)`; also gates `destroy()` in the reaper (S1 §2 #4).
- [x] **#5 Graceful game stop** — `fbEndSessionLocked` + daemon `PZFB-Reaper`: stdin EOF → close read end → Unix SIGTERM → 1500 ms → `destroyForcibly`; shutdown hook same, bounded join, also kills ffmpeg (S1 §2 #5). No joins on the Lua thread anymore.
- [x] **#6 Small leaks** — `fbDestroy` always queued (FIFO after creation, id checked inside); stale threads cannot write (sessions) (S1 §2 #6).
- [x] **#7 Rebuild & verify** — vanilla base identical to 42.21 jar; `PZFB_VERSION` 1.8.0; `mod.info` 1.8.0; 10 class files + 10 `.dat` byte-identical; `-Xlint:all` clean; 123-case harness; 38-case Lua stub test (S1 §4, §3). `datFiles` synced by the coordinator (10 names).

## Section 2 — PZFB setup, input & installers

- [x] **#8 "Setup panel / install script never appears"** — root causes found in the 42.21 Java/Lua (save-specific mod lists, server list, LPVGC pre-install, tier failures, PZ_Opt AOT); `detect()`+`prepareInstall()` at load time, panel on `OnMainMenuEnter` + `OnGameStart`, full `[PZFB]` console report, `.txt` always attempted, foreign-Color detection; 92-check harness (S2 §1, §6). `[A]` z-order/look of the main-menu panel in game (TEST_PLAN §5). A user's `console.txt` would still confirm the real cause for the Oct reports.
- [x] **#9 PZ_Optimization conflict** — static analysis of 3805285544: AOT classpath without `"."` + one-launch-late jar → detection loop; `UiRetained` write-counter → stale frames. Mitigations: console/panel explanation when `PzoptUpdateDialog` exists; `PZFBInputPanel:prerender` writes `_pzfbFrame` every frame (S2 §2). `[A]` unverified in game (TEST_PLAN §10, optional).
- [x] **#10 HOME/END test window → debug only** — `getDebug()` gate at load; `PZFB.TEST_DISABLED` still honoured (S2 §3; `PZFBTest.lua` 147–158).
- [x] **#11 PZFBInput fixes** — axis callbacks vs last *reported* value + final center report; public idempotent `cleanup()`; `_addEventListeners()` re-registration on `grabInput()`; 43-check harness (S2 §4). `[A]` slow-stick-return check with a real pad (TEST_PLAN §8).
- [x] **#12 Repo installers** — `install.sh/.bat`, `uninstall.sh/.bat` rewritten (Windows layout, `$1`/`%~1` first, sed not grep -oP, paren-safe/no delayed expansion/chcp, registry + drive sweep, Flatpak + vdf, stale `Color*.class` removal); fake-layout + wine suites 0 failures (S2 §5, §6).
- [x] **#13 Real uninstall path** — uninstallers list/remove exactly the PZFB files + empty dirs; "Verify Integrity does NOT remove" stated in scripts, README, INSTALL.md, descriptions, replies (S2 §5; Section 6).

## Section 3 — PZEMU bridge (C)

- [x] **#18 Old-CPU crash on Windows** — `-march=x86-64 -mtune=generic` in `make windows`, `make bmi2check`; OLD exe 30 BMI2 → NEW 0 / Linux 0 / SDL2 0 (S3 §4 #18). `[A]` real pre-BMI2 hardware if available (TEST_PLAN §11.7).
- [x] **#16 (bridge) Volume command** — keycode 68, `scale_sample` int32 gain in both audio callbacks, 0 = zeroed buffers, default 255 (S3 §1, §2).
- [x] **#19 (bridge) SRAM survives closing** — QUIT (21), stdin EOF/broken pipe/frame-write failure/SIGTERM = quit, periodic flush every 10 s when changed, atomic tmp+fsync+rename for SRAM and states; Linux 113–164 ms through PZFB 1.8's exact stop order, wine 31–64 ms (S3 §4). `[A]` in-game save → close → reopen (TEST_PLAN §2.3).
- [x] **#20 (bridge) Explicit pause on/off** — 19/20 idempotent, 18 toggle kept (S3 §2).
- [x] **#25 Windows Unicode paths** — `CommandLineToArgvW`, `_wfopen/LoadLibraryW/_wmkdir/_wremove/MoveFileExW`, UTF-8 internally; CJK path verified under wine; OLD exe failure reproduced (S3 §1, §4, §6). `[A]` real Windows (TEST_PLAN §11.4).
- [x] **(bridge) Windows stdin reader thread** — blocking `ReadFile` + ring buffer replaces `PeekNamedPipe` polling (S3 §3.1). Correction recorded in AVOID.md #21: the old loop failed on non-Win32 pipes (Linux harness via Wine), not on real Windows/Proton (S5 §6 item 6).

## Section 4 — PZEMU Lua: gameplay, UI, loot

- [x] **#16 (Lua) Volume control** — `PZEMUVolumeBar` + `-`/`=`/`M`, flash, default 50 % sandbox, `PZEMU_settings.ini`, sent after launch/on RUNNING/on change (S4 §1, §3).
- [x] **#17 Remappable keys** — `PZEMUBindings.lua` (`PZEMU_keys.ini`, validation, reserved keys, stealing), `PZEMUControlsPanel` editor, WASD presets per console, welcome shows live bindings (S4 §1, §3). 152-check pure-logic test.
- [x] **#19 (Lua) Graceful stop** — `sendQuit()` then scoped `PZFB.gameStop(id)`; deferred ~1 s legacy stop with hand-off heuristics on 1.7 class files (S4 §1 PZEMUGame).
- [x] **#20 (Lua) Scroll-Lock release → PAUSE ON** (19), ESC stays toggle (S4 §1 PZEMUWindow).
- [x] **#21 Window teardown** — `PZEMUWindow:close()` stops, `cleanup()`/fallback on both input panels, clears instance, `removeFromUIManager()`; `OnMainMenuEnter`/`OnPlayerDeath` close managed instance (S4 §1).
- [x] **#22 TV detection** — `instanceof(obj, "IsoTelevision")` (S4 §1 PZEMUMain 312).
- [x] **#23 Handheld battery drain** — real-time drain via `DrainableComboItem` uses, `HandheldBatteryMinutes` sandbox (default 600 = 10 h, max 1440, 0 = off), dead freeze + PAUSE ON, `UsesBattery` tag → vanilla Insert/Remove Battery recipes, auto-resume, fractional drain persisted in item modData `PZEMU_BatteryDrainAcc` so it accumulates across sessions (S4 §1). DECISIONS #3 resolved 2026-10-15 (was 60), `[A]` TEST_PLAN §2.9.
- [x] **#24 `CartridgeCountMultiplier = 0`** — returns before spawning; min-1 for positive multipliers (S4 §1 Distributions 450–470; DECISIONS #4).
- [x] **Session adoption** — id stored, `ownsSession` first in `update()` → `LOST`, scoped frames/stops (S4 §1 PZEMUGame 532–546, 830, 913, 953).
- [x] **#26 Game list** — `GAMES.md` (224 games, 7 systems) generated by `tools/gen_games_md.py` (found 2 data bugs); "How to add your own games and cartridges" section (S4 §1). Linked from description, README, notice panel.
- [x] **#27 "Genesis device menu won't open"** — LPVGC's menu (audit); PZEMU side: every silent path now a greyed option with tooltip reason (S4 §1 PZEMUMain 396). Reply drafted.
- [~] **#28 Git hygiene** — Linux `.dat` binaries present in the working tree (`pzemu-bridge.dat` rebuilt + 5 cores); `[A]` must be `git add`ed (RELEASE_CHECKLIST §2) — they are still untracked.
- [~] **#30 Optional** — done: "NES: …" prefixes, first-run ROM notice, cartridge-blowing (sandbox, off). Skipped (S4 §9): time-accurate loot (no reliable dates), custom-icon drop-in (documented manually in GAMES.md §4 instead), missing-ROM fallback animation, gamepad window control.

## Section 5 — PZDOOM 0.3.0 + PZVP 1.1.0

- [x] **#31 DOOM status bar** — root cause: upstream 1-byte `boolean` vs `(int *)&weaponowned[]`; 4 patches (int boolean, per-widget `numicons` + bounds, int shadow array for arms, `V_DrawPatch` NULL guard); face 100 % of status-bar frames over 420 s, IDKFA keys/arms drawn; old binary SIGSEGV at 49.2 s reproduced (S5 §3). Bonus: Windows `freopen(NUL)` frame-pipe fix (S5 §3.4). `[A]` TEST_PLAN §7.
- [x] **#32 Commit the doomgeneric patches** — `doom/patches/0001–0004`, `build.sh` pinned to `3b1d530`, idempotent apply, `--windows/--all/--install/--reset`, BMI2 refusal, fresh-clone build byte-identical (S5 §1, §6.3). `[A]` `git add doom/patches/`.
- [x] **#33 Only stop what DOOM started** — `started` + `sessionId`, scoped stop, `TAKEN` state, early return when not STARTING/RUNNING (S5 §1 PZDOOMGame).
- [x] **#34 `gameStartArgs`** — `{"-iwad", wad}` with legacy fallback (S5 §1).
- [x] **#35 Window teardown + TV detection** — real `close()`, `IsoTelevision` (S5 §1). Also fixed: 0.2.1 redeploy never ran (`findBinary()` early return) — stamp file now (S5 §4).
- [x] **#36 PZVP: only stop what PZVP started** — `started`/`sessionId`, `audioStop` only if loaded, `streamStop(id)` only if started, takeover message, `streamSeek` gated (S5 §1 PZVPPlayer).
- [x] **#37 PZVP: remove leftover `captureKey` calls** (S5 §1 PZVPWindow 43–45).
- [x] **#38 PZVP: stale `CLAUDE.md` + `tools/convert.sh`** — CLAUDE.md rewritten (145 lines), `convert.sh` deleted (S5 §1, §4). `[A]` `git rm tools/convert.sh`.
- [~] **#39 PZVP: verify APIs on 42.21** — static check of every PZ/PZFB call: nothing missing (S5 §6.7). `[A]` in-game run (TEST_PLAN §9) → then post the Seans reply.

## Section 6 — Docs, descriptions & release prep  *(after Sections 1–5)*

- [x] **#14 Docs** — pzfb `CLAUDE.md` (Key Facts 8, 15–22: 10 inner classes, 42.21, memory/session/stop/Proton/PZ_Opt/main-menu/LPVGC; Lua API 1.8; mapAction one-per-call), `docs/TECHNICAL.md` (memory model, session model, graceful stop, Proton, PZ_Opt, main-menu detection, 10 files, reflection notes fixed, stale future item removed), `docs/API_REFERENCE.md` (Sessions, Streaming section, scoped stops/frames, graceful stop, `cleanup()`, axis rule, test window, mapAction examples split), `README.md` (install/FAQ/uninstall/API tables/sessions), new `docs/INSTALL.md`; `docs/test_framebuffer.lua` deleted. pzemu: `CHANGELOG`, `CLAUDE.md` (protocol table, persistence, modules, settings files, LPVGC FYI, structure), `analog.md` (table + stale-listing notes), `AVOID.md` #21, new `README.md`, `mod.info` description. pzdoom: `CHANGELOG`, `CLAUDE.md` (build section, patches, redeploy, sessions, audio/frame facts), `mod.info` description. pzvp: `README.md`, new `CHANGELOG.md` (1.0.0 reconstructed + 1.1.0), `mod.info` description.
- [x] **#15 Workshop descriptions** — `pz-release-next/WORKSHOP_DESCRIPTIONS/{PZFB,PZEMU,PZDOOM,PZVP}.txt`: library-shows-nothing, panel on main menu + per-save mod lists, INSTALL.md link, 10 files, FAQ (LPVGC/TV&R → their pages, PZ_Opt two launches, Verify Integrity, Proton, MP, HOME/END), GAMES.md + how-to pointer, PZFB 1.8.0 recommended. `[A]` paste + upload.
- [x] **#13 (docs) Uninstall instructions** — README, INSTALL.md §8, all four descriptions.
- [x] **#29 Correct public statements** — standalone PZEMU correction comment + FAQ lines (no ROM renaming; saves unreliable before 0.8.0; Verify Integrity doesn't uninstall) in `COMMUNITY_REPLIES.md`, CHANGELOGs, descriptions.
- [x] **#40 Versions** — `mod.info` 1.8.0 / 0.8.0 / 0.3.0 / 1.1.0; `PZFB_VERSION` 1.8.0; dependents degrade on 1.7 class files (C5).
- [x] **#42 Paperwork** — CHANGELOGs ×4, `mod.info` versions + descriptions, `CHANGE_NOTES/*.txt` ×4.
- [x] **#43 Draft replies** — `COMMUNITY_REPLIES.md` (PZFB: Skooma Dealer, 𝕹𝖚𝖙𝖘, Brin, crimson.dolarhyde, Exsiuse, Djackz, LordMode, Vico + GitHub #1; PZEMU: Patzzzz, GURU/Pleasance, CristoAsrihell, Hits/114BRYSON, Moldi, Haggar, Renji, Lilo, corrections; PZVP: Seans [after test]; PZDOOM: SimKDT). `[A]` Adam posts.
- [x] Sync `datFiles` in `PZFBInit.lua` with the final class-file list (coordinator; 10 names verified).

## Section 7 — Needs Adam  `[A]`

- [A] **#41 Test plan** — `pz-release-next/TEST_PLAN.md` (12 sections, risk-ordered): class files + GL path, PZEMU play + SRAM, cross-mod sessions, 2 h soak, setup-panel flows incl. 1.7-class-file simulation, legacy degrade, PZDOOM status bar/redeploy, input axis, PZVP 42.21, PZ_Optimization (optional), Windows laptop (installer, bridge, Unicode, DOOM, old CPU), dedicated server (optional).
- [A] **Release** — `pz-release-next/RELEASE_CHECKLIST.md`: review/commit per repo (incl. the untracked files that must be added), `./build.sh --deploy`, real-copy sync of `~/Zomboid/mods/*` and Workshop staging, descriptions into `workshop.txt`, upload PZFB first then dependents, post replies, watch list.
- [x] **Decisions** — `pz-release-next/DECISIONS_FOR_ADAM.md` resolved 2026-10-15: #1 C3 `close()` fallback, #2 kind-scoped legacy stops, #4 min-1 carts, #5 panel re-show per menu entry, #6 `.bat` LF — kept; #3 battery default → 600 min (10 h), max 1440 — applied; #7/#8 PZEMU license / NeoGen-NeoClassic MIT notice — ignored unless it becomes an actual issue; #9/#10 LPVGC — not supported, no outreach, no port help.

## Section 8 — Third-party mods using PZFB

- [x] **#44 Audits** — `AUDIT_Literally_Playable_Video_Game_Consoles.md`: MINOR CONCERNS, not malicious — copies PZFB's `.dat` files via its own main-menu installer (the "Main Menu prompt" users describe), ships replacement `PZEMUMain.lua`/`PZEMU_Distributions.lua` + monkey-patches PZEMU UI, modified copy of the bridge, always deploys the Windows exe (broken on Linux → "code 127"), consent-less installer loophole, encoded-PowerShell restart, ~420 lines of PZEMU Lua without named credit; PZEMU repo has no license. `AUDIT_TV_Radio_ReInvented.md`: CLEAN, doesn't use PZFB; its VHS/static videos are what LPVGC shows when the emulator sends no frames; NeoGen DON TV + NeoClassic TV (LordMode) ship modified `PZVPWindow.lua` ×3 without the MIT notice.
- [x] Resulting tasks done this release: FAQ lines on all four pages redirecting LPVGC/TV&R issues to their own pages; PZEMU 0.8.0's shared logic lives in `PZEMUSettings`/`PZEMUBindings` (good design, not a compatibility promise — pzemu `CLAUDE.md` has an FYI, no rule); crimson.dolarhyde/Haggar replies explain which mod is which.
- [x] Licensing (DECISIONS #7/#8) — Adam, 2026-10-15: ignore unless it ever becomes an actual issue. No license added to PZEMU/PZDOOM, no message to LordMode about the MIT notice.
- [x] LPVGC (DECISIONS #9/#10) — Adam, 2026-10-15: not supported (nor any mod that forces ZombieBuddy). No outreach to Korhal, no help porting features, no compatibility promise; not broken on purpose either — its users are redirected to its own page.

### Follow-ups (not in this release)
- [ ] `build.sh`: regenerate `mod/PZFB/42/media/pzfb/*.dat` from `class_files/` and fail if `PZFBInit.lua`'s `datFiles` disagrees (manual today; the 12→10 change had to be synced by hand).
- [ ] PZFB startup orphan scan for `pzemu-bridge`/`pzdoom` leftovers (the shutdown hook can't run on SIGKILL / "End task").
- [ ] A second PZFB game/stream slot (sessions make sharing safe, not concurrent: a video on one TV + an emulator on another is still impossible).
- [ ] `PZFBInit.lua`: `VANILLA_COLOR_MEMBERS` must be refreshed whenever the vanilla `Color` class is re-diffed (a new PZ static would trip the foreign-class hint — only while PZFB is also missing).
- [ ] PZEMU: `SRAM_FLUSH_INTERVAL_MS` is compile-time (10 s); consider a sandbox/ini knob if anyone complains about disk writes.
- [ ] PZEMU: Pleasance's remaining asks — CRT shader, gamepad window control, missing-ROM fallback animation, custom-icon drop-in — explicitly not promised (see reply).
- [ ] PZEMU/PZDOOM: real-Windows run of the new stdin thread / `freopen(NUL)` / Unicode paths (only Wine so far) — TEST_PLAN §11.
- [ ] pzfb: `cfr.jar` → `.gitignore`; decide whether `TODO.md` lives in the repo.
- [ ] If PZ_Optimization's `_pzfbFrame` workaround doesn't hold in game (TEST_PLAN §10), the fallback advice is its "Mods: max compatibility" / disable "UI: reuse windows that mods draw in".

---

## Cross-section contracts (all agents code against these)

### C1 — PZFB 1.8 session API
Java (`zombie.core.Color`), new/changed in 1.8.0:
- `int fbApiLevel()` → `2`. (Absent ≤ 1.7.x; Lua treats absence as level 1.)
- `int fbGameStart(String bin, int w, int h, String args)`, `int fbGameStartArgv(String bin, int w, int h, String[] argv)`, `int fbStreamStart(String path, double scale, int bufFrames)` → now return the new **session id** (> 0; one counter shared by games and streams). **As built:** returned even when the launch fails (status 4/5; the failed session owns the slot until stopped/replaced).
- `int fbSessionId()` → id currently occupying the shared ring buffer, `0` if none.
- `boolean fbGameStopSession(int id)`, `boolean fbStreamStopSession(int id)` → stop only if `id` is current (true), else no-op (false). **As built:** both are kind-agnostic (either ends whatever `id` owns).
- `boolean fbStreamFrameSession(Texture tex, int frameIndex, int id)` → `false` if `id` is not current, else same as `fbStreamFrame`. **As built:** also `false` transiently when 3 uploads are already pending — retry, not "ended".
- Legacy `fbGameStop()`, `fbStreamStop()`: id-unconditional but **kind-scoped as built** (each ends the current session only if it is its own kind). `fbStreamFrame()` gains the #2 size check. **No joins** anywhere: `fbGameIsRunning()` is false immediately after a stop while the process may live ≤ 1.5 s.

Lua (`PZFBApi.lua`) 1.8.0:
- `PZFB.hasSessions()` → true iff class files report `fbApiLevel() >= 2` (pcall-guarded, cached).
- `PZFB.gameStart(...)`, `PZFB.gameStartArgs(...)`, `PZFB.streamStart(...)` → return the session id when `hasSessions()`, else `nil`.
- `PZFB.sessionId()` → current id, or `nil` when unsupported.
- `PZFB.ownsSession(id)` → `true` when unsupported or `id == nil` (legacy behavior); else `id == current`.
- `PZFB.gameStop(id)` / `PZFB.streamStop(id)` → `id == nil`: legacy stop; `id` given + supported: scoped stop; `id` given + unsupported: legacy stop.
- `PZFB.streamFrame(fb, frameIndex, id)` → scoped when `id` given + supported.
- Status getters stay global — consumers must check `ownsSession(id)` before trusting `gameStatus()/streamStatus()`.

### C2 — Graceful stop (PZFB 1.8)
Stopping a game session (explicit stop, scoped stop, implicit stop on a new start, JVM shutdown): end the session immediately (status 0; detach buffers so stale threads can't write) → close child **stdin** (EOF) → close child **stdout** read end (a child blocked writing frames gets EPIPE) → Unix: `Process.destroy()` (SIGTERM) → daemon reaper waits ≤ ~1500 ms → `destroyForcibly()`. Windows: `destroy()` is TerminateProcess, so skip it and rely on EOF/broken pipe (+ PZEMU QUIT) before the forced kill. The Lua/main thread never blocks; the shutdown hook waits synchronously (bounded). Children must treat stdin EOF and frame-write failure as "save and exit". **Built as specified** (PZEMU bridge and PZDOOM backend both honour EOF/EPIPE).

### C3 — `PZFBInputPanel:cleanup()`
Public, idempotent: releases capture and removes every event listener the panel registered; safe on child panels. Window teardown code calls `if panel.cleanup then panel:cleanup() else panel:releaseInput() end`. **As built:** PZDOOM/PZVP use `else panel:close()` (superset on 1.7.x), PZEMU `releaseInput()` + `_removeEventListeners()` — DECISIONS #1.

### C4 — PZEMU bridge wire protocol additions
Wire bytes `[value, keycode]` via `PZFB.gameSendInput(keycode, value)`:
| keycode | meaning |
|---|---|
| 0–15 | libretro joypad buttons (1/0) — unchanged |
| 16 / 17 | save / load state (on value ≠ 0) — unchanged |
| 18 | pause **toggle** — unchanged (legacy) |
| **19** | **PAUSE ON** (idempotent, on value ≠ 0) |
| **20** | **PAUSE OFF** (idempotent, on value ≠ 0) |
| **21** | **QUIT** — flush SRAM, exit cleanly (on value ≠ 0) |
| 64–67 | analog axes — unchanged |
| **68** | **VOLUME** — value 0–255 → linear gain value/255 (0 = mute); default gain 1.0 until set |
Plus: stdin EOF / broken pipe ⇒ QUIT; periodic SRAM flush when changed (atomic tmp+rename). **Built as specified.**

### C5 — Versions & compatibility
PZFB 1.8.0 (`PZFB_VERSION` + `mod.info`), PZEMU 0.8.0, PZDOOM 0.3.0, PZVP 1.1.0. Dependents must degrade gracefully when PZFB Lua is 1.8 but the deployed class files are still 1.7.0 (`PZFB.hasSessions()` false) — no errors, legacy behavior. **Built as specified** (all three dependents feature-detect; TEST_PLAN §6 verifies in game).
