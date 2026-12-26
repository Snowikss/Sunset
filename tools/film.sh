#!/usr/bin/env bash
# Films the scenes of the trailer in the real client (mod/src/dev/.../FilmScenes.java) and prints them to the log as base64.
# Run: tools/film.sh draft|full|draft-tall|full-tall [scenes, comma separated]. A draft is small, 4 frames a second, and comes back as contact sheets. The tall modes are for a phone: 1080x1920.
set -uo pipefail
cd "$(dirname "$0")/../mod"
MODE=$1 ONLY=${2:-}
mkdir -p run
D=6; [[ "$MODE" = full* ]] && D=12
printf "onboardAccessibility:false\ntutorialStep:none\npauseOnLostFocus:false\nrenderDistance:$D\nsimulationDistance:5\nentityDistanceScaling:3.0\nmaxFps:260\nenableVsync:false\nbiomeBlendRadius:3\nmipmapLevels:4\nao:true\ngraphicsMode:1\nrenderClouds:\"true\"\nsoundCategory_master:0.0\n" > run/options.txt
# The land around the set stays green: the scenes bring the Darkness themselves
mkdir -p run/defaultconfigs
printf '[darkness]\n\tdensity = ["20:0.0", "1024:0.0"]\n[fear]\n\tsickLand = false\n' > run/defaultconfigs/fadedworld-server.toml
LIBGL_ALWAYS_SOFTWARE=1 timeout 5400 xvfb-run -a -s '-screen 0 1920x1920x24' ./gradlew runClient -Pfilm="$MODE" -PfilmOnly="$ONLY" ${SCOUT:+-PfilmScout} --no-daemon > client.out 2>&1
grep -E "Scene |Rolling|Film set|film is finished" client.out
FAIL=0
grep -q "The film is finished" client.out || { echo "=== the film was not finished"; tail -100 client.out; FAIL=1; }
grep -E "error:|Exception|Caused by" -A6 client.out | head -80
send() { echo "BEGIN $1"; base64 -w 4000 "$2"; echo "END $1"; }
for f in run/film/*.mp4; do
  [ -f "$f" ] || continue
  n=$(basename "$f" .mp4)
  cat "run/film/$n.log"
  if [[ "$MODE" = draft* ]]; then
    all=$(ffprobe -v error -select_streams v -count_packets -show_entries stream=nb_read_packets -of csv=p=0 "$f")
    ffmpeg -v error -y -i "$f" -vf "select='not(mod(n,$(((all + 7) / 8))))',scale='if(gt(iw,ih),640,360)':-1,tile=4x2:padding=4" -frames:v 1 -q:v 4 "$n.jpg" && send "$n.jpg" "$n.jpg"
  else
    ffmpeg -v error -y -i "$f" -c:v libx265 -preset medium -crf 19 -x265-params log-level=error -pix_fmt yuv420p10le "$n.mkv" && send "$n.mkv" "$n.mkv"
  fi
done
exit $FAIL
