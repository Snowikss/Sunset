package com.snowikss.fadedworld.act1;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/** The bow of dusk: no arrows are carried, it draws one out of the shade. Only in act 1. */
public class DuskBow extends Item {
    static final String MARK = "fadedworld_dusk";

    public DuskBow(Properties p) {
        super(p);
    }

    /** How far it is drawn, 0 to 1. */
    public static float pull(int ticks) {
        float k = ticks / 22F;
        return Math.min(1, (k * k + k * 2) / 3);
    }

    @Override
    public int getUseDuration(ItemStack s) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack s) {
        return UseAnim.BOW;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        if (!Act1.isHere(level)) return InteractionResultHolder.fail(p.getItemInHand(hand));
        p.startUsingItem(hand);
        return InteractionResultHolder.consume(p.getItemInHand(hand));
    }

    @Override
    public void releaseUsing(ItemStack s, Level level, LivingEntity who, int left) {
        float pull = pull(getUseDuration(s) - left);
        if (pull < 0.25F || !(who instanceof ServerPlayer p) || !Giant.draws(p)) return;
        Arrow a = new Arrow(level, p);
        a.shootFromRotation(p, p.getXRot(), p.getYRot(), 0, pull * 2.8F, 0.4F);
        a.pickup = AbstractArrow.Pickup.DISALLOWED;
        a.setBaseDamage(0);
        a.addTag(MARK);
        a.setNoGravity(pull >= 1);
        level.addFreshEntity(a);
        Foes.flies(a, pull);
        level.playSound(null, p.blockPosition(), SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 0.8F, 0.7F + pull * 0.3F);
    }
}
