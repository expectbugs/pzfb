-- PZFB — Video Framebuffer: Startup Detection & Auto-Install
-- Checks if patched Color class files are deployed and sets PZFB.AVAILABLE.
-- When class files are missing (or stale after a Workshop update), generates
-- a platform-specific install script and shows the user where to run it.
--
-- PZ 42.20+ (first stable B42, 2026-07-29): getFileWriter() only writes files
-- with an allowlisted extension (ini/cfg/txt/log/json) and SILENTLY returns
-- nil for anything else, so pzfb_install.bat/.sh can no longer be written to
-- <Zomboid>/Lua/. getModFileWriter() has no extension allowlist and writes
-- into the mod's common/ folder instead. Three-tier strategy:
--   1. getFileWriter("pzfb_install.bat"/".sh")  — PZ builds before 42.20
--   2. getModFileWriter() into the mod's common/ folder — PZ 42.20+
--   3. getFileWriter("pzfb_install.txt") — allowed on every build; Linux runs
--      it with bash directly, Windows users rename it to .bat

PZFB = PZFB or {}
PZFB.AVAILABLE = false
PZFB.VERSION = nil
PZFB._checked = false

local function isWindows()
    return getFileSeparator() == "\\"
end

-- Find the directory containing the .dat class files.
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

local datFiles = {
    "Color.dat", "Color$1.dat", "Color$2.dat", "Color$3.dat",
    "Color$4.dat", "Color$5.dat", "Color$6.dat", "Color$6$1.dat",
    "Color$7.dat", "Color$8.dat", "Color$9.dat", "Color$10.dat",
}

local function buildWindowsScriptLines(datDir)
    local L = {}
    local function add(s) table.insert(L, s) end
    add("@echo off")
    add("REM Paths below are stored as UTF-8; switch the console codepage to match.")
    add("chcp 65001 >nul")
    add("REM PZFB Auto-Generated Installer")
    add("REM Copies PZFB class files from the mod folder into the PZ install directory.")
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
    add("if exist \"%SRC_DIR%\\Color.dat\" goto :srcok")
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
    add("if not exist \"%PZ_DIR%\\zombie\\core\" mkdir \"%PZ_DIR%\\zombie\\core\"")
    for _, dat in ipairs(datFiles) do
        local cls = dat:sub(1, -5) .. ".class"
        add("copy /Y \"%SRC_DIR%\\" .. dat .. "\" \"%PZ_DIR%\\zombie\\core\\" .. cls .. "\" >nul")
    end
    add("echo.")
    add("echo SUCCESS: PZFB class files installed.")
    add("echo Restart Project Zomboid to activate.")
    add("pause")
    return L
end

local function buildLinuxScriptLines(datDir)
    local L = {}
    local function add(s) table.insert(L, s) end
    add("#!/bin/bash")
    add("# PZFB Auto-Generated Installer")
    add("# Copies PZFB class files from the mod folder into the PZ install directory.")
    add("# Usage: bash <this file> [/path/to/ProjectZomboid/projectzomboid]")
    add("set -e")
    add("")
    add("SRC_DIR=\"" .. datDir .. "\"")
    add("")
    add("if [ ! -f \"$SRC_DIR/Color.dat\" ]; then")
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
    add("mkdir -p \"$PZ_DIR/zombie/core\"")
    for _, dat in ipairs(datFiles) do
        local cls = dat:sub(1, -5) .. ".class"
        -- Filenames contain $ (Java inner classes) — they must be single-quoted
        -- or bash expands Color$1.dat to Color.dat ($1 = script argument).
        add("cp \"$SRC_DIR/\"'" .. dat .. "' \"$PZ_DIR/zombie/core/\"'" .. cls .. "'")
    end
    add("echo \"\"")
    add("echo \"SUCCESS: PZFB class files installed.\"")
    add("echo \"Restart Project Zomboid to activate.\"")
    return L
end

-- Generate the install script. Attempts, in order:
--   1. getFileWriter .bat/.sh into <Zomboid>/Lua (PZ < 42.20)
--   2. getModFileWriter .bat/.sh into the mod's common/ dir (PZ 42.20+)
--   3. getFileWriter .txt into <Zomboid>/Lua (allowed on all builds)
-- Returns { primary = entry, fallback = entry|nil } or nil.
-- entry = { path = display path, name = filename, kind = "bat"|"sh"|"txt", loc = "luadir"|"moddir" }
local function generateInstallScript()
    local sep = getFileSeparator()
    local windows = isWindows()
    local datDir = findDatDir()
    if not datDir then return nil end
    if windows then
        datDir = datDir:gsub("/", "\\")
    end

    local lines = windows and buildWindowsScriptLines(datDir) or buildLinuxScriptLines(datDir)
    local scriptName = windows and "pzfb_install.bat" or "pzfb_install.sh"
    local scriptKind = windows and "bat" or "sh"
    local luaDirDisplay = windows and "%USERPROFILE%\\Zomboid\\Lua\\" or "~/Zomboid/Lua/"

    local function tryWrite(writer)
        if not writer then return false end
        local ok = pcall(function()
            for _, line in ipairs(lines) do
                writer:writeln(line)
            end
        end)
        pcall(function() writer:close() end)
        return ok
    end

    -- Tier 1: legacy location. 42.20+ silently returns nil for .bat/.sh.
    if tryWrite(getFileWriter(scriptName, true, false)) then
        return {
            primary = { path = luaDirDisplay .. scriptName, name = scriptName,
                        kind = scriptKind, loc = "luadir" },
        }
    end

    local result = {}

    -- Tier 2: 42.20+ — the mod's common/ folder has no extension allowlist.
    if getModFileWriter then
        local ok, w = pcall(function() return getModFileWriter("PZFB", scriptName, true, false) end)
        if ok and tryWrite(w) then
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
    end

    -- Tier 3: .txt fallback (txt is on the 42.20 allowlist; lowercase required).
    if tryWrite(getFileWriter("pzfb_install.txt", true, false)) then
        local entry = { path = luaDirDisplay .. "pzfb_install.txt", name = "pzfb_install.txt",
                        kind = "txt", loc = "luadir" }
        if result.primary then
            result.fallback = entry
        else
            result.primary = entry
        end
    end

    if not result.primary then return nil end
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

local function checkDeployment()
    if PZFB._checked then return end
    PZFB._checked = true

    local windows = isWindows()
    local ok, result = pcall(function() return Color.fbPing() end)
    if ok and result then
        PZFB.AVAILABLE = true
        -- Read version from mod.info (authoritative, covers Lua-only updates)
        local modInfo = getModInfoByID("PZFB")
        if modInfo then
            PZFB.VERSION = modInfo:getModVersion()
        end
        if not PZFB.VERSION or PZFB.VERSION == "" then
            local ver = tostring(result)
            PZFB.VERSION = ver:match("PZFB (.+)") or ver
        end
        -- Compare the class-file's reported version to the mod.info version.
        -- A mismatch means Workshop pushed new mod files but the user hasn't
        -- re-run the install script yet — the deployed bytecode is stale.
        --
        -- Patch-level skew tolerance (1.7.1+): only compare major.minor. Lua-only
        -- patch releases bump mod.info but leave class files alone, so a 1.7.0
        -- class file satisfies any 1.7.x mod release without forcing every
        -- subscriber to re-run the install script. Minor (1.7 → 1.8) and major
        -- bumps still surface the "Update Required" panel.
        local pingVer = tostring(result):match("PZFB (.+)") or ""
        PZFB._classVersion = pingVer
        local function _majMinor(v)
            if not v or v == "" then return "" end
            local maj, min = string.match(v, "^(%d+)%.(%d+)")
            if maj and min then return maj .. "." .. min end
            return v
        end
        local pingMM = _majMinor(pingVer)
        local modMM  = _majMinor(PZFB.VERSION)
        if pingMM ~= "" and modMM ~= "" and pingMM ~= modMM then
            PZFB._needsUpdate = true
            PZFB._installScripts = generateInstallScript()
            PZFB._installScript = PZFB._installScripts and PZFB._installScripts.primary.path or nil
            print("[PZFB] Video Framebuffer v" .. PZFB.VERSION
                  .. " — class files out of date (v" .. pingVer .. ").")
            if PZFB._installScripts then
                print("[PZFB] Install script regenerated: " .. PZFB._installScripts.primary.path)
                for _, line in ipairs(instructionLines(PZFB._installScripts.primary, windows)) do
                    print("[PZFB] " .. line)
                end
                if PZFB._installScripts.fallback then
                    print("[PZFB] Fallback copy: " .. PZFB._installScripts.fallback.path)
                end
            end
        else
            print("[PZFB] Video Framebuffer v" .. PZFB.VERSION .. " loaded.")
        end
    else
        PZFB.AVAILABLE = false
        -- Generate install script for user
        PZFB._installScripts = generateInstallScript()
        PZFB._installScript = PZFB._installScripts and PZFB._installScripts.primary.path or nil
        if PZFB._installScripts then
            print("[PZFB] WARNING: Class files not deployed. Framebuffer unavailable.")
            print("[PZFB] Install script generated: " .. PZFB._installScripts.primary.path)
            for _, line in ipairs(instructionLines(PZFB._installScripts.primary, windows)) do
                print("[PZFB] " .. line)
            end
            if PZFB._installScripts.fallback then
                print("[PZFB] Fallback copy: " .. PZFB._installScripts.fallback.path)
            end
            print("[PZFB] Restart Project Zomboid after running it.")
        else
            local datDir = findDatDir()
            print("[PZFB] WARNING: Class files not deployed and could not generate an install script.")
            if datDir then
                print("[PZFB] Manual install: rename each Color*.dat in " .. datDir
                      .. " to .class and copy them into <PZ install>/zombie/core/")
            end
            print("[PZFB] See the Steam Workshop page for detailed instructions.")
        end
    end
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

local function showInstallPrompt()
    -- Show when class files are missing (first install) OR when class files
    -- are stale relative to the mod version (post-Workshop-update re-install).
    if PZFB.AVAILABLE and not PZFB._needsUpdate then return end

    local windows = isWindows()
    local upgrade = PZFB._needsUpdate == true
    local scripts = PZFB._installScripts
    local primary = scripts and scripts.primary or nil
    local fallback = scripts and scripts.fallback or nil

    -- Precompute all text lines so the panel height fits the content.
    local pathLines = primary and wrapPath(primary.path, 66) or {}
    local instrLines = primary and instructionLines(primary, windows, true) or {}
    local fallbackLines = {}
    if fallback then
        table.insert(fallbackLines, "If that file is blocked or missing, a fallback copy was written to:")
        for _, l in ipairs(wrapPath(fallback.path, 66)) do
            table.insert(fallbackLines, l)
        end
        for _, l in ipairs(instructionLines(fallback, windows, true)) do
            table.insert(fallbackLines, l)
        end
    end

    local w = 640
    local lineH = 20
    local textLines = 2 + (primary and 1 or 1)
        + #pathLines + #instrLines + #fallbackLines + 2
    local h = 70 + textLines * lineH + 50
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

    local classVer = PZFB._classVersion or "?"
    local modVer   = PZFB.VERSION or "?"
    panel.render = function(self)
        ISPanel.render(self)
        local y = 15
        if upgrade then
            self:drawText("Video Framebuffer - Update Required",
                20, y, 1, 0.7, 0.3, 1, UIFont.Medium)
            y = y + 40
            self:drawText("Class files are out of date (installed v" .. classVer
                          .. ", mod v" .. modVer .. ").",
                20, y, 1, 1, 1, 1, UIFont.Small)
        else
            self:drawText("Video Framebuffer - Setup Required",
                20, y, 1, 0.4, 0.4, 1, UIFont.Medium)
            y = y + 40
            self:drawText("PZFB class files are not installed.",
                20, y, 1, 1, 1, 1, UIFont.Small)
        end
        y = y + 25
        if primary then
            local verb = upgrade and "Re-run the install script:" or "An install script has been created for you:"
            self:drawText(verb, 20, y, 0.8, 0.8, 0.8, 1, UIFont.Small)
            y = y + lineH
            for _, line in ipairs(pathLines) do
                self:drawText(line, 40, y, 0.5, 1, 0.5, 1, UIFont.Small)
                y = y + lineH
            end
            for _, line in ipairs(instrLines) do
                self:drawText(line, 20, y, 0.8, 0.8, 0.8, 1, UIFont.Small)
                y = y + lineH
            end
            for _, line in ipairs(fallbackLines) do
                self:drawText(line, 20, y, 0.6, 0.6, 0.6, 1, UIFont.Small)
                y = y + lineH
            end
            y = y + 5
            self:drawText("Then restart Project Zomboid.",
                20, y, 0.8, 0.8, 0.8, 1, UIFont.Small)
            y = y + lineH
        else
            self:drawText("An install script could not be generated on this PZ build.",
                20, y, 0.8, 0.8, 0.8, 1, UIFont.Small)
            y = y + lineH
            self:drawText("See the Steam Workshop page for manual install instructions.",
                20, y, 0.8, 0.8, 0.8, 1, UIFont.Small)
            y = y + lineH
        end
        self:drawText("The Workshop page has detailed instructions if needed.",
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
    panel:setVisible(true)
end

Events.OnGameStart.Add(function()
    local ok, err = pcall(checkDeployment)
    if not ok then
        print("[PZFB] ERROR during deployment check: " .. tostring(err))
    end
    local ok2, err2 = pcall(showInstallPrompt)
    if not ok2 then
        print("[PZFB] ERROR showing install prompt: " .. tostring(err2))
    end
end)
