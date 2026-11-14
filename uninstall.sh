#!/bin/bash
# PZFB — Video Framebuffer: Linux uninstaller
# Runs `pzfb.Setup uninstall` with Project Zomboid's own Java: it puts the
# launcher file (ProjectZomboid64.json) back the way it was, deletes PZFB's
# loader folder (<PZ install>/pzfb) and any loose zombie/core/Color*.class files
# from PZFB 1.8 and older.
# Steam's "Verify integrity of game files" also restores the launcher file;
# after that, deleting the <PZ install>/pzfb folder removes the rest.
#
# Usage:  ./uninstall.sh [/path/to/ProjectZomboid/projectzomboid]
#   The optional path is the folder that contains projectzomboid.jar. It is
#   checked FIRST and wins over auto-detection.
set -e

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PZ_DIR=""

# 1) Explicit path argument wins and is checked first
if [ -n "$1" ]; then
    if [ -f "$1/projectzomboid.jar" ]; then
        PZ_DIR="$1"
    elif [ -f "$1/projectzomboid/projectzomboid.jar" ]; then
        PZ_DIR="$1/projectzomboid"
    else
        echo "ERROR: No projectzomboid.jar in: $1"
        echo "Pass the folder that contains projectzomboid.jar."
        exit 1
    fi
fi

# 2) Standard install locations (native Steam, Flatpak Steam)
DEFAULT_PATH="$HOME/.local/share/Steam/steamapps/common/ProjectZomboid/projectzomboid"
FLATPAK_PATH="$HOME/.var/app/com.valvesoftware.Steam/.local/share/Steam/steamapps/common/ProjectZomboid/projectzomboid"
if [ -z "$PZ_DIR" ] && [ -f "$DEFAULT_PATH/projectzomboid.jar" ]; then PZ_DIR="$DEFAULT_PATH"; fi
if [ -z "$PZ_DIR" ] && [ -f "$FLATPAK_PATH/projectzomboid.jar" ]; then PZ_DIR="$FLATPAK_PATH"; fi

# 3) Scan Steam library folders (sed, not grep: a non-matching grep would abort under set -e)
if [ -z "$PZ_DIR" ]; then
    for VDF in "$HOME/.local/share/Steam/steamapps/libraryfolders.vdf" \
               "$HOME/.var/app/com.valvesoftware.Steam/.local/share/Steam/steamapps/libraryfolders.vdf"; do
        if [ -f "$VDF" ]; then
            while IFS= read -r line; do
                path=$(printf '%s' "$line" | sed -n 's/.*"path"[[:space:]]*"\([^"]*\)".*/\1/p')
                if [ -n "$path" ] && [ -f "$path/steamapps/common/ProjectZomboid/projectzomboid/projectzomboid.jar" ]; then
                    PZ_DIR="$path/steamapps/common/ProjectZomboid/projectzomboid"
                    break 2
                fi
            done < "$VDF"
        fi
    done
fi

if [ -z "$PZ_DIR" ]; then
    echo "ERROR: Could not find a Project Zomboid installation."
    echo "Usage: $0 /path/to/ProjectZomboid/projectzomboid"
    exit 1
fi

echo "PZ install: $PZ_DIR"
JAVA_BIN="$PZ_DIR/jre64/bin/java"
JAR="$SCRIPT_DIR/class_files/pzfb-boot.jar"
# Prefer the repository's jar (outside the game folder, so pzfb/ can be deleted
# completely); fall back to the setup jar the installer left in the game folder.
[ -f "$JAR" ] || JAR="$PZ_DIR/pzfb/pzfb-setup.jar"

if [ -x "$JAVA_BIN" ] && [ -f "$JAR" ]; then
    cd "$PZ_DIR"
    if ! "$JAVA_BIN" -cp "$JAR" pzfb.Setup uninstall; then
        echo ""
        echo "Uninstall reported a problem (see above). Steam's 'Verify integrity of game files'"
        echo "restores Project Zomboid's launcher files; then delete the folder $PZ_DIR/pzfb"
        exit 1
    fi
else
    # No Java or no PZFB jar: only the loose class files of PZFB 1.8 and older can be removed here.
    COUNT=0
    for f in "$PZ_DIR/zombie/core"/Color*.class; do
        [ -e "$f" ] || continue
        rm -f "$f"
        COUNT=$((COUNT + 1))
    done
    rmdir "$PZ_DIR/zombie/core" 2>/dev/null || true
    rmdir "$PZ_DIR/zombie" 2>/dev/null || true
    echo "Removed $COUNT loose PZFB class file(s)."
    echo "If PZFB 1.9 or newer was installed: Steam -> Project Zomboid -> Properties -> Installed Files ->"
    echo "'Verify integrity of game files' restores the launcher file; then delete the folder $PZ_DIR/pzfb"
fi
