#!/bin/bash
# PZFB — Video Framebuffer: Build Script
#
#   1. compiles the patched zombie.core.Color (Java 25, against PZ's own jar)
#      -> class_files/Color*.class
#   2. compiles the loader + installer (java/pzfb/*.java; --release 17, no PZ
#      dependency, so they run - and fail politely - on any Java a PZ build ships)
#   3. packages class_files/pzfb-boot.jar = pzfb.Boot + pzfb.Setup + pzfb.Json +
#      an embedded copy of the Color class files (pzfb/classes/*.dat), with
#      Main-Class pzfb.Setup and Implementation-Version = mod.info's modversion
#   4. syncs the Workshop copies in mod/PZFB/42/media/pzfb/: Color*.dat
#      (byte-identical to class_files/*.class; stale ones deleted) and
#      pzfb-boot.dat (= pzfb-boot.jar; the Workshop refuses .class/.jar names)
#
# Usage:
#   ./build.sh            # build
#   ./build.sh --deploy   # build + install into the local PZ (runs pzfb.Setup like a player would)

set -e

PZ="$HOME/.local/share/Steam/steamapps/common/ProjectZomboid/projectzomboid"
JDK="/usr/lib64/openjdk-25/bin"
REPO_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
MOD_INFO="$REPO_DIR/mod/PZFB/42/mod.info"
DAT_DIR="$REPO_DIR/mod/PZFB/42/media/pzfb"
BUILD="$REPO_DIR/build"

if [ ! -f "$PZ/projectzomboid.jar" ]; then
    echo "ERROR: PZ jar not found at $PZ/projectzomboid.jar"
    exit 1
fi
for tool in javac jar; do
    if [ ! -x "$JDK/$tool" ]; then
        echo "ERROR: Java 25 $tool not found at $JDK/$tool"
        exit 1
    fi
done

VERSION="$(sed -n 's/^modversion=//p' "$MOD_INFO" | tr -d '\r')"
COLOR_VERSION="$(sed -n 's/.*PZFB_VERSION = "\([^"]*\)".*/\1/p' "$REPO_DIR/java/zombie/core/Color.java")"
if [ -z "$VERSION" ] || [ "$VERSION" != "$COLOR_VERSION" ]; then
    echo "ERROR: mod.info modversion ($VERSION) and Color.java PZFB_VERSION ($COLOR_VERSION) must match."
    exit 1
fi
echo "PZFB $VERSION"

# 1. Color
echo "Compiling Color.java with Java 25..."
rm -rf "$BUILD/zombie"
mkdir -p "$BUILD"
"$JDK/javac" -cp "$PZ/projectzomboid.jar" "$REPO_DIR/java/zombie/core/Color.java" -d "$BUILD/"
mkdir -p "$REPO_DIR/class_files"
rm -f "$REPO_DIR/class_files/"Color*.class
cp "$BUILD/zombie/core/"Color*.class "$REPO_DIR/class_files/"
COUNT=$(ls -1 "$REPO_DIR/class_files/"Color*.class | wc -l)
echo "  $COUNT Color class files."

# 2. Loader + installer
echo "Compiling the loader and installer (--release 17)..."
rm -rf "$BUILD/boot"
"$JDK/javac" --release 17 -Xlint:all -Werror -d "$BUILD/boot" "$REPO_DIR"/java/pzfb/*.java

# 3. Jar (sorted entries + fixed timestamps: the same sources give the same bytes)
echo "Packaging class_files/pzfb-boot.jar..."
rm -rf "$BUILD/jar"
mkdir -p "$BUILD/jar/pzfb/classes"
cp "$BUILD/boot/pzfb/"*.class "$BUILD/jar/pzfb/"
: > "$BUILD/jar/pzfb/classes/index.txt"
for f in $(cd "$REPO_DIR/class_files" && ls -1 Color*.class | LC_ALL=C sort); do
    base="${f%.class}"
    cp "$REPO_DIR/class_files/$f" "$BUILD/jar/pzfb/classes/$base.dat"
    printf '%s\n' "$base.dat" >> "$BUILD/jar/pzfb/classes/index.txt"
done
cat > "$BUILD/manifest.txt" <<EOF
Main-Class: pzfb.Setup
Implementation-Title: PZFB loader
Implementation-Version: $VERSION
Implementation-Vendor: expectbugs
EOF
ENTRIES=$(cd "$BUILD/jar" && find pzfb -type f | LC_ALL=C sort)
rm -f "$REPO_DIR/class_files/pzfb-boot.jar"
(cd "$BUILD/jar" && "$JDK/jar" --create --date=2026-01-01T00:00:00Z \
    --file "$REPO_DIR/class_files/pzfb-boot.jar" --manifest "$BUILD/manifest.txt" $ENTRIES)

# 4. Workshop copies (.dat)
echo "Syncing mod/PZFB/42/media/pzfb/..."
mkdir -p "$DAT_DIR"
rm -f "$DAT_DIR/"Color*.dat
for f in "$REPO_DIR/class_files/"Color*.class; do
    base="$(basename "$f" .class)"
    cp "$f" "$DAT_DIR/$base.dat"
done
cp "$REPO_DIR/class_files/pzfb-boot.jar" "$DAT_DIR/pzfb-boot.dat"
echo "  $(ls -1 "$DAT_DIR/"Color*.dat | wc -l) Color .dat files + pzfb-boot.dat"

if [ "$1" = "--deploy" ]; then
    echo "Installing into $PZ with pzfb.Setup..."
    mkdir -p "$PZ/pzfb"
    cp "$REPO_DIR/class_files/pzfb-boot.jar" "$PZ/pzfb/pzfb-setup.jar"
    (cd "$PZ" && ./jre64/bin/java -cp pzfb/pzfb-setup.jar pzfb.Setup install)
fi

echo "Done."
