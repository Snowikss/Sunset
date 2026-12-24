# Part of test_pack.sh: the player's own body and second hand (First-person Model) with our lanterns, armour and weapons, shaders on.
wear() { for s in "head helmet" "chest chestplate" "legs leggings" "feet boots"; do send "item replace entity Keeper armor.${s% *} with fadedworld:${1}_${s#* }" 0.2; done; }
hold() { send "item replace entity Keeper weapon.mainhand with $1" 0.2; send "item replace entity Keeper weapon.offhand with $2" 0.2; }
look() { send "execute as Keeper at @s run tp @s ~ ~ ~ 180 $1" 2.5; shot "body_$2"; }
send "gamemode survival Keeper"
# an open meadow in the air: nothing in front of the face
send "execute in minecraft:overworld run fill $((X - 6)) $((Y + 30)) $((Z - 26)) $((X + 6)) $((Y + 30)) $((Z - 14)) grass_block" 2
send "execute in minecraft:overworld run tp Keeper $X $((Y + 31)) $((Z - 17)) 180 0" 4
send "clear Keeper"
send "xp set Keeper 0"
look 5 hands
look 40 hands_low
look 62 hands_down
look 85 hands_feet
hold fadedworld:light_lantern fadedworld:dark_lantern
look 5 lanterns
xdotool click 1; sleep 0.12; shot body_swing
look 85 lanterns_down
hold minecraft:iron_pickaxe minecraft:torch
look 5 tools
hold minecraft:cobblestone minecraft:bread
look 5 things
wear dawn; hold fadedworld:dawn_glaive minecraft:air
look 5 dawn
look 62 dawn_down
look 85 dawn_feet
wear dusk; hold fadedworld:dark_blade fadedworld:light_lantern
look 5 dusk
look 33 dusk_low
look 85 dusk_down
# the player in the window of things keeps the head
xdotool key e; sleep 3; shot body_bag; xdotool key Escape; sleep 1
# no longer mortal before the meadow is taken away
send "gamemode creative Keeper"
send "execute in minecraft:overworld run fill $((X - 6)) $((Y + 30)) $((Z - 26)) $((X + 6)) $((Y + 30)) $((Z - 14)) air"
send "clear Keeper"
grep -q "Own body: joined First-person Model" game/client.out || { echo "=== First-person Model does not listen to our mod"; FAIL=1; }
