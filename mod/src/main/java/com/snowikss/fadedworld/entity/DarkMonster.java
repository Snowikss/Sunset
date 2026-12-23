package com.snowikss.fadedworld.entity;

import com.snowikss.fadedworld.game.LightItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.UUID;

/** Base for all creatures of Darkness. */
public abstract class DarkMonster extends Monster {
    private static final UUID STAGE_HEALTH = UUID.fromString("6c0a3f1e-7b51-4f0e-9a2c-5d1e3a7f9b10");

    protected DarkMonster(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 5;
    }

    /** Darkness grows: its creatures get tougher with each stage. */
    public void applyDarknessStage(int stage) {
        AttributeInstance hp = getAttribute(Attributes.MAX_HEALTH);
        boolean thick = level() instanceof net.minecraft.server.level.ServerLevel sl
                && com.snowikss.fadedworld.game.DarknessMind.knows(com.snowikss.fadedworld.data.WorldState.get(sl.getServer()), "blade");
        double bonus = 0.15 * Math.max(0, stage - 1) + (thick ? 0.25 : 0);
        if (hp != null && bonus > 0) {
            hp.removeModifier(STAGE_HEALTH);
            hp.addPermanentModifier(new AttributeModifier(STAGE_HEALTH, "darkness stage", bonus, AttributeModifier.Operation.MULTIPLY_TOTAL));
            setHealth(getMaxHealth());
        }
    }

    public abstract void onLightBeam(ServerPlayer source, float damage);

    public abstract void onLightFlash(ServerPlayer source, float damage);

    /** A Darkness lantern hides its holder: shadows notice them only within ~4 blocks. */
    @Override
    public boolean canAttack(LivingEntity target) {
        if (target instanceof Player p && LightItems.holdingDarkLantern(p) && distanceToSqr(p) > 4.5 * 4.5) return false;
        if (target instanceof ServerPlayer p && com.snowikss.fadedworld.game.DarkLanternArts.hidden(p)) return false;
        if (target instanceof ServerPlayer p && com.snowikss.fadedworld.game.Quiet.hides(p, position())) return false;
        return super.canAttack(target);
    }

    @Override
    public boolean removeWhenFarAway(double dist) {
        return true;
    }

    protected boolean isLookedAtBy(Player p, double maxDist, double minDot) {
        if (p.isSpectator() || distanceToSqr(p) > maxDist * maxDist) return false;
        var look = p.getViewVector(1.0F).normalize();
        var to = position().add(0, getBbHeight() * 0.6, 0).subtract(p.getEyePosition()).normalize();
        return look.dot(to) > minDot && p.hasLineOfSight(this);
    }
}
