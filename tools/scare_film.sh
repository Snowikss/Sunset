#!/usr/bin/env bash
# Films the guest of the mines in the real client (mod/src/dev/.../ScareFilm.java) and prints the takes and the sounds they need to the log as base64.
# The picture and the sound are put together by tools/scare_cut.py.
set -uo pipefail
TAKES=never          # any of early,late,never: only what has changed is filmed
cd "$(dirname "$0")/../mod"
mkdir -p run
printf 'onboardAccessibility:false\ntutorialStep:none\npauseOnLostFocus:false\nrenderDistance:4\nsimulationDistance:5\nmaxFps:260\nenableVsync:false\nmipmapLevels:4\nao:true\ngraphicsMode:1\nguiScale:4\nbobView:true\n' > run/options.txt
# OpenAL without a device: the sound engine runs and chooses its files, nobody hears them
ALSOFT_DRIVERS=null LIBGL_ALWAYS_SOFTWARE=1 timeout 4800 xvfb-run -a -s '-screen 0 1920x1080x24' ./gradlew runClient -Pscare="$TAKES" --no-daemon > client.out 2>&1
grep -oE "(Rolling|Take|SOUND) .*|The scare is filmed" client.out
FAIL=0
grep -q "The scare is filmed" client.out || { echo "=== the film was not finished"; tail -100 client.out; FAIL=1; }
send() { echo "BEGIN $1"; base64 -w 4000 "$2"; echo "END $1"; }
for f in run/film/*.mp4; do
  [ -f "$f" ] || continue
  n=$(basename "$f" .mp4)
  cat "run/film/$n.log"
  ffmpeg -v error -y -i "$f" -c:v libx265 -preset medium -crf 18 -x265-params log-level=error -pix_fmt yuv420p10le "$n.mkv" && send "$n.mkv" "$n.mkv"
done
for f in run/film/sounds/*; do [ -f "$f" ] && send "$(basename "$f")" "$f"; done
exit $FAIL
