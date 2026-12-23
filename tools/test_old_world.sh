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
echo "=== before"; cat before.txt
echo "=== after"; cat after.txt
shot old_world
grep -q "разжиганий: 1" before.txt || { echo "=== the old game did not get to the first ignition"; FAIL=1; }
for what in "разжиганий" "light_lantern" "dark_shard"; do
  [ "$(grep -o "$what[^·,]*" before.txt | head -1)" = "$(grep -o "$what[^·,]*" after.txt | head -1)" ] || { echo "=== lost in the update: $what"; FAIL=1; }
done
send "core admin trades" 3
send "core admin points 100000" 2
send "core admin ignite" 4
send "core admin finish" 15
send "core info" 2
grep -q "Trades: .*exchange ok" server/server.out || { echo "=== no barter in the old world"; FAIL=1; }
grep -q "разжиганий: 2" server/server.out || { echo "=== the old game does not go on"; FAIL=1; }
if grep -E "Exception|Caused by|Missing registry|Failed to load" server/server.out | grep -iE "fadedworld|snowikss|registry"; then echo "=== errors in the old world"; FAIL=1; fi
send "stop" 10
[ "$FAIL" = 0 ] && echo "=== the old world goes on in the new build"
