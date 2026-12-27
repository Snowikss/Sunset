package com.snowikss.fadedworld.client;

import com.snowikss.fadedworld.game.WispTree;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.network.WispActionPacket;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** What to ask of the small light: pictures in a row on a plate of their own. Click one or press its number. Key C, or crouch + right click on the light. */
public class WispMenuScreen extends Screen {
    private record Order(String id, String title, String hint, String needs, String locked) {}

    private static final String FETCH = "Нужно умение «Гостинец»";
    private static final Order[] ORDERS = {
            new Order("find", "Найди руду", "Покажет дорогу к ближайшей руде", "ore", "Нужно умение «Нюх на руду»"),
            new Order("wood", "Принеси дерево", "Срубит дикое дерево и посадит новое", "fetch", FETCH),
            new Order("mine", "Принеси руду", "Добудет руду рядом и принесёт тебе", "fetch", FETCH),
            new Order("crop", "Собери урожай", "Снимет только спелое и посеет снова", "fetch", FETCH),
            new Order("home", "Дорога домой", "Покажет, в какой стороне Ядро. Ещё быстрее: клавиша B", "home", "Нужно умение «Дорога домой»"),
            new Order("follow", "За мной", "Бросит все дела и вернётся к тебе", "", "")};
    private static final int H = 188;
    /** Pictures and names of WispTree.ORES. */
    private static final ItemStack[] ORE_ITEMS = {new ItemStack(Items.COAL), new ItemStack(Items.RAW_COPPER), new ItemStack(Items.RAW_IRON), new ItemStack(Items.RAW_GOLD), new ItemStack(Items.REDSTONE),
            new ItemStack(Items.LAPIS_LAZULI), new ItemStack(Items.DIAMOND), new ItemStack(Items.EMERALD), new ItemStack(ModItems.DARK_SHARD.get())};
    private static final String[] ORE_NAMES = {"Уголь", "Медь", "Железо", "Золото", "Редстоун", "Лазурит", "Алмазы", "Изумруды", "Осколки и прочее"};
    private int age;

    public WispMenuScreen() {
        super(Component.literal("Огонёк"));
    }

    private int plateW() {
        return Math.min(width - 8, 420);
    }

    private int top() {
        return (height - H) / 2;
    }

    private int step() {
        return (plateW() - 20) / ORDERS.length;
    }

    private int pic() {
        return Math.min(54, step() - 6);
    }

    private int x(int i) {
        return width / 2 + Math.round((i - (ORDERS.length - 1) / 2F) * step());
    }

    private int row() {
        return top() + 58;
    }

    private static boolean seeks() {
        return ClientState.wispNodes.contains("ore") || ClientState.wispNodes.contains("fetch");
    }

    private int oreX(int i) {
        return width / 2 + 24 + (i - ORE_ITEMS.length / 2) * 21;
    }

    private int oreY() {
        return top() + H - 46;
    }

    private int oreAt(double mx, double my) {
        if (seeks() && Math.abs(my - oreY()) <= 10) for (int i = 0; i < ORE_ITEMS.length; i++) if (Math.abs(mx - oreX(i)) <= 10) return i;
        return -1;
    }

    /** What to look for: a row of ores, each can be put out with a click. */
    private void ores(GuiGraphics g, int over) {
        g.drawString(font, "Искать:", oreX(0) - 16 - font.width("Искать:"), oreY() - 4, 0xFFCFC4B0, false);
        for (int i = 0; i < ORE_ITEMS.length; i++) {
            boolean on = ClientState.wispOres.contains(WispTree.ORES.get(i));
            int x = oreX(i), y = oreY();
            g.fill(x - 10, y - 10, x + 10, y + 10, i == over ? 0xFFFFE0A0 : on ? 0xFFB98440 : 0xFF3A3440);
            g.fill(x - 9, y - 9, x + 9, y + 9, on ? 0xFF38281C : 0xFF141018);
            g.renderItem(ORE_ITEMS[i], x - 8, y - 8);
            if (on) continue;
            // Asleep: the picture sinks into the dark.
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            g.fill(x - 9, y - 9, x + 9, y + 9, 0xB4141018);
            g.pose().popPose();
        }
    }

    @Override
    protected void init() {
        addRenderableWidget(new UiTheme.FadedButton(width / 2 - 50, top() + H - 24, 100, 14, Component.literal("Древо умений (U)"),
                b -> Net.CHANNEL.sendToServer(new WispActionPacket("open", ""))));
        if (ClientState.echo > 0) {
            addRenderableWidget(new UiTheme.FadedButton(width / 2 - 184, top() + H - 24, 128, 14, Component.literal(ClientState.echo == 1 ? "Прогнать Отражение" : "Позвать Отражение"), b -> {
                Net.CHANNEL.sendToServer(new WispActionPacket("echo", ""));
                onClose();
            }));
        }
        // Only two of the key skills are asked for, the others work by themselves.
        WispTree.Skill key = WispTree.tree(ClientState.wispKind).key();
        if (key != null && (key.id().equals("k_light") || key.id().equals("k_keeper"))) {
            addRenderableWidget(new UiTheme.FadedButton(width / 2 + 56, top() + H - 24, 128, 14, Component.literal(key.title() + " (" + ClientEvents.WISP_SKILL_KEY.getTranslatedKeyMessage().getString() + ")"), b -> {
                Net.CHANNEL.sendToServer(new WispActionPacket("key", ""));
                onClose();
            }));
        }
    }

    @Override
    public void tick() {
        age++;
    }

    private static boolean open(Order o) {
        return o.needs.isEmpty() || ClientState.wispNodes.contains(o.needs);
    }

    private int at(double mx, double my) {
        for (int i = 0; i < ORDERS.length; i++) if (Math.abs(mx - x(i)) <= step() / 2.0 && my > row() - pic() / 2.0 - 2 && my < row() + pic() / 2.0 + 24) return i;
        return -1;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, 0x70080610);
        WispArt.panel(g, (width - plateW()) / 2, top(), plateW(), H);
        float pulse = 0.5F + 0.5F * Mth.sin((age + pt) * 0.15F);
        int hover = at(mx, my), y = row();
        // How much strength it has for errands.
        int bw = 46, x1 = (width + plateW()) / 2 - 16, y1 = top() + 17, on1 = Math.round(bw * ClientState.wispStrength / 100F);
        g.drawString(font, "Силы", x1 - bw - 6 - font.width("Силы"), y1 - 4, 0xFFCFC4B0, false);
        g.fill(x1 - bw - 1, y1 - 3, x1 + 1, y1 + 4, 0xFF7A5428);
        g.fill(x1 - bw, y1 - 2, x1, y1 + 3, 0xFF1A121E);
        g.fill(x1 - bw, y1 - 2, x1 - bw + on1, y1 + 3, ClientState.wispStrength < 40 ? 0xFFB8502C : 0xFFF0A840);
        g.drawCenteredString(font, Component.literal("О чём попросить Огонька?").withStyle(ChatFormatting.BOLD), width / 2 - 30, top() + 13, 0xFFF0C060);
        for (int i = 0; i < ORDERS.length; i++) {
            Order o = ORDERS[i];
            boolean ok = open(o), on = i == hover;
            int d = pic() + (on ? 4 : 0);
            WispArt.picture(g, o.id, x(i), y, d, ok);
            if (on && ok) WispArt.frame(g, x(i), y, d, 0.6F + 0.4F * pulse);
            // Two lines where the names would touch.
            String[] lines = font.width(o.title) > step() - 6 ? o.title.split(" ", 2) : new String[]{o.title};
            for (int j = 0; j < lines.length; j++) g.drawCenteredString(font, lines[j], x(i), y + pic() / 2 + 4 + j * 10, on ? 0xFFFFE6B4 : ok ? 0xFFE6DECC : 0xFF8C8494);
            int bx = x(i) - pic() / 2 + 5, by = y - pic() / 2 + 5;
            g.fill(bx - 5, by - 5, bx + 6, by + 6, 0xFF7A5428);
            g.fill(bx - 4, by - 4, bx + 5, by + 5, 0xFF1A121E);
            g.drawString(font, "" + (i + 1), bx - 2, by - 3, ok ? 0xFFFFE0A0 : 0xFF8C8494, false);
        }
        int over = oreAt(mx, my);
        if (seeks()) ores(g, over);
        if (over >= 0) {
            g.drawCenteredString(font, ORE_NAMES[over] + (ClientState.wispOres.contains(WispTree.ORES.get(over)) ? ": ищет. Нажми, чтобы не искал" : ": не ищет. Нажми, чтобы искал"), width / 2, row() + pic() / 2 + 27, 0xFFCFC4B0);
        } else if (hover >= 0) {
            Order o = ORDERS[hover];
            g.drawCenteredString(font, open(o) ? o.hint : o.locked, width / 2, row() + pic() / 2 + 27, open(o) ? 0xFFCFC4B0 : 0xFFF0A060);
        }
        super.render(g, mx, my, pt);
    }

    private boolean order(int i) {
        if (i < 0 || i >= ORDERS.length || !open(ORDERS[i])) return false;
        Net.CHANNEL.sendToServer(new WispActionPacket("order", ORDERS[i].id));
        onClose();
        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int ore = button == 0 ? oreAt(mx, my) : -1;
        if (ore >= 0) {
            Net.CHANNEL.sendToServer(new WispActionPacket("ores", WispTree.ORES.get(ore)));
            minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK.value(), 1.3F, 0.35F));
            return true;
        }
        return super.mouseClicked(mx, my, button) || button == 0 && order(at(mx, my));
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key >= '1' && key < '1' + ORDERS.length && order(key - '1')) return true;
        if (ClientEvents.WISP_MENU_KEY.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
