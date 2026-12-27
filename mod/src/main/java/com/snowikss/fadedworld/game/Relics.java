package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.registry.ModSounds;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.entity.DarkMonster;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

import java.util.Random;
import java.util.UUID;

/** Relics: up to 3 personal slots. Right-click a relic to attach it, /core relics to see or take them off. Upgraded in the Ember Forge. */
public final class Relics {
    public static final int SLOTS = 3;
    public static final int MAX_LEVEL = 3;
    private static final String KEY = "fadedworld_relics";
    private static final UUID HEART_ID = UUID.fromString("5b0c7c39-8f0e-4c55-9a5e-2f7d61c0a8e1");

    public enum Kind {
        WARM_HEART("Тёплое сердце", "+2 к здоровью за уровень"),
        DUSK_EYE("Око сумерек", "За краем света видно в темноте, а тени рядом подсвечены (6 + 4 бл. за уровень)"),
        DAWN_SHARD("Осколок рассвета", "+12% урона по врагам за уровень"),
        ASH_FEATHER("Пепельное перо", "Быстрее шаг за пределами безопасной зоны (на 3-м уровне ещё быстрее)");

        public final String title, effect;

        /** What it gives at this level, in numbers. */
        public String at(int lvl) {
            return switch (this) {
                case WARM_HEART -> "+" + 2 * lvl + " к здоровью";
                case DUSK_EYE -> "За краем света видно в темноте, а тени подсвечены на " + (6 + 4 * lvl) + " бл.";
                case DAWN_SHARD -> "+" + 12 * lvl + "% урона по врагам";
                case ASH_FEATHER -> lvl >= MAX_LEVEL ? "Намного быстрее шаг за пределами безопасной зоны" : "Быстрее шаг за пределами безопасной зоны";
            };
        }

        Kind(String title, String effect) {
            this.title = title;
            this.effect = effect;
        }
    }

    public static int level(ItemStack stack) {
        return stack.hasTag() ? Math.max(1, Math.min(MAX_LEVEL, stack.getTag().getInt("lvl"))) : 1;
    }

    public static void setLevel(ItemStack stack, int lvl) {
        stack.getOrCreateTag().putInt("lvl", lvl);
    }

    public static ItemStack randomRelic(Random rnd) {
        return switch (rnd.nextInt(4)) {
            case 0 -> new ItemStack(ModItems.RELIC_WARM_HEART.get());
            case 1 -> new ItemStack(ModItems.RELIC_DUSK_EYE.get());
            case 2 -> new ItemStack(ModItems.RELIC_DAWN_SHARD.get());
            default -> new ItemStack(ModItems.RELIC_ASH_FEATHER.get());
        };
    }

    private static ListTag list(Player p) {
        CompoundTag pd = p.getPersistentData();
        if (!pd.contains(Player.PERSISTED_NBT_TAG)) pd.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        CompoundTag root = pd.getCompound(Player.PERSISTED_NBT_TAG);
        if (!root.contains(KEY)) root.put(KEY, new ListTag());
        return root.getList(KEY, Tag.TAG_COMPOUND);
    }

    public static int level(Player p, Kind kind) {
        ListTag l = list(p);
        for (int i = 0; i < l.size(); i++) {
            CompoundTag t = l.getCompound(i);
            if (kind.name().equals(t.getString("id"))) return t.getInt("lvl");
        }
        return 0;
    }

    /** Right-click with a relic. */
    public static void attach(ServerPlayer p, ItemStack stack, Kind kind) {
        ListTag l = list(p);
        int worn = level(p, kind);
        if (worn > 0 && level(stack) > worn) {
            // the better one takes the place of the worn one, which goes back into the bag
            for (int i = 0; i < l.size(); i++) if (kind.name().equals(l.getCompound(i).getString("id"))) l.getCompound(i).putInt("lvl", level(stack));
            stack.shrink(1);
            ItemStack old = new ItemStack(item(kind));
            setLevel(old, worn);
            if (!p.getInventory().add(old)) p.drop(old, false);
            p.playNotifySound(ModSounds.ITEM_RELIC.get(), net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 1.0F);
            p.displayClientMessage(Component.literal(kind.title + ": " + kind.at(level(p, kind)) + ".").withStyle(ChatFormatting.GOLD), true);
            apply(p);
            return;
        }
        if (worn > 0) {
            p.displayClientMessage(Component.literal("Такая реликвия уже на тебе.").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        if (l.size() >= SLOTS) {
            p.displayClientMessage(Component.literal("Все " + SLOTS + " слота заняты. Сними одну: /core relics").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        CompoundTag t = new CompoundTag();
        t.putString("id", kind.name());
        t.putInt("lvl", level(stack));
        l.add(t);
        stack.shrink(1);
        p.playNotifySound(ModSounds.ITEM_RELIC.get(), net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 1.0F);
        p.displayClientMessage(Component.literal(kind.title + " теперь с тобой (" + l.size() + "/" + SLOTS + "): " + kind.at(level(p, kind)) + ".").withStyle(ChatFormatting.GOLD), true);
        apply(p);
    }

    public static void show(ServerPlayer p) {
        ListTag l = list(p);
        p.sendSystemMessage(Component.literal("— Реликвии (" + l.size() + "/" + SLOTS + ") —").withStyle(ChatFormatting.GOLD));
        if (l.isEmpty()) {
            p.sendSystemMessage(Component.literal("Пусто. Реликвии находят в руинах и у Ключей Ядра. ПКМ реликвией, чтобы надеть.").withStyle(ChatFormatting.GRAY));
        }
        for (int i = 0; i < l.size(); i++) {
            CompoundTag t = l.getCompound(i);
            Kind k = kind(t.getString("id"));
            if (k == null) continue;
            p.sendSystemMessage(Component.literal(k.title + " " + "I".repeat(Math.max(1, t.getInt("lvl"))) + " · " + k.at(Math.max(1, t.getInt("lvl"))) + " ")
                    .withStyle(ChatFormatting.YELLOW)
                    .append(Component.literal("[снять]").setStyle(Style.EMPTY.withColor(ChatFormatting.AQUA)
                            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/core relics take " + i))
                            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("Вернуть в инвентарь"))))));
        }
    }

    public static void take(ServerPlayer p, int index) {
        take(p, index, true);
    }

    /** Worn relics as "KIND:level", for the Keeper's inventory screen. */
    public static java.util.List<String> worn(Player p) {
        java.util.List<String> out = new java.util.ArrayList<>();
        ListTag l = list(p);
        for (int i = 0; i < l.size(); i++) out.add(l.getCompound(i).getString("id") + ":" + Math.max(1, l.getCompound(i).getInt("lvl")));
        return out;
    }

    public static void take(ServerPlayer p, int index, boolean chat) {
        ListTag l = list(p);
        if (index < 0 || index >= l.size()) return;
        CompoundTag t = l.getCompound(index);
        Kind k = kind(t.getString("id"));
        l.remove(index);
        if (k != null) {
            ItemStack s = new ItemStack(item(k));
            setLevel(s, Math.max(1, t.getInt("lvl")));
            if (!p.getInventory().add(s)) p.drop(s, false);
        }
        apply(p);
        if (chat) show(p);
    }

    public static Kind kind(String id) {
        try {
            return Kind.valueOf(id);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static net.minecraft.world.item.Item item(Kind k) {
        return switch (k) {
            case WARM_HEART -> ModItems.RELIC_WARM_HEART.get();
            case DUSK_EYE -> ModItems.RELIC_DUSK_EYE.get();
            case DAWN_SHARD -> ModItems.RELIC_DAWN_SHARD.get();
            case ASH_FEATHER -> ModItems.RELIC_ASH_FEATHER.get();
        };
    }

    private static void apply(ServerPlayer p) {
        AttributeInstance hp = p.getAttribute(Attributes.MAX_HEALTH);
        if (hp == null) return;
        int lvl = level(p, Kind.WARM_HEART);
        AttributeModifier cur = hp.getModifier(HEART_ID);
        double want = 2.0 * lvl;
        if (cur != null && cur.getAmount() == want) return;
        if (cur != null) hp.removeModifier(HEART_ID);
        if (lvl > 0) hp.addPermanentModifier(new AttributeModifier(HEART_ID, "fadedworld warm heart", want, AttributeModifier.Operation.ADDITION));
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }

    public static void everySecond(MinecraftServer server, WorldState state) {
        if (state.corePos == null) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            apply(p);
            double d = Border.distToCenter(state, p);
            int eye = level(p, Kind.DUSK_EYE);
            if (eye > 0 && d > state.radius - 1) {
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 260, 0, true, false));
                double r = 6 + 4 * eye;
                for (DarkMonster m : p.serverLevel().getEntitiesOfClass(DarkMonster.class, new AABB(p.blockPosition()).inflate(r))) {
                    m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 30, 0, true, false));
                }
            }
            int feather = level(p, Kind.ASH_FEATHER);
            if (feather > 0 && d > CoreManager.safeRadius(state, state.radius)) {
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 30, feather >= 3 ? 1 : 0, true, false));
            }
        }
    }

    /** Damage multiplier against everything hostile. */
    public static float damageBonus(Player p) {
        return 1.0F + 0.12F * level(p, Kind.DAWN_SHARD);
    }

    private Relics() {}
}
