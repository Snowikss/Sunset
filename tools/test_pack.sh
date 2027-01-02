#!/usr/bin/env bash
# CI check of the finished pack: installs the server and the client packs exactly as a player would, joins, photographs the screen
# with shaders on and off. The pictures go to the log as text: grep SHOT and decode base64.
set -uo pipefail
cd "$(dirname "$0")/.."
ROOT=$PWD
rm -rf dist/play && mkdir -p dist/play/server dist/play/game dist/play/mc
cd dist/play

# ---- the client pack, unpacked by the rules of the .mrpack format
python3 - "$ROOT/dist/fadedworld-client.mrpack" game <<'PY' || exit 1
import hashlib, json, sys, urllib.request, zipfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
pack, game = zipfile.ZipFile(sys.argv[1]), Path(sys.argv[2])
def fetch(f):
    if f['env']['client'] != 'required':
        return
    req = urllib.request.Request(f['downloads'][0], headers={'User-Agent': 'modpack-build-script/1.0'})
    data = urllib.request.urlopen(req, timeout=120).read()
    assert hashlib.sha512(data).hexdigest() == f['hashes']['sha512'] and len(data) == f['fileSize'], f['path']
    out = game / f['path']
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_bytes(data)
list(ThreadPoolExecutor(6).map(fetch, json.loads(pack.read('modrinth.index.json'))['files']))
for folder in ('overrides/', 'client-overrides/'):
    for name in pack.namelist():
        if name.startswith(folder) and not name.endswith('/'):
            out = game / name[len(folder):]
            out.parent.mkdir(parents=True, exist_ok=True)
            out.write_bytes(pack.read(name))
print(len(list((game / 'mods').iterdir())), 'client mods')
PY
# A runner without a graphics card: small picture, short sight, nothing that waits for a click.
printf 'onboardAccessibility:false\npauseOnLostFocus:false\nskipMultiplayerWarning:true\njoinedFirstServer:true\nsoundCategory_master:0.0\n' >> game/options.txt
sed -i 's/^renderDistance:.*/renderDistance:5/; s/^simulationDistance:.*/simulationDistance:5/' game/options.txt

# ---- the server pack
cd server
unzip -q "$ROOT/dist/fadedworld-serverpack.zip"
sed -i 's/-Xmx5G/-Xmx3G/' user_jvm_args.txt
sed -i 's/^online-mode=.*/online-mode=false/; s/^view-distance=.*/view-distance=5/' server.properties
echo 'server-ip=127.0.0.1' >> server.properties
[ -n "${SCENE:-}" ] && sed -i '/^level-seed=/d' server.properties && echo 'level-seed=20261226' >> server.properties
# The voice chat too must leave 127.0.0.2 to the relay.
mkdir -p config/voicechat && printf 'port=24454\nbind_address=127.0.0.1\n' > config/voicechat/voicechat-server.properties
bash install.sh > install.log 2>&1 || { tail -50 install.log; exit 1; }
# OLD_JAR: start a world with an older mod, then open it with this build, see test_old_world.sh.
if [ -n "${OLD_JAR:-}" ]; then
  mkdir -p ../new && cp mods/fadedworld-*.jar ../new/
  rm -f mods/fadedworld-*.jar ../game/mods/fadedworld-*.jar
  cp "$OLD_JAR" mods/ && cp "$OLD_JAR" ../game/mods/
fi
mkfifo console
./run.sh nogui < console > server.out 2>&1 &
exec 3>console
cd ..
wait_for() { for _ in $(seq 1 "$3"); do grep -q "$1" "$2" 2>/dev/null && return 0; sleep 1; done; return 1; }
# A server that went down by itself must say why, or every later check only tells that nothing happened.
send() {
  if ! echo "$1" >&3 2>/dev/null && [ -z "${GONE:-}" ]; then
    GONE=1; FAIL=1; echo "=== the server went down before: $1"; tail -40 server/server.out; tail -n +1 server/crash-reports/* server/hs_err* 2>/dev/null | head -90
  fi
  sleep "${2:-1}"; }
wait_for 'Done (' server/server.out 420 || { echo "Server did not start"; tail -100 server/server.out; exit 1; }

# ---- play
# The client joins the way a guest does through a tunnel program: the game and the voice chat are passed on by a relay.
python3 "$ROOT/tools/relay.py" 25565 24454 > relay.out 2>&1 &
export LIBGL_ALWAYS_SOFTWARE=1 DISPLAY=:77
Xvfb :77 -screen 0 ${SIZE:-854x480}x24 > /dev/null 2>&1 &
shot() { import -window root shot.png && convert shot.png -quality 80 shot.jpg && echo "SHOT pack_$1 $(base64 -w0 shot.jpg)"; }
join() {
  : > game/client.out
  portablemc --main-dir mc --work-dir game start forge:1.20.1-47.4.0 --jvm "$JAVA_HOME/bin/java" "--jvm-args=-Xmx4G -Dfadedworld.demoSky=true" \
    -u Keeper --resolution ${SIZE:-854x480} -s 127.0.0.2 -p 25565 > game/client.out 2>&1 &
  local before; before=$(grep -c "Keeper joined the game" server/server.out)
  for _ in $(seq 1 600); do
    [ "$(grep -c "Keeper joined the game" server/server.out)" -gt "$before" ] && return 0
    kill -0 $! 2>/dev/null || break
    sleep 1
  done
  return 1
}
memory() {
  echo "=== memory: $1"
  for pid in $(pgrep -x java); do
    ps -o rss=,args= -p "$pid" | awk '{print "process MB:", int($1/1024), ($0 ~ /nogui/ ? "server" : "client")}'
    "$JAVA_HOME/bin/jcmd" "$pid" GC.heap_info | grep -m1 used
  done
}
# Is the head of the player in free air? A camera inside a block sees the world through the ground.
free() { send "execute as Keeper at @s anchored eyes positioned ^ ^ ^ if block ~ ~ ~ #minecraft:replaceable run say EYES FREE $1" 2
  grep -q "EYES FREE $1" server/server.out && echo "eyes free: $1" || { echo "=== the player's head is inside a block: $1"; FAIL=1; }; }
# The camera stands on the ground beside the Core and looks at it. Low branches make way for it.
stand() { send "execute in minecraft:overworld positioned $((X + $1)) 0 $((Z + $2)) positioned over motion_blocking_no_leaves run tp Keeper ~ ~$3 ~ facing $X $((Y + 4)) $Z" 1; send "execute at Keeper run fill ~-1 ~ ~-1 ~1 ~2 ~1 air replace #minecraft:leaves" "$4"; }
# With Lootr in the pack every chest of ours has to be its chest: own loot for each player.
own_loot() { send "core admin holds test" 40
  grep "Holds:" server/server.out | tail -1
  grep -qE "Holds:.* chests 4, own loot 4, old ruins refilled true, used kept true, beside true" server/server.out || { echo "=== a chest is not for everyone"; grep "Hold " server/server.out | tail; FAIL=1; }; }
leave() { pkill -f 'username Keeper'; sleep 8; }
# By day, a step from the Wall, in the middle of its smoke: the Wall has to be solid, no land may be seen behind it.
wall() { send "core info" 1; local r; r=$(grep -oE "свет: [0-9]+" server/server.out | tail -1 | grep -oE "[0-9]+")
  send "execute in minecraft:overworld positioned $X 0 $((Z + r - 2)) positioned over motion_blocking_no_leaves run tp Keeper ~ ~0.1 ~ 20 4" 8
  send "execute as Keeper at @s anchored eyes run particle fadedworld:dark_wisp ^ ^ ^2.5 1.2 0.8 1.2 0 40 force" 1.2
  shot "$1"; sleep 2; shot "${1}_later"
  # everything half-transparent at once: words over a head, a name, glass
  send "execute as Keeper at @s anchored eyes positioned ^0.7 ^0.4 ^3 run summon text_display ~ ~ ~ {Tags:[\"seen\"],billboard:\"center\",text:'\"За словами стоит Стена\"'}"
  send "execute as Keeper at @s positioned ^-1.4 ^ ^3.5 run summon armor_stand ~ ~ ~ {Tags:[\"seen\"],CustomName:'\"Имя у Стены\"',CustomNameVisible:1b}"
  send "execute as Keeper at @s positioned ^2.4 ^1 ^3.5 run setblock ~ ~ ~ minecraft:purple_stained_glass" 2
  shot "${1}_words"
  send "execute as Keeper at @s positioned ^2.4 ^1 ^3.5 run setblock ~ ~ ~ minecraft:air"; send "kill @e[tag=seen]"
  # a pond at the Wall: from under the water and over it no land may be seen beyond
  send "execute at Keeper run fill ~-4 ~-4 ~-5 ~4 ~-1 ~2 minecraft:stone"
  send "execute at Keeper run fill ~-3 ~-3 ~-4 ~3 ~-1 ~1 minecraft:water"
  send "execute as Keeper at @s run tp @s ~ ~-2.6 ~-3 0 -28" 4; shot "${1}_under_water"
  send "execute as Keeper at @s run tp @s ~ ~2.2 ~ 0 12" 3; shot "${1}_over_water"
  # from the other side the Wall is light
  send "gamemode spectator Keeper"
  send "execute in minecraft:overworld positioned $X 0 $((Z + r + 13)) positioned over motion_blocking_no_leaves run tp Keeper ~ ~1 ~ 180 -4" 6; shot "${1}_light"
  send "execute in minecraft:overworld positioned $X 0 $((Z + r + 36)) positioned over motion_blocking_no_leaves run tp Keeper ~ ~4 ~ 180 -2" 5; shot "${1}_light_far"
  send "gamemode creative Keeper"; }
# The moon in the east, above the Wall: full, a thin one, a half, and high up at midnight.
moon() { send "gamemode spectator Keeper"; send "effect clear Keeper"; send "weather clear"; send "gamerule doMobSpawning false"
  send "execute in minecraft:overworld run tp Keeper $((X + 1)) $((Y + 40)) $((Z + 6)) -90 -52"
  send "time set 16000" 12; shot "$1_moon_full"
  send "time set 88000" 7; send "core admin night end" 1; shot "$1_moon_thin"
  send "time set 160000" 7; send "core admin night end" 1; shot "$1_moon_half"
  send "execute as Keeper at @s run tp @s ~ ~ ~ -90 -80"
  send "time set 18000" 7; send "core admin night end" 1; shot "$1_moon_high"; send "gamerule doMobSpawning true"; }
FAIL=0
if [ -n "${OLD_JAR:-}" ]; then . "$ROOT/tools/test_old_world.sh"; exit "$FAIL"; fi
if join; then
  # a new world begins with the flight to the Core, then the player stands on the nine blocks beside it
  for k in 1 2 3 4 5; do sleep 5; shot "prologue$k"; done
  sleep 20
  shot joined
  free joined
  send "gamerule doImmediateRespawn true"     # a mob may kill the player: the screen of death must not stop the rest
  send "gamerule doDaylightCycle false"
  # one player alone wakes the Core with two touches, nobody else is needed
  # (a slow machine may miss a click that is this short, so up to four)
  for _ in 1 2 3 4; do xdotool click 3; sleep 2.5; grep -q "The Core wakes" server/server.out && break; done; sleep 2.5
  grep -q "The Core wakes, players here: 1" server/server.out || { echo "=== the Core does not wake for one player"; FAIL=1; send "core admin start" 6; }
  for k in 1 2 3 4; do shot "reveal$k"; sleep 3; done
  # in the middle of the scene the Core offers the classes and waits; the third one is picked when the screen opens
  for _ in $(seq 30); do grep -q "The choice of classes is open for 1" server/server.out && break; sleep 2; done
  sleep 3; shot class_choice
  xdotool key Left; sleep 1; shot class_choice_shadow; xdotool key Right; sleep 1; xdotool key Return; sleep 2
  grep -q "Class chosen: keeper" server/server.out || { echo "=== the class was not chosen on the screen"; FAIL=1; send "execute as Keeper run core rays class keeper" 2; }
  sleep 20
  send "core admin morning" 12
  AT=$(grep -oE "Placed the Core at .*" server/server.out | grep -oE -- "-?[0-9]+" | head -3 | tr '\n' ' ')
  read -r X Y Z <<< "$AT"
  echo "Core at $AT"
  free morning
  send "execute as Keeper at @s run tp @s ~ ~ ~ facing $X $((Y + 4)) $Z" 4
  shot start
  send "gamemode creative Keeper"
  send "time set 5000"
  send "core admin points 100000"
  send "core admin ignite" 4
  stand 1 12 0.1 25
  free day
  shot shaders_day
  # SCENE=name: only the pictures of one part, see test_<name>.sh
  if [ -n "${SCENE:-}" ]; then
    . "$ROOT/tools/test_$SCENE.sh"
    if [ -z "${PLAIN:-}" ]; then
      leave; sed -i 's/^enableShaders=.*/enableShaders=false/' game/config/oculus.properties; PLAIN=1
      shot() { import -window root shot.png && convert shot.png -quality 90 shot.jpg && echo "SHOT pack_plain_$1 $(base64 -w0 shot.jpg)"; }
      join && sleep 30 && . "$ROOT/tools/test_$SCENE.sh"
    fi
    grep -E "Exception|Caused by|ERROR" game/client.out | grep -iE "fadedworld|snowikss|shader" | head -20
    exit "$FAIL"
  fi
  . "$ROOT/tools/test_own_body.sh"
  stand 1 12 0.1 2
  send "time set 18000" 15
  shot shaders_night
  # the real end of an ignition: the timer runs out, the camera flies, a blow does nothing, the camera comes back
  send "gamemode survival Keeper"
  send "core admin charge" 3
  shot shaders_scene1
  send "damage Keeper 4 minecraft:mob_attack" 1
  send "data get entity Keeper Health" 3
  grep "has the following entity data: " server/server.out | tail -1 | grep -q "20.0f" || { echo "=== the player was hurt during the scene"; FAIL=1; }
  shot shaders_scene2
  sleep 4
  shot shaders_finish
  sleep 2
  shot shaders_scene3
  sleep 8
  shot shaders_scene_end
  send "gamemode creative Keeper"
  stand 1 12 0.1 2
  send "core admin night end" 2     # the night may have begun something by itself
  send "core admin night siege" 3
  shot shaders_attack
  send "core admin night end" 6
  send "core admin citadel 0" 4
  AT=$(grep -oE "Citadel at .*" server/server.out | tail -1 | grep -oE -- "-?[0-9]+" | tr '\n' ' '); read -r CX CY CZ <<< "$AT"
  send "execute in minecraft:overworld positioned $((CX + 36)) 0 $CZ positioned over motion_blocking_no_leaves run tp Keeper ~ ~0.1 ~ facing $CX $CY $CZ" 7
  shot shaders_citadel1; sleep 2; shot shaders_citadel2; sleep 6
  # the village of act 1 under the shaders: its houses are drawn from a buffer of our own
  send "execute as Keeper run act1 start" 30
  send "gamemode spectator Keeper" 1
  send "execute in fadedworld:act1_home run tp Keeper 1 76 -19 190 8" 8; shot shaders_village
  send "execute in fadedworld:act1_home run tp Keeper 18 72 -22 200 4" 5; shot shaders_village_house
  send "execute as Keeper run act1 leave" 8
  send "gamemode creative Keeper" 1
  stand 1 12 0.1 4
  # small events with a real player, by day and with nobody hostile near
  send "core admin night end"
  send "gamerule doMobSpawning false"
  send "time set 6000"
  stand 2 14 0.1 3
  for m in fadedworld:whisperer fadedworld:weeper minecraft:zombie minecraft:skeleton minecraft:creeper minecraft:spider; do send "kill @e[type=$m]" 0.3; done
  sleep 3
  send "clear Keeper"
  # this one waits while a player swims or something hostile is near: dry stone by the Core, no monsters of any kind
  send "difficulty peaceful"
  send "execute in minecraft:overworld run tp Keeper $X $Y $((Z + 3)) 180 0" 3
  send "execute at Keeper run core admin happening breath here" 17
  send "clear Keeper fadedworld:dark_shard 0" 2
  grep -qE "Found 1 matching item.* on player Keeper" server/server.out || { echo "=== a patient player got nothing"; FAIL=1; }
  send "difficulty normal"
  stand 2 14 0.1 2
  send "execute at Keeper run core admin happening crack here" 16
  grep -rqh "Трещина закрыта" game/client.out game/logs/latest.log || { echo "=== the crack did not close"; FAIL=1; }
  send "core admin happening wind" 6
  send "core admin happening end"
  # the memory of the Core: each island is photographed, then a player goes in by the door, falls, comes back
  where() { send "execute as Keeper at @s if dimension $1 run say KEEPER IN $2" 2; grep -q "KEEPER IN $2" server/server.out || { echo "=== the player is not where they should be: $2"; FAIL=1; }; }
  send "core admin memory open" 4
  DOOR=$(grep -oE "Memory opened at .*" server/server.out | tail -1 | grep -oE -- "-?[0-9]+" | xargs); echo "door $DOOR"
  send "execute in minecraft:overworld run tp Keeper $DOOR" 3
  send "gamemode survival Keeper" 3
  shot door
  xdotool keydown Shift_L; sleep 3; shot door_crouch; sleep 2; xdotool keyup Shift_L; sleep 5
  where fadedworld:memory "MEMORY BY THE DOOR"
  send "execute as Keeper at @s if dimension fadedworld:memory run tp @s ~ 95 ~" 5
  send "execute as Keeper at @s if entity @s[y=118,dy=6] run say KEEPER ON THE ISLAND" 2
  grep -q "KEEPER ON THE ISLAND" server/server.out || { echo "=== a fall was not caught"; FAIL=1; }
  xdotool key F1
  for k in lamps orchard bridge sleeper choice; do
    send "gamemode creative Keeper"
    send "execute as Keeper run core admin memory show $k" 5
    shot "memory_$k"
    if [ $k = sleeper ]; then      # asleep, stirring, listening: a whole round passes in these pictures
      send "execute in fadedworld:memory if entity @e[type=fadedworld:slumberer] run say GIANT IS THERE"
      send "execute as Keeper at @s run tp @s ~41 ~1 ~ -90 0"
      for n in 1 2 3 4 5 6; do shot "giant_$n"; sleep 1.3; done
    fi
    send "gamemode spectator Keeper"
    send "execute as Keeper at @s run tp @s ~-9 ~9 ~14 -128 24" 3
    shot "memory_${k}_far"
  done
  xdotool key F1
  send "gamemode creative Keeper"
  send "core admin memory close" 8
  where minecraft:overworld "WORLD AGAIN"
  send "execute in fadedworld:memory if entity @e[type=fadedworld:slumberer] run say GIANT IS LEFT BEHIND"
  grep -q "GIANT IS THERE" server/server.out && ! grep -q "GIANT IS LEFT BEHIND" server/server.out || { echo "=== the giant of the field does not come or does not go"; FAIL=1; }
  # the night by the fire
  send "time set 14000"
  send "core admin tale fire" 2
  FIRE=$(grep -oE "Tale: fire at [-0-9 ]+" server/server.out | tail -1 | grep -oE -- "-?[0-9]+" | tr '\n' ' '); read -r FX FY FZ <<< "$FIRE"
  send "execute in minecraft:overworld run setblock $((FX + 1)) $((FY - 1)) $((FZ - 4)) minecraft:stone"     # may be water
  send "execute in minecraft:overworld run fill $((FX + 1)) $FY $((FZ - 4)) $((FX + 1)) $((FY + 2)) $((FZ - 4)) minecraft:air"
  send "execute in minecraft:overworld run tp Keeper $((FX + 1)) $FY $((FZ - 4)) facing $((FX - 2)) $((FY + 1)) $((FZ - 1))"
  send "give Keeper minecraft:bread 1" 72
  shot tale
  send "execute as Keeper run core camp share" 2
  send "core admin tale status" 2
  grep -q "Tale: part 7, .* shared 1" server/server.out || { echo "=== nobody came to the fire"; grep "Tale:" server/server.out; FAIL=1; }
  send "core admin tale end"
  # the Split: near, from the Core, and half sealed
  send "core admin night end" 1
  send "time set 18000"
  send "gamemode creative Keeper"
  send "core admin night split" 5
  RIFT=$(grep -oE "Split at [-0-9 ]+" server/server.out | tail -1 | grep -oE -- "-?[0-9]+" | xargs); read -r RX RY RZ <<< "$RIFT"; echo "rift $RIFT"
  send "execute in minecraft:overworld positioned $((RX + 5)) 0 $((RZ + 5)) positioned over motion_blocking_no_leaves run tp Keeper ~ ~ ~ facing $RX $((RY + 2)) $RZ" 4
  shot rift
  send "gamemode spectator Keeper"
  send "execute in minecraft:overworld positioned $X 0 $((Z + 4)) positioned over motion_blocking_no_leaves run tp Keeper ~ ~6 ~ facing $RX $((RY + 9)) $RZ" 3
  shot rift_far
  send "gamemode creative Keeper"
  send "execute in minecraft:overworld run setblock $((RX + 2)) $((RY - 1)) $((RZ + 2)) minecraft:stone"     # may be a slope
  send "execute in minecraft:overworld run fill $((RX + 2)) $RY $((RZ + 2)) $((RX + 2)) $((RY + 2)) $((RZ + 2)) minecraft:air"
  send "execute in minecraft:overworld run tp Keeper $((RX + 2)) $RY $((RZ + 2)) facing $RX $((RY + 2)) $RZ" 21
  shot rift_sealing
  sleep 13
  grep -rqh "Трещина закрыта" game/logs/latest.log && grep -q "Split sealed" server/server.out || { echo "=== the tear did not close"; FAIL=1; }
  send "core admin night end"
  # fuel shortens an ignition
  send "core admin points 100000"
  send "core admin ignite" 3
  send "clear Keeper"     # gifts of the earlier events would spoil the count
  send "item replace entity Keeper weapon.mainhand with fadedworld:smoldering_ember 16"
  send "gamemode survival Keeper"
  # from one side after another: a cow or a wall may stand between the player and the Core
  for side in "0 2 180" "2 0 90" "0 -2 0" "-2 0 -90"; do
    read -r SX SZ SA <<< "$side"
    for k in cow sheep pig chicken horse donkey rabbit; do send "execute in minecraft:overworld positioned $X $Y $Z run kill @e[type=minecraft:$k,distance=..12]" 0; done
    send "execute in minecraft:overworld run tp Keeper $((X + SX)) $Y $((Z + SZ)) $SA 30" 3
    xdotool click 3; sleep 2.5; shot stoke
    send "clear Keeper fadedworld:smoldering_ember 0" 2
    ! grep -q "Found 15 matching item" server/server.out || break
  done
  grep -q "Found 15 matching item" server/server.out || { echo "=== the Core did not take the fuel"; FAIL=1; }
  send "gamemode creative Keeper"
  send "core admin finish" 12
  send "clear Keeper"
  send "gamerule doMobSpawning true"
  echo "=== events in the server log"; grep -E "KEEPER|Memory|Tale|matching item|No items|mall event" server/server.out | tail -40
  send "kill @e[type=fadedworld:whisperer]"
  send "gamemode spectator Keeper"
  stand 1 46 14 1
  send "core admin night end"
  send "time set 6000" 25
  shot shaders_outside
  send "gamemode creative Keeper"
  wall shaders_wall
  # the lantern of Light eats the dark ground around the player
  stand 4 9 0.1 2
  send "execute at Keeper run fill ~-6 ~-1 ~-6 ~6 ~-1 ~6 fadedworld:gloom_grass"
  send "execute as Keeper at @s run tp @s ~ ~ ~ ~ 38" 1
  send "item replace entity Keeper weapon.mainhand with fadedworld:light_lantern{Charge:300}" 0.9
  shot burn1; sleep 0.4; shot burn2; sleep 1; shot burn3
  send "clear Keeper"
  # thrown out beyond the Wall without a lantern: comes to at the Wall, in full once, and not again right after
  R=$(grep -oE "свет: [0-9]+" server/server.out | tail -1 | grep -oE "[0-9]+")
  send "gamemode survival Keeper"
  for side in "0 1" "0 -1" "1 0" "-1 0"; do      # a place that lets people stand behind the Wall may lie on any side of a random world
    read -r DX DZ <<< "$side"
    out="execute in minecraft:overworld positioned $((X + DX * (R + 9))) 0 $((Z + DZ * (R + 9))) positioned over motion_blocking_no_leaves run tp Keeper ~ ~ ~ 0 0"
    send "$out" 1.6; grep -q "Waking: Keeper" server/server.out && break
    send "execute in minecraft:overworld run tp Keeper $X $Y $((Z + 2)) 180 0" 1
  done
  for k in 1 2 3 4 5; do shot "waking$k"; sleep 1; done
  sleep 6; send "$out" 2; shot waking_again
  [ "$(grep -c 'Waking: Keeper waking.*in full true' server/server.out)" = 1 ] && [ "$(grep -c 'Waking: Keeper' server/server.out)" = 1 ] || { echo "=== the waking at the Wall went wrong"; grep "Waking:" server/server.out; FAIL=1; }
  # a bed far away does not matter: whoever dies alone comes back at the Core
  send "execute in minecraft:overworld positioned $((X + 20)) 0 $((Z + 3)) positioned over motion_blocking_no_leaves run spawnpoint Keeper ~ ~ ~"
  send "kill Keeper" 5
  send "execute in minecraft:overworld positioned $X $Y $Z if entity @a[name=Keeper,distance=..7] run say back at the Core" 2
  grep -q "back at the Core" server/server.out || { echo "=== a dead player does not come back at the Core"; FAIL=1; }
  send "gamemode creative Keeper"
  send "time set 18000"
  send "gamemode spectator Keeper"
  R=$(grep -oE "свет: [0-9]+" server/server.out | tail -1 | grep -oE "[0-9]+")
  send "execute in minecraft:overworld positioned $X 0 $((Z + R + 13)) positioned over motion_blocking_no_leaves run tp Keeper ~ ~1 ~ 180 -4" 12; shot shaders_wall_night_light
  send "execute in minecraft:overworld positioned $X 0 $((Z + R - 6)) positioned over motion_blocking_no_leaves run tp Keeper ~ ~0.1 ~ 20 -4" 6; shot shaders_wall_night
  send "gamemode spectator Keeper"
  stand 1 46 14 1
  send "time set 18000" 15
  shot shaders_outside_night
  send "execute as Keeper at @s run tp @s ~ ~ ~ 0 -16" 3
  shot shaders_sky_dark
  send "execute in minecraft:overworld run tp Keeper $((X + 1)) $((Y + 26)) $((Z + 6)) 200 12"
  send "time set 1500" 20
  shot shaders_above
  send "execute in minecraft:overworld run tp Keeper $((X + 1)) $((Y + 26)) $((Z + 6)) -90 -38"
  send "time set 2600" 15
  shot shaders_sun
  send "time set 14500" 15
  shot shaders_above_night
  moon shaders
  memory 'both, after 5 minutes of play'
  leave
  sed -i 's/^enableShaders=.*/enableShaders=false/' game/config/oculus.properties
  send "time set 6000"
  if join; then
    sleep 45
    send "gamemode creative Keeper"
    stand 1 12 0.1 20
    # a pillar of light beyond the Wall has to stay visible
    send "execute in minecraft:overworld run particle minecraft:end_rod $X $((Y + 22)) $((Z - 70)) 0.2 9 0.2 0 250 force" 1
    shot plain_day
    wall plain_wall
    send "gamemode spectator Keeper"
    send "execute in minecraft:overworld run tp Keeper $((X + 1)) $((Y + 26)) $((Z + 6)) -90 -38"
    send "time set 2600" 10
    shot plain_sun
    moon plain
    send "gamemode spectator Keeper"
    stand 1 46 14 1
    send "time set 6000" 20
    shot plain_outside
    send "time set 18000" 10
    shot plain_outside_night
    send "execute as Keeper at @s run tp @s ~ ~ ~ 0 -16" 3
    shot plain_sky_dark
    leave
  else
    echo "=== the client did not join with shaders off"; tail -60 game/client.out; shot failed; FAIL=1
  fi
else
  echo "=== the client did not join"; tail -150 game/client.out; shot failed; FAIL=1
fi
own_loot
send "stop"
wait_for 'All dimensions are saved' server/server.out 60 || true
echo "=== voice chat through the tunnel"; cat relay.out; grep -hi voicechat server/server.out game/client.out | grep -iE "connect|auth|listen|start|port" | head -20
grep -q "voice: 10 packets to guest" relay.out || { echo "The voice chat did not work through the tunnel"; FAIL=1; }
echo "=== shader settings"; cat game/config/oculus.properties
echo "=== configs written by the mods"; ls game/config; grep -n 'mode' game/config/ryoamiclights.toml; echo '=== shader options'; cat game/shaderpacks/*.txt
echo "=== errors"
grep -E "ERROR|FATAL|Exception|Caused by" game/client.out | sort | uniq -c | sort -rn | head -60
ls game/crash-reports 2>/dev/null && { tail -n +1 game/crash-reports/* | head -120; FAIL=1; }
if grep -E "Exception|Caused by|ERROR" game/client.out | grep -iE "fadedworld|snowikss"; then echo "=== mod errors found"; FAIL=1; fi
exit $FAIL
