#!/bin/bash
# PZFB — Video Framebuffer: Linux uninstaller
# Removes exactly the PZFB class files (<PZ install>/zombie/core/Color*.class)
# so Project Zomboid goes back to the Color class inside projectzomboid.jar.
# Steam's "Verify integrity of game files" does NOT remove these files — it
# only checks files that belong to the game; it ignores extra ones.
#
# Usage:  ./uninstall.sh [/path/to/ProjectZomboid/projectzomboid]
#   The optional path is the folder that contains projectzomboid.jar. It is
#   checked FIRST and wins over auto-detection.
set -e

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

COUNT=0
for f in "$PZ_DIR/zombie/core"/Color*.class; do
    [ -e "$f" ] || continue
    rm -f "$f"
    echo "  removed $f"
    COUNT=$((COUNT + 1))
done

if [ "$COUNT" -eq 0 ]; then
    echo "No PZFB class files found in $PZ_DIR/zombie/core/ — nothing to remove."
else
    echo ""
    echo "SUCCESS: removed $COUNT PZFB class file(s) from $PZ_DIR/zombie/core/"
fi

# Remove the folders PZFB created if they are empty now (rmdir refuses otherwise;
# other class-replacing mods keep their own files in zombie/).
rmdir "$PZ_DIR/zombie/core" 2>/dev/null || true
rmdir "$PZ_DIR/zombie" 2>/dev/null || true

echo "Restart Project Zomboid; it will use its built-in Color class again."
echo "Note: Steam's 'Verify integrity of game files' does NOT remove these files — only this script (or deleting them by hand) does."
