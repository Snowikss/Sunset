#!/usr/bin/env bash
# The circle menu of act 1 without the game: look.sh OUT scale "open,0,3,8" "rest:2,4,4,1" "in:4:1,5,5,1" "lock:5,4,4,1"
set -e
here=$(cd "$(dirname "$0")" && pwd); root=$here/../../..; out=$1; shift; mkdir -p "$out" /tmp/circle-look
javac -d /tmp/circle-look "$root"/mod/src/main/java/com/snowikss/fadedworld/client/act1/{Drawing,CirclePicture,HudPicture,ActsPicture,TalkPicture}.java "$here/Look.java"
java -Djava.awt.headless=true -cp /tmp/circle-look Look "$out" "$root/mod/src/main/resources/assets/fadedworld/textures/gui/act1" "$@"
