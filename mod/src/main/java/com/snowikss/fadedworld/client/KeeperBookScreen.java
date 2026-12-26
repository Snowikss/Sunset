package com.snowikss.fadedworld.client;

import com.snowikss.fadedworld.registry.ModSounds;
import com.snowikss.fadedworld.game.CoreRecipes;
import com.snowikss.fadedworld.game.WispTree;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.network.WispActionPacket;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Keeper's Book: every thing of this world in one place, with how to make it or where to find it. Key J. */
@OnlyIn(Dist.CLIENT)
public class KeeperBookScreen extends Screen {
    private record Entry(String group, Supplier<Item> item, String text) {}

    private static final List<Entry> ENTRIES = new ArrayList<>();
    /** Marks the page of the player's small light (drawn from ClientState, not from an item). */
    private static final String WISP = "@wisp";
    private static final String TASK = "@task";

    private static void e(String group, Supplier<Item> item, String text) {
        ENTRIES.add(new Entry(group, item, text));
    }

    static {
        e("Сейчас", () -> ModItems.CORE.get(), TASK);
        e("Материалы", () -> ModItems.SMOLDERING_EMBER.get(), "Выпадает при чистке блоков Тьмы, из Ловушки и Корня. Ядро ценит угольки выше обычных ресурсов.");
        e("Материалы", () -> ModItems.LIGHT_SHARD.get(), "Из руды Света. Основа почти всех светлых вещей.");
        e("Материалы", () -> ModItems.DARK_SHARD.get(), "Из руды Тьмы и Плакальщиц. Нужен Кузне и тёмным вещам.");
        e("Материалы", () -> ModItems.DUSK_DUST.get(), "Даёт Сумеречный тигель. Немного оставляют Световой бур и Теневая мельница, если стоят рядом.");
        e("Материалы", () -> ModItems.LUMEN_RESIN.get(), "Даёт Световой бур (режим смолы). Ядро принимает её выше обычных ресурсов.");
        e("Материалы", () -> ModItems.ASH_THREAD.get(), "Даёт Теневая мельница (режим нити). Иногда остаётся от Сердца Корня.");
        e("Материалы", () -> ModItems.STAR_GLASS.get(), "Даёт Звёздный сборщик. Выпадает из отбитых Цитаделей.");
        e("Материалы", () -> ModItems.ECHO_CRYSTAL.get(), "Даёт Эхо-резонатор. Редко остаётся от Сердца Корня.");
        e("Машины", () -> ModItems.LIGHT_DRILL.get(), "");
        e("Машины", () -> ModItems.SHADOW_MILL.get(), "");
        e("Машины", () -> ModItems.DUSK_CRUCIBLE.get(), "");
        e("Машины", () -> ModItems.STAR_COLLECTOR.get(), "");
        e("Машины", () -> ModItems.ECHO_RESONATOR.get(), "");
        e("Машины", () -> ModItems.CORE_LENS.get(), "ПКМ по машине: +1 уровень (до 3-го).");
        e("Машины", () -> ModItems.DAWN_PRISM.get(), "ПКМ по машине 3-го уровня: 4-й уровень.");
        e("Свет и Тьма", () -> ModItems.LIGHT_BLOCK.get(), "Тьма не растёт рядом.");
        e("Свет и Тьма", () -> ModItems.LIGHT_LANTERN.get(), "В руке выжигает Тьму. Shift+ПКМ: режим. Подзарядка и улучшение у Ядра.");
        e("Свет и Тьма", () -> ModItems.DARK_LANTERN.get(), "Тени замечают тебя только вблизи, пускает за Стену, пока горит. Зажми ПКМ: раствориться. Shift+ПКМ: вернуться туда, где стоял 6 секунд назад.");
        e("Свет и Тьма", () -> ModItems.DARK_BLADE.get(), "Силён против теней, но копит озабоченность. ПКМ по врагу: шагнуть ему за спину.");
        e("Свет и Тьма", () -> ModItems.DAWN_GLAIVE.get(), "Кузня: алмазный меч в руке, осколки Света во второй (6), 4 уголька. Удары разогревают глефу, ПКМ выпускает жар.");
        e("Свет и Тьма", () -> ModItems.armor(com.snowikss.fadedworld.game.ShardArmorItem.Side.DAWN, net.minecraft.world.item.ArmorItem.Type.CHESTPLATE), "Броня Света. Кузня: алмазная броня в руке, осколки Света во второй (3-5), 2 уголька. Для тех, кто держит удар. Чары остаются.");
        e("Свет и Тьма", () -> ModItems.armor(com.snowikss.fadedworld.game.ShardArmorItem.Side.DUSK, net.minecraft.world.item.ArmorItem.Type.CHESTPLATE), "Броня Тьмы. Кузня: алмазная броня в руке, осколки Тьмы во второй (3-5), 2 уголька. Для тех, кто бьёт в спину. Чары остаются.");
        e("Свет и Тьма", () -> ModItems.SHADOW_TRAP.get(), "Ставь у края света: затягивает тени рядом.");
        e("Свет и Тьма", () -> ModItems.LIGHT_WARDEN.get(), "Ставь на пути Корня Тьмы: держит его.");
        e("Свет и Тьма", () -> ModItems.SIEGE_BEACON.get(), "ПКМ по сердцу Цитадели: начать осаду.");
        e("За Стеной", () -> ModItems.NIGHT_NOOK.get(), "Хранит вещи, у каждого свои, и открывается из любой другой Ниши. Shift+ПКМ пустой рукой: позвать ту, что её дала. Ставится только за Стеной.");
        e("За Стеной", () -> ModItems.MIDNIGHT.get(), "Плата за просьбы. На свету не держится: вернётся в твою Нишу.");
        e("За Стеной", () -> ModItems.HUSH_SILK.get(), "Плата за просьбы. На свету не держится: вернётся в твою Нишу.");
        e("За Стеной", () -> ModItems.NIGHT_POOL.get(), "Возвращает вдвое больше простых материалов: до 8 слитков, руды, угля, кожи и прочего, до 4 осколков, до 2 алмазов или изумрудов. Просит осколок полночи и четыре минуты. Ставится только за Стеной.");
        e("За Стеной", () -> ModItems.NIGHT_CURTAIN.get(), "Игроки проходят насквозь, остальные нет. Ставится только за Стеной.");
        e("Постройки", () -> ModItems.HEARTH.get(), "Лечит и снимает страх в 6 блоках.");
        e("Постройки", () -> ModItems.DISTILLER.get(), "Перегоняет осколки Света и Тьмы друг в друга.");
        e("Постройки", () -> ModItems.EMBER_FORGE.get(), "Ковка Ключа Ядра (только руками), улучшение реликвий, перековка алмазной брони и меча в снаряжение Света или Тьмы.");
        e("Постройки", () -> ModItems.CLEANSING_WORKSHOP.get(), "Снимает искажение со снаряжения.");
        e("Постройки", () -> ModItems.GREENHOUSE.get(), "Ускоряет рост посевов вокруг.");
        e("Постройки", () -> ModItems.OBSERVATORY.get(), "Показывает, что творится во Тьме.");
        e("Постройки", () -> ModItems.WATCHTOWER.get(), "Подсвечивает тени вокруг и звонит, когда они близко.");
        e("Еда у Ядра", () -> ModItems.ASH_LOAF.get(), "Испечена прямо в золе. Хрустит на зубах, но греет. Обмен у Ядра: Shift+ПКМ пустой рукой.");
        e("Еда у Ядра", () -> ModItems.EMBER_FRUIT.get(), "Сладкий, с дымком. Косточка внутри ещё светится. Обмен у Ядра: Shift+ПКМ пустой рукой.");
        e("Еда у Ядра", () -> ModItems.BAKED_ROOTS.get(), "Их пекли на углях задолго до того, как погас свет. Обмен у Ядра: Shift+ПКМ пустой рукой.");
        e("Еда у Ядра", () -> ModItems.HEARTH_STEW.get(), "Густая и горячая. Одной миски хватает надолго. Обмен у Ядра: Shift+ПКМ пустой рукой.");
        e("Еда у Ядра", () -> ModItems.SMOKED_MEAT.get(), "Провисело ночь над жаром Ядра. Обмен у Ядра: Shift+ПКМ пустой рукой.");
        e("Еда у Ядра", () -> ModItems.SUN_COMB.get(), "Мёд, который помнит прежнее солнце. Обмен у Ядра: Shift+ПКМ пустой рукой.");
        e("Особое", () -> ModItems.CORE_KEY.get(), "Найти во Тьме (/core key) или выковать в Кузне руками: 12 осколков Тьмы, 8 угольков, 4 осколка Света, потом 5 ударов сидя.");
        e("Спутник", () -> ModItems.SMOLDERING_EMBER.get(), WISP);
        e("Спутник", () -> ModItems.WISP_SCARF.get(), "Обновка для Огонька, только для красоты. ПКМ по нему: надеть. Снять: на экране его древа.");
        e("Спутник", () -> ModItems.WISP_GOGGLES.get(), "Обновка для Огонька, только для красоты. ПКМ по нему: надеть. Снять: на экране его древа.");
        e("Спутник", () -> ModItems.WISP_CROWN.get(), "Обновка для Огонька. Такую не сделать: ищи там, где Тьма держит осаду.");
        e("Спутник", () -> ModItems.WISP_SNUFFER.get(), "Обновка для Огонька. Такую не сделать: ищи в сундуках развалин.");
        e("Особое", () -> ModItems.SPHERE.get(), "Из отбитой Цитадели. Сбрасывает древо Лучей и возвращает все Лучи.");
        e("Для гостей", () -> com.snowikss.fadedworld.registry.ModBlocks.GUEST.get("stool").get().asItem(), "Для самых маленьких гостей. Доска в руке меняет дерево мебели, краситель меняет ткань, и ничего не тратится.");
        e("Для гостей", () -> com.snowikss.fadedworld.registry.ModBlocks.GUEST.get("armchair").get().asItem(), "Большому сюда не сесть, а маленькому в самый раз.");
        e("Для гостей", () -> com.snowikss.fadedworld.registry.ModBlocks.GUEST.get("sofa").get().asItem(), "Мягкий и немного скрипучий.");
        e("Для гостей", () -> com.snowikss.fadedworld.registry.ModBlocks.GUEST.get("tea_table").get().asItem(), "Чай на нём не остывает.");
        e("Для гостей", () -> com.snowikss.fadedworld.registry.ModBlocks.GUEST.get("daybed").get().asItem(), "Вдруг гости устанут.");
        e("Для гостей", () -> com.snowikss.fadedworld.registry.ModBlocks.GUEST.get("floor_lamp").get().asItem(), "Тёплый свет для уютного угла.");
        e("Для гостей", () -> com.snowikss.fadedworld.registry.ModBlocks.GUEST.get("shelf").get().asItem(), "Книжки, баночки и чей-то портрет.");
        e("Для гостей", () -> com.snowikss.fadedworld.registry.ModBlocks.GUEST.get("rug").get().asItem(), "Ноги вытирать не обязательно.");
        e("Для гостей", () -> com.snowikss.fadedworld.registry.ModBlocks.GUEST.get("rocking_horse").get().asItem(), "Кто-то точно будет на ней качаться.");
    }

    private int selected;
    private int scroll;

    public KeeperBookScreen() {
        super(Component.literal("Книга Хранителя"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private UiTheme.FadedButton wispTree;

    @Override
    protected void init() {
        wispTree = new UiTheme.FadedButton(listX() + 304, top() + 4, 90, 14, Component.literal("Древо (U)"),
                b -> Net.CHANNEL.sendToServer(new WispActionPacket("open", "")));
        addRenderableWidget(wispTree);
    }

    private int listX() { return width / 2 - 200; }
    private int top() { return 30; }
    private int rows() { return (height - top() - 20) / 18; }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int x = listX();
        if (mx >= x && mx < x + 140 && my >= top()) {
            int i = (int) ((my - top()) / 18) + scroll;
            int row = 0;
            String group = null;
            for (int idx = 0; idx < ENTRIES.size(); idx++) {
                if (!ENTRIES.get(idx).group().equals(group)) {
                    group = ENTRIES.get(idx).group();
                    row++;
                }
                if (row == i) {
                    if (selected != idx) net.minecraft.client.Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(ModSounds.UI_PAGE.get(), 1.0F));
                    selected = idx;
                    return true;
                }
                row++;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        int total = ENTRIES.size() + (int) ENTRIES.stream().map(Entry::group).distinct().count();
        scroll = Math.max(0, Math.min(Math.max(0, total - rows()), scroll - (int) Math.signum(delta)));
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        wispTree.visible = ENTRIES.get(selected).text().equals(WISP) && ClientState.wispLevel > 0;
        int x0 = listX();
        UiTheme.panel(g, x0 - 6, top() - 22, 412, height - top() + 12);
        g.fill(x0 + 144, top() - 4, x0 + 145, height - 16, 0x60FFD27A);
        g.drawString(font, "Книга Хранителя", x0, top() - 15, 0xFFD27A);
        g.fill(x0, top() - 5, x0 + 140, top() - 4, UiTheme.GOLD_DIM);
        // list
        int row = 0;
        String group = null;
        ItemStack hover = ItemStack.EMPTY;
        for (int idx = 0; idx < ENTRIES.size(); idx++) {
            Entry en = ENTRIES.get(idx);
            if (!en.group().equals(group)) {
                group = en.group();
                int y = top() + (row - scroll) * 18;
                if (row >= scroll && row - scroll < rows()) g.drawString(font, group, x0, y + 5, 0x9C8FB8);
                row++;
            }
            int y = top() + (row - scroll) * 18;
            if (row >= scroll && row - scroll < rows()) {
                boolean locked = locked(en);
                if (idx == selected) g.fill(x0 - 2, y - 1, x0 + 140, y + 17, 0x40FFD27A);
                ItemStack st = en.text().equals(TASK) ? TaskHud.icon() : new ItemStack(en.item().get());
                g.renderItem(st, x0 + 2, y);
                String name = en.text().equals(WISP) ? "Огонёк" : en.text().equals(TASK) ? "Задание Ядра" : st.getHoverName().getString();
                g.drawString(font, locked ? "???" : font.plainSubstrByWidth(name, 112), x0 + 22, y + 5, locked ? 0x666066 : 0xE8E2D0);
            }
            row++;
        }
        // page
        Entry en = ENTRIES.get(selected);
        int px = x0 + 154, py = top();
        ItemStack st = new ItemStack(en.item().get());
        CoreRecipes.Recipe core = CoreRecipes.byResult(en.item().get());
        if (en.text().equals(TASK)) {
            taskPage(g, px, py);
            super.render(g, mx, my, pt);
            return;
        }
        if (en.text().equals(WISP)) {
            wispPage(g, px, py);
            super.render(g, mx, my, pt);
            return;
        }
        if (locked(en)) {
            g.drawString(font, "???", px, py, 0xAAAAAA);
            g.drawString(font, "Ядро расскажет об этом после " + core.stage() + "-го разжигания.", px, py + 16, 0x888888);
            super.render(g, mx, my, pt);
            return;
        }
        g.pose().pushPose();
        g.pose().scale(2, 2, 1);
        g.renderItem(st, px / 2, py / 2);
        g.pose().popPose();
        g.drawString(font, st.getHoverName(), px + 38, py + 4, 0xFFD27A);
        g.drawString(font, en.group(), px + 38, py + 18, 0x9C8FB8);
        int ty = py + 42;
        String text = core != null ? core.where() : en.text();
        for (FormattedCharSequence line : font.split(Component.literal(text), 240)) {
            g.drawString(font, line, px, ty, 0xD8D0C0);
            ty += 11;
        }
        ty += 8;
        if (core != null) {
            g.drawString(font, "Сборка у Ядра: брось эти части рядом с Ядром.", px, ty, 0xFFD27A);
            ty += 14;
            int cx = px;
            for (CoreRecipes.Part part : core.parts()) {
                ItemStack ps = new ItemStack(part.item().get(), part.count());
                slot(g, cx, ty);
                g.renderItem(ps, cx + 1, ty + 1);
                g.renderItemDecorations(font, ps, cx + 1, ty + 1);
                if (in(mx, my, cx, ty)) hover = ps;
                cx += 22;
            }
            g.drawString(font, "→", cx + 2, ty + 5, 0xFFD27A);
            slot(g, cx + 14, ty);
            g.renderItem(st, cx + 15, ty + 1);
            ty += 26;
            g.drawString(font, "Нужно разжиганий: " + core.stage() + ". Сколько машин потянет Ядро: 3 + разжигания / 2.", px, ty, 0x888888);
        } else {
            CraftingRecipe r = findCrafting(en.item().get());
            if (r != null) {
                g.drawString(font, "Верстак:", px, ty, 0xFFD27A);
                ty += 14;
                int w = r instanceof ShapedRecipe sr ? sr.getWidth() : 3;
                List<Ingredient> ing = r.getIngredients();
                for (int i = 0; i < 9; i++) {
                    int sx = px + (i % 3) * 20, sy = ty + (i / 3) * 20;
                    slot(g, sx, sy);
                    int col = i % 3, rowI = i / 3;
                    int k = col < w ? rowI * w + col : -1;
                    if (k >= 0 && k < ing.size() && !ing.get(k).isEmpty()) {
                        ItemStack[] opts = ing.get(k).getItems();
                        ItemStack is = opts[(int) ((System.currentTimeMillis() / 1000) % opts.length)];
                        g.renderItem(is, sx + 1, sy + 1);
                        if (in(mx, my, sx, sy)) hover = is;
                    }
                }
                ItemStack res = r.getResultItem(Minecraft.getInstance().level.registryAccess());
                g.drawString(font, "→", px + 66, ty + 25, 0xFFD27A);
                slot(g, px + 80, ty + 20);
                g.renderItem(res, px + 81, ty + 21);
                g.renderItemDecorations(font, res, px + 81, ty + 21);
            }
        }
        if (!hover.isEmpty()) g.renderTooltip(font, hover, mx, my);
        super.render(g, mx, my, pt);
    }

    /** The Core's task of this player, so that nobody has to remember it. */
    private void taskPage(GuiGraphics g, int px, int py) {
        boolean active = TaskHud.active(), done = TaskHud.done();
        g.pose().pushPose();
        g.pose().scale(2, 2, 1);
        g.renderItem(TaskHud.icon(), px / 2, py / 2);
        g.pose().popPose();
        g.drawString(font, "Задание Ядра", px + 38, py + 4, 0xFFD27A);
        var t = TaskHud.task;
        g.drawString(font, !active ? "Сейчас задания нет" : done ? "Выполнено" : "Принеси: " + t.amount() + " " + t.name(), px + 38, py + 18, done ? 0xB8D888 : 0xE8E2D0);
        int ty = py + 44;
        String text = "Задание появится утром или после разжигания.";
        if (active) {
            TaskHud.bar(g, px, ty, 236, 8, t.delivered() / (float) Math.max(1, t.amount()));
            ty += 14;
            g.drawString(font, "Сдано " + t.delivered() + " из " + t.amount(), px, ty, 0xE8E2D0);
            if (!done) g.drawString(font, "С собой: " + TaskHud.carried(), px + 130, ty, 0x9A9088);
            ty += 18;
            text = done ? "Следующее Ядро даст после разжигания." : "Возьми в руку и нажми ПКМ по Ядру. Можно сдавать частями."
                    + (t.canReroll() ? " Не нравится задание? Один раз за разжигание можно попросить другое: ПКМ пустой рукой по Ядру." : "");
        }
        for (FormattedCharSequence line : font.split(Component.literal(text), 240)) {
            g.drawString(font, line, px, ty, 0xD8D0C0);
            ty += 11;
        }
        g.drawString(font, "Строка на экране: клавиша " + ClientEvents.TASK_KEY.getTranslatedKeyMessage().getString(), px, ty + 8, 0x888888);
    }

    /** What the small light is now and what it has learned. Nothing about what comes later. */
    private void wispPage(GuiGraphics g, int px, int py) {
        int lvl = ClientState.wispLevel;
        if (lvl <= 0) {
            g.drawString(font, "???", px, py, 0xAAAAAA);
            g.drawString(font, "Пока здесь пусто.", px, py + 16, 0x888888);
            return;
        }
        float t = (System.currentTimeMillis() % 100000) / 1000F;
        int cx = px + 16, cy = py + 14;
        int r = 6 + lvl;
        for (int i = r + 6; i > 0; i--) {
            int a = (int) (110 * (1 - i / (float) (r + 7)) * (0.8F + 0.2F * net.minecraft.util.Mth.sin(t * 3)));
            g.fill(cx - i, cy - i / 2, cx + i, cy + i / 2, a << 24 | 0xFFA040);
        }
        g.fill(cx - 3, cy - 3, cx + 3, cy + 3, 0xFFFFE6B0);
        g.drawString(font, "Огонёк", px + 38, py + 4, 0xFFD27A);
        g.drawString(font, "Спутник · ступень " + lvl, px + 38, py + 18, 0x9C8FB8);
        int ty = py + 42;
        // Progress to the next step.
        if (ClientState.wispProgress < 100) {
            g.drawString(font, "До следующей ступени:", px, ty, 0xD8D0C0);
            ty += 12;
            g.fill(px, ty, px + 160, ty + 6, 0xFF2A2430);
            g.fill(px + 1, ty + 1, px + 1 + (int) (158 * ClientState.wispProgress / 100F), ty + 5, 0xFFE8A040);
            ty += 14;
        }
        g.drawString(font, "Что умеет:", px, ty, 0xFFD27A);
        ty += 12;
        if (ClientState.wispNodes.isEmpty()) {
            g.drawString(font, "пока ничего", px + 6, ty, 0x888888);
            ty += 11;
        }
        StringBuilder known = new StringBuilder();
        for (WispTree.Skill s : WispTree.SKILLS) {
            if (!ClientState.wispNodes.contains(s.id())) continue;
            if (known.length() > 0) known.append(", ");
            known.append(s.title()).append(' ').append(WispTree.roman(WispTree.rank(s, ClientState.wispUses.getOrDefault(s.id(), 0F))));
        }
        for (FormattedCharSequence line : font.split(Component.literal(known.toString()), 234)) {
            g.drawString(font, line, px + 6, ty, 0xE8E2D0);
            ty += 11;
        }
        ty += 8;
        for (FormattedCharSequence line : font.split(Component.literal("Растёт, когда ты подолгу смотришь на него и кормишь его. Больше всего любит тлеющие угольки. Учится тому, что ты делаешь чаще всего, а умения крепнут от дела."), 240)) {
            g.drawString(font, line, px, ty, 0x9A9088);
            ty += 11;
        }
    }

    private static boolean in(int mx, int my, int x, int y) {
        return mx >= x && mx < x + 18 && my >= y && my < y + 18;
    }

    private static void slot(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + 18, y + 18, 0xFF2A2430);
        g.fill(x + 1, y + 1, x + 17, y + 17, 0xFF3A3242);
    }

    private static boolean locked(Entry en) {
        CoreRecipes.Recipe core = CoreRecipes.byResult(en.item().get());
        return core != null && ClientState.stage < core.stage();
    }

    private static CraftingRecipe findCrafting(Item item) {
        var level = Minecraft.getInstance().level;
        if (level == null) return null;
        for (CraftingRecipe r : level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            if (r.getResultItem(level.registryAccess()).is(item)) return r;
        }
        return null;
    }
}
