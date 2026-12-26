package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.DarkMonster;
import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.registry.ModItems;
import com.snowikss.fadedworld.registry.ModParticles;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayerFactory;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * How one fights with the gear of the two sides. Light stands: blows given heat the glaive, blows taken fill the lamp in
 * the breastplate, and both come back as light. Darkness moves: behind the back, one strong blow, gone.
 * Nothing here touches players or peaceful creatures.
 */
public final class ShardArts {
    /** The lamp is full after this much damage; how far it answers. */
    private static final float LAMP_FULL = 14, LAMP_REACH = 4.5F;
    private static final double STEP_REACH = 9, TOLL_REACH = 6.5;
    /** Less than this is a hasty flick, it does not heat the glaive. */
    private static final float FULL_BLOW = 5;
    private static final int MARK_TICKS = 50, DEAF_TICKS = 80;
    /** Creatures with more health than this are too big to lose their enemy or be held for long. */
    private static final float BIG = 60;

    private record Mark(int target, long until) {}
    private record Leap(int heat, long since) {}

    private static final Map<UUID, Mark> MARKS = new HashMap<>();
    private static final Map<UUID, Leap> LEAPS = new HashMap<>();
    private static final Map<UUID, Float> LAMPS = new HashMap<>();
    private static final Map<UUID, Long> DEAF = new HashMap<>();
    /** True while one of the arts itself deals damage: that is no blow of the weapon. */
    private static boolean inArt;

    public static void clear() {
        MARKS.clear();
        LEAPS.clear();
        LAMPS.clear();
        DEAF.clear();
    }

    private static boolean foe(LivingEntity e) {
        return e instanceof Enemy && e.isAlive();
    }

    // ---- blows ------------------------------------------------------------------------------------------------------

    /** Multiplier for a blow of a player; also writes down what the blow does to the weapon. */
    public static float strike(ServerPlayer p, LivingEntity target, boolean direct, float amount) {
        if (inArt || !direct) return 1;
        ItemStack s = p.getMainHandItem();
        long now = p.level().getGameTime();
        float mult = 1;
        if (s.getItem() instanceof DawnGlaiveItem) {
            int heat = DawnGlaiveItem.heat(s, p.level());
            if (foe(target) && amount >= FULL_BLOW && heat < DawnGlaiveItem.MAX_HEAT) {
                DawnGlaiveItem.setHeat(s, p.level(), heat + 1);
                if (heat + 1 == DawnGlaiveItem.MAX_HEAT) p.playNotifySound(ModSounds.ITEM_RECHARGE.get(), SoundSource.PLAYERS, 0.6F, 1.5F);
            } else if (foe(target)) DawnGlaiveItem.setHeat(s, p.level(), heat);
            if (target instanceof DarkMonster) mult *= 1.25F;
        }
        Mark m = MARKS.get(p.getUUID());
        if (m != null) {
            if (m.until < now) MARKS.remove(p.getUUID());
            else if (m.target == target.getId()) {
                MARKS.remove(p.getUUID());
                mult *= 1.6F;
                p.serverLevel().sendParticles(ParticleTypes.REVERSE_PORTAL, target.getX(), target.getY(0.6), target.getZ(), 24, 0.2, 0.3, 0.2, 0.05);
            }
        }
        if (s.getItem() instanceof DarkBladeItem b && b.bell && deaf(target, now)) mult *= 1.35F;
        if (ShardArmorItem.worn(p, ShardArmorItem.Side.DUSK) >= 2 && behind(p, target)) mult *= 1.3F;
        return mult;
    }

    private static boolean deaf(LivingEntity e, long now) {
        Long until = DEAF.get(e.getUUID());
        return until != null && until >= now;
    }

    private static boolean behind(LivingEntity who, LivingEntity target) {
        Vec3 look = Vec3.directionFromRotation(0, target.yBodyRot), to = who.position().subtract(target.position()).multiply(1, 0, 1);
        return to.lengthSqr() > 0.01 && look.dot(to.normalize()) < -0.35;
    }

    /** Multiplier for the damage a player takes. The lamp of Light drinks the blow and, when full, gives it back. */
    public static float suffer(ServerPlayer p, @Nullable LivingEntity from, float amount) {
        int n = ShardArmorItem.worn(p, ShardArmorItem.Side.DAWN);
        if (n < 2 || from == null || from == p || !foe(from)) return 1;
        float lamp = LAMPS.getOrDefault(p.getUUID(), 0F);
        if (lamp >= LAMP_FULL) {
            LAMPS.remove(p.getUUID());
            answer(p, n == 4);
        } else {
            lamp += amount;
            LAMPS.put(p.getUUID(), lamp);
            if (lamp >= LAMP_FULL) p.playNotifySound(ModSounds.ITEM_RECHARGE.get(), SoundSource.PLAYERS, 0.8F, 0.8F);
        }
        return n == 4 && p.isCrouching() ? 0.8F : 1;
    }

    private static void answer(ServerPlayer p, boolean full) {
        burst(p, p.position(), full ? LAMP_REACH + 1 : LAMP_REACH, 6, 1.1);
        if (!full) return;
        for (ServerPlayer o : p.serverLevel().players()) {
            if (o.distanceToSqr(p) < 64) o.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 200, 0, true, false, true));
        }
    }

    public static void killed(ServerPlayer p, LivingEntity dead) {
        DEAF.remove(dead.getUUID());
        if (!(dead instanceof Enemy) || ShardArmorItem.worn(p, ShardArmorItem.Side.DUSK) < 4) return;
        DarkLanternArts.vanish(p, 50);
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 80, 0, true, false, true));
    }

    /** Every second: a full lamp glows, so that its owner and friends know. Old notes are thrown away. */
    public static void everySecond(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (LAMPS.getOrDefault(p.getUUID(), 0F) < LAMP_FULL) continue;
            if (ShardArmorItem.worn(p, ShardArmorItem.Side.DAWN) < 2) LAMPS.remove(p.getUUID());
            else p.serverLevel().sendParticles(ModParticles.LIGHT_MOTE.get(), p.getX(), p.getY() + 1.1, p.getZ(), 5, 0.3, 0.3, 0.3, 0.01);
        }
        if (!DEAF.isEmpty()) {
            long now = server.overworld().getGameTime();
            DEAF.values().removeIf(t -> t < now);
        }
    }

    // ---- light ------------------------------------------------------------------------------------------------------

    private static void lightHit(ServerPlayer p, LivingEntity e, Vec3 from, float damage, double push) {
        inArt = true;
        try {
            if (e instanceof DarkMonster m) m.onLightFlash(p, damage);
            else e.hurt(p.damageSources().playerAttack(p), damage);
        } finally {
            inArt = false;
        }
        Vec3 d = e.position().subtract(from).multiply(1, 0, 1);
        if (d.lengthSqr() < 0.01) d = p.getLookAngle().multiply(1, 0, 1);
        e.knockback(push, -d.x, -d.z);
    }

    private static int burst(ServerPlayer p, Vec3 at, double r, float damage, double push) {
        ServerLevel level = p.serverLevel();
        int n = 0;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(at, r * 2, 5, r * 2), ShardArts::foe)) {
            if (e.distanceToSqr(at) > r * r) continue;
            lightHit(p, e, at, damage, push);
            n++;
        }
        level.playSound(null, BlockPos.containing(at), ModSounds.ITEM_FLASH.get(), SoundSource.PLAYERS, 0.9F, 1.1F);
        Ambience.fx(level, FxPacket.Kind.LIGHT_RING, BlockPos.containing(at), (float) r, 32);
        level.sendParticles(ModParticles.LIGHT_MOTE.get(), at.x, at.y + 0.6, at.z, 40, r / 3, 0.4, r / 3, 0.12);
        return n;
    }

    /** A half circle of light in front, as far as five blocks. */
    public static int sweep(ServerPlayer p, int heat) {
        ServerLevel level = p.serverLevel();
        Vec3 look = Vec3.directionFromRotation(0, p.getYRot());
        double r = 3.6 + heat * 0.3;
        int n = 0;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r, 1.5, r), ShardArts::foe)) {
            Vec3 to = e.position().subtract(p.position()).multiply(1, 0, 1);
            if (to.length() > r + e.getBbWidth() / 2 || to.lengthSqr() > 0.5 && look.dot(to.normalize()) < 0.2 || !p.hasLineOfSight(e)) continue;
            lightHit(p, e, p.position(), 4 + heat * 1.6F, 0.6 + heat * 0.15);
            n++;
        }
        for (int i = -8; i <= 8; i++) {
            Vec3 d = look.yRot((float) Math.toRadians(i * 9.5));
            for (double k = r - 1.1; k <= r; k += 0.55) {
                level.sendParticles(ModParticles.LIGHT_MOTE.get(), p.getX() + d.x * k, p.getY() + 1.0 + i * 0.03, p.getZ() + d.z * k, 1, 0.04, 0.04, 0.04, 0.02);
            }
            if (i % 4 == 0) level.sendParticles(ParticleTypes.SWEEP_ATTACK, p.getX() + d.x * (r - 1.4), p.getY() + 1, p.getZ() + d.z * (r - 1.4), 1, 0, 0, 0, 0);
        }
        level.playSound(null, p.blockPosition(), ModSounds.ITEM_BEAM.get(), SoundSource.PLAYERS, 1.0F, 0.7F);
        p.swing(InteractionHand.MAIN_HAND, true);
        return n;
    }

    /** The wing carries its owner up; the light falls together with them. */
    public static void leap(ServerPlayer p, int heat) {
        Vec3 d = Vec3.directionFromRotation(0, p.getYRot()).scale(0.75);
        p.setDeltaMovement(d.x, 0.85, d.z);
        p.hurtMarked = true;
        LEAPS.put(p.getUUID(), new Leap(heat, p.level().getGameTime()));
        p.serverLevel().sendParticles(ParticleTypes.WHITE_ASH, p.getX(), p.getY() + 0.5, p.getZ(), 40, 0.5, 0.3, 0.5, 0.05);
        p.serverLevel().playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 1.0F, 0.8F);
    }

    /** Every tick while the winged glaive is carried. */
    public static void leapTick(ServerPlayer p) {
        Leap l = LEAPS.get(p.getUUID());
        if (l == null) return;
        long age = p.level().getGameTime() - l.since;
        if (age < 0 || age > 100 || !p.isAlive()) {
            LEAPS.remove(p.getUUID());
            return;
        }
        p.fallDistance = 0;
        if (age % 2 == 0) p.serverLevel().sendParticles(ModParticles.LIGHT_MOTE.get(), p.getX(), p.getY() + 0.3, p.getZ(), 3, 0.3, 0.1, 0.3, 0.01);
        if (age < 6 || !p.onGround() && !p.isInWater()) return;
        LEAPS.remove(p.getUUID());
        burst(p, p.position(), 3.4 + l.heat * 0.35, 5 + l.heat * 1.8F, 0.9);
    }

    // ---- darkness ---------------------------------------------------------------------------------------------------

    /** The enemy the player looks at, near enough to step to. */
    @Nullable
    public static LivingEntity aimed(Player p) {
        Vec3 eye = p.getEyePosition(), way = p.getLookAngle().scale(STEP_REACH);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(p.level(), p, eye, eye.add(way), p.getBoundingBox().expandTowards(way).inflate(1),
                e -> e instanceof LivingEntity l && foe(l), 0.4F);
        return hit != null && hit.getEntity() instanceof LivingEntity e && p.hasLineOfSight(e) ? e : null;
    }

    public static boolean step(ServerPlayer p) {
        LivingEntity e = aimed(p);
        if (e == null || p.isPassenger() || Rescue.isFallen(p.getUUID())) return false;
        Vec3 to = spotBehind(p, e);
        if (to == null) {
            p.displayClientMessage(net.minecraft.network.chat.Component.literal("За его спиной негде встать.").withStyle(net.minecraft.ChatFormatting.DARK_PURPLE), true);
            return false;
        }
        ServerLevel level = p.serverLevel();
        DarkLanternArts.puff(level, p.position());
        Vec3 d = e.position().subtract(to);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        p.teleportTo(level, to.x, to.y, to.z, yaw, 5);
        p.fallDistance = 0;
        DarkLanternArts.puff(level, to);
        level.playSound(null, BlockPos.containing(to), ModSounds.WHISPERER_VANISH.get(), SoundSource.PLAYERS, 0.6F, 1.3F);
        MARKS.put(p.getUUID(), new Mark(e.getId(), level.getGameTime() + MARK_TICKS));
        return true;
    }

    /** Free ground right behind the enemy, else a little to the side of its back. */
    @Nullable
    private static Vec3 spotBehind(ServerPlayer p, LivingEntity e) {
        WorldState state = WorldState.get(p.server);
        double r = e.getBbWidth() / 2 + 1.0;
        for (int turn : new int[]{0, 40, -40, 80, -80}) {
            Vec3 d = Vec3.directionFromRotation(0, e.yBodyRot + 180 + turn).scale(r);
            for (double up : new double[]{0, 1, -1}) {
                Vec3 at = e.position().add(d.x, up, d.z);
                AABB body = p.getBoundingBox().move(at.subtract(p.position())).deflate(0.01);
                if (!p.level().noCollision(p, body) || p.level().noCollision(p, body.move(0, -1.1, 0))) continue;
                if (p.level().containsAnyLiquid(body) || !Border.mayBeAt(state, p, at)) continue;
                return at;
            }
        }
        return null;
    }

    /** A blow on the bell's tongue: everything hostile around goes deaf for some seconds. */
    public static boolean toll(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        long until = level.getGameTime() + DEAF_TICKS;
        for (Mob e : level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(TOLL_REACH, 3, TOLL_REACH), ShardArts::foe)) {
            if (e.distanceToSqr(p) > TOLL_REACH * TOLL_REACH) continue;
            boolean big = e.getMaxHealth() > BIG;
            DEAF.put(e.getUUID(), until);
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, big ? 40 : DEAF_TICKS, big ? 1 : 3, true, false));
            if (big) continue;
            e.getNavigation().stop();
            e.setTarget(null);
            e.setLastHurtByMob(null);
        }
        DarkLanternArts.vanish(p, 30);
        level.playSound(null, p.blockPosition(), ModSounds.BUILD_TOWER_BELL.get(), SoundSource.PLAYERS, 1.0F, 0.55F);
        Ambience.fx(level, FxPacket.Kind.RUMBLE, p.blockPosition(), 0.5F, 16);
        for (int i = 0; i < 48; i++) {
            double a = i * Math.PI / 24;
            for (double r = 2; r <= TOLL_REACH; r += 2.2) {
                level.sendParticles(ModParticles.DARK_WISP.get(), p.getX() + Math.cos(a) * r, p.getY() + 0.15, p.getZ() + Math.sin(a) * r, 1, 0, 0, 0, 0);
            }
        }
        return true;
    }

    // ---- check without a player --------------------------------------------------------------------------------------

    public static String selfTest(MinecraftServer server) {
        ServerLevel level = server.overworld();
        ServerPlayer p = FakePlayerFactory.getMinecraft(level);
        BlockPos core = WorldState.get(server).corePos, g = (core != null ? core : level.getSharedSpawnPos()).atY(200);
        for (BlockPos q : BlockPos.betweenClosed(g.offset(-6, -1, -6), g.offset(6, -1, 6))) level.setBlock(q, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
        ItemStack kept = p.getMainHandItem();
        p.moveTo(g.getX() + 0.5, g.getY(), g.getZ() - 1.5, 0, 0);
        var m = net.minecraft.world.entity.EntityType.HUSK.create(level);
        if (m == null) return "Arms: no enemy";
        m.setNoAi(true);
        m.moveTo(g.getX() + 0.5, g.getY(), g.getZ() + 0.5, 180, 0);
        m.yBodyRot = 180;
        level.addFreshEntity(m);

        ItemStack glaive = new ItemStack(ModItems.DAWN_GLAIVE.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, glaive);
        for (int i = 0; i < 7; i++) strike(p, m, true, 8);
        int heat = DawnGlaiveItem.heat(glaive, level);
        float before = m.getHealth();
        inArt = false;
        int swept = sweep(p, heat);
        boolean hurt = m.getHealth() < before;
        m.moveTo(g.getX() + 0.5, g.getY(), g.getZ() + 0.5, 180, 0);

        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.DARK_BLADE.get()));
        boolean aims = aimed(p) == m;
        Vec3 back = spotBehind(p, m);
        boolean far = back != null && back.z > m.getZ() + 0.5;
        MARKS.put(p.getUUID(), new Mark(m.getId(), level.getGameTime() + 5));
        String marked = String.format(java.util.Locale.ROOT, "%.1f then %.1f", strike(p, m, true, 8), strike(p, m, true, 8));

        ShardArmorItem.Side[] sides = ShardArmorItem.Side.values();
        String[] worn = new String[2];
        for (int k = 0; k < 2; k++) {
            for (var a : ModItems.ARMOR.get(sides[k])) p.setItemSlot(((ShardArmorItem) a.get()).getEquipmentSlot(), new ItemStack(a.get()));
            worn[k] = ShardArmorItem.worn(p, sides[k]) + "";
            if (k == 0) {
                LAMPS.remove(p.getUUID());
                m.setHealth(20);
                m.invulnerableTime = 0;
                suffer(p, m, 9);
                suffer(p, m, 9);
                float h = m.getHealth();
                suffer(p, m, 1);
                worn[0] += " " + (h == 20 && m.getHealth() < 20) + " " + LAMPS.containsKey(p.getUUID());
            } else {
                m.yBodyRot = 0;
                worn[1] += String.format(java.util.Locale.ROOT, " %.1f", strike(p, m, true, 8));
            }
        }
        toll(p);
        boolean deaf = deaf(m, level.getGameTime());
        m.discard();

        // the Forge: enough shards, then too few
        p.getInventory().clearContent();
        ItemStack helmet = new ItemStack(net.minecraft.world.item.Items.DIAMOND_HELMET);
        helmet.enchant(net.minecraft.world.item.enchantment.Enchantments.UNBREAKING, 2);
        p.setItemInHand(InteractionHand.MAIN_HAND, helmet);
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.DARK_SHARD.get(), 3));
        p.getInventory().add(new ItemStack(ModItems.SMOLDERING_EMBER.get(), 8));
        ShardForge.use(p, level, g, helmet);
        ItemStack made = p.getMainHandItem();
        String forged = made.getItem() + " " + made.getEnchantmentLevel(net.minecraft.world.item.enchantment.Enchantments.UNBREAKING) + " left " + p.getOffhandItem().getCount();
        ItemStack chest = new ItemStack(net.minecraft.world.item.Items.DIAMOND_CHESTPLATE);
        p.setItemInHand(InteractionHand.MAIN_HAND, chest);
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.DARK_SHARD.get(), 2));
        ShardForge.use(p, level, g, chest);
        boolean refused = p.getMainHandItem() == chest && p.getOffhandItem().getCount() == 2;

        p.getInventory().clearContent();
        for (EquipmentSlot s : EquipmentSlot.values()) if (s.isArmor()) p.setItemSlot(s, ItemStack.EMPTY);
        p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        p.setItemInHand(InteractionHand.MAIN_HAND, kept);
        p.removeAllEffects();
        clear();
        for (BlockPos q : BlockPos.betweenClosed(g.offset(-6, -1, -6), g.offset(6, -1, 6))) level.removeBlock(q, false);
        return "Arms: heat " + heat + ", swept " + swept + " " + hurt + ", aims " + aims + ", behind " + far + ", marked " + marked + ", dawn " + worn[0]
                + ", dusk " + worn[1] + ", deaf " + deaf + ", forged " + forged + ", refused " + refused;
    }

    private ShardArts() {}
}
