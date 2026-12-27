package com.snowikss.fadedworld.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.snowikss.fadedworld.data.Phase;
import com.snowikss.fadedworld.data.PlayerRecord;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.game.CoreManager;
import com.snowikss.fadedworld.game.DarknessGrowth;
import com.snowikss.fadedworld.game.FearDirector;
import com.snowikss.fadedworld.game.Ruins;
import com.snowikss.fadedworld.game.CoreKeys;
import com.snowikss.fadedworld.game.Relics;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.world.item.ItemStack;
import com.snowikss.fadedworld.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class CoreCommand {

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("core")
                .executes(c -> info(c))
                .then(Commands.literal("info").executes(CoreCommand::info))
                .then(Commands.literal("task").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    CoreManager.sendTaskInfo(p, WorldState.get(p.server));
                    return 1;
                }))
                .then(Commands.literal("reroll").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    WorldState s = WorldState.get(p.server);
                    PlayerRecord r = s.player(p.getUUID());
                    if (s.phase != Phase.GATHERING || r.rerollUsed || r.taskComplete() || r.taskDelivered > 0) {
                        p.sendSystemMessage(Component.literal("Сейчас Ядро не даст другое задание.").withStyle(ChatFormatting.GRAY));
                        return 0;
                    }
                    CoreManager.assignTask(p, s, true);
                    return 1;
                }))
                .then(Commands.literal("pin").then(Commands.argument("id", StringArgumentType.word()).executes(c -> {
                    com.snowikss.fadedworld.game.Quests.pin(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "id"), false);
                    return 1;
                })))
                .then(Commands.literal("trade").executes(c -> {
                    com.snowikss.fadedworld.game.Trades.open(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("top").executes(CoreCommand::top))
                .then(Commands.literal("me").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    PlayerRecord r = WorldState.get(p.server).player(p.getUUID());
                    p.sendSystemMessage(Component.literal("Вклад: " + CoreManager.fmt(r.totalContributed) + " искр · заданий: " + r.tasksDone
                            + " · озабоченность: " + Math.round(r.concern) + "%").withStyle(ChatFormatting.GOLD));
                    return 1;
                }))
                .then(Commands.literal("journal").executes(c -> {
                    WorldState s = WorldState.get(c.getSource().getServer());
                    List<String> j = s.journal;
                    c.getSource().sendSystemMessage(Component.literal("— Журнал —").withStyle(ChatFormatting.GOLD));
                    for (int i = Math.max(0, j.size() - 15); i < j.size(); i++) {
                        c.getSource().sendSystemMessage(Component.literal(j.get(i)).withStyle(ChatFormatting.GRAY));
                    }
                    return 1;
                }))
                .then(Commands.literal("whispers").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    List<String> w = WorldState.get(p.server).player(p.getUUID()).whispers;
                    p.sendSystemMessage(Component.literal("— То, что шептали тебе —").withStyle(ChatFormatting.DARK_PURPLE));
                    for (String s : w) p.sendSystemMessage(Component.literal(s).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
                    return 1;
                }))
                .then(Commands.literal("ask").then(Commands.argument("q", StringArgumentType.word()).executes(c -> {
                    CoreManager.ask(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "q"));
                    return 1;
                })))
                .then(Commands.literal("replay").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    if (!CoreManager.nearCore(p, WorldState.get(p.server), 8)) {
                        p.sendSystemMessage(Component.literal("Переслушать можно только у Ядра.").withStyle(ChatFormatting.GRAY));
                        return 0;
                    }
                    CoreManager.replay(p);
                    return 1;
                }))
                .then(Commands.literal("relics")
                        .executes(c -> {
                            Relics.show(c.getSource().getPlayerOrException());
                            return 1;
                        })
                        .then(Commands.literal("take").then(Commands.argument("i", IntegerArgumentType.integer(0, 8)).executes(c -> {
                            Relics.take(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "i"));
                            return 1;
                        }))))
                .then(Commands.literal("rays")
                        .executes(c -> {
                            com.snowikss.fadedworld.game.Rays.sync(c.getSource().getPlayerOrException(), true);
                            return 1;
                        })
                        .then(Commands.literal("chat").executes(c -> {
                            com.snowikss.fadedworld.game.Rays.show(c.getSource().getPlayerOrException());
                            return 1;
                        }))
                        .then(Commands.literal("class").then(Commands.argument("b", StringArgumentType.word()).executes(c -> {
                            com.snowikss.fadedworld.game.Rays.chooseClass(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "b"));
                            return 1;
                        })))
                        .then(Commands.literal("open").then(Commands.argument("b", StringArgumentType.word()).executes(c -> {
                            com.snowikss.fadedworld.game.Rays.openPath(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "b"));
                            return 1;
                        })))
                        .then(Commands.literal("unlock").then(Commands.argument("id", StringArgumentType.word()).executes(c -> {
                            com.snowikss.fadedworld.game.Rays.unlock(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "id"));
                            return 1;
                        }))))
                .then(Commands.literal("echo").executes(c -> {
                    com.snowikss.fadedworld.game.Companions.toggleEcho(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("wisp").executes(c -> {
                    com.snowikss.fadedworld.game.WispTree.open(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("key").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    WorldState s = WorldState.get(p.server);
                    if (!CoreKeys.keyNeeded(s)) p.sendSystemMessage(Component.literal("Вставлено Ключей: " + s.keysInserted + ". Сейчас Ядру Ключ не нужен.").withStyle(ChatFormatting.GRAY));
                    else CoreKeys.sendHint(p, s);
                    return 1;
                }))
                .then(Commands.literal("move")
                        .executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            WorldState s = WorldState.get(c.getSource().getServer());
                            String why = CoreManager.moveProblem(p, s);
                            if (why != null) {
                                p.sendSystemMessage(Component.literal(why).withStyle(ChatFormatting.GRAY));
                                return 0;
                            }
                            p.sendSystemMessage(Component.literal("Ядро переедет сюда, туда, где ты стоишь. Свет, безопасная зона и Стена сдвинутся вместе с ним. Это можно сделать только один раз за мир. ")
                                    .withStyle(ChatFormatting.GOLD)
                                    .append(Component.literal("[Перенести]").withStyle(st -> st.withColor(ChatFormatting.AQUA)
                                            .withClickEvent(new net.minecraft.network.chat.ClickEvent(net.minecraft.network.chat.ClickEvent.Action.RUN_COMMAND, "/core move confirm")))));
                            return 1;
                        })
                        .then(Commands.literal("confirm").executes(c -> CoreManager.moveCore(c.getSource().getPlayerOrException()) ? 1 : 0)))
                .then(Commands.literal("decline").executes(c -> {
                    com.snowikss.fadedworld.game.NightEvents.decline(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("camp").then(Commands.argument("what", StringArgumentType.word()).executes(c -> {
                    com.snowikss.fadedworld.game.Tale.answer(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "what"));
                    return 1;
                })))
                .then(Commands.literal("admin").requires(s -> s.hasPermission(2))
                        .then(Commands.literal("night").then(Commands.argument("kind", StringArgumentType.word()).executes(c -> {
                            MinecraftServer server = c.getSource().getServer();
                            String kind = StringArgumentType.getString(c, "kind");
                            if (kind.equals("end")) {
                                com.snowikss.fadedworld.game.NightEvents.forceEnd(server);
                                return ok(c, "Night event ended.");
                            }
                            boolean started = com.snowikss.fadedworld.game.NightEvents.forceStart(server, kind);
                            return ok(c, started ? "Night event started: " + kind : "Could not start night event: " + kind);
                        })))
                        .then(Commands.literal("tale").then(Commands.argument("what", StringArgumentType.word()).executes(c ->
                                ok(c, com.snowikss.fadedworld.game.Tale.admin(c.getSource().getServer(), StringArgumentType.getString(c, "what"))))))
                        .then(Commands.literal("memory")
                                .then(Commands.literal("test").executes(c -> ok(c, com.snowikss.fadedworld.game.Memory.selfTest(c.getSource().getServer()))))
                                .then(Commands.literal("open").executes(c -> ok(c, com.snowikss.fadedworld.game.Memory.adminOpen(c.getSource().getServer()))))
                                .then(Commands.literal("close").executes(c -> {
                                    com.snowikss.fadedworld.game.Memory.adminClose(c.getSource().getServer());
                                    return ok(c, "Memory closed");
                                }))
                                .then(Commands.literal("show").then(Commands.argument("kind", StringArgumentType.word()).executes(c ->
                                        ok(c, com.snowikss.fadedworld.game.Memory.adminShow(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "kind"))))))
                                .then(Commands.literal("room").then(Commands.argument("i", IntegerArgumentType.integer(0, 4)).executes(c ->
                                        ok(c, com.snowikss.fadedworld.game.Memory.adminRoom(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "i")))))))
                        .then(Commands.literal("finale")
                                .then(Commands.literal("test").executes(c -> ok(c, com.snowikss.fadedworld.game.Finale.selfTest(c.getSource().getServer()))))
                                .then(Commands.argument("what", StringArgumentType.word()).executes(c ->
                                        ok(c, com.snowikss.fadedworld.game.Finale.admin(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "what"))))))
                        .then(Commands.literal("happening")
                                .then(Commands.literal("test").executes(c -> ok(c, com.snowikss.fadedworld.game.Happenings.selfTest(c.getSource().getServer()))))
                                .then(Commands.literal("end").executes(c -> {
                                    com.snowikss.fadedworld.game.Happenings.forceEnd(c.getSource().getServer());
                                    return ok(c, "Small event ended.");
                                }))
                                .then(Commands.argument("kind", StringArgumentType.word())
                                        .executes(c -> ok(c, com.snowikss.fadedworld.game.Happenings.forceStart(c.getSource().getServer(), StringArgumentType.getString(c, "kind"), null)
                                                ? "Small event started." : "Could not start this small event."))
                                        .then(Commands.literal("here").executes(c -> ok(c, com.snowikss.fadedworld.game.Happenings.forceStart(c.getSource().getServer(),
                                                StringArgumentType.getString(c, "kind"), BlockPos.containing(c.getSource().getPosition())) ? "Small event started." : "Could not start this small event.")))))
                        .then(Commands.literal("fight").then(Commands.argument("n", IntegerArgumentType.integer(1, 30)).executes(c ->
                                ok(c, com.snowikss.fadedworld.game.FightBar.testWave(c.getSource().getServer(), IntegerArgumentType.getInteger(c, "n"))))))
                        .then(Commands.literal("holds")
                                .then(Commands.literal("search").executes(c -> ok(c, com.snowikss.fadedworld.game.Holds.search(c.getSource().getServer()))))
                                .then(Commands.literal("test").executes(c -> ok(c, com.snowikss.fadedworld.game.Holds.selfTest(c.getSource().getServer()))))
                                .then(Commands.argument("kind", StringArgumentType.word()).executes(c -> ok(c, com.snowikss.fadedworld.game.Holds.force(c.getSource().getServer(), StringArgumentType.getString(c, "kind"))))))
                        .then(Commands.literal("lairs")
                                .then(Commands.literal("test").executes(c -> ok(c, com.snowikss.fadedworld.game.Lairs.selfTest(c.getSource().getServer()))))
                                .then(Commands.argument("kind", StringArgumentType.word()).executes(c -> ok(c, com.snowikss.fadedworld.game.Lairs.force(c.getSource().getServer(), StringArgumentType.getString(c, "kind"))))))
                        .then(Commands.literal("shades").executes(c -> ok(c, com.snowikss.fadedworld.game.Shades.selfTest(c.getSource().getServer()))))
                        .then(Commands.literal("quests").executes(c -> ok(c, com.snowikss.fadedworld.game.Quests.selfTest(c.getSource().getServer()))))
                        .then(Commands.literal("lights").executes(c -> ok(c, com.snowikss.fadedworld.game.LightFolk.selfTest(c.getSource().getServer())))
                                .then(Commands.literal("guide").executes(c -> ok(c, com.snowikss.fadedworld.game.LightFolk.call(c.getSource().getPlayerOrException(), true))))
                                .then(Commands.literal("candler").executes(c -> ok(c, com.snowikss.fadedworld.game.LightFolk.call(c.getSource().getPlayerOrException(), false)))))
                        .then(Commands.literal("kind").executes(c -> ok(c, com.snowikss.fadedworld.game.KindGuests.selfTest(c.getSource().getServer())))
                                .then(Commands.argument("who", StringArgumentType.word()).executes(c -> ok(c, com.snowikss.fadedworld.game.KindGuests.call(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "who"))))))
                        .then(Commands.literal("fauna").executes(c -> ok(c, com.snowikss.fadedworld.game.Fauna.selfTest(c.getSource().getServer()))))
                        .then(Commands.literal("umbra").executes(c -> ok(c, com.snowikss.fadedworld.game.Umbra.selfTest(c.getSource().getServer())))
                                .then(Commands.literal("call").executes(c -> ok(c, com.snowikss.fadedworld.game.Umbra.call(c.getSource().getPlayerOrException())))))
                        .then(Commands.literal("outside").executes(c -> ok(c, com.snowikss.fadedworld.game.Outside.selfTest(c.getSource().getServer())))
                                .then(Commands.literal("surveyor").executes(c -> ok(c, com.snowikss.fadedworld.game.Outside.call(c.getSource().getPlayerOrException(), -1))))
                                .then(Commands.literal("cast").executes(c -> ok(c, com.snowikss.fadedworld.game.Outside.call(c.getSource().getPlayerOrException(), 0))))
                                .then(Commands.literal("door").executes(c -> ok(c, com.snowikss.fadedworld.game.Outside.call(c.getSource().getPlayerOrException(), 1))))
                                .then(Commands.literal("well").executes(c -> ok(c, com.snowikss.fadedworld.game.Outside.call(c.getSource().getPlayerOrException(), 2)))))
                        .then(Commands.literal("beasts").executes(c -> ok(c, com.snowikss.fadedworld.game.Beasts.selfTest(c.getSource().getServer())))
                                .then(Commands.literal("back").executes(c -> ok(c, com.snowikss.fadedworld.game.Beasts.back(c.getSource().getServer()))))
                                .then(Commands.literal("moth").executes(c -> ok(c, com.snowikss.fadedworld.game.Beasts.call(c.getSource().getPlayerOrException(), com.snowikss.fadedworld.game.Beasts.Kind.MOTH))))
                                .then(Commands.literal("ringer").executes(c -> ok(c, com.snowikss.fadedworld.game.Beasts.call(c.getSource().getPlayerOrException(), com.snowikss.fadedworld.game.Beasts.Kind.RINGER)))))
                        .then(Commands.literal("trades").executes(c -> ok(c, com.snowikss.fadedworld.game.Trades.selfTest(c.getSource().getServer().overworld()))))
                        .then(Commands.literal("wisptree").executes(c -> ok(c, com.snowikss.fadedworld.game.WispTree.selfTest() + ". " + com.snowikss.fadedworld.game.WildBlocks.selfTest(c.getSource().getServer().overworld(), c.getSource().getServer().overworld().getSharedSpawnPos()))))
                        .then(Commands.literal("depths").executes(c -> ok(c, com.snowikss.fadedworld.game.Depths.selfTest(c.getSource().getServer().overworld())))
                                .then(Commands.literal("speak").executes(c -> ok(c, com.snowikss.fadedworld.game.Depths.again(c.getSource().getPlayerOrException())))))
                        .then(Commands.literal("machines").executes(c -> ok(c, com.snowikss.fadedworld.game.Machines.selfTest(c.getSource().getServer()))))
                        .then(Commands.literal("citadel").then(Commands.argument("i", IntegerArgumentType.integer(0, 2)).executes(c -> {
                            MinecraftServer server = c.getSource().getServer();
                            BlockPos p = com.snowikss.fadedworld.game.Citadels.forceBuild(server.overworld(), WorldState.get(server), IntegerArgumentType.getInteger(c, "i"));
                            return ok(c, p == null ? "Citadel not built" : "Citadel at " + p.getX() + " " + p.getY() + " " + p.getZ());
                        })))
                        .then(Commands.literal("life")
                                .executes(c -> ok(c, com.snowikss.fadedworld.game.Settlers.testReport(c.getSource().getServer(), WorldState.get(c.getSource().getServer()))))
                                .then(Commands.literal("village").executes(c -> ok(c, com.snowikss.fadedworld.game.Village.test(c.getSource().getServer().overworld(), WorldState.get(c.getSource().getServer())))))
                                .then(Commands.literal("defend").executes(c -> ok(c, com.snowikss.fadedworld.game.Settlers.testDefence(c.getSource().getServer(), WorldState.get(c.getSource().getServer()))))
                                        .then(Commands.literal("report").executes(c -> ok(c, com.snowikss.fadedworld.game.Settlers.testDefenceReport(WorldState.get(c.getSource().getServer()))))))
                                .then(Commands.literal("talk").executes(c -> ok(c, com.snowikss.fadedworld.game.Settlers.testCoreTalk(c.getSource().getServer(), WorldState.get(c.getSource().getServer()))))
                                        .then(Commands.literal("report").executes(c -> ok(c, com.snowikss.fadedworld.game.CoreTalk.testReport()))))
                                .then(Commands.literal("wake").executes(c -> ok(c, com.snowikss.fadedworld.game.Settlers.testWake(c.getSource().getServer(), WorldState.get(c.getSource().getServer()))))))
                        .then(Commands.literal("blight").executes(c -> ok(c, com.snowikss.fadedworld.game.Blight.report(c.getSource().getServer())))
                                .then(Commands.literal("test").executes(c -> ok(c, com.snowikss.fadedworld.game.Blight.selfTest(c.getSource().getServer())))))
                        .then(Commands.literal("lantern").executes(c -> ok(c, com.snowikss.fadedworld.game.DarkLanternArts.selfTest(c.getSource().getServer()))))
                        .then(Commands.literal("materials").executes(c -> ok(c, com.snowikss.fadedworld.game.MaterialItem.selfTest(c.getSource().getServer()) + "; " + com.snowikss.fadedworld.game.Packs.selfTest(c.getSource().getServer()))))
                        .then(Commands.literal("might").executes(c -> ok(c, com.snowikss.fadedworld.game.Might.selfTest(c.getSource().getServer()))))
                        .then(Commands.literal("arms").executes(c -> ok(c, com.snowikss.fadedworld.game.ShardArts.selfTest(c.getSource().getServer()))))
                        .then(Commands.literal("passage").executes(c -> ok(c, com.snowikss.fadedworld.game.Passage.selfTest(c.getSource().getServer()))))
                        .then(Commands.literal("quiet")
                                .then(Commands.literal("test").executes(c -> ok(c, com.snowikss.fadedworld.game.Quiet.selfTest(c.getSource().getServer()))))
                                .then(Commands.argument("level", IntegerArgumentType.integer(0, 4)).executes(c ->
                                        ok(c, com.snowikss.fadedworld.game.Quiet.force(c.getSource().getServer(), IntegerArgumentType.getInteger(c, "level"))))))
                        .then(Commands.literal("citadelguard").then(Commands.argument("i", IntegerArgumentType.integer(0, 2)).executes(c ->
                                ok(c, com.snowikss.fadedworld.game.Citadels.garrisonTest(c.getSource().getServer(), IntegerArgumentType.getInteger(c, "i"))))))
                        .then(Commands.literal("keysite").executes(c -> {
                            MinecraftServer server = c.getSource().getServer();
                            WorldState s = WorldState.get(server);
                            CoreKeys.forceSite(server, s);
                            c.getSource().sendSystemMessage(Component.literal("Key site: " + s.keySite + (s.keySiteBuilt ? " (built)" : " (waiting for chunks)")));
                            return 1;
                        }))
                        .then(Commands.literal("keys").then(Commands.argument("n", IntegerArgumentType.integer(0, 50)).executes(c -> {
                            WorldState s = WorldState.get(c.getSource().getServer());
                            s.keysInserted = IntegerArgumentType.getInteger(c, "n");
                            s.setDirty();
                            c.getSource().sendSystemMessage(Component.literal("Ключей вставлено: " + s.keysInserted + ", нужен ещё: " + CoreKeys.keyNeeded(s)));
                            return 1;
                        })))
                        .then(Commands.literal("rays").then(Commands.argument("n", IntegerArgumentType.integer(0, 999)).executes(c -> {
                            WorldState s = WorldState.get(c.getSource().getServer());
                            int n = IntegerArgumentType.getInteger(c, "n");
                            for (PlayerRecord r : s.players.values()) r.rays += n;
                            s.setDirty();
                            c.getSource().sendSystemMessage(Component.literal("Лучей выдано всем: " + n));
                            return 1;
                        })))
                        .then(Commands.literal("classes").executes(c -> ok(c, com.snowikss.fadedworld.game.Callings.selfTest(c.getSource().getServer()))))
                        .then(Commands.literal("paths").executes(c -> ok(c, com.snowikss.fadedworld.game.Rays.selfTest())))
                        .then(Commands.literal("raysreset").executes(c -> {
                            WorldState s = WorldState.get(c.getSource().getServer());
                            for (PlayerRecord r : s.players.values()) com.snowikss.fadedworld.game.Rays.reset(r);
                            s.setDirty();
                            c.getSource().sendSystemMessage(Component.literal("Древо сброшено, Лучи возвращены."));
                            return 1;
                        }))
                        .then(Commands.literal("fall").executes(c -> {
                            com.snowikss.fadedworld.game.Rescue.fall(c.getSource().getPlayerOrException());
                            return 1;
                        }))
                        .then(Commands.literal("givekey").executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            p.getInventory().add(new ItemStack(ModItems.CORE_KEY.get()));
                            return 1;
                        }))
                        .then(Commands.literal("start").executes(c -> {
                            WorldState s = WorldState.get(c.getSource().getServer());
                            CoreManager.beginCountdown(c.getSource().getServer(), s);
                            return ok(c, "Отсчёт запущен.");
                        }))
                        .then(Commands.literal("morning").executes(c -> {
                            MinecraftServer server = c.getSource().getServer();
                            WorldState s = WorldState.get(server);
                            server.overworld().setDayTime((server.overworld().getDayTime() / 24000 + 1) * 24000);
                            server.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(true, server);
                            CoreManager.beginMorning(server, s);
                            return ok(c, "Утро: задания розданы.");
                        }))
                        .then(Commands.literal("points").then(Commands.argument("n", DoubleArgumentType.doubleArg(0)).executes(c -> {
                            WorldState s = WorldState.get(c.getSource().getServer());
                            s.stagePoints = DoubleArgumentType.getDouble(c, "n");
                            for (PlayerRecord r : s.players.values()) if (r.hasTask()) r.taskDelivered = r.taskAmount;
                            s.setDirty();
                            return ok(c, "Искры выставлены, задания закрыты.");
                        })))
                        .then(Commands.literal("ignite").executes(c -> {
                            CoreManager.startIgnition(c.getSource().getServer(), WorldState.get(c.getSource().getServer()));
                            return ok(c, "Разжигание запущено.");
                        }))
                        .then(Commands.literal("solo").executes(c -> {
                            WorldState s = WorldState.get(c.getSource().getServer());
                            s.alone = !s.alone;
                            s.setDirty();
                            return ok(c, s.alone ? "Играем без отсутствующих: печати и доли считаются только по тем, кто в сети." : "Снова ждём всех, кто был здесь за последние дни.");
                        }))
                        .then(Commands.literal("charge").executes(c -> {
                            WorldState s = WorldState.get(c.getSource().getServer());
                            s.ignitionTicks = s.ignitionTotalTicks;
                            return ok(c, "Таймер разжигания: ноль.");
                        }))
                        .then(Commands.literal("cinema").then(Commands.argument("scene", com.mojang.brigadier.arguments.StringArgumentType.word())
                                .then(Commands.argument("ticks", IntegerArgumentType.integer(0, 2400)).executes(c -> {
                                    MinecraftServer server = c.getSource().getServer();
                                    com.snowikss.fadedworld.game.Cinema.play(server.getPlayerList().getPlayers(), com.mojang.brigadier.arguments.StringArgumentType.getString(c, "scene"),
                                            WorldState.get(server).corePos, IntegerArgumentType.getInteger(c, "ticks"));
                                    return ok(c, "Сцена запущена.");
                                }))))
                        .then(Commands.literal("finish").executes(c -> {
                            CoreManager.finishIgnition(c.getSource().getServer(), WorldState.get(c.getSource().getServer()));
                            return ok(c, "Разжигание завершено.");
                        }))
                        .then(Commands.literal("radius").then(Commands.argument("r", IntegerArgumentType.integer(1, 5000)).executes(c -> {
                            WorldState s = WorldState.get(c.getSource().getServer());
                            s.radius = s.targetRadius = IntegerArgumentType.getInteger(c, "r");
                            s.setDirty();
                            return ok(c, "Радиус света: " + s.radius);
                        })))
                        .then(Commands.literal("darkness").then(Commands.argument("stage", IntegerArgumentType.integer(1, DarknessGrowth.MAX_STAGE)).executes(c -> {
                            WorldState s = WorldState.get(c.getSource().getServer());
                            s.darkSeconds = (IntegerArgumentType.getInteger(c, "stage") - 1) * DarknessGrowth.SECONDS_PER_STAGE;
                            s.setDirty();
                            return ok(c, "Стадия Тьмы: " + DarknessGrowth.stage(s));
                        })))
                        .then(Commands.literal("tension").executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            FearDirector.setTension(p.getUUID(), 100000);
                            return ok(c, "Напряжение заполнено: встреча в ближайшую секунду (у края света).");
                        }))
                        .then(Commands.literal("spawn")
                                .then(Commands.literal("whisperer").executes(c -> spawn(c, ModEntities.WHISPERER.get())))
                                .then(Commands.literal("weeper").executes(c -> spawn(c, ModEntities.WEEPER.get())))
                                .then(Commands.literal("glutton").executes(c -> spawn(c, ModEntities.GLUTTON.get())))
                                .then(Commands.literal("folded").executes(c -> spawn(c, ModEntities.FOLDED.get())))
                                .then(Commands.literal("dustling").executes(c -> spawn(c, ModEntities.DUSTLING.get())))
                                .then(Commands.literal("skulker").executes(c -> spawn(c, ModEntities.SKULKER.get())))
                                .then(Commands.literal("sooter").executes(c -> spawn(c, ModEntities.SOOTER.get())))
                                .then(Commands.literal("knocker").executes(c -> knocker(c, (int) (Math.random() * 3)))
                                        .then(Commands.literal("front").executes(c -> knocker(c, 0)))
                                        .then(Commands.literal("ceiling").executes(c -> knocker(c, 1)))
                                        .then(Commands.literal("hole").executes(c -> knocker(c, 2)))))
                        .then(Commands.literal("crowd").executes(c -> ok(c, com.snowikss.fadedworld.game.Crowd.table()))
                                .then(Commands.argument("n", IntegerArgumentType.integer(0, com.snowikss.fadedworld.game.Crowd.MOST)).executes(c ->
                                        ok(c, com.snowikss.fadedworld.game.Crowd.pretend(IntegerArgumentType.getInteger(c, "n"))))))
                        .then(Commands.literal("horde").executes(c -> ok(c, com.snowikss.fadedworld.game.Horde.selfTest(c.getSource().getServer()))))
                        .then(Commands.literal("ruins").executes(c -> {
                            MinecraftServer server = c.getSource().getServer();
                            WorldState s = WorldState.get(server);
                            for (Ruins.Site site : Ruins.sites()) {
                                BlockPos p = Ruins.position(server.overworld(), s, site);
                                c.getSource().sendSystemMessage(Component.literal("#" + site.index() + " " + site.kind() + " t" + site.tier()
                                        + " @ " + p.getX() + " " + p.getZ() + (s.builtRuins.contains(site.index()) ? " ✔" : "")));
                            }
                            return 1;
                        }))
                        .then(Commands.literal("reset").executes(c -> {
                            MinecraftServer server = c.getSource().getServer();
                            WorldState s = WorldState.get(server);
                            s.phase = Phase.DORMANT;
                            s.phaseTicks = 0;
                            s.stage = 0;
                            s.stagePoints = 0;
                            s.radius = s.targetRadius = CoreManager.radii().get(0);
                            s.darkSeconds = 0;
                            s.firstSealMillis = 0;
                            s.keysInserted = 0;
                            s.keySite = null;
                            s.keySiteBuilt = false;
                            s.keyGuardSpawned = false;
                            s.forgeLoads.clear();
                            s.hunger.clear();
                            s.journal.clear();
                            com.snowikss.fadedworld.game.NightEvents.forceEnd(server);
                            s.lastNightDay = -1;
                            s.nightShrink = 0;
                            s.citadels = new net.minecraft.nbt.CompoundTag();
                            s.machines = new net.minecraft.nbt.CompoundTag();
                            com.snowikss.fadedworld.game.Citadels.clear();
                            com.snowikss.fadedworld.game.Holds.reset(server.overworld());
                            com.snowikss.fadedworld.game.Settlers.reset(server.overworld(), s);
                            com.snowikss.fadedworld.game.Quiet.reset(server.overworld(), s);
                            for (PlayerRecord r : s.players.values()) {
                                r.ready = false;
                                r.heardIntro = false;
                                r.sealed = false;
                                r.taskKey = "";
                                r.taskAmount = 0;
                                r.taskDelivered = 0;
                                r.stageContributed = 0;
                                r.concern = 0;
                                r.trades.clear();
                            }
                            s.setDirty();
                            CoreManager.setGlow(server.overworld(), s, 0);
                            CoreManager.onServerStarted(server);
                            return ok(c, "Прогресс главы сброшен. Мир снова на паузе.");
                        }))));
    }

    private static int knocker(CommandContext<CommandSourceStack> c, int way) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        return ok(c, "Стукарь: " + (com.snowikss.fadedworld.game.Horde.knock(p.serverLevel(), p, way) != null));
    }

    private static int spawn(CommandContext<CommandSourceStack> c, net.minecraft.world.entity.EntityType<? extends com.snowikss.fadedworld.entity.DarkMonster> type) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        WorldState s = WorldState.get(p.server);
        FearDirector.spawnNear(p.serverLevel(), s, p, type, 4, 0.5);
        return ok(c, "Призвано за границей света.");
    }

    private static int ok(CommandContext<CommandSourceStack> c, String msg) {
        c.getSource().sendSuccess(() -> Component.literal(msg), true);
        return 1;
    }

    private static int info(CommandContext<CommandSourceStack> c) {
        MinecraftServer server = c.getSource().getServer();
        WorldState s = WorldState.get(server);
        c.getSource().sendSystemMessage(Component.literal("Ядро · фаза: " + s.phase + " · разжиганий: " + s.stage
                + " · свет: " + Math.round(s.radius) + " бл. · стадия Тьмы: " + DarknessGrowth.stage(s)).withStyle(ChatFormatting.GOLD));
        if (s.phase == Phase.GATHERING) {
            c.getSource().sendSystemMessage(Component.literal("Искры: " + CoreManager.fmt(s.stagePoints) + "/" + CoreManager.fmt(CoreManager.stageCost(server, s))
                    + " · активных игроков: " + CoreManager.activePlayers(server, s).size()).withStyle(ChatFormatting.GRAY));
        }
        return 1;
    }

    private static int top(CommandContext<CommandSourceStack> c) {
        WorldState s = WorldState.get(c.getSource().getServer());
        List<PlayerRecord> list = new ArrayList<>(s.players.values());
        list.sort(Comparator.comparingDouble((PlayerRecord r) -> r.totalContributed).reversed());
        c.getSource().sendSystemMessage(Component.literal("— Вклад в Ядро —").withStyle(ChatFormatting.GOLD));
        for (PlayerRecord r : list) {
            c.getSource().sendSystemMessage(Component.literal(r.name + ": " + CoreManager.fmt(r.totalContributed) + " искр, заданий " + r.tasksDone));
        }
        return 1;
    }

    private CoreCommand() {}
}
