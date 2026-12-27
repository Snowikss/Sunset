package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.Config;
import com.snowikss.fadedworld.data.Phase;
import com.snowikss.fadedworld.data.PlayerRecord;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.DarkMonster;
import com.snowikss.fadedworld.registry.ModItems;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * SPOILERS. A long story in several parts, about once in an evening of play: footprints lead to a cold camp, its fire has to be
 * brought back, and at night somebody comes to it. What happens then depends on the Keepers. Nothing is lost if they walk away;
 * the story waits for them, also over a restart.
 */
public final class Tale {
    private static final Random RANDOM = new Random();
    private static final int EMBERS = 3;
    /** How near to the fire one has to sit down, and how far one may move without scaring the guest away. */
    private static final double SIT = 8, STAY = 9.5;

    /** Parts of the story, kept in WorldState.tales under "camp". */
    private static final int REST = 0, STEPS = 1, FIRE = 2, EVENING = 3, VIGIL = 4, TALK = 5, FIGHT = 6, MORNING = 7;

    private static int pause;
    private static boolean busy;
    private static final List<DarkMonster> FOES = new ArrayList<>();

    static void clear() {
        pause = 0;
        busy = false;
        FOES.clear();
    }

    private static CompoundTag camp(WorldState s) {
        if (!s.tales.contains("camp")) s.tales.put("camp", new CompoundTag());
        return s.tales.getCompound("camp");
    }

    private static int part(WorldState s) {
        return s.tales.getCompound("camp").getInt("part");
    }

    private static void go(WorldState s, int part) {
        CompoundTag c = camp(s);
        c.putInt("part", part);
        c.putInt("time", 0);
        s.setDirty();
    }

    /** While somebody sits by the fire at night, the big night events wait. */
    static boolean holdsNight(WorldState s) {
        int p = part(s);
        return p == EVENING || p == VIGIL || p == TALK || p == FIGHT;
    }

    static void quest(List<Quests.Quest> out, WorldState s) {
        String text = switch (part(s)) {
            case FIRE -> "Костёр потух, а угли из него кто-то разбросал. Собери их или разожги огонь сам.";
            case EVENING -> "Костёр снова горит. Приходи ночью и сядь поближе, может, вернётся хозяин.";
            case VIGIL -> "Кто-то идёт к костру. Не уходи от огня.";
            case TALK -> "У костра гость. Он ждёт ответа.";
            case MORNING -> "Гость сидит у огня. Загляни сюда утром.";
            default -> null;
        };
        if (text != null) Quests.place(out, "camp", net.minecraft.world.item.Items.CAMPFIRE, "Чужой лагерь", text, BlockPos.of(camp(s).getLong("fire")), 0);
    }

    static boolean underway(WorldState s) {
        return part(s) != REST;
    }

    // ------------------------------------------------------------------ every second

    public static void everySecond(MinecraftServer server, WorldState s) {
        // A story that has begun goes on while the Core is being ignited: that takes hours, and nobody could tell why the fire is silent.
        if (s.corePos == null || server.getPlayerList().getPlayers().isEmpty() || !s.phase.calm() && s.phase != Phase.IGNITING || CoreManager.charging(s)) return;
        ServerLevel level = server.overworld();
        CompoundTag c = camp(s);
        int part = c.getInt("part");
        if (part == REST) {
            if (!s.phase.calm()) return;
            double minutes = Config.TALE_MINUTES.get();
            if (minutes <= 0) return;
            if (!c.contains("wait")) c.putInt("wait", (int) (minutes * 60 * 0.4));
            int wait = c.getInt("wait") - 1;
            c.putInt("wait", wait);
            long t = level.getDayTime() % 24000;
            // It begins by day, so that the fire is ready when the night comes.
            if (wait <= 0 && t < 9000 && !NightEvents.isActive() && Happenings.idle()) begin(server, s);
            return;
        }
        BlockPos fire = BlockPos.of(c.getLong("fire"));
        Vec3 at = Vec3.atCenterOf(fire);
        // Their own flint will do as well as the embers.
        if (part == FIRE && lit(level, fire)) {
            burning(server, s, fire);
            return;
        }
        if (pause > 0) {
            pause--;
            return;
        }
        c.putInt("time", c.getInt("time") + 1);
        switch (part) {
            case STEPS -> {
                if (!busy && Happenings.idle()) steps(server, s, fire);
            }
            case FIRE -> {
                if (!busy && Happenings.idle()) ember(server, s, fire);
            }
            case EVENING -> {
                if (near(level, at, 48).isEmpty()) return;
                if (level.getBlockState(fire).isAir()) put(level, fire, Blocks.CAMPFIRE.defaultBlockState());
                if (cold(level, fire)) {
                    hint(level, c, at, "Костёр погас. Разожги его снова.");
                    return;
                }
                if (c.getInt("time") % 5 == 0) smoke(level, at);
                if (!NightEvents.isNight(level)) {
                    int left = (int) (Math.floorMod(13000 - level.getDayTime(), 24000L) / 20);
                    hint(level, c, at, left < 60 ? "Костёр ждёт ночи. Уже скоро." : "Костёр ждёт ночи. Осталось минут: " + (left + 59) / 60 + ".");
                } else if (near(level, at, SIT).isEmpty()) {
                    hint(level, c, at, "Подойди ближе к костру и побудь у огня.");
                } else {
                    go(s, VIGIL);
                    for (ServerPlayer p : near(level, at, 24)) told(p, "Огонь трещит. Где-то за кругом света хрустнула ветка.");
                }
            }
            case VIGIL -> vigil(level, s, c, at);
            case TALK -> talk(level, s, c, at);
            case FIGHT -> fight(server, level, s, c, fire);
            case MORNING -> {
                if (!NightEvents.isNight(level) && !near(level, at, 48).isEmpty()) {
                    drop(level, fire.above(), new ItemStack(ModItems.EMBER_FRUIT.get(), 4));
                    drop(level, fire.above(), new ItemStack(ModItems.LIGHT_SHARD.get(), 3));
                    drop(level, fire.above(), Happenings.scrap());
                    tell(server, "У костра кто-то оставил свёрток. Следов вокруг нет.", ChatFormatting.GOLD);
                    finish(s);
                }
            }
            default -> finish(s);
        }
    }

    private static void finish(WorldState s) {
        CompoundTag c = camp(s);
        c.putInt("part", REST);
        c.putInt("wait", (int) (Config.TALE_MINUTES.get() * 60 * (0.8 + RANDOM.nextDouble() * 0.4)));
        c.putInt("told", c.getInt("told") + 1);
        FOES.clear();
        busy = false;
        s.setDirty();
    }

    // ------------------------------------------------------------------ 1: footprints lead to a cold camp

    private static boolean begin(MinecraftServer server, WorldState s) {
        ServerLevel level = server.overworld();
        BlockPos p = Happenings.wildSpot(level, s, Math.min(26, s.radius * 0.5), Math.min(50, s.radius * 0.85));
        if (p == null) {
            camp(s).putInt("wait", 60);
            return false;
        }
        CompoundTag c = camp(s);
        c.putLong("fire", p.asLong());
        c.putInt("embers", 0);
        go(s, STEPS);
        return true;
    }

    private static void steps(MinecraftServer server, WorldState s, BlockPos fire) {
        busy = Happenings.chain(server, Happenings.Kind.STEPS, fire, ok -> {
            busy = false;
            pause = ok ? 2 : 120;
            if (!ok) return;
            pitch(server.overworld(), fire);
            tell(server, "Следы привели к чужому лагерю. Костёр потух, а угли из него кто-то разбросал. Собери их или разожги огонь сам.", ChatFormatting.GOLD);
            go(s, FIRE);
        });
        if (!busy) pause = 20;
    }

    /** A dead fire and two logs to sit on; only air and plants give way. */
    private static void pitch(ServerLevel level, BlockPos fire) {
        put(level, fire, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        put(level, fire.offset(2, 0, 0), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, net.minecraft.core.Direction.Axis.Z));
        put(level, fire.offset(0, 0, 2), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, net.minecraft.core.Direction.Axis.X));
    }

    private static void put(ServerLevel level, BlockPos p, BlockState b) {
        BlockState was = level.getBlockState(p);
        if ((was.isAir() || was.canBeReplaced()) && was.getFluidState().isEmpty() && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), net.minecraft.core.Direction.UP)) level.setBlock(p, b, 3);
    }

    // ------------------------------------------------------------------ 2: three embers bring the fire back

    private static void ember(MinecraftServer server, WorldState s, BlockPos fire) {
        ServerLevel level = server.overworld();
        BlockPos p = Happenings.wildSpot(level, s, Math.min(10, s.radius * 0.4), Math.min(60, s.radius * 0.88));
        busy = p != null && Happenings.chain(server, Happenings.Kind.STAR, p, ok -> {
            busy = false;
            pause = ok ? 25 : 60;
            if (!ok || part(s) != FIRE) return;
            CompoundTag c = camp(s);
            int n = c.getInt("embers") + 1;
            c.putInt("embers", n);
            s.setDirty();
            if (n < EMBERS) {
                tell(server, "Уголь из чужого костра: " + n + " из " + EMBERS + ". Сейчас отзовётся следующий.", ChatFormatting.GOLD);
                return;
            }
            put(level, fire, Blocks.CAMPFIRE.defaultBlockState());
            if (level.getBlockState(fire).is(Blocks.CAMPFIRE)) level.setBlock(fire, Blocks.CAMPFIRE.defaultBlockState(), 3);
            burning(server, s, fire);
        });
        if (!busy && pause == 0) pause = 20;
    }

    private static void burning(MinecraftServer server, WorldState s, BlockPos fire) {
        pause = 0;
        server.overworld().playSound(null, fire, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 3.0F, 0.8F);
        tell(server, "Костёр в чужом лагере снова горит. Если посидеть у него ночью, может, вернётся хозяин.", ChatFormatting.GOLD);
        go(s, EVENING);
    }

    private static boolean lit(ServerLevel level, BlockPos fire) {
        return level.isLoaded(fire) && CampfireBlock.isLitCampfire(level.getBlockState(fire));
    }

    /** There is a campfire, and it does not burn. Whatever else somebody has built there does not stop the story. */
    private static boolean cold(ServerLevel level, BlockPos fire) {
        BlockState b = level.getBlockState(fire);
        return b.getBlock() instanceof CampfireBlock && !b.getValue(CampfireBlock.LIT);
    }

    // ------------------------------------------------------------------ 3: the night by the fire

    private static void vigil(ServerLevel level, WorldState s, CompoundTag c, Vec3 at) {
        smoke(level, at);
        List<ServerPlayer> here = near(level, at, STAY);
        if (here.isEmpty() || !NightEvents.isNight(level)) {
            int now = Math.max(0, c.getInt("time") - 2);
            c.putInt("time", now);
            if (!NightEvents.isNight(level)) go(s, EVENING);        // the next night will do as well
            else if (now % 4 == 0) for (ServerPlayer p : near(level, at, 20)) hint(p, "Шаги стихли. Вернись к костру.");
            return;
        }
        int t = c.getInt("time");
        // Between the lines, so that they can be read in peace.
        if (t % 4 == 0 && t != 0 && t != 16 && t != 32 && t != 48) for (ServerPlayer p : here) hint(p, "Кто-то идёт на свет. Не уходи от огня.");
        for (ServerPlayer p : here) {
            PlayerRecord r = s.player(p.getUUID());
            r.concern = Math.max(0, r.concern - 0.3);
        }
        String line = switch (t) {
            case 14 -> "Шаги. Далеко, и вроде бы одни.";
            case 30 -> "Кто-то остановился там, куда свет не достаёт.";
            case 46 -> "Он стоит. Он ждёт, прогоните вы его или нет.";
            case 60 -> "Тень садится напротив, по ту сторону огня.";
            default -> null;
        };
        if (line != null) for (ServerPlayer p : here) told(p, line);
        if (t == 14 || t == 22 || t == 30) level.playSound(null, BlockPos.containing(at.add(-12 + t / 3.0, 0, -6)), SoundEvents.GRASS_STEP, SoundSource.AMBIENT, 1.4F, 0.6F);
        if (t >= 30) figure(level, at.add(-2.2 - Math.max(0, 60 - t) / 6.0, -0.5, -1.4 - Math.max(0, 60 - t) / 12.0), t >= 60);
        if (t < 62) return;
        go(s, TALK);
        for (ServerPlayer p : near(level, at, 16)) ask(p);
    }

    private static void ask(ServerPlayer p) {
        say(p, "— Это мой костёр. Был. Можно, я посижу?", ChatFormatting.WHITE);
        p.sendSystemMessage(choice("[Поделиться едой]", "share", ChatFormatting.GREEN).append("  ")
                .append(choice("[Расспросить]", "ask", ChatFormatting.AQUA)).append("  ").append(choice("[Прогнать]", "drive", ChatFormatting.RED)));
    }

    private static MutableComponent choice(String text, String what, ChatFormatting color) {
        return Component.literal(text).withStyle(st -> st.withColor(color).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/core camp " + what)));
    }

    private static void talk(ServerLevel level, WorldState s, CompoundTag c, Vec3 at) {
        smoke(level, at);
        figure(level, at.add(-2.2, -0.5, -1.4), true);
        int t = c.getInt("time");
        if (t < 180) {
            // The words may have run away in the chat, or somebody has come only now.
            if (t % 60 == 0) for (ServerPlayer p : near(level, at, 16)) ask(p);
            if (t % 3 == 1) for (ServerPlayer p : near(level, at, 16)) p.displayClientMessage(Component.literal("Гость ждёт. Открой чат (").append(Component.keybind("key.chat"))
                    .append(") и нажми на ответ.").withStyle(ChatFormatting.GOLD), true);
            return;
        }
        for (ServerPlayer p : near(level, at, 24)) say(p, "Он посидел молча и ушёл. На бревне осталось немного тепла.", ChatFormatting.GRAY);
        drop(level, BlockPos.containing(at).above(), new ItemStack(ModItems.SMOLDERING_EMBER.get(), 4));
        finish(s);
    }

    /** A Keeper by the fire has made up their mind. */
    public static void answer(ServerPlayer p, String what) {
        WorldState s = WorldState.get(p.server);
        CompoundTag c = camp(s);
        BlockPos fire = BlockPos.of(c.getLong("fire"));
        Vec3 at = Vec3.atCenterOf(fire);
        if (part(s) != TALK || p.level() != p.server.overworld() || p.distanceToSqr(at) > 16 * 16) {
            say(p, "Сейчас отвечать некому.", ChatFormatting.GRAY);
            return;
        }
        ServerLevel level = p.serverLevel();
        List<ServerPlayer> all = near(level, at, 24);
        switch (what) {
            case "share" -> {
                ItemStack food = ItemStack.EMPTY;
                for (ItemStack i : p.getInventory().items) if (i.isEdible() && !i.is(net.minecraft.world.item.Items.ROTTEN_FLESH) && (food.isEmpty() || value(i) < value(food))) food = i;
                if (food.isEmpty()) {
                    say(p, "Делиться нечем: в сумке нет еды. Он терпеливо ждёт.", ChatFormatting.GRAY);
                    return;
                }
                String name = food.getHoverName().getString();
                food.shrink(1);
                count(s, "shared");
                for (ServerPlayer o : all) {
                    say(o, p.getGameProfile().getName() + " протягивает еду: " + name + ".", ChatFormatting.GRAY);
                    say(o, "— Давно меня не угощали. Я этого не забуду.", ChatFormatting.WHITE);
                }
                for (PlayerRecord r : CoreManager.activePlayers(p.server, s)) Rays.give(p.server, r, 1, "гость у костра");
                go(s, MORNING);
            }
            case "ask" -> {
                count(s, "asked");
                String where = ruin(level, s);
                for (ServerPlayer o : all) {
                    say(o, "— Нас было много. Потом стало меньше, чем костров.", ChatFormatting.WHITE);
                    say(o, where != null ? "— Один дом ещё стоит. " + where + " Там пусто, но не совсем." : "— Домов, где вы не были, я уже не знаю. Возьмите вот это.", ChatFormatting.WHITE);
                }
                drop(level, fire.above(), new ItemStack(where != null ? ModItems.LIGHT_SHARD.get() : ModItems.DUSK_DUST.get(), where != null ? 2 : 6));
                drop(level, fire.above(), Happenings.scrap());
                for (PlayerRecord r : CoreManager.activePlayers(p.server, s)) Rays.give(p.server, r, 1, "гость у костра");
                finish(s);
            }
            case "drive" -> {
                count(s, "driven");
                for (ServerPlayer o : all) say(o, "— Как скажете. Но я пришёл не один, а они просить не станут.", ChatFormatting.WHITE);
                level.playSound(null, fire, ModSounds.WHISPER.get(), SoundSource.HOSTILE, 2.0F, 0.6F);
                FOES.clear();
                c.remove("came");
                go(s, FIGHT);
            }
            default -> { }
        }
    }

    private static int value(ItemStack i) {
        var f = i.getItem().getFoodProperties();
        return f == null ? 99 : f.getNutrition();
    }

    /** For later Epochs: how the Keepers have treated the one who comes. */
    private static void count(WorldState s, String key) {
        CompoundTag c = camp(s);
        c.putInt(key, c.getInt(key) + 1);
        s.setDirty();
    }

    /** Where the nearest ruin that nobody has come near yet lies. */
    private static String ruin(ServerLevel level, WorldState s) {
        for (Ruins.Site r : Ruins.sites()) {
            if (s.builtRuins.contains(r.index())) continue;
            BlockPos q = Ruins.position(level, s, r);
            double d = Math.hypot(q.getX() - s.corePos.getX(), q.getZ() - s.corePos.getZ());
            return "Идите от Ядра к " + Happenings.toward(s.corePos, q) + ", шагов " + Math.round(d / 10) * 10 + ".";
        }
        return null;
    }

    private static void fight(MinecraftServer server, ServerLevel level, WorldState s, CompoundTag c, BlockPos fire) {
        int t = c.getInt("time");
        if (t < 3) return;
        // No room at the Wall for them at once: they try again for a while.
        if (t == 3 || FOES.isEmpty() && !c.getBoolean("came") && t < 20) {
            List<ServerPlayer> here = near(level, Vec3.atCenterOf(fire), 32);
            int n = here.size() <= 1 ? 2 : Math.min(5, here.size() + 1);
            var band = Horde.band(s, n, false);
            for (int i = 0; i < n && !here.isEmpty(); i++) {
                ServerPlayer p = here.get(i % here.size());
                DarkMonster m = FearDirector.spawnNear(level, s, p, band.get(i), 0, 0.6);
                if (m == null) continue;
                FOES.add(m);
                c.putBoolean("came", true);
                FightBar.add("camp", "Те, кто не просит", m, fire);
            }
            return;
        }
        FOES.removeIf(m -> !m.isAlive());
        if (t < 6 || !FOES.isEmpty() && t < 240) {
            for (DarkMonster m : FOES) if (m.getTarget() == null && t % 3 == 0) m.getNavigation().moveTo(fire.getX() + 0.5, fire.getY(), fire.getZ() + 0.5, 1.0);
            return;
        }
        if (FOES.isEmpty()) {
            drop(level, fire.above(), new ItemStack(ModItems.DARK_SHARD.get(), 4));
            drop(level, fire.above(), new ItemStack(ModItems.SMOLDERING_EMBER.get(), 4));
            tell(server, "У костра снова тихо. Хозяин больше не вернётся.", ChatFormatting.GOLD);
        }
        finish(s);
    }

    // ------------------------------------------------------------------ helpers

    private static void say(ServerPlayer p, String text, ChatFormatting color) {
        p.sendSystemMessage(Component.literal(text).withStyle(color));
    }

    /** A line of the night: in the chat and before the eyes. */
    private static void told(ServerPlayer p, String text) {
        say(p, text, ChatFormatting.GRAY);
        p.displayClientMessage(Component.literal(text), true);
    }

    /** What the fire waits for, said to those who stand by it. */
    private static void hint(ServerLevel level, CompoundTag c, Vec3 at, String text) {
        if (c.getInt("time") % 2 == 0) for (ServerPlayer p : near(level, at, 16)) hint(p, text);
    }

    private static void hint(ServerPlayer p, String text) {
        p.displayClientMessage(Component.literal(text).withStyle(ChatFormatting.GOLD), true);
    }

    private static void tell(MinecraftServer server, String text, ChatFormatting color) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) say(p, text, color);
    }

    private static List<ServerPlayer> near(ServerLevel level, Vec3 c, double r) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : level.players()) if (!p.isSpectator() && !Rescue.isFallen(p.getUUID()) && p.distanceToSqr(c) < r * r) out.add(p);
        return out;
    }

    private static void drop(ServerLevel level, BlockPos p, ItemStack s) {
        Block.popResource(level, p.east(), s);
    }

    private static void show(ServerLevel level, ParticleOptions what, Vec3 c, int n, double spread) {
        for (ServerPlayer p : level.players()) if (p.distanceToSqr(c) < 128 * 128) level.sendParticles(p, what, true, c.x, c.y, c.z, n, spread, spread, spread, 0.001);
    }

    private static void smoke(ServerLevel level, Vec3 at) {
        show(level, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, at.add(0, 0.6, 0), 1, 0.1);
        show(level, ModParticles.LIGHT_MOTE.get(), at.add(0, 0.8, 0), 2, 0.4);
    }

    /** Somebody made of dusk: a head, shoulders, knees; standing or sitting. */
    private static void figure(ServerLevel level, Vec3 feet, boolean sitting) {
        double k = sitting ? 0.62 : 1;
        for (double y = 0.1; y < 1.4; y += 0.16) {
            double w = y < 0.7 ? 0.16 : 0.24;
            show(level, ParticleTypes.SMOKE, feet.add(0, y * k, 0), 3, w * 0.5);
        }
        show(level, ParticleTypes.LARGE_SMOKE, feet.add(0, 1.65 * k, 0), 2, 0.05);
        show(level, ModParticles.DARK_WISP.get(), feet.add(0, 0.8 * k, 0), 3, 0.2);
        if (sitting) for (int s = -1; s <= 1; s += 2) show(level, ParticleTypes.SMALL_FLAME, feet.add(0.16, 1.68 * k, s * 0.09), 1, 0);
    }

    // ------------------------------------------------------------------ admin and tests

    public static String admin(MinecraftServer server, String what) {
        WorldState s = WorldState.get(server);
        ServerLevel level = server.overworld();
        CompoundTag c = camp(s);
        switch (what) {
            case "start" -> {
                clear();
                Happenings.forceEnd(server);
                return "Tale: " + (begin(server, s) ? "begun" : "no place");
            }
            case "fire" -> {
                clear();
                Happenings.forceEnd(server);
                BlockPos p = Happenings.wildSpot(level, s, 6, Math.min(20, s.radius * 0.7));
                if (p == null) p = CoreManager.findOpenGround(level, s.corePos.offset(10, 0, 0));
                c.putLong("fire", p.asLong());
                pitch(level, p);
                if (level.getBlockState(p).is(Blocks.CAMPFIRE)) level.setBlock(p, Blocks.CAMPFIRE.defaultBlockState(), 3);
                go(s, VIGIL);
                return "Tale: fire at " + p.getX() + " " + p.getY() + " " + p.getZ() + ", burning " + level.getBlockState(p).is(Blocks.CAMPFIRE);
            }
            case "evening" -> {         // the fire of "fire" burns, nobody has sat down yet
                go(s, EVENING);
                return "Tale: evening";
            }
            case "dead" -> {
                pitch(level, BlockPos.of(c.getLong("fire")));
                BlockPos p = BlockPos.of(c.getLong("fire"));
                level.setBlock(p, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false), 3);
                go(s, FIRE);
                pause = 200;
                return "Tale: the fire is dead";
            }
            case "end" -> {
                finish(s);
                Happenings.forceEnd(server);
                return "Tale: ended";
            }
            default -> {
                return "Tale: part " + part(s) + ", time " + c.getInt("time") + ", embers " + c.getInt("embers") + ", told " + c.getInt("told") + ", shared " + c.getInt("shared");
            }
        }
    }

    private Tale() {}
}
