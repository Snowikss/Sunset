# Part of test_pack.sh with SCENE=act1_shaders ([shaders] in the commit): the home and the land of a raid, first under the shader pack, then without it.
at() { send "execute in fadedworld:$1 positioned $2 0 $3 positioned over motion_blocking_no_leaves run tp Keeper ~ ~${6:-0.1} ~ $4 $5" "${7:-8}"; }
send "gamerule sendCommandFeedback false"; send "time set 6000"; send "gamemode creative Keeper"
send "execute as Keeper run act1 start" 30
send "gamemode spectator Keeper" 3; xdotool key F1; sleep 1
at act1_home 1 -19 180 2 8; shot act1_home
at act1_home 18 -22 200 2 6; shot act1_gate
send "execute as Keeper run act1 land 1" 45
send "gamemode spectator Keeper" 3
at act1_raid 0 84 180 2 0.1 15; shot act1_in
at act1_raid 0 60 180 0; shot act1_way
at act1_raid 0 30 180 0; shot act1_mid
at act1_raid 12 8 120 4; shot act1_square
at act1_raid 0 50 180 28 26 10; shot act1_above
xdotool key F1
send "execute as Keeper run act1 leave" 8
