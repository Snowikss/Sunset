#!/usr/bin/env bash
# CI check of everything that is drawn: starts the real client without a screen, photographs the Core and the mobs, quits.
# The pictures go to the log as text, because the artifact store is not always reachable: grep SHOT and decode base64.
set -uo pipefail
cd "$(dirname "$0")/../mod"
mkdir -p run
printf 'onboardAccessibility:false\ntutorialStep:none\npauseOnLostFocus:false\nrenderDistance:4\nmaxFps:30\nsoundCategory_master:0.0\n' > run/options.txt
LIBGL_ALWAYS_SOFTWARE=1 timeout 2100 xvfb-run -a -s '-screen 0 1920x1080x24' ./gradlew runClient -Pshots --no-daemon > client.out 2>&1
FAIL=0
grep -q "All shots saved" client.out || { echo "=== the client did not finish"; grep -m1 -A45 -E "^Description:|Preparing crash report" client.out; tail -40 client.out; FAIL=1; }
grep -q "Mine test: broke the block beyond the Wall" client.out || { echo "=== digging beyond the Wall failed"; grep "Mine test" client.out; FAIL=1; }
grep -q "Prelude test: prelude true, radius 1.6" client.out || { echo "=== new world did not start on the nine blocks"; grep "Prelude test" client.out; FAIL=1; }
if grep -E "Exception|Caused by|ERROR" client.out | grep -iE "fadedworld|snowikss"; then echo "=== mod errors found"; FAIL=1; fi
grep -E "Unable to (load|resolve|bake)|Missing textures|FileNotFound" client.out | grep -i fadedworld && FAIL=1
grep -o "Walk test: .*" client.out
grep -oE "(Horde fight|Knocker test|Knocker met): .*" client.out
[ "$(grep -cE "Horde fight: [a-z]+ hurt true after ([2-9][0-9]|[12][0-9][0-9]) ticks" client.out)" = 3 ] || { echo "=== a new mob does not fight"; FAIL=1; }
grep -q "Knocker test: way 0, face true, health 20.0 then 19.0, on the screen true" client.out && grep -q "Knocker test: way 1, face true, health 1.0 then 1.0, on the screen true" client.out && grep -q "Knocker test: way 2, face true, health 20.0 then 19.0, on the screen true" client.out && grep -q "Knocker test: gone true" client.out || { echo "=== the guest of the mines does not come"; FAIL=1; }
grep -qE "Knocker met: turned after 12, [56]\.[0-9] blocks away, gone true, unhurt true" client.out && grep -qE "Knocker met: turned after 105, [23]\.[0-9] blocks away, gone true, unhurt true" client.out || { echo "=== whoever turns round does not meet the guest"; FAIL=1; }
grep -qE "Walk test: came true, ticks [0-9]+, longest stand [0-4], longest step 0\.[0-4]" client.out || { echo "=== the Weeper stumbles or leaps"; FAIL=1; }
grep -oE "(Glutton|Folded|Might) test: .*" client.out
grep -qE "Might test: weeper 5\.0 9\.0 1\.8 3\.2 1\.2 2\.2, beam on( [a-z]+){4}, lantern in hand 5" client.out || { echo "=== armour or the beam of the lantern does not do what it should"; FAIL=1; }
grep -qE "Glutton test: hurt true, warned (1[5-9]|2[0-9]|3[0-9]) ticks before, health left (9|1[0-9])" client.out || { echo "=== the Glutton does not strike as it should"; FAIL=1; }
grep -q "Rays test: skills that touch 0" client.out || { echo "=== skills of a tree touch each other"; grep -oE "Rays test: .*" client.out; FAIL=1; }
grep -q "Watch test: view 1, through a friend true, beyond true, dark true" client.out && grep -q "Watch test: home true" client.out || { echo "=== the Keeper does not see the darkness through the Core"; grep -oE "Watch test: .*" client.out; FAIL=1; }
grep -qE "Folded test: moved while watched 0\.0[0-9], stood up true" client.out && grep -q "Folded test: gone true, player unhurt true" client.out || { echo "=== the Folded one misbehaves"; FAIL=1; }
grep -oE "Guide test: .*" client.out
grep -qE "Guide test: outside [1-9][0-9]*, ticks [0-9]+, hurt false, pulled true, hurt then false, candle left 1[0-9][0-9]" client.out || { echo "=== the light of the Guide does not protect"; FAIL=1; }
grep -oE "Path test: .*" client.out
grep -qE "Path test: goal:4 goal_citadel0:4 goal_citadel1:4 goal_citadel2:4 goal_fire:4 " client.out || { echo "=== the path of the Epoch is not on the list"; FAIL=1; }
grep -oE "Quest test: .*" client.out
grep -q "Quest test: pinned candle, listed true, packet true" client.out || { echo "=== the quests do not reach the screen"; FAIL=1; }
grep -oE "Wisp mood test: .*" client.out
for m in "dig, mood 2:1" "chop, mood 2:1" "fight, mood 1:7"; do
  grep -qE "Wisp mood test: ${m%:*}, off crosshair (1[2-9]|[2-9][0-9]), .* in the way false, feels ${m#*:}" client.out || { echo "=== the small light: wrong at $m"; FAIL=1; }
done
grep -q "Wisp mood test: pet, .*feels 2" client.out && grep -q "Pet test: screen none" client.out || { echo "=== the small light does not answer a right click"; grep -E "test: pet|Pet test" client.out; FAIL=1; }
grep -oE "Harvest test: .*" client.out
grep -qE "Wisp mood test: company, .* off crosshair (3[5-9]|[4-9][0-9])," client.out || { echo "=== the small light hides the one its Keeper talks to"; FAIL=1; }
grep -q "Harvest test: planted again 5, young left 1, wheat brought 5" client.out || { echo "=== the small light does not bring the harvest"; FAIL=1; }
grep -qE "Bolt test: hits [1-9]" client.out || { echo "=== the small light does not hit with its balls"; grep "Bolt test" client.out; FAIL=1; }
grep -qE "Ram test: hits [1-9]" client.out || { echo "=== the small light does not ram the foe before its Keeper"; grep "Ram test" client.out; FAIL=1; }
grep -oE "Beast test: .*" client.out
grep -q "Guide test: .*candler back true" client.out || { echo "=== the Candler does not come back to whoever has his candle"; FAIL=1; }
grep -q "Beast test: music MOTH" client.out && grep -q "Beast test: ringer gone true" client.out || { echo "=== no music in the fight or the beast does not go"; FAIL=1; }
grep -qE "Beast test: moth down true, after [0-9]+ ticks, bite closed [1-9][0-9], open 1[0-9][0-9], player" client.out && grep -q "Beast test: moth gone true, wing true, trophy true" client.out || { echo "=== the moth misbehaves"; FAIL=1; }
grep -q "Beast test: glaive true, wings left 1, blade true, tongues left 0" client.out || { echo "=== the Forge does not take the parts of the beasts"; FAIL=1; }
grep -qE "Beast test: ringer down true, after [0-9]+ ticks, bite open 1[0-9][0-9]," client.out && grep -qE "Beast test: toll behind a column 0, in the open [1-9]" client.out || { echo "=== the ringer misbehaves"; FAIL=1; }
grep -oE "Finale test: .*" client.out
grep -q "Finale test: inside true, there true" client.out && grep -qE "Finale test: kneels true, after [0-9]+ ticks, bite closed [2-5][0-9], open 1[0-9][0-9], left of a quarter 75, stands up true" client.out && grep -qE "Finale test: fell true, gone true, trophies [1-9], home true" client.out || { echo "=== the end of the Epoch misbehaves"; FAIL=1; }
grep -q "Echo test: near true, spent 1" client.out || { echo "=== the Echo crystal does not bring its holder home"; grep "Echo test" client.out; FAIL=1; }
grep -oE "Depths test: .*" client.out
grep -q "Depths test: stone overhead 1.0" client.out || { echo "=== a mine does not sound like a mine"; FAIL=1; }
grep -oE "Outside test: .*" client.out
grep -qE "Outside test: cast worn true, gave [1-9]" client.out && grep -qE "Outside test: plumb pulls true, from afar false, digs true, gave [1-9]" client.out || { echo "=== the things beyond the Wall give nothing"; FAIL=1; }
grep -oE "Kind test: .*" client.out
grep -qE "Kind test: planted true false true, beds 3, gifts [1-9]" client.out && grep -q "Kind test: solid asleep true" client.out && grep -q "Kind test: mended true, worn 100, seam true, patches 4" client.out && grep -qE "Kind test: young lay true, carried true, home true, stars [1-9]" client.out || { echo "=== a kind guest does not do what it is for"; FAIL=1; }
grep -oE "Fauna test: .*" client.out
grep -qE "Fauna test: shorn true, again false, wool [1-3], milk true" client.out && grep -qE "Fauna test: calm true, shy true, angry true, meat [3-9]" client.out || { echo "=== an animal does not do what it should"; FAIL=1; }
grep -oE "Umbra test: .*" client.out
grep -q "Umbra test: bread taken true, midnight 2, left in the pockets 0, in the niche 2" client.out || { echo "=== a deal with the Darkness goes wrong"; FAIL=1; }
grep -oE "Wall test: .*" client.out
grep -qE "Wall test: somebody seen (1\.0|0\.[5-9])" client.out || { echo "=== nobody in the Wall"; FAIL=1; }
grep -oE "Class test: .*" client.out
grep -qE "Class test: lifted true, height [12]" client.out && grep -q "Class test: veiled true, seen false" client.out && grep -q "Class test: flare hurt true" client.out && grep -qE "Class test: wheat stands [2-7]" client.out || { echo "=== a key skill of a class does nothing"; FAIL=1; }
grep -oE "Cinema test: .*" client.out
grep -q "Cinema test: watching true, safe true, hurt false" client.out && grep -q "Cinema test: camera back true, watching false" client.out || { echo "=== a scene does not protect the player or keeps the camera"; FAIL=1; }
grep -oE "Menu test: .*" client.out
[ "$(grep -cE "Menu test: button [0-3] opened a screen, broken false" client.out)" = 4 ] && grep -q "Menu test: old menu true, its button works true" client.out || { echo "=== the main menu does not work"; FAIL=1; }
grep -oE "Pack test: .*" client.out
grep -q "Pack test: open true, inside 8" client.out && grep -q "Pack test: off true, things in it 8" client.out || { echo "=== the pack does not open or loses things"; FAIL=1; }
grep -oE "Game test: .*" client.out
grep -q "Game test: forge keys 1, embers [02]" client.out && grep -qE "Game test: still light [78], dark left 0" client.out && grep -qE "Game test: lens light left [34], distortion 0" client.out || { echo "=== a game at a block gives the wrong thing"; FAIL=1; }
grep -oE "Act1 test: .*" client.out
grep -q "Act1 test: start null, here true, mode adventure, villagers 6, alarm false" client.out && grep -qE "Act1 test: took .*carried 2, .*, noticed after [0-9]+, alarm after [0-9]+, caught after [0-9]+ .here true, .*carried 0, stock 0, inside false" client.out && grep -qE "Act1 test: calm again true, slowed true, brought .*carried 0, stock 2.*, dark true, lit again after ([1-7]?[0-9]?[0-9]|8[0-7][0-9])$" client.out && grep -q "Act1 test: shades, flower true, used true, porter brought .*stock 4" client.out && grep -qE "Act1 test: land, taken ([4-9][0-9]|[0-9]{3}), kept true, grass true, crack true, voice true" client.out && grep -q "Act1 test: hall, stages 3, percent 100, pockets 8, light true, table true" client.out && grep -q "Act1 test: talk met true, closeness .*, window true" client.out && grep -q "Act1 test: ray low true, window true" client.out && grep -qE "Act1 test: raid, asked true, away true, running true, other true, chests ([0-9]+) of \1, walkers [0-9]+$" client.out && grep -q "Act1 test: raided, hidden true, cool true, slid true, shards 1, over true, earned true, won 5" client.out && grep -q "Act1 test: circle true" client.out && grep -q "Act1 test: home true, mode survival, food 13, speed true" client.out || { echo "=== the stealth of act 1 is broken"; FAIL=1; }
for f in run/shots/*.png; do
  [ -f "$f" ] && convert "$f" -quality 82 shot.jpg && echo "SHOT $(basename "$f" .png) $(base64 -w0 shot.jpg)"
done
exit $FAIL
