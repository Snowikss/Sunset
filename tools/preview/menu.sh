#!/usr/bin/env bash
# Draws the main menu without the game. Usage: tools/preview/menu.sh <output folder> [gui width] [gui height] [gui scale]
set -euo pipefail
cd "$(dirname "$0")/../.."
work=${TMPDIR:-/tmp}/fadedworld-menu; mkdir -p "$work"
M=mod/src/main/java/com/snowikss/fadedworld/client/menu
javac -nowarn -d "$work" $M/MenuPainter.java $M/MenuScene.java $M/MenuPlate.java $M/MenuLayout.java tools/preview/menu/MenuPreview.java
java -Djava.awt.headless=true -cp "$work" MenuPreview "$@"
