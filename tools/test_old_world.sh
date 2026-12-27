# Sourced by test_pack.sh when OLD_JAR is set: a game begun with the older mod has to go on in this build.
ask() { : > "$1"; local from; from=$(wc -l < server/server.out)
  send "core info" 2; send "core top" 2; send "data get entity Keeper Inventory" 2; send "data get entity Keeper Pos" 2
  tail -n +"$((from + 1))" server/server.out | grep -E "MinecraftServer\]: " | sed 's/.*MinecraftServer\]: //' > "$1"; }
join || { echo "=== the old client did not join"; tail -60 game/client.out; exit 1; }
sleep 30
send "core admin start" 40
send "core admin morning" 12
send "gamemode survival Keeper"
send "core admin points 100000"
send "core admin ignite" 4
send "core admin finish" 15
send "core admin rays 3" 2
send "core admin points 40" 2
send "give Keeper fadedworld:light_lantern" 1
send "give Keeper fadedworld:dark_shard 7" 1
send "save-all flush" 5
ask before.txt
leave
send "stop"
for _ in $(seq 1 60); do pgrep -f nogui > /dev/null || break; sleep 1; done
grep -E "ERROR|Exception" server/server.out | grep -i fadedworld | head
cp server/server.out server/old.out

rm -f server/mods/fadedworld-*.jar game/mods/fadedworld-*.jar
cp new/*.jar server/mods/ && cp new/*.jar game/mods/
: > server/server.out
exec 3>&-
cd server && { ./run.sh nogui < console >> server.out 2>&1 & } && exec 3>console && cd ..
wait_for 'Done (' server/server.out 420 || { echo "=== the old world did not open"; tail -100 server/server.out; exit 1; }
join || { echo "=== the new client did not join the old world"; tail -60 game/client.out; tail -40 server/server.out; exit 1; }
sleep 40
ask after.txt
grep -h "Starter circle" server/old.out | sed 's/.*Starter/before: Starter/'; grep "Starter circle" server/server.out | sed 's/.*Starter/after: Starter/'
grep -qE "Starter circle ready: radius [1-3][0-9], logs ([2-9][0-9]|[0-9]{3}), water true, animals ([4-9]|[1-9][0-9])" server/old.out server/server.out || { echo "=== no trees, water or animals in a world that is already going on"; FAIL=1; }
echo "=== before"; cat before.txt
echo "=== after"; cat after.txt
shot old_world
grep -q "разжиганий: 1" before.txt || { echo "=== the old game did not get to the first ignition"; FAIL=1; }
for what in "разжиганий" "light_lantern" "dark_shard"; do
  [ "$(grep -o "$what[^·,]*" before.txt | head -1)" = "$(grep -o "$what[^·,]*" after.txt | head -1)" ] || { echo "=== lost in the update: $what"; FAIL=1; }
done
# The first Dark lantern needs 3 shards: a vein must appear by itself in the world that is already going on.
vein() { # name of the check
  wait_for "Darkness ore vein laid at" server/server.out 90 || { echo "=== no vein of Darkness ore: $1"; FAIL=1; return; }
  read -r VX VY VZ <<< "$(grep "Darkness ore vein laid at" server/server.out | tail -1 | grep -oE -- "[xyz]=-?[0-9]+" | cut -d= -f2 | tr '\n' ' ')"
  send "clear Keeper fadedworld:dark_shard" 1
  local q
  for q in "$VX $VY $VZ" "$VX $((VY - 1)) $VZ" "$((VX + 1)) $((VY - 1)) $VZ" "$VX $((VY - 2)) $VZ"; do
    send "execute if block $q fadedworld:dark_ore run loot give Keeper mine $q minecraft:iron_pickaxe" 1
  done
  local n; send "clear Keeper fadedworld:dark_shard 0" 2
  n=$(grep -oE "Found [0-9]+ matching" server/server.out | tail -1 | grep -oE "[0-9]+")
  echo "vein at $VX $VY $VZ gives ${n:-0} shards: $1"
  [ "${n:-0}" -ge 3 ] || { echo "=== not enough shards for the first lantern: $1"; FAIL=1; }
}
# An older build that knows the vein has laid it already; then only the next ignition brings a new one.
if grep -q "Darkness ore vein laid at" server/old.out; then echo "the old game has its vein already"; else vein "after opening the old world"; fi
send "core admin trades" 3
send "core admin points 100000" 2
send "core admin ignite" 4
send "core admin finish" 15
send "core info" 2
send "core admin blight" 3
grep -q "Trades: .*exchange ok" server/server.out || { echo "=== no barter in the old world"; FAIL=1; }
grep -q "разжиганий: 2" server/server.out || { echo "=== the old game does not go on"; FAIL=1; }
if grep -E "Exception|Caused by|Missing registry|Failed to load" server/server.out | grep -iE "fadedworld|snowikss|registry"; then echo "=== errors in the old world"; FAIL=1; fi
sleep 60
[ "$(cat server/old.out server/server.out | grep -c "Darkness ore vein laid at")" -ge 2 ] || { echo "=== no new vein after the ignition"; FAIL=1; }
vein "after the next ignition"
grep -oE "Fauna: .* came into the light.*" server/server.out | head -5 || true      # our own animals walk in by themselves
grep -oE "Animals (came into the light|wait outside).*" server/server.out || {
  echo "=== no animals came back after the ignition"; grep -o "Animals could not come yet.*" server/server.out; FAIL=1; }
grep -iE "blight" server/server.out | tail -3
send "time set 1000" 1
places() { grep -ohE "Hold [A-Z]+ stands at.*" server/old.out server/server.out | sort -u | wc -l; }      # some may have come in the old build
big() { grep -hE "Lair MILL stands at" server/old.out server/server.out; }
for _ in $(seq 1 70); do [ "$(places)" -ge 1 ] && break; sleep 3; done
[ "$(places)" -ge 1 ] || { echo "=== no new place appeared by itself in the old world"; FAIL=1; }
# the next days bring the next place and the first of the big buildings, by themselves too
# one place a day; the old world may be on any of its first days already, so go far ahead
send "time set 241000" 1
for _ in $(seq 1 60); do [ "$(places)" -ge 2 ] && break; sleep 3; done
grep -hE "Hold [A-Z]+ stands at" server/old.out server/server.out
grep -o "[A-Z]*: no room after.*" server/server.out
send "time set 265000" 1
for i in $(seq 1 110); do
  big > /dev/null && break
  [ $((i % 20)) = 0 ] && send "core admin holds search" 1
  sleep 3
done
grep -o "Search: .*" server/server.out
big || { echo "=== no big building appeared by itself in the old world"; grep -o "[A-Z]*: no room after.*" server/server.out | tail -4; FAIL=1; }
grep -E "Ruin [0-9]+: " server/server.out
own_loot
send "core admin lairs choir" 5             # looking for room makes new land, which takes a while
for _ in $(seq 1 50); do grep -qE "Lair CHOIR( at|: no room)" server/server.out && break; sleep 3; done
send "core admin lairs test" 15
grep -E "Lair [A-Z]+ stands at" server/server.out
grep -qE "Lairs:( [A-Z]+ chests 4 own 4 reached 4 hall true floor true holes 9;){2} open true, beasts at home 2" server/server.out || { echo "=== the big buildings are broken in the old world"; grep "Lairs\?[: ]" server/server.out; FAIL=1; }
if grep -E "Exception|Caused by" server/server.out | grep -iE "fadedworld|snowikss"; then echo "=== errors after the new places"; FAIL=1; fi
send "stop" 10
[ "$FAIL" = 0 ] && echo "=== the old world goes on in the new build"
