@echo off
REM PZFB - Video Framebuffer: Windows uninstaller
REM Runs "pzfb.Setup uninstall" with Project Zomboid's own Java: it puts the
REM launcher files (ProjectZomboid64.json, ProjectZomboid64*.bat) back the way
REM they were, deletes PZFB's loader folder (<PZ install>\pzfb) and any loose
REM zombie\core\Color*.class files from PZFB 1.8 and older.
REM Steam's "Verify integrity of game files" also restores the launcher files;
REM after that, deleting the <PZ install>\pzfb folder removes the rest.
REM
REM Usage:  uninstall.bat ["C:\path\to\steamapps\common\ProjectZomboid"]
REM   The optional path is the folder that contains projectzomboid.jar. It is
REM   checked FIRST and wins over auto-detection.
REM
REM Script rules: goto-style flow, no %VAR% expansion inside (...) blocks, no
REM delayed expansion (see install.bat / docs\TECHNICAL.md).
chcp 65001 >nul
setlocal

set "SCRIPT_DIR=%~dp0"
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
REM Prefer the repository's jar (outside the game folder, so pzfb\ can be deleted
REM completely); fall back to the setup jar the installer left in the game folder.
set "JAR=%SCRIPT_DIR%class_files\pzfb-boot.jar"
if not exist "%JAR%" set "JAR=%PZ_DIR%\pzfb\pzfb-setup.jar"
if not exist "%PZ_DIR%\jre64\bin\java.exe" goto :nojava
if not exist "%JAR%" goto :nojava
cd /d "%PZ_DIR%"
"jre64\bin\java.exe" -cp "%JAR%" pzfb.Setup uninstall
if errorlevel 1 goto :failed
pause
exit /b 0

:nojava
REM No Java or no PZFB jar: only the loose class files of PZFB 1.8 and older can be removed here.
set /a COUNT=0
if not exist "%PZ_DIR%\zombie\core\" goto :nojavadone
REM A quoted wildcard in a FOR set is taken literally: change into the folder and
REM iterate the bare pattern instead (%%~fF = full path; no %VAR% in FOR sets).
pushd "%PZ_DIR%\zombie\core"
for %%F in (Color*.class) do call :delone "%%~fF"
popd
rd "%PZ_DIR%\zombie\core" 2>nul
rd "%PZ_DIR%\zombie" 2>nul
:nojavadone
echo Removed %COUNT% loose PZFB class file(s).
echo If PZFB 1.9 or newer was installed: Steam - Project Zomboid - Properties - Installed Files -
echo "Verify integrity of game files" restores the launcher files; then delete the folder "%PZ_DIR%\pzfb".
pause
exit /b 0

:failed
echo.
echo Uninstall reported a problem (see above). Steam's "Verify integrity of game files"
echo restores Project Zomboid's launcher files; then delete the folder "%PZ_DIR%\pzfb".
pause
exit /b 1

:delone
del /q "%~1"
set /a COUNT+=1
exit /b 0
