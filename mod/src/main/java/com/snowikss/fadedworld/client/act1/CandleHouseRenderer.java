package com.snowikss.fadedworld.client.act1;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.act1.CandleHouseBlock;
import com.snowikss.fadedworld.client.model.CandleHouse;
import com.snowikss.fadedworld.client.model.mesh.CandleHouseGooseMesh;
import com.snowikss.fadedworld.client.model.mesh.CandleHouseLampMesh;
import com.snowikss.fadedworld.client.model.mesh.CandleHouseStubMesh;
import com.snowikss.fadedworld.client.model.mesh.CandleHouseTallMesh;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * The houses and lamps of the Light's village. A house has up to a thousand boxes, so all that stands still is given to the graphics card once
 * and only the flames, signs and glass are drawn part by part.
 */
@OnlyIn(Dist.CLIENT)
public final class CandleHouseRenderer implements BlockEntityRenderer<CandleHouseBlock.Body> {
    private static final String[] NAMES = {"tall", "stub", "goose", "lamp"}, MOVES = {"flame", "sign", "lamp_door", "vane", "thread0", "thread1", "thread2", "thread3", "thread4", "thread5", "thread6", "thread7"};
    private static final int LIGHT = LightTexture.pack(11, 5);
    /** For measuring what the houses cost. */
    public static boolean off;
    private final Look[] looks = new Look[NAMES.length];

    public CandleHouseRenderer(BlockEntityRendererProvider.Context c) {}

    private static final class Look {
        final ModelPart root;
        final List<ModelPart> all;
        final RenderType skin, glow;
        final VertexBuffer still;

        Look(int kind) {
            root = (switch (kind) {
                case 0 -> CandleHouseTallMesh.create();
                case 1 -> CandleHouseStubMesh.create();
                case 2 -> CandleHouseGooseMesh.create();
                default -> CandleHouseLampMesh.create();
            }).bakeRoot();
            all = root.getAllParts().toList();
            skin = RenderType.entityCutoutNoCull(FadedWorld.id("textures/entity/candle_house_" + NAMES[kind] + ".png"));
            glow = RenderType.eyes(FadedWorld.id("textures/entity/candle_house_" + NAMES[kind] + "_eyes.png"));
            List<ModelPart> moving = new ArrayList<>();
            for (ModelPart p : all) for (String n : MOVES) if (p.hasChild(n)) moving.add(p.getChild(n));
            for (ModelPart p : moving) p.visible = false;
            BufferBuilder b = new BufferBuilder(1 << 20);
            b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
            root.render(new PoseStack(), b, LIGHT, OverlayTexture.NO_OVERLAY);
            still = new VertexBuffer(VertexBuffer.Usage.STATIC);
            still.bind();
            still.upload(b.end());
            VertexBuffer.unbind();
            for (ModelPart p : moving) p.visible = true;
            // from now on only what moves, and what it hangs on without its own boxes
            Set<ModelPart> live = Collections.newSetFromMap(new IdentityHashMap<>());
            for (ModelPart p : moving) live.addAll(p.getAllParts().toList());
            for (ModelPart p : all) if (!live.contains(p)) {
                p.skipDraw = true;
                if (p.getAllParts().noneMatch(live::contains)) p.visible = false;
            }
        }

        void still(RenderType type, Matrix4f at) {
            type.setupRenderState();
            still.bind();
            still.drawWithShader(new Matrix4f(RenderSystem.getModelViewMatrix()).mul(at), RenderSystem.getProjectionMatrix(), RenderSystem.getShader());
            VertexBuffer.unbind();
            type.clearRenderState();
        }
    }

    @Override
    public void render(CandleHouseBlock.Body e, float pt, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
        BlockState s = e.getBlockState();
        if (off || e.getLevel() == null || !s.hasProperty(CandleHouseBlock.KIND)) return;
        int kind = s.getValue(CandleHouseBlock.KIND);
        boolean lamp = kind == CandleHouseBlock.LAMP, lit = !lamp || s.getValue(CandleHouseBlock.LIT);
        Look l = looks[kind] == null ? looks[kind] = new Look(kind) : looks[kind];
        Matrix3f eye = new Matrix3f(ps.last().pose());
        ps.pushPose();
        ps.translate(0.5, lamp ? -CandleHouseBlock.HEAD : -CandleHouseBlock.ROOF, 0.5);
        PoseStack own = new PoseStack(); // how the house itself is turned
        own.mulPose(Axis.YP.rotationDegrees(180 - s.getValue(CandleHouseBlock.FACING).toYRot()));
        own.scale(-2, -2, 2);
        ps.mulPoseMatrix(own.last().pose());
        ps.last().normal().mul(own.last().normal());
        ps.translate(0, -1.5, 0);

        // the boxes lie in the card as they were made, so the light is turned to them
        Lighting.setupLevel(new Matrix4f(new Matrix3f(own.last().normal()).transpose()));
        l.still(l.skin, ps.last().pose());
        Lighting.setupLevel(new Matrix4f(eye)); // as the level itself had it
        if (lit) l.still(l.glow, ps.last().pose());

        l.all.forEach(ModelPart::resetPose);
        float time = e.getLevel().getGameTime() % 100000 + pt + e.getBlockPos().getX() * 7 + e.getBlockPos().getZ() * 3;
        if (lit) CandleHouse.live(l.root, time, StealthHud.alarm());
        if (lit || !lamp) {
            l.root.render(ps, buffers.getBuffer(l.skin), LIGHT, OverlayTexture.NO_OVERLAY);
            l.root.render(ps, buffers.getBuffer(l.glow), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        }
        ps.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(CandleHouseBlock.Body e) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 160;
    }
}
