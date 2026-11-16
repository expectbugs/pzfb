-- PZFB — Video Framebuffer: Startup Detection & Auto-Install
-- Checks whether PZFB's Java classes are active and sets PZFB.AVAILABLE.
-- When they are not (or are stale / installed the pre-1.9 way), generates a
-- platform-specific install script and shows the user where to run it.
--
-- How PZFB is installed (1.9.0+): PZ 42.22 signs projectzomboid.jar, and the
-- JVM refuses unsigned classes in a signed package, so the old loose
-- zombie/core/Color*.class files stop the game from starting. Instead, the
-- install script copies the mod's pzfb-boot.dat to <PZ>/pzfb/pzfb-setup.jar
-- and runs `pzfb.Setup install` with PZ's own Java. Setup points PZ's launcher
-- (ProjectZomboid64.json "mainClass", and the Windows .bat launchers) at
-- pzfb.Boot, which defines PZFB's Color classes next to the game jar's own
-- zombie.core classes before any game code runs, then starts the game.
-- Boot loads the class files from the mod folder named in
-- <Zomboid>/Lua/pzfb_boot.txt — this file rewrites it at every load — so a
-- Workshop update of PZFB needs no reinstall. Boot reports what it did in
-- <Zomboid>/Lua/pzfb_boot_status.txt and the "pzfb.boot" system property
-- (Color.fbBootInfo()); the panel uses both to explain problems.
--
-- Timing (1.8.0): detection runs when this file is loaded, i.e. during PZ's
-- Lua boot (GameWindow.init -> LuaManager.LoadDirBase), so PZFB.AVAILABLE is
-- correct before any event fires. The install scripts are generated right
-- away as well. The setup panel is shown on the MAIN MENU (OnMainMenuEnter —
-- a mod enabled in the main-menu mod list has its client Lua loaded at boot;
-- Core.ResetLua after a mod-list change also fires OnMainMenuEnter) and again
-- when a game starts (OnGameStart), once per context per Lua environment.
-- Returning to the menu or changing mods re-runs all Lua (LuaManager.init), so
-- a fresh environment shows it again — the classes cannot have appeared in
-- between without a restart anyway.
--
-- PZ 42.20+ (first stable B42, 2026-07-29): getFileWriter() only writes files
-- with an allowlisted extension (ini/cfg/txt/log/json) and SILENTLY returns
-- nil for anything else, so pzfb_install.bat/.sh can no longer be written to
-- <Zomboid>/Lua/. getModFileWriter() has no extension allowlist and writes
-- into the mod's common/ folder instead. Three-tier strategy:
--   1. getFileWriter("pzfb_install.bat"/".sh")  — PZ builds before 42.20
--   2. getModFileWriter() into the mod's common/ folder — PZ 42.20+
--   3. getFileWriter("pzfb_install.txt") — allowed on every build; Linux runs
--      it with bash directly, Windows users rename it to .bat. Always written
--      whenever tier 1 failed, even if tier 2 succeeded.

require "ISUI/ISPanel"
require "ISUI/ISButton"

PZFB = PZFB or {}
PZFB.AVAILABLE = false
PZFB.VERSION = nil
PZFB._checked = false
PZFB._promptShown = {}      -- context ("menu"/"game") -> true once the panel was shown
PZFB._installPrepared = false

-- The loader + installer jar, shipped as .dat (the Workshop refuses .jar/.class).
local BOOT_DAT = "pzfb-boot.dat"
-- Written by this file, read by pzfb.Boot at the next game start.
local BOOT_PATHS_FILE = "pzfb_boot.txt"
-- Written by pzfb.Boot at every game start, read by this file.
local BOOT_STATUS_FILE = "pzfb_boot_status.txt"

local function isWindows()
    return getFileSeparator() == "\\"
end

-- Find the directory containing the .dat files (mod's media/pzfb).
local function findDatDir()
    local sep = getFileSeparator()
    local modInfo = getModInfoByID("PZFB")
    if not modInfo then return nil end

    local dir = modInfo:getDir()
    if dir then
        -- Version dir is authoritative when available (absolute, resolved by PZ)
        local ok, vdir = pcall(function() return modInfo:getVersionDir() end)
        if ok and vdir then
            return vdir .. sep .. "media" .. sep .. "pzfb"
        end
        return dir .. sep .. "42" .. sep .. "media" .. sep .. "pzfb"
    end
    return nil
end

-- True when PZ loaded PZFB from a Workshop upload staging folder,
-- <Zomboid>/Workshop/<item>/Contents/mods/<mod>. (A subscribed copy lives in
-- .../steamapps/workshop/content/108600/..., lowercase, no "Contents/mods".)
-- Plain substrings: neither contains a Lua pattern character.
local function isStagedUploadCopy()
    local modInfo = getModInfoByID("PZFB")
    if not modInfo then return false end
    local ok, d = pcall(function() return modInfo:getDir() end)
    if not ok or not d then return false end
    local p = string.gsub(tostring(d), "\\", "/")
    return string.find(p, "/Workshop/") ~= nil and string.find(p, "/Contents/mods/") ~= nil
end

local function buildWindowsScriptLines(datDir, version)
    local L = {}
    local function add(s) table.insert(L, s) end
    add("@echo off")
    add("REM Paths below are stored as UTF-8; switch the console codepage to match.")
    add("chcp 65001 >nul")
    add("REM PZFB " .. version .. " - auto-generated installer.")
    add("REM Copies PZFB's loader (pzfb-boot.dat from the mod folder) into the Project Zomboid")
    add("REM install folder as pzfb\\pzfb-setup.jar and runs its setup with Project Zomboid's own")
    add("REM Java. Setup points PZ's launcher at PZFB's loader after testing it; if the test")
    add("REM fails it changes nothing. Undo: Steam - Verify integrity of game files.")
    -- Plain setlocal: delayed expansion is unused, and when enabled it eats
    -- "!" characters out of paths at parse time.
    add("setlocal")
    add("")
    add("set \"SRC_DIR=" .. datDir .. "\"")
    add("")
    -- goto-style, NOT a parenthesized block: %SRC_DIR% almost always contains
    -- "(x86)", and cmd expands %VAR% at parse time — an unquoted ")" inside a
    -- (...) block closes the block early and real cmd aborts with
    -- "<rest of path> was unexpected at this time."
    add("if exist \"%SRC_DIR%\\" .. BOOT_DAT .. "\" goto :srcok")
    add("echo ERROR: Mod data files not found at:")
    add("echo \"%SRC_DIR%\"")
    add("echo Launch Project Zomboid once to regenerate this script, or reinstall the mod.")
    add("pause")
    add("exit /b 1")
    add(":srcok")
    add("")
    add("REM Auto-detect PZ install directory")
    add("REM Windows: projectzomboid.jar sits directly in ProjectZomboid\\ (no inner projectzomboid subdir)")
    add("set \"PZ_DIR=\"")
    add("REM If this script lives inside the Workshop mod folder, PZ is usually in the same Steam library")
    add("if exist \"%~dp0..\\..\\..\\..\\..\\..\\..\\common\\ProjectZomboid\\projectzomboid.jar\" (")
    add("    set \"PZ_DIR=%~dp0..\\..\\..\\..\\..\\..\\..\\common\\ProjectZomboid\"")
    add("    goto :found")
    add(")")
    add("for %%P in (")
    add("    \"C:\\Program Files (x86)\\Steam\\steamapps\\common\\ProjectZomboid\"")
    add("    \"C:\\Program Files\\Steam\\steamapps\\common\\ProjectZomboid\"")
    add("    \"D:\\Steam\\steamapps\\common\\ProjectZomboid\"")
    add("    \"D:\\SteamLibrary\\steamapps\\common\\ProjectZomboid\"")
    add("    \"E:\\Steam\\steamapps\\common\\ProjectZomboid\"")
    add("    \"E:\\SteamLibrary\\steamapps\\common\\ProjectZomboid\"")
    add(") do (")
    add("    if exist \"%%~P\\projectzomboid.jar\" (")
    add("        set \"PZ_DIR=%%~P\"")
    add("        goto :found")
    add("    )")
    add(")")
    add("for /f \"tokens=2*\" %%A in ('reg query \"HKLM\\SOFTWARE\\WOW6432Node\\Valve\\Steam\" /v InstallPath 2^>nul') do (")
    add("    set \"STEAM_PATH=%%B\"")
    add(")")
    add("if defined STEAM_PATH (")
    add("    if exist \"%STEAM_PATH%\\steamapps\\common\\ProjectZomboid\\projectzomboid.jar\" (")
    add("        set \"PZ_DIR=%STEAM_PATH%\\steamapps\\common\\ProjectZomboid\"")
    add("        goto :found")
    add("    )")
    add(")")
    add("echo ERROR: Could not find Project Zomboid installation.")
    add("echo Edit this script and set PZ_DIR manually at the top, or see the Workshop page.")
    add("pause")
    add("exit /b 1")
    add(":found")
    add("echo PZ install: %PZ_DIR%")
    add("if exist \"%PZ_DIR%\\jre64\\bin\\java.exe\" goto :javaok")
    add("echo ERROR: Project Zomboid's own Java was not found:")
    add("echo \"%PZ_DIR%\\jre64\\bin\\java.exe\"")
    add("echo In Steam: right-click Project Zomboid - Properties - Installed Files - Verify integrity of game files. Then run this again.")
    add("pause")
    add("exit /b 1")
    add(":javaok")
    add("if not exist \"%PZ_DIR%\\pzfb\" mkdir \"%PZ_DIR%\\pzfb\"")
    add("copy /Y \"%SRC_DIR%\\" .. BOOT_DAT .. "\" \"%PZ_DIR%\\pzfb\\pzfb-setup.jar\" >nul")
    add("if errorlevel 1 goto :copyfail")
    -- From here on only short relative ASCII paths reach java.exe, so its
    -- command-line encoding never matters (PZ_DIR may contain any characters).
    add("cd /d \"%PZ_DIR%\"")
    add("\"jre64\\bin\\java.exe\" -cp \"pzfb\\pzfb-setup.jar\" pzfb.Setup install")
    add("if errorlevel 1 goto :setupfail")
    add("echo.")
    add("echo SUCCESS: PZFB is installed.")
    add("echo Restart Project Zomboid to activate it.")
    add("pause")
    add("exit /b 0")
    add(":copyfail")
    add("echo ERROR: Could not copy " .. BOOT_DAT .. " into \"%PZ_DIR%\\pzfb\\\".")
    add("echo Close Project Zomboid completely and run this script again.")
    add("pause")
    add("exit /b 1")
    add(":setupfail")
    add("echo.")
    add("echo PZFB was NOT installed - see the messages above.")
    add("pause")
    add("exit /b 1")
    return L
end

local function buildLinuxScriptLines(datDir, version)
    local L = {}
    local function add(s) table.insert(L, s) end
    add("#!/bin/bash")
    add("# PZFB " .. version .. " - auto-generated installer.")
    add("# Copies PZFB's loader (pzfb-boot.dat from the mod folder) into the Project Zomboid")
    add("# install folder as pzfb/pzfb-setup.jar and runs its setup with Project Zomboid's own")
    add("# Java. Setup points PZ's launcher at PZFB's loader after testing it; if the test fails")
    add("# it changes nothing. Undo: Steam - Verify integrity of game files.")
    add("# Usage: bash <this file> [/path/to/ProjectZomboid/projectzomboid]")
    add("set -e")
    add("")
    add("SRC_DIR=\"" .. datDir .. "\"")
    add("")
    add("if [ ! -f \"$SRC_DIR/" .. BOOT_DAT .. "\" ]; then")
    add("    echo \"ERROR: Mod data files not found at: $SRC_DIR\"")
    add("    echo \"Launch Project Zomboid once to regenerate this script, or reinstall the mod.\"")
    add("    exit 1")
    add("fi")
    add("")
    add("PZ_DIR=\"\"")
    add("# 1) Explicit path argument wins")
    add("if [ -n \"$1\" ] && [ -f \"$1/projectzomboid.jar\" ]; then")
    add("    PZ_DIR=\"$1\"")
    add("elif [ -n \"$1\" ]; then")
    add("    echo \"ERROR: No projectzomboid.jar in: $1\"")
    add("    exit 1")
    add("fi")
    add("# 2) If this script lives inside the Workshop mod folder, PZ is usually in the same Steam library")
    add("if [ -z \"$PZ_DIR\" ]; then")
    add("    SCRIPT_DIR=\"$(cd \"$(dirname \"$0\")\" && pwd)\"")
    add("    CAND=\"$SCRIPT_DIR/../../../../../../../common/ProjectZomboid/projectzomboid\"")
    add("    if [ -f \"$CAND/projectzomboid.jar\" ]; then PZ_DIR=\"$CAND\"; fi")
    add("fi")
    add("# 3) Standard install locations")
    add("DEFAULT_PATH=\"$HOME/.local/share/Steam/steamapps/common/ProjectZomboid/projectzomboid\"")
    add("FLATPAK_PATH=\"$HOME/.var/app/com.valvesoftware.Steam/.local/share/Steam/steamapps/common/ProjectZomboid/projectzomboid\"")
    add("if [ -z \"$PZ_DIR\" ] && [ -f \"$DEFAULT_PATH/projectzomboid.jar\" ]; then PZ_DIR=\"$DEFAULT_PATH\"; fi")
    add("if [ -z \"$PZ_DIR\" ] && [ -f \"$FLATPAK_PATH/projectzomboid.jar\" ]; then PZ_DIR=\"$FLATPAK_PATH\"; fi")
    add("# 4) Scan Steam library folders")
    add("if [ -z \"$PZ_DIR\" ]; then")
    add("    for VDF in \"$HOME/.local/share/Steam/steamapps/libraryfolders.vdf\" \\")
    add("               \"$HOME/.var/app/com.valvesoftware.Steam/.local/share/Steam/steamapps/libraryfolders.vdf\"; do")
    add("        if [ -f \"$VDF\" ]; then")
    add("            while IFS= read -r line; do")
    add("                path=$(printf '%s' \"$line\" | sed -n 's/.*\"path\"[[:space:]]*\"\\([^\"]*\\)\".*/\\1/p')")
    add("                if [ -n \"$path\" ] && [ -f \"$path/steamapps/common/ProjectZomboid/projectzomboid/projectzomboid.jar\" ]; then")
    add("                    PZ_DIR=\"$path/steamapps/common/ProjectZomboid/projectzomboid\"")
    add("                    break 2")
    add("                fi")
    add("            done < \"$VDF\"")
    add("        fi")
    add("    done")
    add("fi")
    add("if [ -z \"$PZ_DIR\" ]; then")
    add("    echo \"ERROR: Could not find Project Zomboid installation.\"")
    add("    echo \"Usage: bash $0 /path/to/ProjectZomboid/projectzomboid\"")
    add("    exit 1")
    add("fi")
    add("echo \"PZ install: $PZ_DIR\"")
    add("JAVA_BIN=\"$PZ_DIR/jre64/bin/java\"")
    add("if [ ! -x \"$JAVA_BIN\" ]; then")
    add("    echo \"ERROR: Project Zomboid's own Java was not found: $JAVA_BIN\"")
    add("    echo \"In Steam: right-click Project Zomboid - Properties - Installed Files - Verify integrity of game files. Then run this again.\"")
    add("    exit 1")
    add("fi")
    add("mkdir -p \"$PZ_DIR/pzfb\"")
    add("cp \"$SRC_DIR/" .. BOOT_DAT .. "\" \"$PZ_DIR/pzfb/pzfb-setup.jar\"")
    add("cd \"$PZ_DIR\"")
    add("if ! \"$JAVA_BIN\" -cp pzfb/pzfb-setup.jar pzfb.Setup install; then")
    add("    echo \"\"")
    add("    echo \"PZFB was NOT installed - see the messages above.\"")
    add("    exit 1")
    add("fi")
    add("echo \"\"")
    add("echo \"SUCCESS: PZFB is installed.\"")
    add("echo \"Restart Project Zomboid to activate it.\"")
    return L
end

-- Generate the install script. Attempts, in order:
--   1. getFileWriter .bat/.sh into <Zomboid>/Lua (PZ < 42.20)
--   2. getModFileWriter .bat/.sh into the mod's common/ dir (PZ 42.20+)
--   3. getFileWriter .txt into <Zomboid>/Lua (allowed on all builds). Always
--      attempted when tier 1 failed — even if tier 2 succeeded — so there is a
--      second copy for users who cannot find or run the one in common/.
-- Returns nil only when the mod's data folder cannot be resolved; otherwise
-- { primary = entry|nil, fallback = entry|nil, notes = {string...} }.
-- entry = { path = display path, name = filename, kind = "bat"|"sh"|"txt", loc = "luadir"|"moddir" }
-- notes = one human-readable line for every tier that did NOT produce a file.
local function generateInstallScript()
    local sep = getFileSeparator()
    local windows = isWindows()
    local datDir = findDatDir()
    if not datDir then return nil end
    if windows then
        datDir = datDir:gsub("/", "\\")
    end
    local version = PZFB.VERSION or "?"

    local lines = windows and buildWindowsScriptLines(datDir, version) or buildLinuxScriptLines(datDir, version)
    local scriptName = windows and "pzfb_install.bat" or "pzfb_install.sh"
    local scriptKind = windows and "bat" or "sh"
    local luaDirDisplay = windows and "%USERPROFILE%\\Zomboid\\Lua\\" or "~/Zomboid/Lua/"
    local notes = {}

    local function tryWrite(writer, label)
        if not writer then return false end
        local ok, err = pcall(function()
            for _, line in ipairs(lines) do
                writer:writeln(line)
            end
        end)
        pcall(function() writer:close() end)
        if not ok then
            table.insert(notes, "Writing " .. label .. " failed: " .. tostring(err))
        end
        return ok
    end

    -- Tier 1: legacy location. 42.20+ silently returns nil for .bat/.sh.
    if tryWrite(getFileWriter(scriptName, true, false), luaDirDisplay .. scriptName) then
        return {
            primary = { path = luaDirDisplay .. scriptName, name = scriptName,
                        kind = scriptKind, loc = "luadir" },
            notes = notes,
        }
    end
    table.insert(notes, "Not written: " .. luaDirDisplay .. scriptName
        .. " (this PZ build only lets mods write .ini/.cfg/.txt/.log/.json there)")

    local result = { notes = notes }

    -- Tier 2: 42.20+ — the mod's common/ folder has no extension allowlist.
    -- Never when PZ loaded PZFB from a Workshop UPLOAD folder
    -- (<Zomboid>/Workshop/<item>/Contents/mods/PZFB — the mod author's staging
    -- copy, which PZ prefers over the subscribed one): PZ's uploader refuses
    -- .sh/.bat anywhere in Contents ("FileTypeNotAllowed"), so a script written
    -- there would block the next upload. Tier 3 below still writes the .txt.
    if isStagedUploadCopy() then
        table.insert(notes, "Not written into the mod's common/ folder: PZ loaded PZFB from a Workshop upload folder,"
            .. " and the Workshop uploader refuses .sh/.bat files")
    elseif getModFileWriter then
        local ok, w = pcall(function() return getModFileWriter("PZFB", scriptName, true, false) end)
        if not ok then
            table.insert(notes, "getModFileWriter failed: " .. tostring(w))
        elseif not w then
            table.insert(notes, "Not written: <PZFB mod folder>" .. sep .. "common" .. sep .. scriptName
                .. " (getModFileWriter returned nothing — mod folder not writable, or mod ID lookup failed)")
        elseif tryWrite(w, "<PZFB mod folder>" .. sep .. "common" .. sep .. scriptName) then
            local commonDir = nil
            local modInfo = getModInfoByID("PZFB")
            if modInfo then
                local okc, c = pcall(function() return modInfo:getCommonDir() end)
                if okc and c then commonDir = c end
                if not commonDir then
                    local dir = modInfo:getDir()
                    if dir then commonDir = dir .. sep .. "common" end
                end
            end
            local path
            if commonDir then
                path = commonDir .. sep .. scriptName
            else
                path = "<PZFB mod folder>" .. sep .. "common" .. sep .. scriptName
            end
            result.primary = { path = path, name = scriptName, kind = scriptKind, loc = "moddir" }
        end
    else
        table.insert(notes, "getModFileWriter does not exist on this PZ build")
    end

    -- Tier 3: .txt fallback (txt is on the 42.20 allowlist; lowercase required).
    -- Always attempted here, whether or not tier 2 succeeded.
    if tryWrite(getFileWriter("pzfb_install.txt", true, false), luaDirDisplay .. "pzfb_install.txt") then
        local entry = { path = luaDirDisplay .. "pzfb_install.txt", name = "pzfb_install.txt",
                        kind = "txt", loc = "luadir" }
        if result.primary then
            result.fallback = entry
        else
            result.primary = entry
        end
    else
        table.insert(notes, "Not written: " .. luaDirDisplay .. "pzfb_install.txt"
            .. " (is your Zomboid folder writable?)")
    end

    return result
end

-- Human instructions for running a generated script entry.
-- forPanel=true produces lines that fit the 640px panel (long paths are not
-- repeated inside commands there — the Copy Path button provides them).
local function instructionLines(entry, windows, forPanel)
    local out = {}
    if entry.kind == "bat" then
        if entry.loc == "luadir" then
            table.insert(out, "Open your Zomboid\\Lua folder and double-click " .. entry.name .. ".")
        else
            table.insert(out, "Copy the path above, paste it into Windows Explorer's address bar,")
            table.insert(out, "and press Enter to run it.")
        end
    elseif entry.kind == "sh" then
        if entry.loc == "luadir" then
            table.insert(out, "Run: bash " .. entry.path)
        elseif forPanel then
            table.insert(out, "Click Copy Path below, then run it in a terminal:")
            table.insert(out, "    bash \"<paste the path here>\"")
        else
            table.insert(out, "Run: bash \"" .. entry.path .. "\"")
        end
    else -- txt
        if windows then
            table.insert(out, "Rename it to pzfb_install.bat, then double-click it.")
            table.insert(out, "(Turn on 'File name extensions' in Explorer's View menu first.)")
        else
            table.insert(out, "Run: bash " .. entry.path)
        end
    end
    return out
end

-- Public static members of the vanilla zombie.core.Color class as Kahlua
-- exposes them in the global `Color` table (PZ 42.21: 17 colour constants and
-- 19 static methods — LuaJavaClassExposer.exposeStatics adds every public
-- static method and field), plus Kahlua's own `class` and `new` entries.
-- Only used for diagnostics when Color.fbPing is missing: members outside this
-- set that are not PZFB's fb* methods mean somebody ELSE's modified Color
-- class is active (another class-replacing mod). A newer PZ build adding a
-- static to Color would also land here, so this is reported as a hint, never
-- as a hard error.
local VANILLA_COLOR_MEMBERS = {
    class = true, new = true,
    transparent = true, white = true, yellow = true, red = true, purple = true,
    blue = true, green = true, black = true, gray = true, cyan = true,
    darkGray = true, lightGray = true, pink = true, orange = true, magenta = true,
    darkGreen = true, lightGreen = true,
    abgrToColor = true, colorToABGR = true, multiplyABGR = true, multiplyBGR = true,
    blendBGR = true, blendABGR = true, tintABGR = true, lerpABGR = true,
    getAlphaChannelFromABGR = true, getBlueChannelFromABGR = true,
    getGreenChannelFromABGR = true, getRedChannelFromABGR = true,
    setAlphaChannelToABGR = true, setBlueChannelToABGR = true,
    setGreenChannelToABGR = true, setRedChannelToABGR = true,
    random = true, decode = true, HSBtoRGB = true,
}

local function unknownColorMembers()
    local out = {}
    local ok = pcall(function()
        for k, _ in pairs(Color) do
            local name = tostring(k)
            if not VANILLA_COLOR_MEMBERS[name] and string.sub(name, 1, 2) ~= "fb" then
                table.insert(out, name)
            end
        end
    end)
    if not ok then return {} end
    table.sort(out)
    return out
end

-- "major.minor" of a version string ("1.7.4" -> "1.7"); "" for nil/empty.
local function majMinor(v)
    if not v or v == "" then return "" end
    local maj, min = string.match(v, "^(%d+)%.(%d+)")
    if maj and min then return maj .. "." .. min end
    return v
end

-- Tell pzfb.Boot where this mod's class files are, for the NEXT game start.
-- Rewritten only when it changed. key=value lines, UTF-8 (getFileWriter).
local function writeBootPaths()
    local datDir = findDatDir()
    if not datDir then return end
    local lines = {
        "# PZFB: where PZFB's loader (pzfb.Boot) finds this mod's class files at the next game start.",
        "# Rewritten by PZFB's Lua every time the mod loads; safe to delete.",
        "classDir=" .. datDir,
        "modVersion=" .. tostring(PZFB.VERSION or "?"),
    }
    local current = {}
    local okr, reader = pcall(function() return getFileReader(BOOT_PATHS_FILE, false) end)
    if okr and reader then
        pcall(function()
            local line = reader:readLine()
            while line do
                table.insert(current, line)
                line = reader:readLine()
            end
        end)
        pcall(function() reader:close() end)
    end
    if table.concat(current, "\n") == table.concat(lines, "\n") then return end
    local writer = getFileWriter(BOOT_PATHS_FILE, true, false)
    if not writer then return end
    pcall(function()
        for _, l in ipairs(lines) do writer:writeln(l) end
    end)
    pcall(function() writer:close() end)
end

-- pzfb.Boot's report from the last game start at which it ran, or nil.
-- ageMs is only used for the console report; reasonLines() does not rely on
-- the clock.
local function readBootStatus()
    local ok, reader = pcall(function() return getFileReader(BOOT_STATUS_FILE, false) end)
    if not ok or not reader then return nil end
    local st = { notes = {} }
    pcall(function()
        local line = reader:readLine()
        while line do
            local k, v = string.match(line, "^(%a+)=(.*)$")
            if k == "note" then
                table.insert(st.notes, v)
            elseif k then
                st[k] = v
            end
            line = reader:readLine()
        end
    end)
    pcall(function() reader:close() end)
    if not st.time then return nil end
    local t = tonumber(st.time)
    local okn, now = pcall(function() return getTimestampMs() end)
    if t and okn and now and now >= t then
        st.ageMs = now - t
    end
    return st
end

-- Detect PZFB's Java classes. Runs once per Lua environment, at load time
-- (bottom of this file), so PZFB.AVAILABLE / PZFB.VERSION are valid before
-- any event fires and dependents can read them from file-level code.
-- Pure detection: no file writes, no UI, no console spam (prepareInstall()
-- does the reporting).
local function detect()
    if PZFB._checked then return end
    PZFB._checked = true

    -- mod.info is authoritative for the mod version (covers Lua-only updates).
    local modInfo = getModInfoByID("PZFB")
    if modInfo then
        local okd, d = pcall(function() return modInfo:getDir() end)
        if okd and d then PZFB._modDir = tostring(d) end
        local okv, v = pcall(function() return modInfo:getModVersion() end)
        if okv and v and v ~= "" then PZFB.VERSION = v end
    end

    PZFB._bootStatus = readBootStatus()

    local ok, result = pcall(function() return Color.fbPing() end)
    local ping = (ok and result) and tostring(result) or nil

    if ping and string.match(ping, "^PZFB ") then
        PZFB.AVAILABLE = true
        local pingVer = string.match(ping, "^PZFB (.+)") or ""
        PZFB._classVersion = pingVer
        if not PZFB.VERSION then PZFB.VERSION = pingVer end
        -- How the classes got here: pzfb.Boot's report, "" for loose
        -- zombie/core class files (the pre-1.9 install). Color.fbBootInfo is
        -- missing in class files older than 1.9.0.
        local okb, bi = pcall(function() return Color.fbBootInfo() end)
        PZFB._bootInfo = (okb and bi) and tostring(bi) or ""
        if PZFB._bootInfo == "" then
            -- Works on this (unsigned, pre-42.22 or modified) game jar, but the
            -- next game update or file check stops PZ from starting. Move to
            -- the loader now.
            PZFB._looseInstall = true
            PZFB._needsUpdate = true
        end
        -- Compare the class-file's reported version to the mod.info version.
        -- Only major.minor: Lua-only patch releases bump mod.info but leave
        -- the class files alone. (Since 1.9.0 the loader reads the class files
        -- from the mod folder, so a mismatch means it fell back to the copy
        -- inside an older loader jar.)
        local pingMM = majMinor(pingVer)
        local modMM  = majMinor(PZFB.VERSION)
        if pingMM ~= "" and modMM ~= "" and pingMM ~= modMM then
            PZFB._needsUpdate = true
            PZFB._staleClasses = true
        end
        return
    end

    PZFB.AVAILABLE = false
    if ping then
        -- Color.fbPing exists but did not answer "PZFB <version>": not ours.
        PZFB._foreignPing = ping
    end
    PZFB._unknownColorMembers = unknownColorMembers()
end

-- Why the panel is shown, as short lines for the panel (max ~85 chars) and a
-- headline. Also used for the console report.
local function reasonLines()
    local out = {}
    local st = PZFB._bootStatus
    if PZFB.AVAILABLE then
        if PZFB._looseInstall then
            table.insert(out, "PZFB now installs differently (required since Project Zomboid 42.22).")
            table.insert(out, "Your current install still works, but the next game update would stop")
            table.insert(out, "Project Zomboid from starting. Run the install script once more.")
        end
        if PZFB._staleClasses then
            table.insert(out, "Class files are out of date (installed v" .. tostring(PZFB._classVersion)
                .. ", mod v" .. tostring(PZFB.VERSION) .. ").")
        end
        return out
    end
    -- No clock guesswork: if the loader had run at THIS game start and loaded
    -- PZFB, Color would be active. So a report saying "ok" while PZFB is not
    -- active can only be from an earlier start - the launcher was reset since.
    if st and st.result == "ok" then
        table.insert(out, "PZFB was set up before, but Project Zomboid's launcher settings were reset")
        table.insert(out, "(a game update or Steam's 'Verify integrity of game files' does that).")
    elseif st and st.result == "failed" then
        table.insert(out, "The last time PZFB's loader ran, it could not load PZFB:")
        local shown = #st.notes
        if shown > 2 then shown = 2 end
        for i = 1, shown do
            local n = st.notes[i]
            if string.len(n) > 84 then n = string.sub(n, 1, 81) .. "..." end
            table.insert(out, "  " .. n)
        end
    else
        table.insert(out, "PZFB is not set up yet.")
    end
    return out
end

-- Generate the install scripts (once per Lua environment) and print the full
-- situation report to the console, so console.txt alone tells a user (or
-- someone helping them) exactly what is installed, where the scripts went and
-- what to do next. Runs at load time right after detect().
local function prepareInstall()
    if PZFB._installPrepared then return end
    PZFB._installPrepared = true

    local windows = isWindows()
    local modVer = PZFB.VERSION or "?"
    local classVer = PZFB._classVersion or "?"
    local function P(s) print("[PZFB] " .. s) end

    if PZFB.AVAILABLE and not PZFB._needsUpdate then
        P("Video Framebuffer v" .. modVer .. " loaded (class files v" .. classVer
          .. " active; loader: " .. tostring(PZFB._bootInfo) .. ").")
        return
    end

    PZFB._installScripts = generateInstallScript()
    local scripts = PZFB._installScripts
    local primary = scripts and scripts.primary or nil
    local fallback = scripts and scripts.fallback or nil
    PZFB._installScript = primary and primary.path or nil

    P("============================================================")
    if PZFB.AVAILABLE then
        P("Video Framebuffer v" .. modVer .. ": UPDATE REQUIRED (class files v" .. classVer
          .. ", loader: " .. (PZFB._bootInfo ~= "" and PZFB._bootInfo or "none - loose zombie/core class files") .. ").")
    elseif PZFB._foreignPing then
        P("Video Framebuffer v" .. modVer .. ": Color.fbPing exists but is not PZFB's (it returned '"
          .. PZFB._foreignPing .. "'). A different modified Color class is active.")
    else
        P("Video Framebuffer v" .. modVer .. ": PZFB's Java classes are NOT active (Color.fbPing is missing).")
        P("Mods built on PZFB (PZVP, PZEMU, PZDOOM, ...) cannot work until PZFB is set up.")
    end
    for _, l in ipairs(reasonLines()) do P(l) end
    local st = PZFB._bootStatus
    if st then
        local age = "age unknown"
        if st.ageMs then age = "written " .. tostring(math.floor(st.ageMs / 60000)) .. " min ago" end
        P("Last loader report (" .. BOOT_STATUS_FILE .. ", " .. age
          .. "): version=" .. tostring(st.version) .. " result=" .. tostring(st.result)
          .. " source=" .. tostring(st.source) .. " classes=" .. tostring(st.classes))
        for _, n in ipairs(st.notes) do P("  note: " .. n) end
    else
        P("Loader report: none (" .. BOOT_STATUS_FILE .. " not found - PZFB's loader has not run on this machine).")
    end
    local unknown = PZFB._unknownColorMembers
    if unknown and #unknown > 0 then
        P("NOTE: zombie.core.Color has members PZFB does not know: " .. table.concat(unknown, ", "))
        P("      Another mod that replaces game classes provides its own Color class. Two mods cannot both")
        P("      replace the same class; remove that mod's class files (or stop using it).")
    end
    if PZFB._modDir then
        P("PZFB mod folder: " .. PZFB._modDir)
    end
    if primary then
        P("Install script: " .. primary.path)
        for _, line in ipairs(instructionLines(primary, windows)) do
            P("  -> " .. line)
        end
        if fallback then
            P("Fallback copy (same script, saved as .txt): " .. fallback.path)
            for _, line in ipairs(instructionLines(fallback, windows)) do
                P("  -> " .. line)
            end
        end
    else
        P("WARNING: no install script could be written on this PZ build.")
    end
    if scripts and scripts.notes then
        for _, n in ipairs(scripts.notes) do
            P("  (" .. n .. ")")
        end
    end
    local datDir = findDatDir()
    if datDir then
        if windows then datDir = datDir:gsub("/", "\\") end
        P("Manual install (what the script does): copy " .. datDir .. (windows and "\\" or "/") .. BOOT_DAT
          .. " to <PZ install>" .. (windows and "\\pzfb\\pzfb-setup.jar" or "/pzfb/pzfb-setup.jar")
          .. ", then in the PZ install folder run: "
          .. (windows and "jre64\\bin\\java.exe -cp pzfb\\pzfb-setup.jar pzfb.Setup install"
                       or "jre64/bin/java -cp pzfb/pzfb-setup.jar pzfb.Setup install"))
    else
        P("WARNING: getModInfoByID('PZFB') returned nothing — the mod folder could not be resolved, so no script was written.")
    end
    P("A setup panel with these paths is shown on the main menu and again when a game starts.")
    P("Restart Project Zomboid after installing.")
    P("============================================================")
end

-- Split a long path into display lines, breaking after separators when possible.
local function wrapPath(path, maxChars)
    local parts = {}
    local s = path
    while string.len(s) > maxChars do
        local cut = maxChars
        local i = maxChars
        while i > maxChars - 20 and i > 1 do
            local ch = string.sub(s, i, i)
            if ch == "/" or ch == "\\" then
                cut = i
                break
            end
            i = i - 1
        end
        table.insert(parts, string.sub(s, 1, cut))
        s = string.sub(s, cut + 1)
    end
    if string.len(s) > 0 then
        table.insert(parts, s)
    end
    return parts
end

-- Build and show the setup/update panel. Safe on the main menu as well as in
-- game: it uses no player object, only ISPanel/ISButton, getCore() screen size,
-- UIManager and Clipboard — the same calls vanilla MainScreen.lua makes for its
-- own popups at OnMainMenuEnter. context is "menu" or "game" (display only).
local function showInstallPrompt(context)
    -- Show when the classes are missing, stale, or installed the pre-1.9 way.
    if PZFB.AVAILABLE and not PZFB._needsUpdate then return end

    local windows = isWindows()
    local upgrade = PZFB._needsUpdate == true
    local scripts = PZFB._installScripts
    local primary = scripts and scripts.primary or nil
    local fallback = scripts and scripts.fallback or nil

    -- All text rows, top to bottom: { text, r, g, b, indent }.
    local rows = {}
    local function row(text, r, g, b, indent)
        table.insert(rows, { text = text, r = r, g = g, b = b, x = indent or 20 })
    end
    for _, l in ipairs(reasonLines()) do row(l, 1, 1, 1) end
    if primary then
        row(upgrade and "Run the install script again:" or "An install script has been created for you:", 0.8, 0.8, 0.8)
        for _, l in ipairs(wrapPath(primary.path, 66)) do row(l, 0.5, 1, 0.5, 40) end
        for _, l in ipairs(instructionLines(primary, windows, true)) do row(l, 0.8, 0.8, 0.8) end
        if fallback then
            row("If that file is blocked or missing, a fallback copy was written to:", 0.6, 0.6, 0.6)
            for _, l in ipairs(wrapPath(fallback.path, 66)) do row(l, 0.6, 0.6, 0.6) end
            for _, l in ipairs(instructionLines(fallback, windows, true)) do row(l, 0.6, 0.6, 0.6) end
        end
        row("Then restart Project Zomboid.", 0.8, 0.8, 0.8)
    else
        row("An install script could not be generated on this PZ build.", 0.8, 0.8, 0.8)
        row("See console.txt and the Steam Workshop page for manual install instructions.", 0.8, 0.8, 0.8)
    end
    if PZFB._foreignPing or (PZFB._unknownColorMembers and #PZFB._unknownColorMembers > 0) then
        row("Another mod's modified Color class seems to be active.", 1, 0.6, 0.3)
        row("Two mods cannot replace the same class - see console.txt.", 1, 0.6, 0.3)
    end
    row((context == "menu")
        and "This panel also appears when a game starts, until PZFB is set up."
        or  "This panel also appears on the main menu, until PZFB is set up.", 0.5, 0.5, 0.5)

    local w = 640
    local lineH = 20
    local h = 70 + #rows * lineH + 75
    local sx = (getCore():getScreenWidth() - w) / 2
    local sy = (getCore():getScreenHeight() - h) / 2

    local panel = ISPanel:new(sx, sy, w, h)
    panel:initialise()
    panel.background = true
    panel.backgroundColor = {r = 0.1, g = 0.1, b = 0.1, a = 0.95}
    -- Orange border for upgrade, red for first-install
    if upgrade then
        panel.borderColor = {r = 0.7, g = 0.45, b = 0.15, a = 1}
    else
        panel.borderColor = {r = 0.6, g = 0.2, b = 0.2, a = 1}
    end
    panel.moveWithMouse = true

    panel.render = function(self)
        ISPanel.render(self)
        local y = 15
        if upgrade then
            self:drawText("Video Framebuffer - Update Required", 20, y, 1, 0.7, 0.3, 1, UIFont.Medium)
        else
            self:drawText("Video Framebuffer - Setup Required", 20, y, 1, 0.4, 0.4, 1, UIFont.Medium)
        end
        y = y + 40
        for _, rw in ipairs(rows) do
            self:drawText(rw.text, rw.x, y, rw.r, rw.g, rw.b, 1, UIFont.Small)
            y = y + lineH
        end
        self:drawText("Details are in console.txt ([PZFB] lines). The Workshop page has step-by-step instructions.",
            20, self.height - 65, 0.5, 0.5, 0.5, 1, UIFont.Small)
    end

    -- ISButton onclick convention: onclick(target, button, ...) — target first.
    -- (The pre-1.7.3 handler treated the first arg as the button and errored on
    -- click because a top-level panel has no .parent; fixed here.)
    local closeBtn = ISButton:new(w - 90, h - 40, 70, 25, "OK", panel, function(target, button)
        target:setVisible(false)
        target:removeFromUIManager()
    end)
    closeBtn:initialise()
    closeBtn:instantiate()
    panel:addChild(closeBtn)

    -- Copy Path button (Clipboard is a Kahlua-exposed PZ class; guard anyway)
    if primary and Clipboard and Clipboard.setClipboard then
        local copyBtn = ISButton:new(w - 200, h - 40, 100, 25, "Copy Path", panel, function(target, button)
            local okc = pcall(function() Clipboard.setClipboard(primary.path) end)
            if okc and button and button.setTitle then
                button:setTitle("Copied!")
            end
        end)
        copyBtn:initialise()
        copyBtn:instantiate()
        panel:addChild(copyBtn)
    end

    panel:addToUIManager()
    -- UIManager draws in insertion order; on the main menu the full-screen
    -- MainScreen panel is (re)added by vanilla's own OnMainMenuEnter handler
    -- just before ours runs. bringToTop() makes sure we are not behind it.
    panel:bringToTop()
    panel:setVisible(true)
    PZFB._promptPanel = panel
end

-- Show the panel at most once per context ("menu" / "game") per Lua
-- environment. Entering a game from the menu keeps the environment (unless
-- the save's mod list differs, which triggers Core.ResetLua), so the user sees
-- it once on the menu and once in game; returning to the menu re-runs all Lua
-- and starts over.
local function promptIfNeeded(context)
    if PZFB.AVAILABLE and not PZFB._needsUpdate then return end
    if PZFB._promptShown[context] then return end
    PZFB._promptShown[context] = true
    showInstallPrompt(context)
    print("[PZFB] Setup panel shown (" .. context .. "). Install script: "
          .. tostring(PZFB._installScript or "none written - see the [PZFB] lines above"))
end

-- Main menu: fired by MainScreenState.enter() at boot and whenever the menu
-- is re-entered, and by Core.ResetLua() after the mod list changed (so turning
-- PZFB on in the Mods screen shows the panel right away).
Events.OnMainMenuEnter.Add(function()
    local ok, err = pcall(function() promptIfNeeded("menu") end)
    if not ok then
        print("[PZFB] ERROR showing install prompt (main menu): " .. tostring(err))
    end
end)

-- In game (single player and when joining a server whose mod list has PZFB).
Events.OnGameStart.Add(function()
    local ok, err = pcall(function() promptIfNeeded("game") end)
    if not ok then
        print("[PZFB] ERROR showing install prompt (game start): " .. tostring(err))
    end
end)

-- Load-time detection and script generation (see the header comment): this
-- runs while PZ boots its Lua, before OnGameBoot / OnMainMenuEnter, so
-- PZFB.AVAILABLE is valid as early as possible.
do
    local ok, err = pcall(detect)
    if not ok then
        print("[PZFB] ERROR during deployment check: " .. tostring(err))
    end
    local okp, errp = pcall(writeBootPaths)
    if not okp then
        print("[PZFB] ERROR writing " .. BOOT_PATHS_FILE .. ": " .. tostring(errp))
    end
    local ok2, err2 = pcall(prepareInstall)
    if not ok2 then
        print("[PZFB] ERROR generating install script: " .. tostring(err2))
    end
end
