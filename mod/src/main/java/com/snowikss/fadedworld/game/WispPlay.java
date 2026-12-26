package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.client.model.WispFace;
import com.snowikss.fadedworld.data.PlayerRecord;
import com.snowikss.fadedworld.entity.EmberWisp;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;

/** What the small light does with things held out to it. None of it is told anywhere: it is there to be found. */
final class WispPlay {
    /** @return whether it knew what to do with the thing */
    static boolean offer(ServerPlayer p, PlayerRecord r, EmberWisp w, ItemStack s) {
        if (s.isEmpty()) return false;
        ServerLevel l = p.serverLevel();
        if (s.is(Items.STICK)) {
            s.shrink(1);
            give(p, new ItemStack(Items.TORCH));
            return react(p, r, w, "stick", WispFace.PROUD, 1.5F, ParticleTypes.FLAME, SoundEvents.FLINTANDSTEEL_USE, "Огонёк лизнул палку, и она занялась. Держи факел.");
        }
        if (s.is(Items.SNOWBALL)) {
            s.shrink(1);
            return react(p, r, w, "snow", WispFace.PROUD, 1.2F, ParticleTypes.CLOUD, SoundEvents.FIRE_EXTINGUISH, "Снежок зашипел и пропал. Огонёк собой доволен.");
        }
        if (s.is(Items.WATER_BUCKET) || s.is(Items.POTION)) {
            WispMoods.dodge(w);
            return react(p, r, w, "", WispFace.FRIGHT, 0.7F, ParticleTypes.SMOKE, null, "Огонёк шарахнулся. Только не это.");
        }
        if (s.is(Items.FEATHER)) {
            w.loopTicks = 30;
            return react(p, r, w, "feather", WispFace.JOY, 1.9F, ParticleTypes.SMALL_FLAME, null, "Огоньку щекотно, искры так и сыплются.");
        }
        if (s.is(Items.GUNPOWDER)) {
            s.shrink(1);
            l.sendParticles(ParticleTypes.EXPLOSION, w.getX(), w.getY() + 0.3, w.getZ(), 1, 0, 0, 0, 0);
            return react(p, r, w, "powder", WispFace.FRIGHT, 1.3F, ParticleTypes.FIREWORK, SoundEvents.FIREWORK_ROCKET_BLAST, "Огонёк хрустнул порохом и громко икнул.");
        }
        if (s.is(ItemTags.FLOWERS)) {
            return react(p, r, w, "flower", WispFace.JOY, 1.4F, ParticleTypes.HAPPY_VILLAGER, null, "Огонёк понюхал цветок издалека, чтобы не подпалить.");
        }
        // Raw food: a campfire of one's own, if it is not too tired.
        SimpleContainer pan = new SimpleContainer(s.copyWithCount(1));
        var recipe = l.getRecipeManager().getRecipeFor(RecipeType.CAMPFIRE_COOKING, pan, l);
        if (recipe.isEmpty()) return false;
        if (r.wispTired > 95) return react(p, r, w, "", WispFace.BORED, 0.7F, ParticleTypes.SMOKE, null, "Огонёк еле тлеет, жарить пока нечем.");
        ItemStack done = recipe.get().assemble(pan, l.registryAccess());
        s.shrink(1);
        r.wispTired += 3;
        give(p, done);
        return react(p, r, w, "cook", WispFace.PROUD, 1.4F, ParticleTypes.CAMPFIRE_COSY_SMOKE, SoundEvents.CAMPFIRE_CRACKLE, "Огонёк поджарил с одного боку, потом с другого. Готово.");
    }

    private static boolean react(ServerPlayer p, PlayerRecord r, EmberWisp w, String game, int feeling, float voice, ParticleOptions dust, SoundEvent sound, String text) {
        ServerLevel l = p.serverLevel();
        w.chirp(voice);
        WispMoods.moment(w, feeling, 40);
        l.sendParticles(dust, w.getX(), w.getY() + 0.35, w.getZ(), dust == ParticleTypes.CAMPFIRE_COSY_SMOKE ? 2 : 10, 0.12, 0.1, 0.12, 0.02);
        if (sound != null) l.playSound(null, w.blockPosition(), sound, SoundSource.NEUTRAL, 0.5F, 1.4F);
        p.displayClientMessage(Component.literal(text).withStyle(ChatFormatting.GOLD), true);
        if (!game.isEmpty()) Companions.played(p, r, w, game);
        return true;
    }

    private static void give(ServerPlayer p, ItemStack s) {
        if (!p.getInventory().add(s)) p.drop(s, false);
    }

    private WispPlay() {}
}
