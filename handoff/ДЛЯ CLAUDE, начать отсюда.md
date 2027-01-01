# Где остановились (2027-01-01)

> ⚠️ Вся ветка `claude/project-thread-b0eyzz` с этой папкой **полностью удаляется после реализации акта 1**. Не вливай её никуда и не начинай код от неё. Когда акт 1 готов, напомни автору удалить ветку.

"The author" below = the owner of the repo. Writes in Russian, wants to be spoken to as an equal, and to play without spoilers.

## Read in this order
1. `notes/правила и вкусы.md` (how the author wants the work done; the spoiler rule comes first)
2. `act-1/план акта 1.md`, then `notes/акт 1, решения.md`
3. `notes/СПОЙЛЕРЫ/` (for Claude only)
4. `notes/репозиторий и сборка.md`, `notes/акт 0, системы.md`, `notes/состояние.md`

## Code
- Newest code: branch `claude/project-thread-wwjce4`, 8a590b0. It is the players' build e374c1f (also the head of `claude/test-build-2312`) plus one CI line. START ACT 1 FROM IT, on a new branch.
- `main` is an empty first commit. The default branch `claude/project-thread-bagbfs` is OLD.
- `claude/project-thread-1j08u7` serves the download site (GitHub Pages). Never delete it.

## State of act 1
NOTHING of act 1 is in the game. Ready: the plan, pictures, and eight "brains" in `act-1/`: plain Java 17 without Minecraft, package `com.snowikss.fadedworld.act1`, each with a test that has a `main`. All were compiled and green when accepted:

| Brain | Checks | Know before wiring it in |
|---|---|---|
| StealthBrain | 183 | `gain()` returns a delta; `Village.tick` wants the full roster and a snapshot per watcher; call `removePlayer` yourself after a capture; LightBudget's clock is per player. Total darkness close by is too easy (16 s at 4 blocks) |
| TerritoryBrain | 281 | 0.12 ms a step on 96x96. Cells of 4x4 blocks. Unlimited power takes ~60% in ~28 min, about 5500 power: tune the power of one resource |
| SkillBrain | 285 | No top level: add a cap, about 10. XP 100, +50 a level; rest 24000 ticks |
| WorkBrain | 198 | Uses TerritoryBrain.Cell; 0.09 ms a step with 20 workers |
| RaidBrain | 1792 | Levels come too fast (10 xp a weight, all 3 abilities after ~3 full raids). maxPartySize is 2, the mod allows more players |
| DreamBrain | 718 | |
| DialogueBrain | 119 | |
| ArmyBrain | 303 | Uses Skill and Territory brains. It ticks SkillBrain ITSELF: do not tick it twice |

They still need wiring together. Run them: `javac --release 17 -d out $(find act-1 -name '*.java')`, then `java -cp out com.snowikss.fadedworld.act1.<Name>Test`.

## Next step
Agreed start: Saturday 2027-01-02, when the author says so.
1. STEALTH on placeholders in its own test dimension (proposed: `fadedworld:act1_test`, commands `/act1 start|leave|reset|debug|light`): watchers, brighter = seen faster, alarm shared by the players, full pockets slow the escape, caught = thrown out with the loot lost and no death.
2. The three shadows (Плакальщица, Рыскарь, Прорва), new models from `act-1/workers/`. Render first, into the game after the author likes it.
3. Capture of one patch of land.
4. Opening scene and the ratusha.
Then village, raids, army, dialogues, the giant boss. First piece = about 30 minutes of play.

Сводка для GPT в `act-1/` местами устарела: поправка TerritoryBrain, SkillBrain и WorkBrain уже сделаны (см. таблицу выше).
