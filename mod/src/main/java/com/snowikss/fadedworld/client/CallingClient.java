package com.snowikss.fadedworld.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.entity.KeeperBody;
import com.snowikss.fadedworld.game.Callings;
import com.snowikss.fadedworld.game.Rays;
import com.snowikss.fadedworld.network.CallingActionPacket;
import com.snowikss.fadedworld.network.CallingPacket;
import com.snowikss.fadedworld.network.Net;
import com.snowikss.fadedworld.network.WispActionPacket;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.UUID;

/** What the classes look like and how they are played: the key, the sign by the hotbar, the view through the Core, the scarf, the grass and the bow. */
@Mod.EventBusSubscriber(modid = FadedWorld.MODID, value = Dist.CLIENT)
public final class CallingClient {
    /** Cells of class_icons.png, see tools/gui/class_art.py. */
    static final int VEIL = 0, FLARE = 1, BOW = 2, BLOOM = 3, BEAM = 4, WATCH = 5, EMBER = 6, SPROUT = 7, HOUR = 8;
    static final int COLS = 10, ROWS = 3;
    /** The great skills with pictures of their own, by the ids of Rays; they follow the cells above. */
    static final List<String> SKILLS = List.of("l1", "l2", "lb", "l3", "l4", "l7", "s1", "s2", "s3", "s4", "s7", "k1", "k2", "k3", "k7", "b1", "bh", "bl", "bt", "b7");
    /** By the order of the classes. */
    static final int[] KEY_ICON = {FLARE, VEIL, BOW, BLOOM};
    private static final ResourceLocation ART = new ResourceLocation(FadedWorld.MODID, "textures/gui/class_icons.png");
    private static final ResourceLocation ART_SMALL = new ResourceLocation(FadedWorld.MODID, "textures/gui/class_icons_small.png");
    private static final ResourceLocation LEAVES = new ResourceLocation(FadedWorld.MODID, "textures/entity/overgrown.png");
    private static final ModelLayerLocation GROWN = new ModelLayerLocation(new ResourceLocation(FadedWorld.MODID, "overgrown"), "main");

    private static int ready, wait = 1, active, breath, breathLeft, noise, beam;

    // ---------------------------------------------------------------- news from the server

    public static void onPacket(CallingPacket p) {
        Callings.LOOKS.clear();
        Callings.LOOKS.putAll(p.looks());
        ready = p.ready();
        wait = Math.max(1, p.pause());
        active = p.active();
        breath = p.breath();
        breathLeft = p.breathLeft();
        noise = p.noise();
        beam = p.beam();
        Minecraft mc = Minecraft.getInstance();
        if (p.screen() == CallingPacket.OPEN) ClassChoiceScreen.open(2);
        if (mc.screen instanceof ClassChoiceScreen s) {
            s.waiting(p.waiting());
            if (p.screen() == CallingPacket.CLOSE) s.leave();
        }
    }

    private static boolean me(int flag) {
        LocalPlayer p = Minecraft.getInstance().player;
        return p != null && Callings.shows(p, flag);
    }

    /** The class whose key skill is open, or null. */
    private static Rays.Branch keyed() {
        Rays.Branch b = Rays.Branch.of(RaysScreen.rayClass);
        return b != null && RaysScreen.NODES.contains(Rays.keyOf(b)) ? b : null;
    }

    private static void send(int what) {
        Net.CHANNEL.sendToServer(new CallingActionPacket(what));
    }

    // ---------------------------------------------------------------- the key and the mouse

    /** Ticks the key is already down; -1 = the menu has been opened by this press. */
    private static int held;
    private static final int HOLD = 6;

    /** A short press is the key skill, a long one the orders of the small light. Without a key skill the key works as it always did. */
    static void key(Minecraft mc) {
        var k = ClientEvents.WISP_MENU_KEY;
        boolean click = false;
        while (k.consumeClick()) click = true;
        if (mc.player == null || mc.screen != null) {
            held = 0;
            return;
        }
        if (me(Callings.WATCHING)) {
            if (click) send(CallingActionPacket.KEY);
            return;
        }
        if (keyed() == null) {
            if (click) Net.CHANNEL.sendToServer(new WispActionPacket("menu", ""));
            return;
        }
        if (k.isDown()) {
            if (held >= 0 && (click || held > 0) && ++held >= HOLD) {
                held = -1;
                Net.CHANNEL.sendToServer(new WispActionPacket("menu", ""));
            }
        } else {
            if (held > 0 || click && held == 0) send(CallingActionPacket.KEY);
            held = 0;
        }
    }

    private static CameraType before;
    private static double liftY = Double.NaN;
    private static int shot;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (e.phase == TickEvent.Phase.END) {
            if (mc.isPaused()) return;
            key(mc);
            ready = Math.max(0, ready - 1);
            active = Math.max(0, active - 1);
            beam = Math.max(0, beam - 1);
            shot = Math.max(0, shot - 1);
            if (p != null && bowReady() && mc.screen == null && mc.options.keyAttack.isDown()) shoot(p);
            return;
        }
        giveBack();
        if (p == null) return;
        boolean watching = me(Callings.WATCHING) && mc.getCameraEntity() != p;
        if (watching) {
            follow(p, mc.getCameraEntity());
            if (before == null) {
                before = mc.options.getCameraType();
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            }
            if (mc.screen == null) {
                // The spectator's own menu and everything else a hand could do stay asleep.
                boolean next = false;
                while (mc.options.keyUse.consumeClick()) next = true;
                boolean ray = false;
                while (mc.options.keyAttack.consumeClick()) ray = true;
                for (var k : mc.options.keyHotbarSlots) while (k.consumeClick()) { }
                while (mc.options.keyPickItem.consumeClick()) { }
                if (next) send(CallingActionPacket.NEXT);
                if (ray) send(CallingActionPacket.KEY);
            }
        } else if (before != null) {
            mc.options.setCameraType(before);
            before = null;
        }
        if (me(Callings.LIFTED) && !p.isSpectator()) {
            if (Double.isNaN(liftY)) liftY = p.getY() + 1;
            Vec3 v = p.getDeltaMovement();
            double up = Mth.clamp((liftY + Mth.sin(p.tickCount * 0.12F) * 0.06 - p.getY()) * 0.3, -0.2, 0.25);
            p.setDeltaMovement(v.x * 0.6, up, v.z * 0.6);
            p.fallDistance = 0;
        } else liftY = Double.NaN;
    }

    /**
     * The server moves the one who watches along with the watched one, the game's client does not: it would still measure the way to the Wall
     * from where the view began. So the darkness beyond the Wall, its fog, specks and sounds were missing for whoever looked through the Core.
     */
    private static void follow(LocalPlayer p, net.minecraft.world.entity.Entity on) {
        if (on == null || on.isRemoved()) return;
        p.setPos(on.getX(), on.getY(), on.getZ());
        p.xo = p.xOld = on.xo;
        p.yo = p.yOld = on.yo;
        p.zo = p.zOld = on.zo;
        p.setDeltaMovement(Vec3.ZERO);
    }

    private static boolean bowReady() {
        return me(Callings.LIFTED) && !me(Callings.TORCH);
    }

    private static void shoot(LocalPlayer p) {
        if (shot > 0) return;
        shot = 9;
        send(CallingActionPacket.SHOT);
        p.swing(InteractionHand.MAIN_HAND);
    }

    /** While the bow is out, the hand neither digs nor hits. */
    @SubscribeEvent
    public static void hand(InputEvent.InteractionKeyMappingTriggered e) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || !e.isAttack() || !bowReady()) return;
        e.setSwingHand(false);
        e.setCanceled(true);
        shoot(p);
    }

    @SubscribeEvent
    public static void left(ClientPlayerNetworkEvent.LoggingOut e) {
        Callings.LOOKS.clear();
        ready = active = breath = breathLeft = noise = beam = held = 0;
        if (before != null) Minecraft.getInstance().options.setCameraType(before);
        before = null;
        liftY = Double.NaN;
    }

    // ---------------------------------------------------------------- the picture on the screen

    static void icon(GuiGraphics g, int i, int x, int y, int size, boolean awake) {
        boolean small = size * Minecraft.getInstance().getWindow().getGuiScale() <= 64;
        int c = small ? 48 : 128;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.blit(small ? ART_SMALL : ART, x, y, size, size, i % COLS * c, (i / COLS + (awake ? 0 : ROWS)) * c, c, c, c * COLS, c * ROWS * 2);
    }

    static void overlay(GuiGraphics g, float pt, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.options.hideGui || com.snowikss.fadedworld.client.fx.Cinema.playing()) return;
        if (me(Callings.WATCHING)) {
            view(g, mc, w, h);
            return;
        }
        if (p.isSpectator()) return;
        int size = 20, x = w / 2 - 91 - 29 - size - 4, y = h - size - 1;
        Rays.Branch b = keyed();
        if (b != null) {
            boolean full = ready <= 0 || active > 0;
            icon(g, KEY_ICON[b.ordinal()], x, y, size, full);
            if (!full) {
                // It wakes from below.
                int up = Math.round(size * (1 - Math.min(1, ready / (float) wait)));
                g.enableScissor(x, y + size - up, x + size, y + size);
                icon(g, KEY_ICON[b.ordinal()], x, y, size, true);
                g.disableScissor();
                String s = String.valueOf((ready + 19) / 20);
                g.drawString(mc.font, s, x + size / 2 - mc.font.width(s) / 2, y + 7, 0xFFFFFFFF, true);
            } else if (active > 0) {
                int c = RaysScreen.color(b);
                g.renderOutline(x - 1, y - 1, size + 2, size + 2, c);
                String s = String.valueOf((active + 19) / 20);
                g.drawString(mc.font, s, x + size - mc.font.width(s) + 2, y + size - 7, c, true);
            }
        }
        // A Shadow's breath beyond the Wall: only while it is being spent or comes back.
        if (breath > 0 && breathLeft < breath) {
            int top = b != null ? y - 6 : h - 8, len = Math.round(size * breathLeft / (float) breath);
            boolean low = breathLeft < 30 && p.tickCount / 5 % 2 == 0;
            g.fill(x - 1, top - 1, x + size + 1, top + 3, 0xC0100A18);
            g.fill(x, top, x + len, top + 2, low ? 0xFFE05070 : 0xFF9A6BD8);
            String s = breathLeft / 60 + ":" + (breathLeft % 60 < 10 ? "0" : "") + breathLeft % 60;
            g.drawString(mc.font, s, x + size / 2 - mc.font.width(s) / 2, top - 11, low ? 0xFFE05070 : 0xFFC9A8EE, true);
        }
    }

    private static void view(GuiGraphics g, Minecraft mc, int w, int h) {
        if (noise > 0) {
            var r = net.minecraft.util.RandomSource.create(mc.level == null ? 0 : mc.level.getGameTime() / 2);
            g.drawManaged(() -> {
                // Thin: the darkness itself is on the picture already.
                g.fill(0, 0, w, h, noise * 55 / 100 << 24 | 0x060A12);
                for (int i = 0; i < noise * 6; i++) {
                    int x = r.nextInt(w), y = r.nextInt(h), l = 1 + r.nextInt(14);
                    g.fill(x, y, x + l, y + 1, (20 + r.nextInt(70)) << 24 | (r.nextBoolean() ? 0x9FD8E8 : 0x101820));
                }
                int band = r.nextInt(h);
                g.fill(0, band, w, band + 3 + r.nextInt(8), 0x1E9FD8E8);
            });
        }
        // The edge of the Core's sight.
        g.fillGradient(0, 0, w, 36, 0x905FC8D8, 0x005FC8D8);
        g.fillGradient(0, h - 36, w, h, 0x005FC8D8, 0x905FC8D8);
        var on = mc.getCameraEntity();
        if (on != null) g.drawCenteredString(mc.font, on.getName(), w / 2, 12, 0xFFDDF6FF);
        icon(g, BEAM, w / 2 - 12, h - 44, 24, beam <= 0);
        if (beam > 0) g.drawCenteredString(mc.font, String.valueOf((beam + 19) / 20), w / 2, h - 36, 0xFFFFFFFF);
        g.drawCenteredString(mc.font, ClientEvents.WISP_MENU_KEY.getTranslatedKeyMessage().getString() + ": луч · ПКМ: другой · " + mc.options.keyShift.getTranslatedKeyMessage().getString() + ": назад", w / 2, h - 14, 0xFFBFE6F0);
    }

    // ---------------------------------------------------------------- bodies

    private static ItemStack[] taken;
    private static Inventory of;

    /** Under the scarf neither armour nor what is in the hands may be seen; in the air by the Core the hand holds the bow. Only for the time of drawing. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void before(RenderPlayerEvent.Pre e) {
        giveBack();
        var p = e.getEntity();
        boolean veil = Callings.shows(p, Callings.VEILED) && p.isInvisible(), bow = Callings.shows(p, Callings.LIFTED) && !Callings.shows(p, Callings.TORCH);
        if (!veil && !bow) return;
        of = p.getInventory();
        taken = new ItemStack[6];
        for (int i = 0; i < 4; i++) taken[i] = of.armor.get(i);
        taken[4] = of.items.get(of.selected);
        taken[5] = of.offhand.get(0);
        if (veil) for (int i = 0; i < 4; i++) of.armor.set(i, ItemStack.EMPTY);
        of.items.set(of.selected, bow ? new ItemStack(ModItems.CORE_BOW.get()) : ItemStack.EMPTY);
        of.offhand.set(0, ItemStack.EMPTY);
        // The game has set the arms by now, by what was in the hands before.
        var model = e.getRenderer().getModel();
        model.rightArmPose = model.leftArmPose = HumanoidModel.ArmPose.EMPTY;
        if (bow && p.getMainArm() == HumanoidArm.RIGHT) model.rightArmPose = HumanoidModel.ArmPose.BOW_AND_ARROW;
        if (bow && p.getMainArm() == HumanoidArm.LEFT) model.leftArmPose = HumanoidModel.ArmPose.BOW_AND_ARROW;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void after(RenderPlayerEvent.Post e) {
        giveBack();
    }

    private static void giveBack() {
        if (taken == null) return;
        for (int i = 0; i < 4; i++) of.armor.set(i, taken[i]);
        of.items.set(of.selected, taken[4]);
        of.offhand.set(0, taken[5]);
        taken = null;
        of = null;
    }

    @SubscribeEvent
    public static void ownHand(RenderHandEvent e) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || !bowReady()) return;
        e.setCanceled(true);
        if (e.getHand() != InteractionHand.MAIN_HAND) return;
        PoseStack pose = e.getPoseStack();
        pose.pushPose();
        float back = shot / 9F;
        pose.translate(0.56F, -0.52F + Mth.sin((p.tickCount + e.getPartialTick()) * 0.1F) * 0.01F, -0.72F + back * back * 0.12F);
        Minecraft.getInstance().getEntityRenderDispatcher().getItemInHandRenderer().renderItem(p, new ItemStack(ModItems.CORE_BOW.get()), ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, false, pose,
                e.getMultiBufferSource(), LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    static void layers(EntityRenderersEvent.RegisterLayerDefinitions e) {
        e.registerLayerDefinition(GROWN, () -> LayerDefinition.create(HumanoidModel.createMesh(new CubeDeformation(0.45F), 0), 64, 32));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static void add(EntityRenderersEvent.AddLayers e) {
        for (String skin : e.getSkins()) {
            Object r = e.getSkin(skin);
            if (r instanceof LivingEntityRenderer lr) lr.addLayer(new Grass(lr, e.getEntityModels().bakeLayer(GROWN)));
        }
    }

    /** A coat of leaves over everything they wear. */
    private static final class Grass extends RenderLayer<AbstractClientPlayer, HumanoidModel<AbstractClientPlayer>> {
        private final HumanoidModel<AbstractClientPlayer> coat;

        Grass(RenderLayerParent<AbstractClientPlayer, HumanoidModel<AbstractClientPlayer>> parent, ModelPart root) {
            super(parent);
            coat = new HumanoidModel<>(root);
        }

        @Override
        public void render(PoseStack ps, MultiBufferSource buffers, int light, AbstractClientPlayer who, float limb, float amount, float partial, float age, float yaw, float pitch) {
            if (!Callings.shows(who, Callings.GROWN) || who.isInvisible()) return;
            getParentModel().copyPropertiesTo(coat);
            coat.setAllVisible(true);
            coat.hat.visible = false;
            coat.renderToBuffer(ps, buffers.getBuffer(RenderType.armorCutoutNoCull(LEAVES)), light, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
        }
    }

    /** The body left by the Core: the owner's own skin, one hand on it. */
    public static final class Body extends LivingEntityRenderer<KeeperBody, PlayerModel<KeeperBody>> {
        private final PlayerModel<KeeperBody> wide, slim;

        public Body(EntityRendererProvider.Context c) {
            super(c, new Reaching(c.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
            wide = model;
            slim = new Reaching(c.bakeLayer(ModelLayers.PLAYER_SLIM), true);
            addLayer(new HumanoidArmorLayer<>(this, new HumanoidModel<KeeperBody>(c.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)), new HumanoidModel<KeeperBody>(c.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), c.getModelManager()));
        }

        private static final class Reaching extends PlayerModel<KeeperBody> {
            Reaching(ModelPart root, boolean slim) {
                super(root, slim);
            }

            @Override
            public void setupAnim(KeeperBody e, float limb, float amount, float age, float yaw, float pitch) {
                super.setupAnim(e, limb, amount, age, yaw, pitch);
                rightArm.xRot = -1.35F + Mth.sin(age * 0.05F) * 0.03F;
                rightArm.yRot = -0.1F;
                rightArm.zRot = 0;
                head.xRot = 0.35F;
                hat.copyFrom(head);
                rightSleeve.copyFrom(rightArm);
            }
        }

        @Override
        public void render(KeeperBody e, float yaw, float pt, PoseStack ps, MultiBufferSource buffers, int light) {
            var info = info(e);
            model = info != null && "slim".equals(info.getModelName()) ? slim : wide;
            super.render(e, yaw, pt, ps, buffers, light);
        }

        private static net.minecraft.client.multiplayer.PlayerInfo info(KeeperBody e) {
            var net = Minecraft.getInstance().getConnection();
            UUID id = e.owner().orElse(null);
            return net == null || id == null ? null : net.getPlayerInfo(id);
        }

        @Override
        public ResourceLocation getTextureLocation(KeeperBody e) {
            var info = info(e);
            return info != null ? info.getSkinLocation() : DefaultPlayerSkin.getDefaultSkin(e.owner().orElse(e.getUUID()));
        }

        @Override
        protected void scale(KeeperBody e, PoseStack ps, float pt) {
            ps.scale(0.9375F, 0.9375F, 0.9375F);
        }

        @Override
        protected boolean shouldShowName(KeeperBody e) {
            return false;
        }
    }

    private CallingClient() {}
}
