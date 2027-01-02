#!/usr/bin/env bash
# Draws previews of the Core and the mobs from the mod's own model classes, without the game.
# Usage: tools/preview/run.sh <output folder> core,whisperer,weeper
# MODEL=distiller tools/preview/run.sh <output folder> building draws any block model from two sides.
# Warning: "guide", "candler", "glutton", "knocker", "sooter", "folded", "guardian", "echo", "wisp", "folk" and "nest" are spoilers.
set -euo pipefail
cd "$(dirname "$0")/../.."
work=${TMPDIR:-/tmp}/fadedworld-preview; mkdir -p "$work/classes"
[ -f "$work/gson.jar" ] || curl -sfo "$work/gson.jar" https://repo1.maven.org/maven2/com/google/code/gson/gson/2.10.1/gson-2.10.1.jar
javac -nowarn -d "$work/classes" -cp "$work/gson.jar" $(find tools/preview/stubs -name '*.java') \
  $(find mod/src/main/java/com/snowikss/fadedworld/client/model -name '*.java' ! -name '*Renderer*' ! -name 'Glow*' ! -name 'Gesture*' ! -name 'WispPortrait*') $(find tools/preview/still -name '*.java') tools/preview/Preview.java
java -Djava.awt.headless=true ${MODEL:+-Dmodel=$MODEL} ${SKIN:+-Dskin=$SKIN} -cp "$work/classes:$work/gson.jar" Preview "$1" "$2"
