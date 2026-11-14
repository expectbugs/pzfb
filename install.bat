@echo off
REM PZFB - Video Framebuffer: Windows installer (GitHub / source checkouts)
REM Copies class_files\pzfb-boot.jar to <PZ install>\pzfb\pzfb-setup.jar and runs
REM its setup with Project Zomboid's own Java (jre64\bin\java.exe). The setup
REM points PZ's launchers (ProjectZomboid64.json and the ProjectZomboid64*.bat
REM files) at PZFB's loader, tests it against the real game jar first, and
REM changes nothing if the test fails. It also removes the loose
REM zombie\core\Color*.class files of PZFB 1.8 and older, which stop PZ 42.22+
REM from starting. See docs\TECHNICAL.md ("Distribution").
REM Steam Workshop subscribers do not need this file: the mod writes its own
REM pzfb_install.bat at runtime.
REM
REM Usage:  install.bat ["C:\path\to\steamapps\common\ProjectZomboid"]
REM   On Windows projectzomboid.jar sits directly in ProjectZomboid\ - there is
REM   no inner projectzomboid\ folder (that is a Linux thing). An explicit path
REM   is checked FIRST and wins over auto-detection.
REM
REM Script rules (learned the hard way, see docs\TECHNICAL.md): goto-style
REM flow; no %VAR% expansion inside a (...) block (cmd expands %VAR% at parse
REM time, so a path containing "(x86)" would close the block early); no
REM "setlocal enabledelayedexpansion" (it eats "!" out of paths). Only FOR
REM variables (%%X) appear inside blocks.
chcp 65001 >nul
setlocal

set "SCRIPT_DIR=%~dp0"
set "JAR=%SCRIPT_DIR%class_files\pzfb-boot.jar"

if exist "%JAR%" goto :srcok
echo ERROR: class_files\pzfb-boot.jar not found next to this script.
echo Run install.bat from the PZFB repository folder.
pause
exit /b 1
:srcok

set "PZ_DIR="

REM 1) Explicit path argument wins and is checked first
if "%~1"=="" goto :autodetect
if exist "%~1\projectzomboid.jar" set "PZ_DIR=%~1"
if defined PZ_DIR goto :found
echo ERROR: No projectzomboid.jar in: "%~1"
echo Pass the folder that contains projectzomboid.jar (usually ...\steamapps\common\ProjectZomboid).
pause
exit /b 1

:autodetect
REM 2) Steam's registered install path
for /f "tokens=2*" %%A in ('reg query "HKLM\SOFTWARE\WOW6432Node\Valve\Steam" /v InstallPath 2^>nul') do set "STEAM_PATH=%%B"
if not defined STEAM_PATH goto :fixedpaths
if exist "%STEAM_PATH%\steamapps\common\ProjectZomboid\projectzomboid.jar" set "PZ_DIR=%STEAM_PATH%\steamapps\common\ProjectZomboid"
if defined PZ_DIR goto :found

:fixedpaths
REM 3) Common Steam library folders on every drive letter (covers the default
REM    C:\Program Files (x86)\Steam and the usual D:\SteamLibrary-style setups).
REM    Only FOR variables are expanded inside these blocks - parse-safe.
for %%D in (C D E F G H I J K L M N O P Q R S T U V W X Y Z) do (
    for %%L in ("Steam" "SteamLibrary" "Games\Steam" "Games\SteamLibrary" "Program Files (x86)\Steam" "Program Files\Steam") do (
        if exist "%%D:\%%~L\steamapps\common\ProjectZomboid\projectzomboid.jar" (
            set "PZ_DIR=%%D:\%%~L\steamapps\common\ProjectZomboid"
            goto :found
        )
    )
)

echo ERROR: Could not find a Project Zomboid installation.
echo Run this script with the game folder as argument, for example:
echo   install.bat "C:\Program Files (x86)\Steam\steamapps\common\ProjectZomboid"
pause
exit /b 1

:found
echo PZ install: "%PZ_DIR%"
if exist "%PZ_DIR%\jre64\bin\java.exe" goto :javaok
echo ERROR: Project Zomboid's own Java was not found:
echo "%PZ_DIR%\jre64\bin\java.exe"
echo In Steam: right-click Project Zomboid - Properties - Installed Files - Verify integrity of game files. Then run this again.
pause
exit /b 1
:javaok
if not exist "%PZ_DIR%\pzfb" mkdir "%PZ_DIR%\pzfb"
copy /Y "%JAR%" "%PZ_DIR%\pzfb\pzfb-setup.jar" >nul
if errorlevel 1 goto :copyfail
cd /d "%PZ_DIR%"
"jre64\bin\java.exe" -cp "pzfb\pzfb-setup.jar" pzfb.Setup install
if errorlevel 1 goto :setupfail
echo.
echo SUCCESS: PZFB is installed.
echo Restart Project Zomboid to activate Video Framebuffer.
pause
exit /b 0

:copyfail
echo ERROR: Could not copy pzfb-boot.jar into "%PZ_DIR%\pzfb\".
echo Close Project Zomboid completely and run this script again.
pause
exit /b 1

:setupfail
echo.
echo PZFB was NOT installed - see the messages above.
pause
exit /b 1
