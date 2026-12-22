#!/usr/bin/env bash
# CI check of the finished pack: installs the server and the client packs exactly as a player would, joins, photographs the screen
# with shaders on and off. With the argument fadedworld-client-replay it checks the replay mod instead: a visit is recorded and opened again. The pictures go to the log as text: grep SHOT and decode base64.
set -uo pipefail
cd "$(dirname "$0")/.."
ROOT=$PWD
CLIENT=${1:-fadedworld-client}
rm -rf dist/play && mkdir -p dist/play/server dist/play/game dist/play/mc
cd dist/play

# ---- the client pack, unpacked by the rules of the .mrpack format
python3 - "$ROOT/dist/$CLIENT.mrpack" game <<'PY' || exit 1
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
# The voice chat too must leave 127.0.0.2 to the relay.
mkdir -p config/voicechat && printf 'port=24454\nbind_address=127.0.0.1\n' > config/voicechat/voicechat-server.properties
bash install.sh > install.log 2>&1 || { tail -50 install.log; exit 1; }
mkfifo console
./run.sh nogui < console > server.out 2>&1 &
exec 3>console
cd ..
wait_for() { for _ in $(seq 1 "$3"); do grep -q "$1" "$2" 2>/dev/null && return 0; sleep 1; done; return 1; }
send() { echo "$1" >&3; sleep "${2:-1}"; }
wait_for 'Done (' server/server.out 420 || { echo "Server did not start"; tail -100 server/server.out; exit 1; }

# ---- play
# The client joins the way a guest does through a tunnel program: the game and the voice chat are passed on by a relay.
python3 "$ROOT/tools/relay.py" 25565 24454 > relay.out 2>&1 &
export LIBGL_ALWAYS_SOFTWARE=1 DISPLAY=:77
Xvfb :77 -screen 0 854x480x24 > /dev/null 2>&1 &
shot() { import -window root shot.png && convert shot.png -quality 80 shot.jpg && echo "SHOT pack_$1 $(base64 -w0 shot.jpg)"; }
join() {
  : > game/client.out
  portablemc --main-dir mc --work-dir game start forge:1.20.1-47.4.0 --jvm "$JAVA_HOME/bin/java" --jvm-args=-Xmx4G \
    -u Keeper --resolution 854x480 -s 127.0.0.2 -p 25565 > game/client.out 2>&1 &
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
# The camera stands on the ground beside the Core and looks at it.
stand() { send "execute in minecraft:overworld positioned $((X + $1)) 0 $((Z + $2)) positioned over motion_blocking_no_leaves run tp Keeper ~ ~$3 ~ facing $X $((Y + 4)) $Z" "$4"; }
# Starts the client without a server and waits for the main menu.
menu() {
  : > game/client.out
  portablemc --main-dir mc --work-dir game start forge:1.20.1-47.4.0 --jvm "$JAVA_HOME/bin/java" --jvm-args=-Xmx4G \
    -u Keeper --resolution 854x480 > game/client.out 2>&1 &
  wait_for 'Sound engine started\|Error starting SoundSystem' game/client.out 300 && sleep 25
}
click() { xdotool mousemove "$1" "$2"; sleep 1; xdotool click ${3:+--repeat "$3" --delay 120} 1; sleep 3; }
# Joins from the server list, as people do. (Joining straight from the command line breaks the replay mod: it tidies its folder after the start
# and moves the recording that has already begun.)
join_from_menu() {
  python3 - game/servers.dat <<'PY'
import sys
def text(name, value):
    return b'\x08' + len(name).to_bytes(2, 'big') + name + len(value).to_bytes(2, 'big') + value
open(sys.argv[1], 'wb').write(b'\x0a\x00\x00' + b'\x09\x00\x07servers\x0a' + (1).to_bytes(4, 'big') + text(b'name', b'Test') + text(b'ip', b'127.0.0.2:25565') + b'\x00\x00')
PY
  menu || return 1
  click 427 345
  shot replay_servers
  click 427 100 2
  wait_for "Keeper joined the game" server/server.out 90
}
# The visit was recorded by itself; now it has to be saved, listed in the menu and played back. LEAVE = menu (as a player does) or kick.
replay_check() {
  local seen; seen=$(wc -l < game/client.out)
  find game/replay_recordings -type f -exec ls -l {} +
  if [ "${LEAVE:-menu}" = menu ]; then
    xdotool mousemove 427 100 key Escape; sleep 4
    shot replay_pause
    click 427 384
  else
    send "kick Keeper"
  fi
  sleep 8
  shot replay_saving
  sleep 25
  shot replay_saved
  echo "=== the client after leaving"; tail -n +"$seen" game/client.out | head -120
  echo "=== recordings"; find game/replay_recordings -type f -exec ls -l {} +
  find game/replay_recordings -name '*.mcpr' -type f | grep -q . || { echo "=== the visit was not saved"; FAIL=1; }
  leave
  menu || { echo "=== no main menu"; FAIL=1; }
  shot replay_menu
  if grep -q 'offering recovery' game/client.out; then FAIL=1; click 268 293; sleep 20; shot replay_recovered; fi
  click 334 394
  shot replay_list
  click 400 90 2
  sleep 40
  shot replay_playing
  sleep 15
  xdotool keydown s; sleep 2; xdotool keyup s
  sleep 2
  shot replay_playing_later
  # A short flight between two points, saved as a video. Only for information: the log and the pictures show how far it went.
  xdotool key t; sleep 2
  # Back to the beginning: later the opening scene covers the world with black.
  click 300 40; sleep 12
  shot replay_rewound
  click 140 103; click 192 103
  shot replay_path_start
  xdotool key Escape; sleep 1
  xdotool keydown d keydown space; sleep 1; xdotool keyup d keyup space
  xdotool key t; sleep 2
  click 242 103
  sleep 1
  click 140 103; click 192 103
  shot replay_path_end
  click 94 103
  shot replay_render_settings
  click 425 400
  for _ in $(seq 60); do
    sleep 10
    ffprobe -v error -show_entries stream=width,height,nb_frames -of csv=p=0 game/replay_videos/*.mp4 2>/dev/null && break
  done
  shot replay_rendering
  echo "=== the video"; ls -l game/replay_videos; cat game/config/immediatelyfast.json
  ffmpeg -v error -y -sseof -1 -i "$(ls game/replay_videos/*.mp4 | head -1)" -frames:v 1 -vf scale=1280:-1 frame.jpg && echo "SHOT pack_replay_video $(base64 -w0 frame.jpg)"
  echo "=== the client with a replay"; tail -60 game/client.out
  leave
}
leave() { pkill -f 'username Keeper'; sleep 8; }
FAIL=0
if [ "$CLIENT" = fadedworld-client-replay ]; then JOIN=join_from_menu; else JOIN=join; fi
if $JOIN; then
  sleep 45
  shot joined
  free joined
  send "gamerule doDaylightCycle false"
  send "core admin start" 40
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
  if [ "$CLIENT" = fadedworld-client-replay ]; then
    stand 12 1 6 10
    memory 'with the recording on'
    replay_check
  else
  send "time set 18000" 15
  shot shaders_night
  send "core admin finish" 3
  shot shaders_finish
  send "gamemode spectator Keeper"
  send "execute in minecraft:overworld run tp Keeper $((X + 1)) $((Y + 12)) $((Z + 62)) 150 6"
  send "core admin night end"
  send "time set 6000" 25
  shot shaders_outside
  send "execute in minecraft:overworld run tp Keeper $((X + 1)) $((Y + 26)) $((Z + 6)) 200 12"
  send "time set 1500" 20
  shot shaders_above
  send "time set 14500" 15
  shot shaders_above_night
  memory 'both, after 5 minutes of play'
  leave
  sed -i 's/^enableShaders=.*/enableShaders=false/' game/config/oculus.properties
  send "time set 6000"
  if join; then
    sleep 45
    send "gamemode creative Keeper"
    stand 1 12 0.1 20
    shot plain_day
    leave
  else
    echo "=== the client did not join with shaders off"; tail -60 game/client.out; shot failed; FAIL=1
  fi
  fi
else
  echo "=== the client did not join"; tail -150 game/client.out; shot failed; FAIL=1
fi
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
