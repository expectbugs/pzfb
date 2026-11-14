#!/bin/bash
# PZFB — Video Framebuffer: Linux installer (GitHub / source checkouts)
# Copies class_files/pzfb-boot.jar to <PZ install>/pzfb/pzfb-setup.jar and runs
# its setup with Project Zomboid's own Java (jre64/bin/java). The setup points
# PZ's launcher (ProjectZomboid64.json) at PZFB's loader, tests it against the
# real game jar first, and changes nothing if the test fails. It also removes
# the loose zombie/core/Color*.class files of PZFB 1.8 and older, which stop
# PZ 42.22+ from starting. See docs/TECHNICAL.md ("Distribution").
# Steam Workshop subscribers do not need this file: the mod writes its own
# pzfb_install.sh at runtime.
#
# Usage:  ./install.sh [/path/to/ProjectZomboid/projectzomboid]
#   The optional path is the folder that contains projectzomboid.jar (on Linux
#   that is the inner "projectzomboid" folder). It is checked FIRST and wins
#   over auto-detection, so it also works when auto-detection fails.
#
# Shell note: under set -e a `var=$(grep ...)` that matches nothing aborts the
# script, so the libraryfolders.vdf scan uses sed.
set -e

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
JAR="$SCRIPT_DIR/class_files/pzfb-boot.jar"

if [ ! -f "$JAR" ]; then
    echo "ERROR: $JAR not found."
    echo "Run this script from the PZFB repository folder (it needs class_files/pzfb-boot.jar)."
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
JAVA_BIN="$PZ_DIR/jre64/bin/java"
if [ ! -x "$JAVA_BIN" ]; then
    echo "ERROR: Project Zomboid's own Java was not found: $JAVA_BIN"
    echo "In Steam: right-click Project Zomboid - Properties - Installed Files - Verify integrity of game files. Then run this again."
    exit 1
fi

mkdir -p "$PZ_DIR/pzfb"
cp "$JAR" "$PZ_DIR/pzfb/pzfb-setup.jar"
cd "$PZ_DIR"
if ! "$JAVA_BIN" -cp pzfb/pzfb-setup.jar pzfb.Setup install; then
    echo ""
    echo "PZFB was NOT installed - see the messages above."
    exit 1
fi
echo ""
echo "SUCCESS: PZFB is installed."
echo "Restart Project Zomboid to activate Video Framebuffer."
