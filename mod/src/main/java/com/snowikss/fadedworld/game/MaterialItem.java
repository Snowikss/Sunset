package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.DarkMonster;
import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModItems;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayerFactory;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The materials of this world. Each says in plain words where it comes from and what it is for (tooltip and
 * Keeper's Book read the same lines), and the ones made by machines also do something of their own on a right click.
 */
public class MaterialItem extends Item {
    private static final int CLEAN = 40, CHARGE = 120, MEND = 15, SIGHT = 40, SIGHT_TIME = 20, SIGHT_REST = 120, HOME_TIME = 60;

    /** from = where to get it, hand = what a right click with it does ("" = nothing), use = what else it is good for, tip = one line for the tooltip. */
    public enum Kind {
        EMBER("Выпадает, когда чистишь блоки Тьмы, и из Ловушки теней.",
                "",
                "Огонёк ест угольки и растёт. Во время разжигания каждый отданный Ядру уголёк убирает 12 секунд ожидания.",
                "Еда для Огонька, топливо для Ядра и Кузни"),
        LIGHT("Руда Света под землёй. Ещё его даёт Перегонный куб из осколков Тьмы.",
                "",
                "Усиливает Фонарь Света: фонарь в руку, осколки во вторую, ПКМ по Ядру (4 штуки, потом 8). В Мастерской снимает искажение.",
                "Основа светлых вещей, усиливает Фонарь Света у Ядра"),
        DARK("Руда Тьмы и Плакальщицы.",
                "",
                "Заправляет Фонарь Тьмы: фонарь в руку, осколок во вторую, ПКМ (+100 секунд).",
                "Основа тёмных вещей, заправляет Фонарь Тьмы"),
        DUST("Сумеречный тигель. Понемногу даёт и Световой бур, если рядом стоит Теневая мельница.",
                "Снимает " + CLEAN + "% искажения со всего снаряжения сразу, где бы ты ни был.",
                "",
                "ПКМ: снять " + CLEAN + "% искажения со снаряжения"),
        RESIN("Световой бур. Нажимай Shift+ПКМ по буру, пока он не покажет «Светлая смола» (с 3-го разжигания).",
                "Заправляет Фонарь Света на " + CHARGE + " прямо в пути, к Ядру идти не нужно.",
                "",
                "ПКМ: заправить Фонарь Света на " + CHARGE),
        THREAD("Теневая мельница. Нажимай Shift+ПКМ по мельнице, пока она не покажет «Пепельная нить».",
                "Чинит на " + MEND + "% самую побитую вещь из тех, что надеты или лежат во второй руке.",
                "",
                "ПКМ: починить надетое на " + MEND + "%"),
        GLASS("Звёздный сборщик ночью. Ещё лежит в отбитых Цитаделях.",
                "Посмотри сквозь него: тени в " + SIGHT + " блоках видны через стены " + SIGHT_TIME + " секунд. Стекло не тратится, отдых 2 минуты.",
                "",
                "ПКМ: увидеть тени сквозь стены. Не тратится"),
        ECHO("Эхо-резонатор глубоко под землёй. Очень редкий.",
                "Держи ПКМ 3 секунды, и он вернёт тебя к Ядру откуда угодно. Удар сбивает. Кристалл рассыпается.",
                "",
                "Держать ПКМ: вернуться к Ядру. Тратится"),
        LENS("Верстак.",
                "ПКМ по машине: +1 уровень, до 3-го. С каждым уровнем она работает на 40% быстрее.",
                "",
                "ПКМ по машине: +1 уровень (до 3-го)"),
        PRISM("Верстак.",
                "ПКМ по машине 3-го уровня: последний, 4-й уровень. Ещё на 40% быстрее.",
                "",
                "ПКМ по машине 3-го уровня: 4-й уровень");

        public final String from, hand, use, tip;

        Kind(String from, String hand, String use, String tip) {
            this.from = from;
            this.hand = hand;
            this.use = use;
            this.tip = tip;
        }
    }

    public final Kind kind;

    public MaterialItem(Kind kind, Properties p) {
        super(p);
        this.kind = kind;
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal(kind.tip).withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("J: где взять и куда идёт").withStyle(ChatFormatting.DARK_GRAY));
    }

    // ------------------------------------------------------------------ right click

    /** Only from the main hand: a stack kept in the other hand must not be spent by accident. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(s);
        switch (kind) {
            case DUST, RESIN, THREAD, GLASS -> {
                if (!(player instanceof ServerPlayer p)) return InteractionResultHolder.success(s);
                boolean done = switch (kind) {
                    case DUST -> clean(p);
                    case RESIN -> refill(p);
                    case THREAD -> mend(p);
                    default -> look(p);
                };
                if (!done) return InteractionResultHolder.fail(s);
                if (kind != Kind.GLASS && !p.isCreative()) s.shrink(1);
                return InteractionResultHolder.consume(s);
            }
            case ECHO -> {
                if (player instanceof ServerPlayer p && !mayGoHome(p)) return InteractionResultHolder.fail(s);
                player.startUsingItem(hand);
                return InteractionResultHolder.consume(s);
            }
            default -> {
                return InteractionResultHolder.pass(s);
            }
        }
    }

    private static boolean clean(ServerPlayer p) {
        if (Distortion.worst(p) <= 0) {
            say(p, "Снаряжение чистое, пыль не нужна.");
            return false;
        }
        Distortion.cleanAll(p, CLEAN);
        shine(p, ModSounds.BUILD_CLEANSE.get(), 1.2F);
        float left = Distortion.worst(p);
        done(p, left <= 0 ? "Искажение снято." : "Искажение отступило. Осталось не больше " + Math.round(left) + "%.");
        return true;
    }

    private static boolean refill(ServerPlayer p) {
        ItemStack found = ItemStack.EMPTY;
        List<ItemStack> all = new ArrayList<>(p.getInventory().offhand);
        all.addAll(p.getInventory().items);
        for (ItemStack s : all) {
            if (s.getItem() instanceof LightLanternItem && LightLanternItem.charge(s) < LightLanternItem.maxCharge(s)) {
                found = s;
                break;
            }
        }
        if (found.isEmpty()) {
            say(p, "Нет Фонаря Света, которому не хватает света.");
            return false;
        }
        LightLanternItem.setCharge(found, LightLanternItem.charge(found) + CHARGE);
        shine(p, ModSounds.ITEM_RECHARGE.get(), 1.1F);
        done(p, "Фонарь Света: " + LightLanternItem.charge(found) + "/" + LightLanternItem.maxCharge(found) + ".");
        return true;
    }

    private static boolean mend(ServerPlayer p) {
        ItemStack worst = ItemStack.EMPTY;
        List<ItemStack> all = new ArrayList<>(p.getInventory().armor);
        all.addAll(p.getInventory().offhand);
        for (ItemStack s : all) {
            if (!s.isDamaged() || s.getItem() instanceof DarkLanternItem) continue;    // its damage is burnt fuel, not wear
            if (worst.isEmpty() || wear(s) > wear(worst)) worst = s;
        }
        if (worst.isEmpty()) {
            say(p, "Чинить нечего. Надень побитую броню или возьми вещь во вторую руку.");
            return false;
        }
        worst.setDamageValue(Math.max(0, worst.getDamageValue() - Math.max(1, worst.getMaxDamage() * MEND / 100)));
        shine(p, ModSounds.BUILD_FORGE_STRIKE.get(), 1.4F);
        done(p, worst.getHoverName().getString() + ": прочность " + Math.round(100 - wear(worst) * 100) + "%.");
        return true;
    }

    private static float wear(ItemStack s) {
        return s.getDamageValue() / (float) s.getMaxDamage();
    }

    private static boolean look(ServerPlayer p) {
        List<DarkMonster> near = p.serverLevel().getEntitiesOfClass(DarkMonster.class, p.getBoundingBox().inflate(SIGHT), m -> m.isAlive());
        for (DarkMonster m : near) m.addEffect(new MobEffectInstance(MobEffects.GLOWING, SIGHT_TIME * 20, 0, true, false));
        p.getCooldowns().addCooldown(ModItems.STAR_GLASS.get(), SIGHT_REST * 20);
        shine(p, ModSounds.ITEM_RECHARGE.get(), 1.6F);
        done(p, near.isEmpty() ? "За стеклом пусто: теней рядом нет." : "Сквозь стекло видно теней: " + near.size() + ".");
        return true;
    }

    // ------------------------------------------------------------------ the way home (Echo crystal)

    private static boolean mayGoHome(ServerPlayer p) {
        WorldState state = WorldState.get(p.server);
        if (state.corePos == null || p.level() != p.server.overworld() || CoreManager.preludeLocks(p)) {
            say(p, "Кристалл молчит: отсюда Ядро не слышно.");
            return false;
        }
        return !Rescue.isFallen(p.getUUID()) && !Cinema.watching(p);
    }

    @Override
    public int getUseDuration(ItemStack s) {
        return kind == Kind.ECHO ? HOME_TIME : 0;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack s) {
        return kind == Kind.ECHO ? UseAnim.BOW : UseAnim.NONE;
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack s, int left) {
        if (kind != Kind.ECHO || !(user instanceof ServerPlayer p)) return;
        if (p.hurtTime > 0) {
            p.stopUsingItem();
            say(p, "Удар сбил эхо. Кристалл цел.");
            return;
        }
        if (left % 10 == 0) p.serverLevel().sendParticles(ModParticles.LIGHT_MOTE.get(), p.getX(), p.getY() + 1, p.getZ(), 8, 0.4, 0.6, 0.4, 0.02);
        if (left % 20 == 0) p.serverLevel().playSound(null, p.blockPosition(), ModSounds.ITEM_RECHARGE.get(), SoundSource.PLAYERS, 0.6F, 1.8F - left / 100F);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack s, Level level, LivingEntity user) {
        if (kind != Kind.ECHO || !(user instanceof ServerPlayer p) || !mayGoHome(p)) return s;
        BlockPos core = WorldState.get(p.server).corePos;
        Vec3 to = besideCore(p, core);
        if (to == null) {
            say(p, "У Ядра негде встать. Кристалл цел.");
            return s;
        }
        shine(p, ModSounds.ITEM_FLASH.get(), 1.3F);
        if (p.isPassenger()) p.stopRiding();
        float yaw = (float) Math.toDegrees(Math.atan2(-(core.getX() + 0.5 - to.x), core.getZ() + 0.5 - to.z));
        p.teleportTo(p.serverLevel(), to.x, to.y, to.z, yaw, 0F);
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked = true;
        p.fallDistance = 0;
        shine(p, ModSounds.ITEM_FLASH.get(), 1.0F);
        done(p, "Эхо вернуло тебя к Ядру.");
        if (!p.isCreative()) s.shrink(1);
        return s;
    }

    /** A free place on firm ground a few steps from the Core. */
    @Nullable
    private static Vec3 besideCore(ServerPlayer p, BlockPos core) {
        ServerLevel level = p.server.overworld();
        level.getChunkAt(core);
        for (int r = 3; r <= 7; r++) {
            for (int a = 0; a < 16; a++) {
                int x = core.getX() + (int) Math.round(Math.cos(a * Math.PI / 8) * r), z = core.getZ() + (int) Math.round(Math.sin(a * Math.PI / 8) * r);
                for (int dy : new int[]{0, -1, 1, -2, 2, -3, 3}) {
                    BlockPos at = new BlockPos(x, core.getY() + dy, z);
                    if (!level.getBlockState(at.below()).isFaceSturdy(level, at.below(), net.minecraft.core.Direction.UP)) continue;
                    if (!level.getFluidState(at).isEmpty() || !level.getFluidState(at.above()).isEmpty()) continue;
                    Vec3 v = Vec3.atBottomCenterOf(at);
                    if (level.noCollision(new AABB(v.x - 0.3, v.y + 0.01, v.z - 0.3, v.x + 0.3, v.y + 1.8, v.z + 0.3))) return v;
                }
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ helpers

    private static void shine(ServerPlayer p, SoundEvent sound, float pitch) {
        ServerLevel level = p.serverLevel();
        level.playSound(null, p.blockPosition(), sound, SoundSource.PLAYERS, 0.8F, pitch);
        level.sendParticles(ModParticles.LIGHT_MOTE.get(), p.getX(), p.getY() + 1, p.getZ(), 20, 0.4, 0.6, 0.4, 0.03);
        Ambience.fx(level, FxPacket.Kind.LIGHT_RING, p.blockPosition(), 2, 24);
    }

    private static void say(ServerPlayer p, String text) {
        p.displayClientMessage(Component.literal(text).withStyle(ChatFormatting.GRAY), true);
    }

    private static void done(ServerPlayer p, String text) {
        p.displayClientMessage(Component.literal(text).withStyle(ChatFormatting.GOLD), true);
    }

    /** /core admin materials: uses each material once and reports what changed. */
    public static String selfTest(MinecraftServer server) {
        ServerLevel level = server.overworld();
        BlockPos core = WorldState.get(server).corePos;
        if (core == null) return "Materials: no core";
        ServerPlayer p = FakePlayerFactory.getMinecraft(level);
        p.getInventory().clearContent();
        p.moveTo(core.getX() + 0.5, core.getY() + 1, core.getZ() + 4.5, 0, 0);
        ItemStack pick = new ItemStack(Items.DIAMOND_PICKAXE), lamp = new ItemStack(ModItems.LIGHT_LANTERN.get()), mail = new ItemStack(Items.DIAMOND_CHESTPLATE);
        Distortion.set(pick, 90);
        LightLanternItem.setCharge(lamp, 10);
        mail.setDamageValue(200);
        p.getInventory().items.set(5, pick);
        p.getInventory().items.set(6, lamp);
        p.getInventory().armor.set(2, mail);
        int left = 0;
        for (Item i : new Item[]{ModItems.DUSK_DUST.get(), ModItems.LUMEN_RESIN.get(), ModItems.ASH_THREAD.get()}) {
            ItemStack s = new ItemStack(i, 2);
            p.setItemInHand(InteractionHand.MAIN_HAND, s);
            i.use(level, p, InteractionHand.MAIN_HAND);
            left += s.getCount();
        }
        int clean = Math.round(Distortion.get(pick)), light = LightLanternItem.charge(lamp), worn = mail.getDamageValue();
        ItemStack dust = new ItemStack(ModItems.DUSK_DUST.get(), 2);
        Distortion.set(pick, 0);
        p.setItemInHand(InteractionHand.MAIN_HAND, dust);
        dust.getItem().use(level, p, InteractionHand.MAIN_HAND);
        DarkMonster m = ModEntities.WEEPER.get().create(level);
        boolean seen = false;
        ItemStack glass = new ItemStack(ModItems.STAR_GLASS.get());
        if (m != null) {
            m.moveTo(p.getX() + 5, p.getY(), p.getZ(), 0, 0);
            level.addFreshEntity(m);
            p.setItemInHand(InteractionHand.MAIN_HAND, glass);
            glass.getItem().use(level, p, InteractionHand.MAIN_HAND);
            seen = m.hasEffect(MobEffects.GLOWING);
            m.discard();
        }
        Vec3 home = besideCore(p, core);
        p.getInventory().clearContent();
        return "Materials: distortion " + clean + ", light " + light + ", worn " + worn + ", left " + left + ", spared " + dust.getCount()
                + ", seen " + seen + " " + glass.getCount() + ", home " + (home != null && home.distanceTo(Vec3.atCenterOf(core)) < 9);
    }
}
