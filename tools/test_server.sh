#!/usr/bin/env bash
# CI smoke test: installs a Forge server with the mod, starts it, walks the chapter with console commands, stops it,
# and fails if the server did not start or the mod threw errors.
set -uo pipefail
cd "$(dirname "$0")/.."
rm -rf dist/test-server && mkdir -p dist/test-server
cd dist/test-server
unzip -q ../fadedworld-serverpack.zip
sed -i 's/-Xmx5G/-Xmx3G/' user_jvm_args.txt
bash install.sh > install.log 2>&1 || { tail -50 install.log; exit 1; }
mkfifo console
./run.sh nogui < console > server.out 2>&1 &
exec 3>console
wait_for() { # pattern, seconds
  for _ in $(seq 1 "$2"); do grep -q "$1" server.out && return 0; sleep 1; done; return 1; }
send() { echo "$1" >&3; sleep "${2:-2}"; }

if ! wait_for 'Done (' 420; then echo "Server did not start"; tail -100 server.out; exit 1; fi
echo "=== server started"
send "core info"
send "core admin ruins"
send "core admin start" 40
send "core info"
send "core admin morning" 12
send "core admin points 100000"
send "core admin ignite" 3
send "core admin finish" 15
send "core info"
send "core admin darkness 3" 3
send "core top"
send "core admin ruins" 5
send "core admin keysite" 5
send "core admin keys 1" 2
send "core admin rays 3" 2
send "core admin raysreset" 2
send "core admin paths" 1
send "core admin classes" 1
send "forceload add 0 0" 1
send "time set 1000" 1
send "core admin lights" 1
send "core admin outside" 1
send "core admin kind" 1
send "core admin fauna" 1
send "core admin umbra" 1
send "core admin life wake" 75
send "core admin life" 2
send "core admin quests" 1
send "core admin life village" 45
send "core admin life" 2
# When the test world has no flat ground, the site hangs in the air, nobody can walk there and every piece takes about ten seconds longer.
for _ in 1 2 3; do grep -qE "Village built: (1|0, building true piece ([3-9]|[1-9][0-9]))" server.out && break; sleep 15; send "core admin life" 2; done
send "core admin life talk" 45
send "core admin life talk report" 1
send "time set 12300" 12
send "core admin life" 2
send "time set 1000" 1
send "core admin life defend" 25
send "core admin life defend report" 2
send "core admin shades" 18
send "core admin horde" 25
send "core admin beasts" 2
send "core admin finale test" 3
send "act1 test" 3
send "forceload remove all" 1
send "core admin citadel 0" 8
send "core admin blight" 3
send "core admin blight test" 20
send "core admin quiet test" 10
send "core admin citadelguard 0" 3
send "core admin lantern" 2
send "core admin passage" 1
send "core admin arms" 2
send "core admin might" 2
send "core admin materials" 2
send "core admin holds test" 25
send "core admin lairs test" 25
send "core admin machines" 3
send "core admin depths" 2
send "core admin trades" 2
send "core admin wisptree" 2
send "core admin fight 12" 3
send "core admin happening test" 6
send "core admin memory test" 10
send "core admin tale start" 2
send "core admin tale end" 2
send "core admin night root" 6
send "core admin night end" 2
send "core admin night siege" 4
send "core admin night end" 2
send "core admin night split" 4
send "core admin night end" 2
wait_for "Lights: guide went" 60 || true
wait_for "Outside: surveyor alive" 60 || true
send "core admin crowd" 1
send "core admin crowd 4" 1
send "core admin night siege1" 20
send "core admin night end" 2
send "core admin night siege3" 20
send "core admin night end" 2
send "core admin night split" 4
send "core admin night end" 2
send "core admin crowd 0" 1
send "stop"
wait_for 'All dimensions are saved' 120 || true
sleep 5
echo "=== mod and command output"
grep -E "FadedWorld|MinecraftServer\]: |Exception|ERROR" server.out | grep -vE "Preparing|Time elapsed" | head -200
FAIL=0
if grep -E "Exception|Caused by" server.out | grep -v "^\s*$" | grep -qiE "fadedworld|snowikss"; then
  echo "=== mod errors found"; FAIL=1
fi
if ! grep -q "Placed the Core" server.out && ! grep -q "Ядро · фаза" server.out; then
  echo "=== core was not set up"; FAIL=1
fi
grep -q "Loaded .* voice line groups" server.out || { echo "=== voice lines not loaded"; FAIL=1; }
grep -q "Разжигание завершено" server.out || { echo "=== console commands did not run"; FAIL=1; }
grep -q "Лучей выдано" server.out || { echo "=== rays command failed"; FAIL=1; }
grep -q "Paths: before false, early false, own false, can true, after true, other locked true, saved true, reset gives back 1, first light, old record garb 3" server.out || { echo "=== the Star of crossroads does not open a path"; grep "Paths:" server.out; FAIL=1; }
grep -q "Trees: renewed true" server.out || { echo "=== an old tree is not given back"; grep "Trees:" server.out; FAIL=1; }
grep -q "Classes: at 9 lost false, crept true, after a blow false, breath 90, blind true, ground true true, keeper asked 0.85, ember true false, thanks 6" server.out || { echo "=== the classes do not do their work"; grep "Classes:" server.out; FAIL=1; }
grep -q "Built Key site" server.out || { echo "=== key site was not built"; FAIL=1; }
grep -q "Machine test: [1-9][0-9]* items in 1 h, machines left: 0" server.out || { echo "=== machines did not work"; FAIL=1; }
grep -q "Pack: worst 50, then 30, same true, filled 2, nests false, takes true, shard gear clean true, bag warps 10 5 false 0 0" server.out || { echo "=== the pack loses or spoils things"; grep -o "Pack: .*" server.out; FAIL=1; }
grep -q "Materials: distortion 50, light 130, worn 121, left 3, spared 2, seen true 1, home true" server.out || { echo "=== the materials do not work in hand"; grep "Materials:" server.out; FAIL=1; }
grep "Might:" server.out
grep -qE "Might: bare 5.0/6.8/9.0 leather [0-9./]+ iron 1.8/2.4/3.2 diamond 1.2/1.6/2.2 .*beam husk [1-9][0-9.]* weeper [1-9][0-9.]* dustling [1-9][0-9.]* skulker [1-9][0-9.]* sooter [1-9][0-9.]* glutton [1-9][0-9.]*; relic 3 1.36; blow 10 10, 24 18, 60 27" server.out || { echo "=== the scales of a fight are wrong"; FAIL=1; }
grep -q "Arms: heat 5, swept 1 true, aims true, behind true, marked 1.6 then 1.0, dawn 4 true false, dusk 4 1.3, deaf true, forged dusk_helmet 2 left 0, refused true" server.out || { echo "=== the gear of Light and Darkness does not do its work"; grep "Arms" server.out; FAIL=1; }
grep -qE "Life: 8 out, [5-8] homes, [1-9][0-9]* flowers, [1-9] birds, circle false, missing lines \[\]" server.out || { echo "=== life around the Core did not wake"; FAIL=1; }
grep -qE "Core talk: seated [1-4], folk said [1-9][0-9]*, core said [1-9], missing \[\]" server.out || { echo "=== the Core does not talk with its neighbours"; grep "Core talk" server.out; FAIL=1; }
grep -qE "Quests: riddles 24, found 8, plans 11, places [0-9]+" server.out || { echo "=== the quests are broken"; grep "Quests:" server.out; FAIL=1; }
grep -q "Foes: 10 of 10" server.out || { echo "=== a page of the journal of enemies has no enemy"; grep -oE "Foes: .*" server.out; FAIL=1; }
grep -q "Finale: bowls 6, way true, lines true, gifts true, door true true true" server.out || { echo "=== the end of the Epoch is broken"; grep "Finale:" server.out; FAIL=1; }
grep -q "Act1: lamps 7, chests 8, ground true, villagers \[0, 1, 2, 3, 4, 5\]" server.out || { echo "=== the world of act 1 is broken"; grep "Act1:" server.out; FAIL=1; }
grep -q "Path: deed true true, cost 0.5, ignitions 4, citadels 3, lines true, complete false" server.out || { echo "=== the goal of the Epoch is broken"; grep "Path:" server.out; FAIL=1; }
grep -q "Village: ok ok ok ok ok ok ok ok ok ok ok, dreams true" server.out || { echo "=== village plans are broken"; FAIL=1; }
grep -q "guard true" server.out || { echo "=== the village would build over players"; FAIL=1; }
grep -qE "Village built: (1|0, building true piece ([3-9]|[1-9][0-9]))" server.out || { echo "=== nobody builds"; FAIL=1; }
grep -q "Mischief: found true, stolen true, left 8" server.out || { echo "=== mischief is broken"; grep "Mischief:" server.out; FAIL=1; }
grep -q "Guests: door true, asked true, opened true, sights 3, sits true, left true" server.out || { echo "=== guests are broken"; grep "Guests:" server.out; FAIL=1; }
grep -qE "Lights: guide went [1-9][0-9] blocks beyond the Wall, there after [1-9][0-9]* s, found [1-9][0-9]*, back true after [0-9]+ s, light left behind false" server.out || { echo "=== the lights lose their way"; grep "Lights:" server.out; FAIL=1; }
grep -qE "Kind: mender waits true, hillock rests true, plants asked [1-9][0-9]*, ray up ([5-9]|[1-9][0-9]), moved true, young lies true" server.out || { echo "=== the kind guests do not settle"; grep "Kind:" server.out; FAIL=1; }
grep -qE "Lights: test started, under trees (1[0-2]|[6-9]), in a floor 0" server.out || { echo "=== the Guide finds nothing under trees or digs up a floor"; grep "Lights: test" server.out; FAIL=1; }
grep -qE "Fauna: alive 5, moved [3-5], left meat 5, meadow true" server.out || { echo "=== the ordinary animals do not live or leave no meat"; grep "Fauna:" server.out; FAIL=1; }
grep -q "Outside: test started, well lost 0, more true, key kept true" server.out && grep -qE "Outside: surveyor alive true, did [2-3] kinds, outside true, inside true, door opened after 4 answers, well gave 2, light left behind false" server.out || { echo "=== the Surveyor or the things beyond the Wall misbehave"; grep "Outside:" server.out; FAIL=1; }
grep -q "Umbra: mute 0, stays in the dark true, leaves the light true, pool 8 then 16, kept 40" server.out || { echo "=== the Darkness in person or her things misbehave"; grep "Umbra:" server.out; FAIL=1; }
grep -q "Beasts: home true, kept true, away true, far true, bowls true" server.out || { echo "=== the halls of the beasts are broken"; grep "Beasts:" server.out; FAIL=1; }
grep -q "Hunt: wild kept kept kept kept kept" server.out || { echo "=== the hunt would touch a player's animals"; grep "Hunt:" server.out; FAIL=1; }
grep -qE "Defence: armed [1-4], bites [1-5], foe alive true; Friends: top 100, after the dark 60, again 72, present true" server.out || { echo "=== nobody defends the Core"; grep -E "Defence:" server.out; FAIL=1; }
grep -qE "Blight: light [0-9]+, chunks [1-9][0-9]*, waiting [0-9]+, sick inside 0, outside [1-9]" server.out || { echo "=== the land beyond the Wall is not sick, or did not heal"; grep "Blight:" server.out; FAIL=1; }
grep -qE "Blight test: ground [1-9][0-9]*, trees [1-9][0-9]*, plants [0-9]+, changed 0, hand kept true, grove true, drops true, looks [4-5], remixed true" server.out || { echo "=== the sick land loses something"; grep "Blight test" server.out; FAIL=1; }
grep -q "Quiet: 0 ok, 1 ok, 2 ok, 3 ok, 4 ok, allows true false, eyes true, shut true false, deals true, kept true, ground 0 true 0, words true, left 0 false" server.out || { grep -qE "Quiet: no room .*water=([5-9][0-9]|[1-9][0-9][0-9])" server.out && echo "an ocean around: no room for the place beyond the Wall this time"; } || { echo "=== the place beyond the Wall is broken"; grep "Quiet" server.out; FAIL=1; }
grep -qE "Lairs:( [A-Z]+ chests 4 own 4 reached 4 hall true floor true holes 9;){2} open true, beasts at home 2" server.out || { echo "=== the big buildings are broken"; grep "Lairs\?[: ]" server.out; FAIL=1; }
grep -qE "Holds:( [A-Z]+ harmed true mended true won true;){4} chests 4, own loot 4, old ruins refilled true, used kept true, beside true, hands kept true, road true, foes [3-9]" server.out || { echo "=== the places to hold are broken"; grep "Holds\?[: ]" server.out; FAIL=1; }
grep -q "Passage: shape true false false false, far false, lit false, shadow out true" server.out || { echo "=== the ways through the Wall are broken"; grep "Passage" server.out; FAIL=1; }
grep -q "Lantern: seen true, hidden true, seen again true, spent 2, fire true false, trail 6 s, torn 1" server.out || { echo "=== the Dark lantern does not do its work"; grep "Lantern" server.out; FAIL=1; }
grep -qE "Life: 8 out, .*circle true" server.out || { echo "=== no evening circle"; FAIL=1; }
grep -q "Wild tree test: logs 5, house left alone true. Garden test: ripe 2, young left true, seed kept true" server.out || { echo "=== wild tree check failed"; FAIL=1; }
grep -q "Wisp tree test: opened 17, dash rank 4, saved true. Wisp classes: light 18/18 shadow 18/18 keeper 17/17 binder 18/18, kept true" server.out || { echo "=== wisp tree failed"; grep "Wisp tree" server.out; FAIL=1; }
grep -q "Fight test: spawned 12, bar .*осталось 3 из 12.*, glowing true" server.out || { echo "=== fight bar did not work"; grep "Fight test" server.out; FAIL=1; }
grep -qE "Trades: [1-9][0-9]* offers, bad \[\], exchange ok" server.out || { echo "=== barter at the Core is broken"; grep "Trades:" server.out; FAIL=1; }
grep -qE "Shades: ([0-9]+) sent, \1 behind the Wall, [1-9][0-9]* came, 0 too deep" server.out || { echo "=== nobody comes out of the Wall"; grep "Shades:" server.out; FAIL=1; }
grep -qE "Horde: 4 sent, [2-4] came in, kept in true, kinds 5" server.out || { echo "=== the mixed band does not come in or falls back out"; grep "Horde:" server.out; FAIL=1; }
grep -q "Happenings: crack ok star ok stray ok steps ok breath ok wind ok, blocks left 0" server.out || { echo "=== small events are broken"; grep "Happenings:" server.out; FAIL=1; }
grep -q "Memory: lamps ok bridge ok orchard ok sleeper ok choice ok lamps ok bridge ok orchard ok sleeper ok choice ok, left 0, door true" server.out || { echo "=== the memory is broken"; grep "Memory:" server.out; FAIL=1; }
grep -q "Tale: begun" server.out || { echo "=== the long story did not begin"; grep "Tale:" server.out; FAIL=1; }
grep -q "Prelude over: the circle opens to 18" server.out || { echo "=== the circle did not open after the touch"; FAIL=1; }
grep -qE "Starter circle ready: radius 1[0-9], logs ([2-9][0-9]|[0-9]{3}), water true, animals ([4-9]|[1-9][0-9])" server.out || { echo "=== the starter circle lacks trees, water or animals"; grep "Starter circle" server.out; FAIL=1; }
grep -q "Built Citadel" server.out || { echo "=== citadel was not built"; FAIL=1; }
grep -q "Citadel garrison: [2-5] placed, [2-5] alive" server.out || { echo "=== citadel had no guards"; grep "Citadel garrison" server.out; FAIL=1; }
grep -q "Depths: open sky 0, mine true, words 5, recorded 5" server.out || { echo "=== the Core does not notice who goes under the ground"; grep "Depths:" server.out; FAIL=1; }
grep -q "Night event started: root" server.out || { echo "=== root night did not start"; FAIL=1; }
grep -q "Crowd: 1 siege 8/12/16 citadel 12 root 85/70; 2 siege 11/26/39 citadel 30 root 44/36; 3 siege 14/31/54 citadel 45 root 37/30; 4 siege 17/41/68 citadel 57 root 32/26;" server.out || { echo "=== the strength for 1 to 4 Keepers is off"; grep "Crowd:" server.out; FAIL=1; }
grep -qE "Siege wave 1 of 3 for 4: 5 sent, [2-5] came, sides 1" server.out && grep -qE "Siege wave 1 of 7 for 4: 8 sent, [4-8] came, sides 1" server.out || { echo "=== the siege for four did not come"; grep "Siege wave" server.out; FAIL=1; }
[ "$(grep -c "Split at" server.out)" -ge 3 ] || { echo "=== no more than one tear for four"; grep "Split at" server.out; FAIL=1; }
grep -q "Night event started: siege" server.out || { echo "=== siege night did not start"; FAIL=1; }
grep -q "фаза: GATHERING" server.out || { echo "=== chapter did not reach the tasks phase"; FAIL=1; }
exit $FAIL
