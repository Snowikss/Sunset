#!/usr/bin/env bash
# The parts of act 1 that need no Minecraft: the numbers of the stealth and the plan of the village.
set -euo pipefail
cd "$(dirname "$0")/../.."
OUT=$(mktemp -d)
S=mod/src/main/java/com/snowikss/fadedworld/act1
javac --release 17 -d "$OUT" $S/StealthBrain.java $S/Act1Map.java $S/RaidLand.java $S/Garden.java $S/TerritoryBrain.java $S/LandPlan.java $S/DialogueBrain.java $S/TalkScript.java $S/RaidPlan.java $S/HomeLand.java tools/act1/*.java
java -cp "$OUT" com.snowikss.fadedworld.act1.StealthBrainTest | sed '/^OK /d'
java -cp "$OUT" com.snowikss.fadedworld.act1.Act1MapTest | sed '/^OK /d'
java -cp "$OUT" com.snowikss.fadedworld.act1.TerritoryBrainTest | sed '/^OK/d'
java -cp "$OUT" com.snowikss.fadedworld.act1.LandPlanTest
java -cp "$OUT" com.snowikss.fadedworld.act1.DialogueBrainTest | sed '/^OK/d'
java -cp "$OUT" com.snowikss.fadedworld.act1.TalkTest darkness ray
java -cp "$OUT" com.snowikss.fadedworld.act1.RaidPlanTest

java -cp "$OUT" com.snowikss.fadedworld.act1.GardenTest
java -cp "$OUT" com.snowikss.fadedworld.act1.RaidLandTest
java -cp "$OUT" com.snowikss.fadedworld.act1.HomeLandTest | tail -1
