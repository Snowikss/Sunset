package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.data.PlayerRecord;
import com.snowikss.fadedworld.data.WorldState;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Gear distortion: tools, weapons and armor slowly warp while their owner is beyond the light; what lies in the bag
 * and on the belt warps at half the pace, what lies in the scout's pack does not (Packs).
 * Distorted tools dig slower, weapons hit weaker, armor lets more damage through. Nothing breaks or vanishes:
 * standing by the Core cleans gear over time, the Cleansing Workshop does it at once for Light shards.
 */
public final class Distortion {
    public static final String TAG = "fw_distortion";
    /** A seam of the Mender: so much distortion it still takes upon itself. */
    public static final String STITCH = "fw_stitch";
    private static int counter;
    /**
     * Distortion owed to the item in the main hand while its owner is digging. Any change of the held tool's data
     * makes the client restart the block it is breaking, so the main hand is only written once digging has paused.
     */
    private static final java.util.Map<java.util.UUID, Float> OWED = new java.util.HashMap<>();
    private static final java.util.Map<java.util.UUID, Long> LAST_DIG = new java.util.HashMap<>();
    private static final int DIG_QUIET = 10 * 20;
    private static final float IN_BAG = 0.5F;

    /** Called when the player starts or keeps hitting a block. */
    public static void onDig(Player p) {
        LAST_DIG.put(p.getUUID(), p.level().getGameTime());
    }

    private static boolean digging(Player p) {
        Long t = LAST_DIG.get(p.getUUID());
        return t != null && p.level().getGameTime() - t < DIG_QUIET;
    }

    /** Lanterns and whatever the Forge made of Light or Darkness: the Darkness cannot twist them. */
    private static boolean immune(ItemStack s) {
        return s.getItem() instanceof DarkBladeItem || s.getItem() instanceof DawnGlaiveItem || s.getItem() instanceof ShardArmorItem
                || s.getItem() instanceof LightLanternItem || s.getItem() instanceof DarkLanternItem;
    }

    public static float get(ItemStack s) {
        return s.hasTag() && !immune(s) ? s.getTag().getFloat(TAG) : 0F;
    }

    public static void set(ItemStack s, float v) {
        v = Math.max(0F, Math.min(100F, v));
        if (v <= 0.01F) {
            if (s.hasTag()) s.getTag().remove(TAG);
        } else {
            s.getOrCreateTag().putFloat(TAG, v);
        }
    }

    public static boolean warpable(ItemStack s) {
        return !s.isEmpty() && s.isDamageableItem() && !immune(s);
    }

    public static void everySecond(MinecraftServer server, WorldState state) {
        if (state.corePos == null) return;
        counter++;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isCreative() || p.isSpectator()) continue;
            PlayerRecord r = state.player(p.getUUID());
            double d = Border.distToCenter(state, p);
            if (d > state.radius && p.hasEffect(com.snowikss.fadedworld.registry.ModEffects.UNTWISTED.get())) continue;
            if (d > state.radius && !Passage.allows(p.position()) && !Quiet.allows(state, p.position())) {
                // ~1% per 5 s, faster with a stronger Darkness.
                float add = 0.2F * (1 + DarknessGrowth.stage(state) * 0.25F);
                add *= (float) Rays.less(r, "distort", 0.2);
                add *= Callings.twist(p);
                int ward = Companions.wispSkill(r, "ward");
                if (ward > 0) add *= 1 - WispTree.wardPercent(ward) / 100F;
                warp(p, add);
            } else if (d < 8 && counter % 2 == 0) {
                cleanAll(p, Rays.has(r, "k4") ? 3F : 1F);
            }
            if (d <= state.radius && !digging(p)) {
                Float owed = OWED.remove(p.getUUID());
                if (owed != null) grow(p, p.getMainHandItem(), owed);
            }
        }
    }

    /** One step of the Darkness over everything the player carries outside the pack. */
    static void warp(ServerPlayer p, float add) {
        ItemStack held = p.getMainHandItem();
        if (digging(p)) OWED.merge(p.getUUID(), add, Float::sum);
        else {
            Float owed = OWED.remove(p.getUUID());
            grow(p, held, add + (owed == null ? 0F : owed));
        }
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.OFFHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            grow(p, p.getItemBySlot(slot), add);
        }
        for (ItemStack s : p.getInventory().items) if (s != held) grow(p, s, add * IN_BAG);
    }

    private static void grow(ServerPlayer p, ItemStack s, float add) {
        if (!warpable(s)) return;
        if (s.hasTag() && s.getTag().contains(STITCH)) {
            float left = s.getTag().getFloat(STITCH) - add;
            if (left > 0) {
                s.getTag().putFloat(STITCH, left);
                return;
            }
            s.getTag().remove(STITCH);
            add = -left;
            p.displayClientMessage(Component.literal(s.getHoverName().getString() + ": шов лопнул, но своё он отслужил.").withStyle(ChatFormatting.GOLD), true);
        }
        float before = get(s);
        float after = Math.min(100F, before + add);
        set(s, after);
        if (before < 50 && after >= 50 || before < 90 && after >= 90) {
            p.displayClientMessage(Component.literal(s.getHoverName().getString() + " искажается: " + Math.round(after) + "%. Очисти у Ядра или Сумеречной пылью.")
                    .withStyle(ChatFormatting.DARK_PURPLE), true);
        }
    }

    public static void cleanAll(Player p, float amount) {
        ItemStack held = p.getMainHandItem();
        boolean busy = digging(p);
        for (ItemStack s : p.getInventory().items) if (get(s) > 0 && !(busy && s == held)) set(s, get(s) - amount);
        for (ItemStack s : p.getInventory().armor) if (get(s) > 0) set(s, get(s) - amount);
        for (ItemStack s : p.getInventory().offhand) if (get(s) > 0) set(s, get(s) - amount);
        Packs.clean(p, amount);
    }

    /** The strongest distortion among everything the player carries. */
    public static float worst(Player p) {
        float v = Packs.worst(p);
        for (ItemStack s : p.getInventory().items) v = Math.max(v, get(s));
        for (ItemStack s : p.getInventory().armor) v = Math.max(v, get(s));
        for (ItemStack s : p.getInventory().offhand) v = Math.max(v, get(s));
        return v;
    }

    /** Multiplier for dig speed and outgoing damage of the main-hand item. */
    public static float toolFactor(Player p) {
        return 1F - get(p.getMainHandItem()) / 100F * 0.5F;
    }

    /** Multiplier for incoming damage from the average distortion of worn armor. */
    public static float armorFactor(Player p) {
        float sum = 0;
        int n = 0;
        for (ItemStack s : p.getInventory().armor) {
            if (s.isEmpty()) continue;
            sum += get(s);
            n++;
        }
        return n == 0 ? 1F : 1F + (sum / n) / 100F * 0.4F;
    }

    private Distortion() {}
}
