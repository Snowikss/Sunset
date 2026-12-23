# Part of test_pack.sh: the player's own body and second hand (First-person Model) with our lanterns, armour and weapons, shaders on.
wear() { for s in "head helmet" "chest chestplate" "legs leggings" "feet boots"; do send "item replace entity Keeper armor.${s% *} with fadedworld:${1}_${s#* }" 0.2; done; }
hold() { send "item replace entity Keeper weapon.mainhand with $1" 0.2; send "item replace entity Keeper weapon.offhand with $2" 0.2; }
look() { send "execute as Keeper at @s run tp @s ~ ~ ~ 180 $1" 2.5; shot "body_$2"; }
send "gamemode survival Keeper"
send "clear Keeper"
send "xp set Keeper 0"
look 5 hands
look 62 hands_down
hold fadedworld:light_lantern fadedworld:dark_lantern
look 5 lanterns
look 62 lanterns_down
wear dawn; hold fadedworld:dawn_glaive minecraft:air
look 5 dawn
look 62 dawn_down
wear dusk; hold fadedworld:dark_blade fadedworld:light_lantern
look 5 dusk
look 62 dusk_down
# the player in the window of things keeps the head
xdotool key e; sleep 3; shot body_bag; xdotool key Escape; sleep 1
send "clear Keeper"
send "gamemode creative Keeper"
grep -q "Own body: joined First-person Model" game/client.out || { echo "=== First-person Model does not listen to our mod"; FAIL=1; }
