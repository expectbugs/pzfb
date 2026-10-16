@echo off
REM PZFB - Video Framebuffer: Windows uninstaller
REM Removes exactly the PZFB class files (<PZ install>\zombie\core\Color*.class)
REM so Project Zomboid goes back to the Color class inside projectzomboid.jar.
REM Steam's "Verify integrity of game files" does NOT remove these files - it
REM only checks files that belong to the game and ignores extra ones.
REM
REM Usage:  uninstall.bat ["C:\path\to\steamapps\common\ProjectZomboid"]
REM   The optional path is the folder that contains projectzomboid.jar. It is
REM   checked FIRST and wins over auto-detection.
REM
REM Script rules: goto-style flow, no %VAR% expansion inside (...) blocks, no
REM delayed expansion (see install.bat / docs\TECHNICAL.md).
chcp 65001 >nul
setlocal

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
REM 3) Common Steam library folders on every drive letter (FOR variables only inside blocks)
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
echo   uninstall.bat "C:\Program Files (x86)\Steam\steamapps\common\ProjectZomboid"
pause
exit /b 1

:found
echo PZ install: "%PZ_DIR%"
set /a COUNT=0
if not exist "%PZ_DIR%\zombie\core\" goto :none
REM A quoted wildcard in a FOR set is taken literally: change into the folder and
REM iterate the bare pattern instead (%%~fF = full path; no %VAR% in FOR sets).
pushd "%PZ_DIR%\zombie\core"
for %%F in (Color*.class) do call :delone "%%~fF"
popd
if %COUNT% EQU 0 goto :none
echo.
echo SUCCESS: removed %COUNT% PZFB class file(s) from "%PZ_DIR%\zombie\core\"
goto :cleanup

:none
echo No PZFB class files found in "%PZ_DIR%\zombie\core\" - nothing to remove.

:cleanup
REM Remove the folders PZFB created if they are empty now (rd refuses otherwise)
rd "%PZ_DIR%\zombie\core" 2>nul
rd "%PZ_DIR%\zombie" 2>nul
echo Restart Project Zomboid; it will use its built-in Color class again.
echo Note: Steam's "Verify integrity of game files" does NOT remove these files - only this script (or deleting them by hand) does.
pause
exit /b 0

:delone
del /q "%~1"
echo   removed %~nx1
set /a COUNT+=1
exit /b 0
