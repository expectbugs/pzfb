#!/bin/bash
# PZFB — Video Framebuffer: Linux installer (GitHub / source checkouts)
# Copies class_files/Color*.class into <PZ install>/zombie/core/ so Project
# Zomboid loads the patched zombie.core.Color instead of the one inside
# projectzomboid.jar ("." precedes the jar on PZ's classpath).
# Steam Workshop subscribers do not need this file: the mod writes its own
# pzfb_install.sh at runtime (see docs/TECHNICAL.md, "Distribution").
#
# Usage:  ./install.sh [/path/to/ProjectZomboid/projectzomboid]
#   The optional path is the folder that contains projectzomboid.jar (on Linux
#   that is the inner "projectzomboid" folder). It is checked FIRST and wins
#   over auto-detection, so it also works when auto-detection fails.
#
# Shell notes (see docs/TECHNICAL.md): Java inner-class filenames contain '$'
# — never put them in double quotes with the '$' unescaped ("Color$1.class"
# becomes "Color.class"); globs and single quotes are safe. Under set -e a
# `var=$(grep ...)` that matches nothing aborts the script, so the
# libraryfolders.vdf scan uses sed.
set -e

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
CLASS_DIR="$SCRIPT_DIR/class_files"

if [ ! -f "$CLASS_DIR/Color.class" ]; then
    echo "ERROR: $CLASS_DIR/Color.class not found."
    echo "Run this script from the PZFB repository folder (it needs class_files/)."
    exit 1
fi

PZ_DIR=""

# 1) Explicit path argument wins and is checked first
if [ -n "$1" ]; then
    if [ -f "$1/projectzomboid.jar" ]; then
        PZ_DIR="$1"
    elif [ -f "$1/projectzomboid/projectzomboid.jar" ]; then
        # The outer ProjectZomboid folder was given; on Linux the jar is one level down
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

# 3) Scan Steam library folders (custom libraries on other drives)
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
mkdir -p "$PZ_DIR/zombie/core"

# Remove previously installed PZFB class files first so no stale inner class
# from an older release lingers next to the new set.
OLD=0
for f in "$PZ_DIR/zombie/core"/Color*.class; do
    [ -e "$f" ] || continue
    rm -f "$f"
    OLD=$((OLD + 1))
done
if [ "$OLD" -gt 0 ]; then
    echo "Removed $OLD previously installed PZFB class file(s)."
fi

COUNT=0
for f in "$CLASS_DIR"/Color*.class; do
    cp "$f" "$PZ_DIR/zombie/core/"
    echo "  installed $(basename "$f")"
    COUNT=$((COUNT + 1))
done

echo ""
echo "SUCCESS: $COUNT class files installed to $PZ_DIR/zombie/core/"
echo "Restart Project Zomboid to activate Video Framebuffer."
