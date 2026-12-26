#!/usr/bin/env bash
# Draws the pictures of the small light's screens into a folder; tools/gui/wisp_icons.py puts them together.
# Names after the folder draw only those pictures.
set -euo pipefail
out=$(realpath -m "$1")
cd "$(dirname "$0")/../.."
work=${TMPDIR:-/tmp}/fadedworld-preview; mkdir -p "$work/classes"
[ -f "$work/gson.jar" ] || curl -sfo "$work/gson.jar" https://repo1.maven.org/maven2/com/google/code/gson/gson/2.10.1/gson-2.10.1.jar
javac -nowarn -d "$work/classes" -cp "$work/gson.jar" $(find tools/preview/stubs -name '*.java') \
  $(find mod/src/main/java/com/snowikss/fadedworld/client/model -name '*.java' ! -name '*Renderer*' ! -name 'Glow*' ! -name 'Gesture*' ! -name 'WispPortrait*') tools/preview/Preview.java tools/preview/Icons.java
java -Djava.awt.headless=true -cp "$work/classes:$work/gson.jar" Icons "$out" "${@:2}"
