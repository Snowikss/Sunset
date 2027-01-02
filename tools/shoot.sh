#!/usr/bin/env bash
# Shots kept_* are films Veil has accepted or seen; call them acts_* to take them again.
# 2027-01-02: the land of the Darkness, the first beacon and the part at the lake that blooms; the three arts again, now to be seen.
# 2027-01-02: the wide land of the raids and the dark that can be seen; the houses are as dark as the place where they stand.
# A look at one new thing in the real client, without the long check: only the pictures whose names begin with a word of ONLY (Shots.java).
# Runs by itself only when this very file changes in a commit marked [film] (.github/workflows/shoot.yml). The pictures go to the log: SHOT name base64.
set -uo pipefail
# acts: the buttons, the own world and the circle menu on film. act1: the stealth of act 1, from a fresh world; the screen in words; the three shadows; the land; the town hall and the opening; the Darkness at home; the raids; the circle with pictures of skills; the curtain of light
ONLY="${1:-acts}" # act1 or acts
SELF="$(realpath "$0")"
cd "$(dirname "$0")/../mod"
mkdir -p run
printf 'lang:ru_ru\nonboardAccessibility:false\ntutorialStep:none\npauseOnLostFocus:false\nrenderDistance:4\nmaxFps:30\noverrideWidth:1280\noverrideHeight:720\nguiScale:3\nsoundCategory_master:0.0\n' > run/options.txt
for try in 1 2 3 4; do # the store of Forge does not always answer
LIBGL_ALWAYS_SOFTWARE=1 timeout 2400 xvfb-run -a -s '-screen 0 1920x1080x24' ./gradlew runClient -Pshots="$ONLY" --no-daemon > client.out 2>&1
grep -qE "Could not (resolve|GET|find any matches)|was not found in any" client.out || break
echo "the store of Forge is silent, try $try"; sleep 60
done
FAIL=0
for want in "Pack test: open true, inside 8" "Pack test: off true, things in it 8" "bag warps 10 5 false 0 0"; do
  [ "$ONLY" != pack ] || grep -q "$want" client.out || { echo "=== missing: $want"; FAIL=1; }
done
if [ "$ONLY" = menu ]; then
  grep -oE "Menu test: .*" client.out
  [ "$(grep -cE "Menu test: button [0-3] opened a screen, broken false" client.out)" = 4 ] && grep -q "Menu test: old menu true, its button works true" client.out || { echo "=== the main menu does not work"; FAIL=1; }
fi
if [ "$ONLY" = kind ]; then
  grep -oE "Kind test: .*" client.out
  grep -qE "Kind test: planted true false true, beds 3, gifts [1-9]" client.out && grep -q "Kind test: solid asleep true" client.out && grep -q "Kind test: mended true, worn 100, seam true, patches 4" client.out && grep -qE "Kind test: young lay true, carried true, home true, stars [1-9]" client.out || { echo "=== a kind guest does not do what it is for"; FAIL=1; }
fi
if [ "$ONLY" = fauna ]; then
  grep -oE "Fauna test: .*" client.out
  grep -qE "Fauna test: shorn true, again false, wool [1-3], milk true" client.out && grep -qE "Fauna test: calm true, shy true, angry true, meat [3-9]" client.out || { echo "=== an animal does not do what it should"; FAIL=1; }
fi
if [[ "$ONLY" = *rays* ]]; then
  grep -oE "Rays test: .*" client.out
  grep -q "Rays test: skills that touch 0" client.out || { echo "=== skills of a tree touch each other"; FAIL=1; }
fi
if [[ "$ONLY" = *watch* ]]; then
  grep -oE "Watch test: .*" client.out
  grep -A14 "Error executing task" client.out | head -60
  grep -q "Watch test: began true" client.out && grep -q "Watch test: view 0, through a friend true, beyond false" client.out && grep -q "Watch test: view 1, through a friend true, beyond true, dark true" client.out && grep -q "Watch test: home true" client.out || { echo "=== the Keeper does not see the darkness through the Core"; FAIL=1; }
fi
if [ "$ONLY" = behind ]; then
  grep -oE "Behind test: .*" client.out
  grep -q "Behind test: keeps away true" client.out && grep -q "Behind test: sent away true, kept true" client.out && grep -q "Behind test: came back true" client.out || { echo "=== the one behind does not do as it is told"; FAIL=1; }
fi
if [ "$ONLY" = news ]; then
  grep -oE "News test: .*" client.out
  for want in "the light in a fight keeps aside true" "the light in a fight far away keeps aside true" "own key opens the orders true" "marks 4 3, named Наш дом, kept true" "journal of enemies 4, kept true" \
      "meal called true, stools 1, stand 1" "sits true, food (1[0-9]|9|20), .* used 1" "lit by hand, Tale: part 3" "at night, Tale: part 4"; do
    grep -qE "News test: .*$want" client.out || { echo "=== missing: $want"; FAIL=1; }
  done
fi
if [ "$ONLY" = acts ]; then
grep -oE "Acts test: .*" client.out
grep -q "Acts test: here true, mode adventure, villagers 0" client.out || { echo "=== the world of act 1 does not open"; FAIL=1; }
fi
if [ "$ONLY" = act1 ]; then
grep -oE "Act1 test: .*" client.out
grep -q "Act1 test: start null, here true, mode adventure, villagers 0, alarm false" client.out && grep -qE "Act1 test: gifts .*carried 3, .*, home .*carried 0, stock 3, .*parts 0" client.out && grep -q "Act1 test: beam, thrown back true" client.out && grep -qE "Act1 test: beacon, before .parts 0, .*heat 0.[0-3].*, then .parts 1, blooming true.*, now .parts 1, blooming false.*, gift true" client.out && grep -q "Act1 test: found true" client.out && grep -q "Act1 test: ring, parts 3, blooming false, ring 76" client.out && grep -q "Act1 test: hall, stages 3, percent 100, pockets 8, light true" client.out && grep -q "Act1 test: talk met true, closeness .*, window true" client.out && grep -q "Act1 test: ray low true, window true" client.out && grep -qE "Act1 test: raid, asked true, away true, running true, other true, chests ([0-9]+) of \1, walkers [0-9]+$" client.out && grep -q "Act1 test: raided, hidden true, cool true, slid true, shards 1, over true, earned true, won 5" client.out && grep -q "Act1 test: circle true" client.out && grep -q "Act1 test: home true, mode survival, food 13, speed true" client.out || { echo "=== the stealth of act 1 is broken"; FAIL=1; }
fi
grep -q "All shots saved" client.out || { echo "=== the client did not finish"; grep -E "error:|\.java:[0-9]+" client.out | grep -v "warning:" | head -60; grep -m1 -A45 -E "^Description:|Preparing crash report" client.out; tail -40 client.out; FAIL=1; }
grep -E "Exception|Caused by|ERROR|Unable to|Missing textures|FileNotFound" client.out | grep -iE "fadedworld|snowikss" | head -30
grep -oE "(Might|Glutton|Beast|Finale) test: .*|Horde fight: .*" client.out
grep -oE "(Pack|Pack test|Waking|Border): .*" client.out
for n in arts valley glade fight house folk beasts siege meet last giant land town door reel sneak talk; do
  ls run/shots/${n}_*.png > /dev/null 2>&1 || continue
  ffmpeg -v error -y -framerate 30 -pattern_type glob -i "run/shots/${n}_*.png" -c:v libx264 -preset slow -crf 17 -pix_fmt yuv420p $n.mp4 && { echo "BEGIN $n.mp4"; base64 -w 4000 $n.mp4; echo "END $n.mp4"; }
  rm -f run/shots/${n}_*.png
done
for f in run/shots/*.png; do
  [ -f "$f" ] && convert "$f" -quality 92 shot.jpg && echo "SHOT $(basename "$f" .png) $(base64 -w0 shot.jpg)"
done
rm -rf run/shots
# the second visit, whatever the first has shown: the buttons of the acts and the own world behind them
if [ $# = 0 ] && [ "$ONLY" = act1 ]; then bash "$SELF" acts || FAIL=1; fi
exit $FAIL
# film: the nameless at home, the Light comes for its land, the giant on a better floor
