package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.Config;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.data.Phase;
import com.snowikss.fadedworld.data.PlayerRecord;
import com.snowikss.fadedworld.data.WorldState;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.network.TradeStatePacket;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Barter at the Core: things the light circle always has (stone, coal, iron) for things it may lack (food, saplings, wood, animals).
 * Every offer has a daily stock per player, so it keeps people alive but never replaces a farm. Offers come from the server config.
 */
public final class Trades {
    private static final double RANGE = 8;

    /** give: any of these items counts as payment, the first one is shown. */
    public record Offer(String category, List<Item> give, int giveCount, Item get, int getCount, int perDay, int stage) {
        public String id() {
            return BuiltInRegistries.ITEM.getKey(give.get(0)) + ">" + BuiltInRegistries.ITEM.getKey(get);
        }

        /** Named or enchanted stacks are never taken as payment. */
        public boolean pays(ItemStack s) {
            return !s.isEmpty() && !s.hasTag() && give.contains(s.getItem());
        }

        public int owned(Inventory inv) {
            int n = 0;
            for (ItemStack s : inv.items) if (pays(s)) n += s.getCount();
            return n;
        }
    }

    public static List<Offer> offers() {
        List<Offer> out = new ArrayList<>();
        for (String line : Config.TRADES.get()) {
            Offer o = parse(line);
            if (o == null) FadedWorld.LOGGER.warn("Bad trade entry: {}", line);
            else out.add(o);
        }
        return out;
    }

    private static Offer parse(String line) {
        try {
            String[] p = line.split("\\|");
            List<Item> give = new ArrayList<>();
            for (String id : p[1].split(",")) give.add(item(id));
            Offer o = new Offer(p[0].trim(), give, Integer.parseInt(p[2].trim()), item(p[3]),
                    Integer.parseInt(p[4].trim()), Integer.parseInt(p[5].trim()), Integer.parseInt(p[6].trim()));
            return o.giveCount > 0 && o.getCount > 0 && o.perDay > 0 ? o : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static Item item(String id) {
        Item i = BuiltInRegistries.ITEM.get(new ResourceLocation(id.trim()));
        if (i == Items.AIR) throw new IllegalArgumentException(id);
        return i;
    }

    public static boolean available(WorldState state) {
        return state.phase.ordinal() >= Phase.FIRST_EVENING.ordinal();
    }

    /** The chat button that opens the window. */
    public static MutableComponent link() {
        return Component.literal("[обмен]").withStyle(Style.EMPTY.withColor(ChatFormatting.GREEN)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/core trade"))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("Еда, саженцы, дерево за камень, уголь и железо.\nИли Shift+ПКМ пустой рукой по Ядру"))));
    }

    public static void open(ServerPlayer p) {
        if (ready(p, WorldState.get(p.server))) sync(p, true);
    }

    private static boolean ready(ServerPlayer p, WorldState state) {
        String why = !available(state) ? "Ядро ещё не готово меняться."
                : !CoreManager.nearCore(p, state, RANGE) ? "Подойди к Ядру, чтобы обменяться." : null;
        if (why != null) p.displayClientMessage(Component.literal(why).withStyle(ChatFormatting.GRAY), true);
        return why == null;
    }

    public static void sync(ServerPlayer p, boolean open) {
        WorldState state = WorldState.get(p.server);
        PlayerRecord r = state.player(p.getUUID());
        newDay(r, day(p.server.overworld()));
        List<TradeStatePacket.Row> rows = new ArrayList<>();
        for (Offer o : offers()) rows.add(new TradeStatePacket.Row(o, r.trades.getOrDefault(o.id(), 0)));
        Net.to(p, new TradeStatePacket(rows, state.stage, open));
    }

    /** A player asks for up to `times` exchanges of one offer. */
    public static void request(ServerPlayer p, String id, int times) {
        WorldState state = WorldState.get(p.server);
        if (!ready(p, state)) return;
        PlayerRecord r = state.player(p.getUUID());
        for (Offer o : offers()) {
            if (!o.id().equals(id)) continue;
            int n = exchange(p, r, o, times, state.stage, day(p.server.overworld()));
            if (n > 0) {
                state.setDirty();
                ServerLevel level = p.server.overworld();
                level.playSound(null, state.corePos, ModSounds.CORE_HUM.get(), SoundSource.BLOCKS, 0.6F, 1.5F);
                level.sendParticles(ParticleTypes.FLAME, state.corePos.getX() + 0.5, state.corePos.getY() + 0.9, state.corePos.getZ() + 0.5, 6, 0.25, 0.25, 0.25, 0.02);
            }
            break;
        }
        sync(p, false);
    }

    private static long day(ServerLevel level) {
        return level.getDayTime() / 24000;
    }

    private static void newDay(PlayerRecord r, long day) {
        if (r.tradeDay == day) return;
        r.tradeDay = day;
        r.trades.clear();
    }

    /** Takes the payment, gives the goods (what does not fit falls at the feet). Returns how many exchanges were made. */
    private static int exchange(Player p, PlayerRecord r, Offer o, int times, int stage, long day) {
        newDay(r, day);
        if (stage < o.stage) return 0;
        int used = r.trades.getOrDefault(o.id(), 0);
        int n = Math.min(Math.min(times, o.perDay - used), o.owned(p.getInventory()) / o.giveCount);
        if (n <= 0) return 0;
        int left = n * o.giveCount;
        for (ItemStack s : p.getInventory().items) {
            if (left <= 0) break;
            if (!o.pays(s)) continue;
            int take = Math.min(left, s.getCount());
            s.shrink(take);
            left -= take;
        }
        r.trades.put(o.id(), used + n);
        for (int total = n * o.getCount; total > 0; ) {
            ItemStack out = new ItemStack(o.get);
            out.setCount(Math.min(total, out.getMaxStackSize()));
            total -= out.getCount();
            p.getInventory().add(out);
            if (!out.isEmpty()) p.drop(out, false);
        }
        return n;
    }

    /** For the CI server: every offer is valid, none of them earns sparks out of nothing, payment and daily stock work. */
    public static String selfTest(ServerLevel level) {
        List<Offer> all = offers();
        List<String> bad = new ArrayList<>();
        if (all.size() != Config.TRADES.get().size()) bad.add("broken entries");
        if (all.stream().map(Offer::id).distinct().count() != all.size()) bad.add("same id twice");
        for (Offer o : all) if (sparks(o.get) * o.getCount > sparks(o.give.get(0)) * o.giveCount) bad.add("profit " + o.id());
        Player p = FakePlayerFactory.getMinecraft(level);
        PlayerRecord r = new PlayerRecord(new UUID(0, 1));
        Offer o = all.get(0);
        p.getInventory().clearContent();
        p.getInventory().add(new ItemStack(o.give.get(0), o.giveCount * 2 + 1));
        ItemStack named = new ItemStack(o.give.get(0), 64).setHoverName(Component.literal("x"));
        p.getInventory().add(named);
        int first = exchange(p, r, o, 1, 0, 1), rest = exchange(p, r, o, 99, 0, 1);
        int left = o.owned(p.getInventory()), got = p.getInventory().countItem(o.get);
        for (int i = 0; i < 9; i++) p.getInventory().add(new ItemStack(o.give.get(0), 64));
        int stock = exchange(p, r, o, 99, 0, 1), none = exchange(p, r, o, 1, 0, 1), next = exchange(p, r, o, 1, 0, 2);
        p.getInventory().clearContent();
        boolean ok = first == 1 && rest == 1 && left == 1 && got == o.getCount * 2 && stock == o.perDay - 2 && none == 0 && next == 1;
        return "Trades: " + all.size() + " offers, bad " + bad + ", exchange " + (ok ? "ok" : first + " " + rest + " " + left + " " + got + " " + stock + " " + none + " " + next);
    }

    /** What the Core pays for one item; a log also counts as the charcoal it burns into. */
    private static double sparks(Item item) {
        ItemStack s = new ItemStack(item);
        TaskPool.Entry e = TaskPool.find(s);
        double v = e == null ? 0 : e.value();
        if (s.is(net.minecraft.tags.ItemTags.LOGS_THAT_BURN)) {
            TaskPool.Entry c = TaskPool.find(new ItemStack(Items.CHARCOAL));
            if (c != null) v = Math.max(v, c.value());
        }
        return v;
    }

    private Trades() {}
}
