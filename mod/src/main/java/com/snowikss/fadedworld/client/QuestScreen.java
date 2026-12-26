package com.snowikss.fadedworld.client;

import com.snowikss.fadedworld.ClientConfig;
import com.snowikss.fadedworld.client.ui.FadedContainerScreen;
import com.snowikss.fadedworld.game.Quests;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.network.QuestsPacket;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;

/** Who asks for what, where they are now, and places the game has told about. A click pins one to the screen and the compass. */
@OnlyIn(Dist.CLIENT)
public class QuestScreen extends Screen {
    private static final int W = 316, CARD_H = 45, GAP = 3, TAB_W = (W - 16) / 3;
    private static final String[] TABS = {"Путь", "Просьбы", "Места"};

    private static int tab;
    private int scroll, age;

    public QuestScreen() {
        super(Component.literal("Книга заданий"));
        for (int t = 0; t < TABS.length && shown().isEmpty(); t++) tab = t;
        if (shown().isEmpty()) tab = 0;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int rows() { return Mth.clamp((height - 74) / (CARD_H + GAP), 2, 5); }
    private int tall() { return 34 + rows() * (CARD_H + GAP) + 20; }
    private int left() { return (width - W) / 2; }
    private int top() { return (height - tall()) / 2 + 4; }
    private int cardX() { return left() + 8; }
    private int cardY(int i) { return top() + 34 + (i - scroll) * (CARD_H + GAP); }

    private static List<Quests.Quest> of(int t) {
        List<Quests.Quest> out = new ArrayList<>();
        for (Quests.Quest q : QuestHud.state.quests()) if ((q.look() >= Quests.GOAL ? 0 : q.look() == Quests.PLACE ? 2 : 1) == t) out.add(q);
        return out;
    }

    private static List<Quests.Quest> shown() {
        return of(tab);
    }

    private static int count(int t) {
        return of(t).size();
    }

    @Override
    protected void init() {
        addRenderableWidget(new UiTheme.FadedButton(left() + W - 98, top() + tall() - 18, 90, 14, compass(), b -> {
            ClientConfig.COMPASS.set(!ClientConfig.COMPASS.get());
            b.setMessage(compass());
        }));
    }

    private static Component compass() {
        return Component.literal("Компас: " + (ClientConfig.COMPASS.get() ? "всегда" : "к метке"));
    }

    @Override
    public void tick() {
        age++;
        scroll = Mth.clamp(scroll, 0, Math.max(0, shown().size() - rows()));
    }

    private int at(double mx, double my) {
        if (mx < cardX() || mx >= cardX() + W - 16) return -1;
        for (int i = scroll; i < Math.min(shown().size(), scroll + rows()); i++) if (my >= cardY(i) && my < cardY(i) + CARD_H) return i;
        return -1;
    }

    private int tabAt(double mx, double my) {
        if (my < top() + 10 || my >= top() + 30 || mx < left() + 8 || mx >= left() + W - 8) return -1;
        return Mth.clamp((int) ((mx - left() - 8) / TAB_W), 0, TABS.length - 1);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            int t = tabAt(mx, my), i = at(mx, my);
            if (t >= 0) {
                tab = t;
                scroll = 0;
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0F));
                return true;
            }
            if (i >= 0) {
                Quests.Quest q = shown().get(i);
                if (q.look() >= Quests.GOAL_AHEAD) return true;
                Net.CHANNEL.sendToServer(new QuestsPacket.Pin(q.id()));
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, q.id().equals(QuestHud.state.pin()) ? 0.8F : 1.2F));
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        scroll = Mth.clamp(scroll - (int) Math.signum(delta), 0, Math.max(0, shown().size() - rows()));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (minecraft.options.keyInventory.matches(key, scan) || ClientEvents.QUESTS_KEY.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        g.fillGradient(0, 0, width, height, 0x40100C14, 0xA0100C14);
        int x = left(), y = top(), h = tall();
        UiTheme.glow(g, x + W / 2, y, 60, 0xFFB050, 0.6F + 0.2F * Mth.sin((age + pt) * 0.08F));
        FadedContainerScreen.roundRect(g, x, y, W, h, UiTheme.GOLD_DIM, FadedContainerScreen.BODY);
        FadedContainerScreen.outline(g, x + 2, y + 2, W - 4, h - 4, 0xFF33251A);
        String title = getTitle().getString();
        int pw = font.width(title) + 18, px = x + (W - pw) / 2;
        FadedContainerScreen.roundRect(g, px, y - 7, pw, 14, UiTheme.GOLD, 0xFF2A1C16);
        g.drawString(font, title, px + 9, y - 4, FadedContainerScreen.TITLE, false);

        Item[] icons = {ModItems.CORE.get(), ModItems.EMBER_FRUIT.get(), ModItems.DARK_LANTERN.get()};
        int tw = TAB_W;
        for (int i = 0; i < TABS.length; i++) {
            int tx = x + 8 + i * tw;
            boolean on = i == tab, over = tabAt(mx, my) == i;
            FadedContainerScreen.roundRect(g, tx, y + 10, tw - 2, 20, on ? UiTheme.GOLD : over ? UiTheme.GOLD_DIM : FadedContainerScreen.RIM, on ? 0xFF3C2818 : FadedContainerScreen.HOLE);
            g.renderItem(new ItemStack(icons[i]), tx + 4, y + 12);
            g.drawString(font, i == 0 ? TABS[i] : TABS[i] + " · " + count(i), tx + 25, y + 16, on ? FadedContainerScreen.TITLE : UiTheme.ASH_DIM, false);
        }

        List<Quests.Quest> all = shown();
        int over = at(mx, my);
        for (int i = scroll; i < Math.min(all.size(), scroll + rows()); i++) card(g, all.get(i), cardX(), cardY(i), i == over, pt);
        if (all.isEmpty()) {
            String[] none = tab == 0 ? new String[]{"Ядро ещё не сказало, чего хочет.", "Переживи первую ночь."} : tab == 1 ? new String[]{"Пока никто ничего не просит.", "Загляни к " + Quests.TO_FOLK + " у Ядра и поговори с ними."} : new String[]{"Пока никуда не зовут.", "О новых местах расскажут."};
            for (int i = 0; i < 2; i++) g.drawCenteredString(font, none[i], width / 2, y + 70 + i * 12, i == 0 ? UiTheme.ASH : UiTheme.ASH_DIM);
        }
        int more = all.size() - rows();
        if (more > 0) {
            int bar = rows() * (CARD_H + GAP) - GAP, knob = bar * rows() / all.size(), at = (bar - knob) * Math.min(scroll, more) / more;
            g.fill(x + W - 6, y + 34, x + W - 4, y + 34 + bar, 0xFF2A2026);
            g.fill(x + W - 6, y + 34 + at, x + W - 4, y + 34 + at + knob, UiTheme.GOLD_DIM);
        }
        QuestArt.mark(g, x + 13, y + h - 11, 4, 1);
        g.drawString(font, "Нажми, чтобы закрепить", x + 22, y + h - 15, UiTheme.ASH_DIM, false);
        super.render(g, mx, my, pt);
    }

    private void card(GuiGraphics g, Quests.Quest q, int x, int y, boolean over, float pt) {
        boolean pinned = q.id().equals(QuestHud.state.pin()), dim = q.look() == Quests.UNASKED || q.look() >= Quests.GOAL_AHEAD, can = q.look() < Quests.GOAL_AHEAD;
        int w = W - 16;
        FadedContainerScreen.roundRect(g, x, y, w, CARD_H, pinned ? UiTheme.GOLD : over ? UiTheme.GOLD_DIM : 0xFF3A2C22, pinned ? 0xFF2C1F18 : over ? 0xFF241A1C : 0xFF1C151A);
        int tx = x + 46, side = 58, room = w - 46 - side;
        g.drawString(font, font.plainSubstrByWidth(q.title(), room), tx, y + 4, dim ? 0xFFA89880 : 0xFFFFD27A, false);
        List<FormattedCharSequence> lines = font.split(Component.literal(q.text()), room);
        int color = q.look() == Quests.RIDDLE ? 0xFFCDB6E6 : dim ? UiTheme.ASH_DIM : UiTheme.ASH;
        for (int i = 0; i < Math.min(q.needs().isEmpty() ? 3 : 2, lines.size()); i++) g.drawString(font, lines.get(i), tx, y + 15 + i * 9, color, false);
        // Where it is when nobody knows the way: under the words if there is room, otherwise in a hint.
        List<FormattedCharSequence> where = q.where().length() > 12 ? font.split(Component.literal(q.where()), room) : List.of();
        boolean fits = q.needs().isEmpty() && lines.size() + where.size() <= 3;
        for (int i = 0; fits && i < where.size(); i++) g.drawString(font, where.get(i), tx, y + 15 + (lines.size() + i) * 9, UiTheme.ASH_DIM, false);
        if (!q.needs().isEmpty()) QuestHud.needs(g, font, q, tx, y + (lines.size() > 1 ? 33 : 27), w - 50);

        // On the right: how far, which way, and until when.
        int mid = x + w - side / 2 + 3;
        if (q.at() != null && QuestHud.here() && minecraft.player != null) {
            QuestArt.arrow(g, mid, y + 13, QuestHud.turn(q.at(), pt), pinned ? QuestArt.MARK : 0xFFB89868);
            String d = QuestHud.distance(q.at());
            g.drawString(font, d, mid - font.width(d) / 2, y + 21, UiTheme.ASH, false);
        }
        String low = q.seconds() > 0 ? QuestHud.clock(q.seconds()) : q.where().length() <= 12 ? q.where() : "";
        g.drawString(font, low, Math.min(mid - font.width(low) / 2, x + w - 4 - font.width(low)), y + 32, q.seconds() > 0 ? 0xFFE0A060 : q.look() == Quests.GOAL_DONE ? 0xFFB8D888 : UiTheme.ASH_DIM, false);
        if (pinned) QuestArt.mark(g, x + w - 8, y + 8, 4, 1);
        else if (over && can) QuestArt.mark(g, x + w - 8, y + 8, 4, 0.4F);
        // new here: a dot until the pointer has been on it
        if (over) QuestBanner.unread.remove(q.id());
        else if (QuestBanner.unread.contains(q.id())) g.drawString(font, "новое", tx + Math.min(font.width(q.title()), room) + 5, y + 4, 0xFFE0A060, false);
        QuestArt.portrait(g, q, x + 23, y + CARD_H / 2, 36, pinned, age + pt);
        if (over && !fits && !where.isEmpty()) setTooltipForNextRenderPass(font.split(Component.literal(q.where()), 180));
    }
}
