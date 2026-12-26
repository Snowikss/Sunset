# Part of test_pack.sh with SCENE=dark: the darkness beyond the Wall, before and after, with every kind of light. No HUD, the pictures are for people.
dark() { # percent of darkness, a command of the client
  xdotool key t; sleep 1; xdotool type --delay 60 "/darkness $1"; sleep 0.5; xdotool key Return; sleep "${2:-3}"; }
hand() { send "item replace entity Keeper weapon.mainhand with $1" "${2:-5}"; }
# On the ground beyond the Wall, looking away from it along the slope. $1 how far, $2 angle, $3 where to look
beyond() {
  local at; at=$(python3 -c "import math; r=$R+6+$1; a=math.radians($2); print(round($X+r*math.cos(a)), round($Z+r*math.sin(a)))"); read -r PX PZ <<< "$at"
  send "execute in minecraft:overworld positioned $PX 0 $PZ run forceload add ~ ~" 6
  send "execute in minecraft:overworld positioned $PX 0 $PZ positioned over motion_blocking_no_leaves run tp Keeper ~ ~0.1 ~ $3 6" 9
  send "execute at Keeper run fill ~-1 ~ ~-1 ~1 ~2 ~1 air replace #minecraft:leaves" 1
  send "execute at Keeper run say AT ~" 0.2; }
send "gamerule doMobSpawning false"; send "gamerule doWeatherCycle false"; send "weather clear"; send "gamerule sendCommandFeedback false"
send "gamemode creative Keeper"; send "clear Keeper"
send "core admin points 100000"; send "core admin ignite" 3; send "core admin finish" 25
send "core info" 1; R=$(grep -oE "свет: [0-9]+" server/server.out | tail -1 | grep -oE "[0-9]+"); echo "radius $R"
send "time set 6000"
xdotool key F1
n=0
for spot in "18 20 ${Y1:-200}" "18 110 300" "18 200 20" "18 290 110"; do
  n=$((n + 1)); read -r far angle yaw <<< "$spot"
  hand air 1; beyond "$far" "$angle" "$yaw"
  dark 0; send "time set 6000" 3; shot "dark_${n}_before"
  dark 100 8; shot "dark_${n}_none"
  if [ $n = 1 ]; then dark -1; shot dark_far; dark 100; fi
  hand fadedworld:light_lantern{Charge:300}; shot "dark_${n}_light"
  hand air 0.1; sleep 0.7; shot "dark_${n}_closing"
  hand fadedworld:dark_lantern; shot "dark_${n}_dark"
done
# a camp, a shadow that comes, the way home, a high look
hand air 1
send "execute as Keeper at @s run setblock ^ ^ ^7 minecraft:campfire"; sleep 6; shot dark_fire
send "execute as Keeper at @s run setblock ^ ^ ^7 air"
send "execute as Keeper at @s positioned ^1 ^ ^7 run summon fadedworld:weeper ~ ~ ~ {NoAI:1b,Silent:1b}" 6; shot dark_mob
send "kill @e[type=fadedworld:weeper]"
hand fadedworld:light_lantern{Charge:300}
send "execute as Keeper at @s run tp @s ~ ~ ~ facing $X $((Y + 4)) $Z" 5; shot dark_home
hand air 5; shot dark_home_none
send "time set 18000" 5; shot dark_home_night
beyond 70 110 300; sleep 6; shot dark_deep_night; send "time set 6000" 3; shot dark_deep_day
# the step through the Wall
for d in -7 -2 1 3 6 9 14; do beyond "$d" 110 20; shot "dark_step_$d"; done
grep -hE "deep_dark|DeepDark|copied" game/client.out | head
grep -A9 "DeepDark:" game/logs/latest.log | tail -22
grep "DeepDark:" game/logs/latest.log | tail -40
