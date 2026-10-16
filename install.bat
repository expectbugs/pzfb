@echo off
REM PZFB - Video Framebuffer: Windows installer (GitHub / source checkouts)
REM Copies class_files\Color*.class into <PZ install>\zombie\core\ so Project
REM Zomboid loads the patched zombie.core.Color instead of the one inside
REM projectzomboid.jar ("." precedes the jar on PZ's classpath).
REM Steam Workshop subscribers do not need this file: the mod writes its own
REM pzfb_install.bat at runtime (see docs\TECHNICAL.md, "Distribution").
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
REM variables (%%X) appear inside blocks; per-file work goes through CALL.
chcp 65001 >nul
setlocal

set "SCRIPT_DIR=%~dp0"
set "CLASS_DIR=%SCRIPT_DIR%class_files"

if exist "%CLASS_DIR%\Color.class" goto :srcok
echo ERROR: class_files\Color.class not found next to this script.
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
if not exist "%PZ_DIR%\zombie\core" mkdir "%PZ_DIR%\zombie\core"

REM Remove previously installed PZFB class files first so no stale inner class
REM from an older release lingers next to the new set.
REM (A quoted wildcard in a FOR set is taken literally, so change into the folder
REM  and iterate the bare pattern; %%~fF is the full path. No %VAR% in FOR sets.)
set /a OLD=0
pushd "%PZ_DIR%\zombie\core"
for %%F in (Color*.class) do call :delone "%%~fF"
popd
if %OLD% GTR 0 echo Removed %OLD% previously installed PZFB class file(s).

set /a COUNT=0
pushd "%CLASS_DIR%"
for %%F in (Color*.class) do call :copyone "%%~fF"
popd

echo.
echo SUCCESS: %COUNT% class files installed to "%PZ_DIR%\zombie\core\"
echo Restart Project Zomboid to activate Video Framebuffer.
pause
exit /b 0

:delone
del /q "%~1"
set /a OLD+=1
exit /b 0

:copyone
copy /Y "%~1" "%PZ_DIR%\zombie\core\" >nul
echo   installed %~nx1
set /a COUNT+=1
exit /b 0
