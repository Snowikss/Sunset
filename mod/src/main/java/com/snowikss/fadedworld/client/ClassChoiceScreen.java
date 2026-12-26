package com.snowikss.fadedworld.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.client.model.PathGarbRenderer;
import com.snowikss.fadedworld.game.Callings;
import com.snowikss.fadedworld.game.Rays;
import com.snowikss.fadedworld.network.CallingActionPacket;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.network.RaysActionPacket;
import com.snowikss.fadedworld.registry.ModItems;
import com.snowikss.fadedworld.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * The Core offers its strength: four portraits, and under them what the picked one can do, what it costs and its key skill.
 * One click to look, the button to take. Portraits and signs: tools/gui/class_art.py.
 */
public class ClassChoiceScreen extends Screen {
    private static final ResourceLocation PORTRAITS = new ResourceLocation(FadedWorld.MODID, "textures/gui/class_portraits.png");

    /** Grass that stands before the Grower. */
    private static final ResourceLocation FRONT = new ResourceLocation(FadedWorld.MODID, "textures/gui/class_front.png");
    /** How each figure stands: aside, turned, legs, right arm, how much it moves, the time it starts with. The same as in tools/preview (classShot). */
    private static final float[][] STANCE = {{0, 20, 0.28F, 1.15F, 0.4F, 230}, {-0.05F, -24, -0.55F, -0.5F, 0.8F, 330}, {0.22F, -26, 0.15F, 1.5F, 0.2F, 262}, {-0.08F, 16, 0.3F, 0.32F, 0.4F, 300}};

    private static final String[] MOTTO = {"Щит и огонь", "Его не видно", "Сердце дома", "Живые руки"};
    private static final String[][] CAN = {
            {"Понемногу светится и очищает больную землю под ногами", "Разломы закрывает быстрее", "Ударом может ослепить врага", "Во Тьме враги бьют его слабее"},
            {"Проходит сквозь Стену сам, поначалу на полторы минуты", "Тьма слабее портит его вещи", "Враги замечают его поздно, а на Shift почти не видят", "Во Тьме бегает быстрее остальных"},
            {"У Ядра быстро лечится, бегает и ускоряет разжигание", "Ядро просит у него меньше и само бьёт теней рядом с ним", "Смотрит через Ядро за напарником и шлёт ему луч", "Ставит во Тьме Уголёк, свой кусочек дома"},
            {"Рядом с ним всё растёт вчетверо быстрее", "Иногда собирает с грядки намного больше", "По траве бегает быстрее остальных", "Светлячки быстрее к нему привыкают, и Ядру это нравится"}};
    private static final String[] PRICE = {"Во Тьме его видно издалека, и ходит он там медленнее", "За силу невидимости Ядро потом просит больше",
            "Во Тьме без Уголька силы молчат, а она давит вдвое сильнее", "В бою до ключевого навыка он обычный боец"};
    private static final String[] KEY_TEXT = {"Ставит фонарь и бьёт по нему: урон всем врагам вокруг, грязь выгорает", "Исчезает для всех живых. Друзья видят мягкий фиолетовый контур",
            "У Ядра взлетает и бьёт из особого лука. Во Тьме светится сам", "Покрывается травой: шипы, +40% к защите, вокруг всё растёт"};

    private int picked, age, waiting;
    private boolean sent;
    private final float[] lift = new float[4];
    private PlayerModel<LocalPlayer> body;
    private int x0, top, cw, ch, gap;
    private int bx, by, bw;

    public ClassChoiceScreen(int first) {
        super(Component.literal("Выбор пути"));
        picked = Mth.clamp(first, 0, 3);
    }

    public static void open(int first) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof ClassChoiceScreen) return;
        if (mc.screen != null && mc.player != null) mc.player.closeContainer();
        mc.setScreen(new ClassChoiceScreen(first));
        mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.UI_RAYS_OPEN.get(), 0.8F, 0.8F));
    }

    void waiting(int n) {
        waiting = n;
    }

    static int color(int i) {
        return RaysScreen.color(Rays.Branch.values()[i]);
    }

    private float small() {
        return width < 560 || height < 300 ? 0.75F : 1;
    }

    private int panelH() {
        return (int) (108 * small()) + 6;
    }

    @Override
    protected void init() {
        if (minecraft.player != null) {
            boolean slim = "slim".equals(minecraft.player.getModelName());
            body = new PlayerModel<>(minecraft.getEntityModels().bakeLayer(slim ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER), slim);
            body.young = false;
        }
        top = 36;
        int room = height - panelH() - 8 - top - 6;
        gap = width > 500 ? 10 : 8;
        cw = Math.max(20, (int) Math.min((room - 14) * 2 / 3F, (width - 5 * gap) / 4F));
        ch = cw * 3 / 2;
        x0 = (width - cw * 4 - gap * 3) / 2;
    }

    @Override
    public void tick() {
        age++;
        for (int i = 0; i < 4; i++) lift[i] += ((i == picked ? 1 : 0) - lift[i]) * 0.35F;
    }

    private int at(double mx, double my) {
        for (int i = 0; i < 4; i++) if (mx >= x0 + i * (cw + gap) && mx < x0 + i * (cw + gap) + cw && my >= top - 2 && my < top + ch + 6) return i;
        return -1;
    }

    private boolean onButton(double mx, double my) {
        return mx >= bx && mx < bx + bw && my >= by && my < by + 15;
    }

    private boolean onLater(double mx, double my) {
        return mx > width - 50 && my < 14 && !sent;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int i = at(mx, my);
        if (sent) return true;
        if (i >= 0) pick(i);
        else if (onButton(mx, my) && age > 12) take();
        else if (onLater(mx, my)) {
            Net.CHANNEL.sendToServer(new CallingActionPacket(CallingActionPacket.LATER));
            leave();
        }
        return true;
    }

    private void pick(int i) {
        if (picked == i) return;
        picked = i;
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.UI_RAYS_HOVER.get(), 0.85F + i * 0.08F, 0.6F));
    }

    private void take() {
        sent = true;
        Net.CHANNEL.sendToServer(new RaysActionPacket("class", Rays.Branch.values()[picked].id));
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ESCAPE) return true;
        if (!sent) {
            if (key == GLFW.GLFW_KEY_LEFT) pick((picked + 3) % 4);
            if (key == GLFW.GLFW_KEY_RIGHT) pick((picked + 1) % 4);
            if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) && age > 12) take();
        }
        return true;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    void leave() {
        minecraft.setScreen(null);
    }

    // ---------------------------------------------------------------- drawing

    /** Text of any size; x is the left edge or the middle. */
    private void put(GuiGraphics g, FormattedCharSequence s, float x, float y, int color, float k, boolean middle) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(k, k, 1);
        g.drawString(font, s, middle ? -font.width(s) / 2 : 0, 0, color, true);
        g.pose().popPose();
    }

    private void middle(GuiGraphics g, String s, float x, float y, int color, float k, float most) {
        FormattedCharSequence t = Component.literal(s).getVisualOrderText();
        put(g, t, x, y, color, Math.min(k, most / Math.max(1, font.width(t))), true);
    }

    private float wrap(GuiGraphics g, String s, float x, float y, float w, int color, float k) {
        for (FormattedCharSequence l : font.split(Component.literal(s), (int) (w / k))) {
            put(g, l, x, y, color, k, false);
            y += 9.5F * k;
        }
        return y;
    }

    private void bold(GuiGraphics g, String s, float x, float y, int color, float k) {
        put(g, Component.literal(s).withStyle(ChatFormatting.BOLD).getVisualOrderText(), x, y, color, k, false);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        float in = Mth.clamp((age + pt) / 14, 0, 1), k = small(), pulse = 0.5F + 0.5F * Mth.sin((age + pt) * 0.12F);
        g.fill(0, 0, width, height, (int) (0xE4 * in) << 24 | 0x05030A);
        if (in < 0.15F) return;
        float wide = width - 60;
        middle(g, "«Я могу дать вам силу, которая нам поможет. Это немного, но пока это всё, что я могу.", width / 2F, 9, 0xFFF4D9A0, 0.9F, wide);
        middle(g, "Выбирайте с умом: больше я дать не смогу»", width / 2F, 20, 0xFFF4D9A0, 0.9F, wide);
        if (!sent) middle(g, "Позже", width - 24, 4, onLater(mx, my) ? 0xFFFFE2A8 : 0xFF6E6658, 0.75F, 44);

        for (int i = 0; i < 4; i++) card(g, i, x0 + i * (cw + gap), top + Math.round(4 * (1 - lift[i])), i == at(mx, my), pulse, k);

        int ph = panelH(), pw = Math.min(width - 12, 620), px = (width - pw) / 2, py = height - ph - 4, c = color(picked);
        WispArt.panel(g, px, py, pw, ph);
        float a = pw * 0.45F, b = pw * 0.20F, x = px + 12, y0 = py + 10, y = y0 + 12 * k;
        bold(g, "Умеет с самого начала", x, y0, c, k);
        for (String s : CAN[picked]) {
            int d = Math.round(y + 3 * k);
            g.fill((int) x, d, (int) x + 2, d + 2, c);
            y = wrap(g, s, x + 7, y, a - 20, 0xFFE6DECC, k) + 1;
        }
        x += a;
        bold(g, "Расплата", x, y0, 0xFFD07060, k);
        wrap(g, PRICE[picked], x, y0 + 12 * k, b - 10, 0xFFC8BEB0, k);
        x += b;
        float w = pw - 24 - a - b;
        int m = (int) (30 * k);
        CallingClient.icon(g, CallingClient.KEY_ICON[picked], (int) x, (int) y0, m, true);
        Rays.Node key = Rays.node(Rays.keyOf(Rays.Branch.values()[picked]));
        bold(g, key == null ? "" : key.title(), x + m + 5, y0 + 2, c, Math.min(k, (w - m - 5) / Math.max(1, font.width(Component.literal(key == null ? "" : key.title()).withStyle(ChatFormatting.BOLD)))));
        put(g, Component.literal("ключевой навык, " + ClientEvents.WISP_MENU_KEY.getTranslatedKeyMessage().getString()).getVisualOrderText(), x + m + 5, y0 + 3 + 11 * k, 0xFF9C8A6E, k * 0.9F, false);
        wrap(g, KEY_TEXT[picked], x, y0 + m + 3, w, 0xFFE6DECC, k);

        bx = (int) x;
        by = py + ph - 24;
        bw = (int) w;
        boolean on = onButton(mx, my) && !sent;
        g.fill(bx, by, bx + bw, by + 15, sent ? 0xFF3A3440 : on ? 0xFFFFE0A0 : RaysScreen.blend(0xFFB08040, 0xFFFFE0A0, pulse * 0.5F));
        g.fill(bx + 1, by + 1, bx + bw - 1, by + 14, sent ? 0xFF1A161E : on ? 0xFF5E4122 : 0xFF46301A);
        middle(g, !sent ? "Это мой путь" : waiting > 0 ? "Ждём остальных: " + waiting : "Да будет так", bx + bw / 2F, by + 4, sent ? 0xFF9C8A6E : 0xFFFFE6B4, 1, bw - 4);
    }

    private void card(GuiGraphics g, int i, int x, int y, boolean hover, float pulse, float k) {
        int c = color(i);
        float l = lift[i];
        if (l > 0.05F) for (int r = 7; r > 0; r--) {
            int al = (int) ((8 - r) * (3 + 2 * pulse) * l);
            g.fill(x - r, y - r, x + cw + r, y + ch + r, al << 24 | c & 0xFFFFFF);
        }
        int edge = RaysScreen.blend(RaysScreen.blend(c, 0xFF000000, hover ? 0.3F : 0.55F), c, l);
        g.fill(x - 1, y - 1, x + cw + 1, y + ch + 1, edge);
        float light = Mth.lerp(l, hover ? 0.8F : 0.6F, 1);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor(light, light, light, 1);
        g.blit(PORTRAITS, x, y, cw, ch, i * 320, 0, 320, 480, 1280, 480);
        figure(g, i, x, y, light);
        g.pose().pushPose();
        g.pose().translate(0, 0, 300);
        if (i == Rays.Branch.BINDER.ordinal()) {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            g.setColor(light, light, light, 1);
            g.blit(FRONT, x, y, cw, ch, 0, 0, 320, 480, 320, 480);
        }
        g.setColor(1, 1, 1, 1);
        g.fillGradient(x, y + ch - 28, x + cw, y + ch, 0x0006040A, 0xE606040A);
        Rays.Branch b = Rays.Branch.values()[i];
        String name = font.width(b.title) * k > cw - 6 ? b.title.split(" ")[0] : b.title;
        middle(g, name, x + cw / 2F, y + ch - 11 - 10 * k, c, k, cw - 4);
        middle(g, MOTTO[i], x + cw / 2F, y + ch - 2 - 10 * k, 0xFFC8BEAC, k * 0.9F, cw - 4);
        List<String> who = taken(i);
        if (!who.isEmpty()) {
            g.fill(x, y, x + cw, y + 11, 0xBE06040A);
            middle(g, String.join(", ", who), x + cw / 2F, y + 2, 0xFFE8DFCC, 0.8F, cw - 4);
        }
        g.pose().popPose();
    }

    /** The player themselves, in their own skin, dressed for this path. */
    private void figure(GuiGraphics g, int i, int x, int y, float light) {
        LocalPlayer p = minecraft.player;
        if (p == null || body == null) return;
        float[] s = STANCE[i];
        float time = age + minecraft.getFrameTime(), size = ch / 2.72F, breath = Mth.sin(time * 0.07F + i) * 0.03F;
        for (ModelPart m : new ModelPart[]{body.head, body.body, body.rightArm, body.leftArm, body.rightLeg, body.leftLeg}) m.setRotation(0, 0, 0);
        body.head.yRot = Mth.sin(time * 0.03F + i * 2) * 0.12F;
        body.rightArm.xRot = -s[3] + breath;
        body.leftArm.xRot = s[2] - breath;
        body.rightArm.zRot = 0.03F + breath * 0.5F;
        body.leftArm.zRot = -0.03F - breath * 0.5F;
        body.rightLeg.xRot = s[2];
        body.leftLeg.xRot = -s[2];
        body.hat.copyFrom(body.head);
        body.jacket.copyFrom(body.body);
        body.rightSleeve.copyFrom(body.rightArm);
        body.leftSleeve.copyFrom(body.leftArm);
        body.rightPants.copyFrom(body.rightLeg);
        body.leftPants.copyFrom(body.leftLeg);

        g.flush();
        g.enableScissor(x, y, x + cw, y + ch);
        PoseStack ps = g.pose();
        ps.pushPose();
        // The steps of the inventory screen, seen from the other side.
        ps.translate(x + cw / 2F, y + ch * 0.868F, 150);
        ps.mulPoseMatrix(new Matrix4f().scaling(size, size, -size));
        ps.mulPose(Axis.ZP.rotationDegrees(180));
        ps.mulPose(Axis.YP.rotationDegrees(180));
        ps.translate(s[0], 0, 0);
        ps.mulPose(Axis.YP.rotationDegrees(180 - s[1]));
        ps.scale(-0.9375F, -0.9375F, 0.9375F);
        ps.translate(0, -1.501F, 0);
        Lighting.setupForEntityInInventory();
        g.setColor(light, light, light, 1);
        var buffers = g.bufferSource();
        body.renderToBuffer(ps, buffers.getBuffer(RenderType.entityTranslucent(p.getSkinTextureLocation())), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
        if (i == Rays.Branch.LIGHT.ordinal()) {
            ps.pushPose();
            body.translateToHand(HumanoidArm.RIGHT, ps);
            ps.mulPose(Axis.XP.rotationDegrees(-90));
            ps.mulPose(Axis.YP.rotationDegrees(180));
            ps.translate(0.0625F, 0.125F, -0.625F);
            minecraft.getItemRenderer().renderStatic(new ItemStack(ModItems.LIGHT_LANTERN.get()), ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, ps, buffers, minecraft.level, 0);
            ps.popPose();
        }
        g.flush();
        PathGarbRenderer.figure(ps, buffers, LightTexture.FULL_BRIGHT, body, i, s[4], s[5] + time);
        g.flush();
        ps.popPose();
        Lighting.setupFor3DItems();
        g.disableScissor();
    }

    /** Who has already gone this way. */
    private List<String> taken(int i) {
        List<String> out = new ArrayList<>();
        if (minecraft.getConnection() == null) return out;
        for (var p : minecraft.getConnection().getOnlinePlayers()) {
            if ((Callings.LOOKS.getOrDefault(p.getProfile().getId(), 0) & 7) == i + 1) out.add(p.getProfile().getName());
        }
        return out;
    }
}
