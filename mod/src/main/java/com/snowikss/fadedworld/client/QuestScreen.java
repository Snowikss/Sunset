package com.snowikss.fadedworld.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.snowikss.fadedworld.ClientConfig;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.game.Marks;
import com.snowikss.fadedworld.game.Quests;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.network.QuestsPacket;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * The diary: an open book. On the left what there is, on the right the chosen one with everything known about it. Ribbons change
 * the chapter. The seal pins one to the screen and the compass. The picture: tools/gui/diary_gui.py.
 */
@OnlyIn(Dist.CLIENT)
public class QuestScreen extends Screen {
    private static final ResourceLocation ART = new ResourceLocation(FadedWorld.MODID, "textures/gui/diary.png");
    /** The book stands under the ribbons, which stick out above it. */
    private static final int W = 400, RIBBONS = 18, H = RIBBONS + 212;
    private static final int ROW = 25, ROWS = 6, LIST_X = 18, LIST_Y = RIBBONS + 34, LIST_W = 172, PAGE_X = 210, PAGE_W = 172, MID = PAGE_X + PAGE_W / 2;
    private static final int BUTTON_Y = RIBBONS + 183, COMPASS_Y = RIBBONS + 188;
    private static final int INK = 0xFF35241A, PALE = 0xFF5E452D, HEAD = 0xFF6E2A18, VIOLET = 0xFF573078, HOT = 0xFFA83014, GREEN = 0xFF4A6426;
    private static final String[] TABS = {"Путь", "Просьбы", "События", "Места", "Враги"};
    private static final String[] HEADS = {"Путь к свету", "Кто чего просит", "Временные события", "Места и метки", ""};
    private static final int EVENTS = 2, PLACES = 3, FOES = 4, TAB = 75;

    private static int tab;
    /** What was open last in every chapter. */
    private static final String[] chosen = {"", "", "", "", ""};
    private int scroll, age;
    private float scale = 1;
    private int left, top;
    /** The new name of a mark while it is being written, null when nothing is. */
    private String writing;

    public QuestScreen() {
        super(Component.literal("Дневник"));
        for (int t = 0; t < FOES && of(tab).isEmpty(); t++) tab = t;
        if (of(tab).isEmpty()) tab = 0;
        Quests.Quest pin = QuestHud.pinned();
        if (pin != null) chosen[chapter(pin)] = pin.id();
        // What has just come and will not wait is on the open page.
        for (Quests.Quest q : of(EVENTS)) if (QuestBanner.unread.contains(q.id())) {
            tab = EVENTS;
            chosen[EVENTS] = q.id();
        }
    }

    /** For the pictures of the tests: which chapter opens next. */
    public static void turn(int t) {
        tab = t;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static int chapter(Quests.Quest q) {
        return q.look() >= Quests.GOAL ? 0 : q.look() == Quests.FOE ? FOES : q.look() == Quests.PLACE || q.look() == Quests.MARK ? PLACES : q.look() == Quests.EVENT ? EVENTS : 1;
    }

    private static List<Quests.Quest> of(int t) {
        if (t == FOES) return FoeBook.pages();
        List<Quests.Quest> out = new ArrayList<>();
        for (Quests.Quest q : QuestHud.state.quests()) if (chapter(q) == t) out.add(q);
        return out;
    }

    /** The one on the right page, or null in an empty chapter. */
    private static Quests.Quest open() {
        List<Quests.Quest> all = of(tab);
        for (Quests.Quest q : all) if (q.id().equals(chosen[tab])) return q;
        return all.isEmpty() ? null : all.get(0);
    }

    @Override
    protected void init() {
        // A very small window gets a smaller book, never one that is cut off.
        scale = Math.min(1, Math.min((width - 6) / (float) W, (height - 4) / (float) H));
        left = Math.round((width - W * scale) / 2);
        top = Math.round((height - H * scale) / 2);
        List<Quests.Quest> all = of(tab);
        scroll = Mth.clamp(all.indexOf(open()) - ROWS + 1, 0, Math.max(0, all.size() - ROWS));
    }

    @Override
    public void tick() {
        age++;
        scroll = Mth.clamp(scroll, 0, Math.max(0, of(tab).size() - ROWS));
    }

    // ------------------------------------------------------------------ the pointer, in units of the book

    private static boolean in(double x, double y, int bx, int by, int w, int h) {
        return x >= bx && x < bx + w && y >= by && y < by + h;
    }

    private static int tabX(int i) {
        return 13 + i * TAB;
    }

    private static int tabAt(double x, double y) {
        for (int i = 0; i < TABS.length; i++) if (in(x, y, tabX(i), 0, TAB - 2, RIBBONS + 3)) return i;
        return -1;
    }

    private int rowAt(double x, double y) {
        if (!in(x, y, LIST_X, LIST_Y, LIST_W, ROW * ROWS)) return -1;
        int i = scroll + (int) (y - LIST_Y) / ROW;
        return i < of(tab).size() ? i : -1;
    }

    private static boolean canPin(Quests.Quest q) {
        return q != null && q.look() < Quests.GOAL_AHEAD && q.look() != Quests.FOE;
    }

    /** The tear of the night may be refused, and only it. */
    private static boolean canRefuse(Quests.Quest q) {
        return q != null && q.id().startsWith("split");
    }

    /** Only one's own mark can be wiped and changed. */
    private boolean mine(Quests.Quest q) {
        return q != null && q.look() == Quests.MARK && minecraft.player != null && Marks.owns(minecraft.player.getUUID(), q.id());
    }

    private static boolean overTitle(double x, double y) {
        return in(x, y, PAGE_X, RIBBONS + 75, PAGE_W, 14);
    }

    private static boolean overPicture(double x, double y) {
        return in(x, y, MID - 21, RIBBONS + 29, 42, 42);
    }

    /** The name goes to the server when it is done. */
    private void written(boolean keep) {
        Quests.Quest q = open();
        if (keep && writing != null && mine(q) && !writing.isBlank() && !writing.equals(q.title())) MarkHud.send(Marks.RENAME, q.id(), writing, BlockPos.ZERO);
        writing = null;
    }

    private int pinX(Quests.Quest q) {
        return canRefuse(q) || mine(q) ? MID + 2 : MID - 41;
    }

    private void play(SoundEvent s, float pitch) {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(s, pitch));
    }

    private void pin(Quests.Quest q) {
        if (!canPin(q)) return;
        Net.CHANNEL.sendToServer(new QuestsPacket.Pin(q.id()));
        play(SoundEvents.AMETHYST_BLOCK_CHIME, q.id().equals(QuestHud.state.pin()) ? 0.8F : 1.2F);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        double x = (mx - left) / scale, y = (my - top) / scale;
        int t = tabAt(x, y), i = rowAt(x, y);
        Quests.Quest q = open();
        if (writing != null) written(true);
        if (i >= 0 && button <= 1) {
            Quests.Quest hit = of(tab).get(i);
            if (button == 1) pin(hit);
            else if (q == null || !hit.id().equals(q.id())) play(SoundEvents.BOOK_PAGE_TURN, 1.3F);
            chosen[tab] = hit.id();
            return true;
        }
        if (button != 0) return super.mouseClicked(mx, my, button);
        if (t >= 0) {
            if (t != tab) play(SoundEvents.BOOK_PAGE_TURN, 1.0F);
            tab = t;
            scroll = 0;
        } else if (canPin(q) && in(x, y, pinX(q), BUTTON_Y, 82, 14)) {
            pin(q);
        } else if (mine(q) && in(x, y, MID - 84, BUTTON_Y, 82, 14)) {
            MarkHud.send(Marks.WIPE, q.id(), "", BlockPos.ZERO);
            play(SoundEvents.CANDLE_EXTINGUISH, 1.0F);
        } else if (mine(q) && overTitle(x, y)) {
            writing = q.title();
            play(SoundEvents.UI_BUTTON_CLICK.value(), 1.2F);
        } else if (mine(q) && overPicture(x, y)) {
            MarkHud.send(Marks.RECOLOR, q.id(), "", BlockPos.ZERO);
            play(SoundEvents.DYE_USE, 1.2F);
        } else if (canRefuse(q) && in(x, y, MID - 84, BUTTON_Y, 82, 14)) {
            play(SoundEvents.BOOK_PAGE_TURN, 0.7F);
            minecraft.player.connection.sendCommand("core decline");
        } else if (in(x, y, LIST_X, COMPASS_Y, LIST_W, 10)) {
            ClientConfig.COMPASS.set(!ClientConfig.COMPASS.get());
            play(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F);
        } else {
            return super.mouseClicked(mx, my, button);
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        scroll = Mth.clamp(scroll - (int) Math.signum(delta), 0, Math.max(0, of(tab).size() - ROWS));
        return true;
    }

    @Override
    public boolean charTyped(char c, int mods) {
        if (writing == null) return super.charTyped(c, mods);
        if (net.minecraft.SharedConstants.isAllowedChatCharacter(c) && writing.length() < Marks.TITLE) writing += c;
        return true;
    }

    @Override
    public void removed() {
        if (writing != null) written(true);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (writing != null) {
            if (key == GLFW.GLFW_KEY_BACKSPACE && !writing.isEmpty()) writing = hasControlDown() ? "" : writing.substring(0, writing.length() - 1);
            else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER || key == GLFW.GLFW_KEY_ESCAPE) written(key != GLFW.GLFW_KEY_ESCAPE);
            return true;
        }
        if (minecraft.options.keyInventory.matches(key, scan) || ClientEvents.QUESTS_KEY.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    // ------------------------------------------------------------------ drawing

    private static void art(GuiGraphics g, int x, int y, int u, int v, int w, int h) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.blit(ART, x, y, w, h, u * 3, v * 3, w * 3, h * 3, 1200, 900);
    }

    private void centred(GuiGraphics g, String s, int x, int y, int color) {
        g.drawString(font, s, x - font.width(s) / 2, y, color, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        renderBackground(g);
        g.fillGradient(0, 0, width, height, 0x40100C14, 0xA0100C14);
        double mx = (mouseX - left) / scale, my = (mouseY - top) / scale;
        // It rises out of the dark in the first quarter of a second.
        float in = 1 - Mth.clamp((age + pt) / 5F, 0, 1);
        g.pose().pushPose();
        g.pose().translate(left, top + 14 * in * in, 0);
        g.pose().scale(scale, scale, 1);
        UiTheme.glow(g, W / 2, RIBBONS + 4, 70, 0xFF8A38, 0.7F + 0.2F * Mth.sin((age + pt) * 0.08F));
        ribbons(g, mx, my);
        art(g, 0, RIBBONS, 0, 0, W, 212);
        list(g, mx, my, pt);
        Quests.Quest q = open();
        if (q == null) nothing(g);
        else page(g, q, mx, my, pt);
        g.pose().popPose();
        super.render(g, mouseX, mouseY, pt);
        if (canRefuse(q) && in(mx, my, MID - 84, BUTTON_Y, 82, 14)) {
            g.renderTooltip(font, Component.literal("Трещины уйдут, а Тьма станет чуть сильнее"), mouseX, mouseY);
        }
    }

    private void ribbons(GuiGraphics g, double mx, double my) {
        Item[] icons = {ModItems.CORE.get(), ModItems.EMBER_FRUIT.get(), ModItems.STAR_GLASS.get(), ModItems.DARK_LANTERN.get(), ModItems.DARK_SHARD.get()};
        int over = tabAt(mx, my);
        for (int i = 0; i < TABS.length; i++) {
            boolean on = i == tab;
            int x = tabX(i), y = on ? 0 : i == over ? 2 : 4, line = on ? 7 : 5;
            // both ends of the painted ribbon, which is longer
            int wide = TAB - 2, half = wide / 2, u = on ? 0 : 96;
            art(g, x, y, u, 213, half, 28);
            art(g, x + half, y, u + 92 - wide + half, 213, wide - half, 28);
            QuestArt.item(g, new ItemStack(icons[i]), x + 11, y + line + 4, 0.7F);
            g.drawString(font, TABS[i], x + 19, y + line, on ? 0xFFFFE2A8 : i == over ? 0xFFE0CDA8 : 0xFFA8967C, false);
            List<Quests.Quest> all = of(i);
            boolean fresh = all.stream().anyMatch(q -> QuestBanner.unread.contains(q.id()));
            if (fresh) QuestArt.mark(g, x + wide - 6, y + line + 3, 3, 0.75F + 0.25F * Mth.sin(age * 0.2F));
            else if (i > 0 && !all.isEmpty() && 19 + font.width(TABS[i] + all.size()) + 3 < wide - 3) g.drawString(font, "" + all.size(), x + wide - 4 - font.width("" + all.size()), y + line, on ? 0xFFD9A85B : 0xFF8A7050, false);
        }
    }

    private void list(GuiGraphics g, double mx, double my, float pt) {
        int mid = LIST_X + LIST_W / 2;
        centred(g, tab == FOES ? FoeBook.head() : HEADS[tab], mid, RIBBONS + 13, HEAD);
        art(g, mid - 75, RIBBONS + 22, 220, 213, 150, 9);
        List<Quests.Quest> all = of(tab);
        Quests.Quest open = open();
        int over = rowAt(mx, my);
        for (int i = scroll; i < Math.min(all.size(), scroll + ROWS); i++) row(g, all.get(i), LIST_Y + (i - scroll) * ROW, all.get(i) == open, i == over, pt);
        int more = all.size() - ROWS;
        if (more > 0) {
            int bar = ROW * ROWS - 4, knob = bar * ROWS / all.size(), at = (bar - knob) * Math.min(scroll, more) / more;
            g.fill(LIST_X + LIST_W + 1, LIST_Y, LIST_X + LIST_W + 3, LIST_Y + bar, 0x40351F10);
            g.fill(LIST_X + LIST_W + 1, LIST_Y + at, LIST_X + LIST_W + 3, LIST_Y + at + knob, 0xC06E2A18);
        }
        boolean on = in(mx, my, LIST_X, COMPASS_Y, LIST_W, 10);
        centred(g, "Компас: " + (ClientConfig.COMPASS.get() ? "виден всегда" : "только к метке"), mid, COMPASS_Y, on ? HEAD : PALE);
    }

    private void row(GuiGraphics g, Quests.Quest q, int y, boolean open, boolean over, float pt) {
        int x = LIST_X, w = LIST_W;
        if (open || over) {
            // a stroke of thin ink, dry at both ends
            int a = open ? 0x46 : 0x20;
            for (int i = 0; i < w; i += 4) g.fill(x + i, y, x + i + 4, y + ROW - 2, (int) (a * Math.min(1, Math.min(i + 4, w - i) / 28F)) << 24 | 0x6E2A18);
        }
        boolean dim = q.look() == Quests.UNASKED || q.look() >= Quests.GOAL_AHEAD, pinned = q.id().equals(QuestHud.state.pin()), fresh = QuestBanner.unread.contains(q.id());
        QuestArt.portrait(g, q, x + 13, y + 11, 20, false, age + pt);
        g.drawString(font, font.plainSubstrByWidth(q.title(), w - 28 - (pinned || fresh ? 14 : 4)), x + 28, y + 3, dim ? PALE : INK, false);
        g.drawString(font, font.plainSubstrByWidth(under(q), w - 32), x + 28, y + 13, q.look() == Quests.EVENT && hurry(q) ? HOT : PALE, false);
        if (pinned) QuestArt.mark(g, x + w - 8, y + 7, 4, 1);
        else if (fresh) UiTheme.disc(g, x + w - 8, y + 7, 2, 0xFF000000 | HOT);
        if (q.look() == Quests.EVENT && q.seconds() > 0) {
            // what is left of it burns away from right to left
            int all = w - 40, left = Math.round(all * QuestBanner.share(q));
            g.fill(x + 28, y + 22, x + 28 + all, y + 23, 0x50351F10);
            g.fill(x + 28, y + 22, x + 28 + left, y + 23, 0xFF000000 | HOT);
            g.fill(x + 27 + left, y + 21, x + 29 + left, y + 24, 0xFFFFB040);
        }
    }

    private static boolean hurry(Quests.Quest q) {
        return q.seconds() > 0 && q.seconds() < 60;
    }

    /** The small line under the title: what it is, or how long and how far. */
    private String under(Quests.Quest q) {
        String far = q.at() != null && QuestHud.here() && minecraft.player != null ? QuestHud.distance(q.at()) : "", what;
        if (q.look() == Quests.FOE) what = "побеждено: " + q.seconds();
        else if (q.seconds() > 0) what = "ещё " + QuestHud.clock(q.seconds());
        else if (!q.needs().isEmpty()) what = "собрано " + q.needs().stream().filter(n -> n.have() >= n.need()).count() + " из " + q.needs().size();
        else what = switch (q.look()) {
            case Quests.RIDDLE -> "загадка";
            case Quests.UNASKED -> "ещё не спрашивали";
            case Quests.GOAL -> "сейчас";
            case Quests.GOAL_AHEAD -> "впереди";
            case Quests.GOAL_DONE -> "позади";
            case Quests.EVENT -> "ждёт";
            case Quests.MARK -> mine(q) ? "твоя метка" : "метка друга";
            default -> "";
        };
        return what.isEmpty() || far.isEmpty() ? what + far : what + " · " + far;
    }

    private void nothing(GuiGraphics g) {
        String[] s = switch (tab) {
            case 0 -> new String[]{"Страница пуста", "Ядро ещё не сказало, чего хочет. Переживи первую ночь."};
            case 1 -> new String[]{"Никто ничего не просит", "Загляни к " + Quests.TO_FOLK + " у Ядра и поговори с ними."};
            case EVENTS -> new String[]{"Сейчас тихо", "Когда что-то случится, сверху прилетит весточка, а здесь появится, где это и сколько осталось."};
            case FOES -> new String[]{"Здесь пока пусто", "Победи врага, и здесь появится запись о нём: кто он и как с ним быть."};
            default -> new String[]{"Пока никуда не зовут", "О новых местах расскажут. А свою метку можно поставить клавишей " + ClientEvents.MARK_KEY.getTranslatedKeyMessage().getString() + ": посмотри на место и нажми."};
        };
        centred(g, s[0], MID, RIBBONS + 78, HEAD);
        art(g, MID - 75, RIBBONS + 88, 220, 213, 150, 9);
        int y = RIBBONS + 102;
        for (FormattedCharSequence l : font.split(Component.literal(s[1]), PAGE_W - 24)) {
            g.drawString(font, l, MID - font.width(l) / 2, y, PALE, false);
            y += 10;
        }
    }

    private void page(GuiGraphics g, Quests.Quest q, double mx, double my, float pt) {
        QuestBanner.unread.remove(q.id());
        boolean pinned = q.id().equals(QuestHud.state.pin());
        String kind = switch (q.look()) {
            case Quests.RIDDLE -> "загадка";
            case Quests.PLACE -> "место";
            case Quests.EVENT -> "временное событие";
            case Quests.MARK -> "метка";
            case Quests.FOE -> "побеждено: " + q.seconds();
            case Quests.GOAL, Quests.GOAL_AHEAD, Quests.GOAL_DONE -> "цель Эпохи";
            default -> "просьба";
        };
        centred(g, kind, MID, RIBBONS + 12, PALE);
        boolean way = q.at() != null && QuestHud.here() && minecraft.player != null;
        List<FormattedCharSequence> text = font.split(Component.literal(q.text()), PAGE_W);
        int end = RIBBONS + (way ? 152 : 180), tall = text.size() * 9 + (q.needs().isEmpty() ? 0 : 19)
                + (q.where().isEmpty() ? 0 : 3 + font.split(Component.literal(q.where()), PAGE_W).size() * 9);
        // Many words get the place of the big picture.
        int up = RIBBONS + 99 + tall > end ? 20 : 0, cy = RIBBONS + 50 - up / 2;
        boolean foe = q.look() == Quests.FOE;
        if (q.seconds() > 0 && !foe) burning(g, MID, cy, 25 - up / 2, QuestBanner.share(q));
        QuestArt.portrait(g, q, MID, cy, (foe ? 52 : 42) - up, false, age + pt);
        if (pinned) art(g, PAGE_X + PAGE_W - 30, RIBBONS + 14, 192, 213, 24, 24);
        if (writing != null && mine(q)) {
            g.fill(MID - 75, RIBBONS + 76, MID + 75, RIBBONS + 89, 0x30351F10);
            centred(g, writing + (age / 6 % 2 == 0 ? "_" : " "), MID, RIBBONS + 79, INK);
        } else centred(g, font.plainSubstrByWidth(q.title(), PAGE_W), MID, RIBBONS + 79 - up, mine(q) && overTitle(mx, my) ? HOT : HEAD);
        art(g, MID - 75, RIBBONS + 88 - up, 220, 213, 150, 9);

        int y = RIBBONS + 99 - up;
        int ink = q.look() == Quests.RIDDLE ? VIOLET : q.look() == Quests.UNASKED || q.look() == Quests.GOAL_AHEAD ? PALE : INK;
        for (FormattedCharSequence l : text) {
            if (y + 8 > end) break;
            g.drawString(font, l, PAGE_X, y, ink, false);
            y += 9;
        }
        if (!q.needs().isEmpty()) y = needs(g, q, y + 2, end);
        if (!q.where().isEmpty()) {
            y += 3;
            for (FormattedCharSequence l : font.split(Component.literal(q.where()), PAGE_W)) {
                if (y + 8 > end) break;
                g.drawString(font, l, PAGE_X, y, q.look() == Quests.GOAL_DONE || foe ? GREEN : PALE, false);
                y += 9;
            }
        }
        if (way) way(g, q, pt);
        if (mine(q)) button(g, MID - 84, "Стереть", mx, my);
        if (canRefuse(q)) button(g, MID - 84, "Отказаться", mx, my);
        if (canPin(q)) button(g, pinX(q), pinned ? "Открепить" : "Закрепить", mx, my);
    }

    /** A ring of sparks round the picture: they go out one after another. */
    private void burning(GuiGraphics g, int x, int y, int r, float share) {
        for (int i = 0; i < 48; i++) {
            double a = i * Math.PI / 24;
            int px = x + (int) Math.round(Math.sin(a) * r), py = y - (int) Math.round(Math.cos(a) * r);
            boolean lit = i < Math.ceil(share * 48);
            g.fill(px - 1, py - 1, px + 1, py + 1, lit ? i % 2 == 0 ? 0xFFE0601C : 0xFFF09A30 : 0x60351F10);
        }
    }

    private int needs(GuiGraphics g, Quests.Quest q, int y, int end) {
        int x = PAGE_X;
        for (Quests.Need n : q.needs()) {
            boolean ok = n.have() >= n.need(), one = q.needs().size() == 1;
            String c = Math.min(n.have(), 99) + "/" + n.need() + (one ? " " + n.name() : "");
            int w = 20 + font.width(c) + 8;
            if (x > PAGE_X && x + w - 8 > PAGE_X + PAGE_W) {
                x = PAGE_X;
                y += 17;
            }
            if (y + 16 > end) return y;
            QuestArt.item(g, new ItemStack(n.item()), x + 8, y + 8, 0.9F);
            g.drawString(font, c, x + 19, y + 5, ok ? GREEN : INK, false);
            x += w;
        }
        return y + 17;
    }

    /** Where it is: the side of the world seen from the Core, and a hand that points there from where one stands. */
    private void way(GuiGraphics g, Quests.Quest q, float pt) {
        int y = RIBBONS + 167, x = PAGE_X + 13;
        RaysScreen.sprite(g, RaysScreen.DISC, x, y, 25, 0xFF2A1A14, false);
        RaysScreen.sprite(g, RaysScreen.RING, x, y, 25, 0xFFB08040, false);
        QuestArt.arrow(g, x, y + 1, QuestHud.turn(q.at(), pt), QuestArt.MARK);
        g.drawString(font, QuestHud.side(q.at()), x + 19, y - 9, INK, false);
        String s = "Отсюда " + QuestHud.distance(q.at());
        g.drawString(font, s, x + 19, y + 1, PALE, false);
        if (q.seconds() > 0) {
            String t = QuestHud.clock(q.seconds());
            g.drawString(font, t, PAGE_X + PAGE_W - font.width(t), y + 1, HOT, false);
        }
    }

    private void button(GuiGraphics g, int x, String s, double mx, double my) {
        boolean over = in(mx, my, x, BUTTON_Y, 82, 14);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.blit(ART, x, BUTTON_Y, 82, 14, 660, over ? 726 : 672, 288, 48, 1200, 900);
        centred(g, s, x + 41, BUTTON_Y + 3, over ? 0xFFFFF0C8 : 0xFFE8D0A0);
    }
}
