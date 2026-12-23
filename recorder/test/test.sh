#!/usr/bin/env bash
# CI check: the finished jar in a real client on a real server, with a stand-in for OBS. Plays a few scenes and reads the marks.
set -uo pipefail
cd "$(dirname "$0")/../.."
ROOT=$PWD
rm -rf dist/marks && mkdir -p dist/marks/{server/mods,game/mods,mc,video} && cd dist/marks
VOICE=https://cdn.modrinth.com/data/9eGKb6K1/versions/S11m0QIb/voicechat-forge-1.20.1-2.6.22.jar
curl -fsSL -o server/mods/voicechat.jar "$VOICE" && cp server/mods/voicechat.jar game/mods/ || exit 1
cp "$ROOT"/recorder/build/libs/fadedmarks-*.jar game/mods/
printf 'lang:ru_ru\nonboardAccessibility:false\ntutorialStep:none\npauseOnLostFocus:false\nskipMultiplayerWarning:true\njoinedFirstServer:true\nrenderDistance:4\nsoundCategory_master:0.5\n' > game/options.txt
# The mod must find the port and the password in the settings of OBS by itself.
mkdir -p ~/.config/obs-studio/plugin_config/obs-websocket
echo '{"server_enabled":true,"server_port":4466,"server_password":"проверка-1"}' > ~/.config/obs-studio/plugin_config/obs-websocket/config.json

cp "$ROOT/serverpack/install.sh" server/ && bash server/install.sh > install.log 2>&1 || { tail -50 install.log; exit 1; }
cd server
printf 'online-mode=false\nlevel-type=minecraft\\:flat\nspawn-protection=0\ngamemode=survival\ndifficulty=easy\nspawn-monsters=false\nview-distance=4\n' > server.properties
mkfifo console && { ./run.sh nogui < console > server.out 2>&1 & }
exec 3>console
cd ..
wait_for() { for _ in $(seq 1 "$3"); do grep -qE "$1" "$2" 2>/dev/null && return 0; sleep 1; done; echo "=== waited in vain for: $1"; return 1; }
send() { echo "$1" >&3; sleep "${2:-1}"; }
wait_for 'Done \(' server/server.out 420 || { tail -80 server/server.out; exit 1; }
send "gamerule doDaylightCycle false"; send "time set 6000"

export LIBGL_ALWAYS_SOFTWARE=1 DISPLAY=:78
Xvfb :78 -screen 0 1280x720x24 > /dev/null 2>&1 &
shot() { import -window root shot.png && convert shot.png -quality 88 shot.jpg && echo "SHOT $1 $(base64 -w0 shot.jpg)"; }
portablemc --main-dir mc --work-dir game start forge:1.20.1-47.4.0 --jvm "$JAVA_HOME/bin/java" --jvm-args=-Xmx3G \
  -u Keeper --resolution 1280x720 -s 127.0.0.1 -p 25565 > client.out 2>&1 &
CLIENT=$!
FAIL=0
wait_for 'Keeper joined the game' server/server.out 600 || { tail -100 client.out; exit 1; }
wait_for 'Marks started, without OBS' client.out 60 || FAIL=1
sleep 3; shot without_obs
python3 "$ROOT/recorder/test/fake_obs.py" "$PWD/video" 'проверка-1' > obs.out 2>&1 &
wait_for 'Marks started, OBS is recording' client.out 60 || { cat obs.out; FAIL=1; }
WINDOW=$(xdotool search --name Minecraft | tail -1); xdotool windowfocus "$WINDOW"
sleep 4; xdotool key F10; sleep 1; shot mark
sleep 20
echo "scene: digs in silence"
send "execute as Keeper at @s run tp @s ~ ~ ~ 0 90"
xdotool mousedown 1; sleep 35; xdotool mouseup 1
echo "scene: a zombie nearby, the player stands still"
# Out of the hole, otherwise they do not see each other.
send "execute as Keeper at @s run tp @s ~6 -60 ~ 0 0"
send "execute at Keeper run summon zombie ~3 ~3 ~ {Invulnerable:1b}" 8
send "kill @e[type=zombie]"
sleep 20
echo "scene: away from the keyboard"; sleep 45
echo "scene: a find and a death"
send "give Keeper diamond" 3
send "kill Keeper" 5
echo "scene: the window is closed"
python3 - "$WINDOW" <<'PY'
import sys
from Xlib import X, display
from Xlib.protocol import event
d = display.Display()
w = d.create_resource_object('window', int(sys.argv[1]))
w.send_event(event.ClientMessage(window=w, client_type=d.intern_atom('WM_PROTOCOLS'), data=(32, [d.intern_atom('WM_DELETE_WINDOW'), X.CurrentTime, 0, 0, 0])))
d.flush()
PY
for _ in $(seq 1 60); do kill -0 $CLIENT 2>/dev/null || break; sleep 1; done
kill -0 $CLIENT 2>/dev/null && { echo "=== the game did not close"; shot stuck; FAIL=1; pkill -f 'username Keeper'; }
send "stop" 5

echo "=== OBS"; cat obs.out
echo "=== files"; ls -la video game/marks
TEXT=$(ls video/*метки.txt | head -1); cat "$TEXT"; echo "=== srt"; cat video/*.srt; echo "=== edl"; head -20 video/*.edl; echo "=== seconds"; cat "$(ls game/marks/*.csv | tail -1)"
# The artifact store is not always reachable, so the small jar goes to the log as text too.
echo "JAR $(sha256sum game/mods/fadedmarks-*.jar | cut -d' ' -f1) $(base64 -w0 game/mods/fadedmarks-*.jar)"
for expected in 'Метка 1' 'Молча копает' 'Замер, рядом' 'АФК' 'Впервые в руках: Алмаз' 'Ты умер'; do
  grep -q "$expected" "$TEXT" || { echo "=== missing in the marks: $expected"; FAIL=1; }
done
grep -q 'StopRecord True' obs.out || { echo "=== the recording was not stopped"; FAIL=1; }
grep -iE 'fadedmarks|voicechat.*plugin' client.out | head -30
grep -E 'Exception|Caused by|ERROR' client.out | grep -iE 'fadedmarks|snowikss' && FAIL=1
ls game/crash-reports 2>/dev/null && { head -80 game/crash-reports/*; FAIL=1; }
exit $FAIL
