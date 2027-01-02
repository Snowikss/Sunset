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
import com.snowikss.fadedworld.client.model.HouseQuads;
import com.snowikss.fadedworld.client.model.mesh.CandleCartLiveMesh;
import com.snowikss.fadedworld.client.model.mesh.CandleFestoonLiveMesh;
import com.snowikss.fadedworld.client.model.mesh.CandleGarlandLiveMesh;
import com.snowikss.fadedworld.client.model.mesh.CandleHeartLiveMesh;
import com.snowikss.fadedworld.client.model.mesh.CandleHivesLiveMesh;
import com.snowikss.fadedworld.client.model.mesh.CandleHouseGooseLiveMesh;
import com.snowikss.fadedworld.client.model.mesh.CandleHouseLampLiveMesh;
import com.snowikss.fadedworld.client.model.mesh.CandleHouseStubLiveMesh;
import com.snowikss.fadedworld.client.model.mesh.CandleHouseTallLiveMesh;
import com.snowikss.fadedworld.client.model.mesh.CandleLaundryLiveMesh;
import com.snowikss.fadedworld.client.model.mesh.CandleStallLiveMesh;
import com.snowikss.fadedworld.client.model.mesh.CandleTreeLiveMesh;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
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

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;

/**
 * The houses and lamps of the Light's village. A house has up to four thousand faces, so all that stands still is given to the graphics card once
 * and only the flames, signs and glass are drawn part by part.
 */
@OnlyIn(Dist.CLIENT)
public final class CandleHouseRenderer implements BlockEntityRenderer<CandleHouseBlock.Body> {
    private static final String[] NAMES = CandleHouseBlock.NAMES;
    /** A thing is given to the card once for each of these: how light it is where it stands. Windows and flames shine in all of them. */
    private static final int[] DIM = {2, 6, 9, 12};
    /** For measuring what the houses cost. */
    public static boolean off;
    private static Look[] looks = new Look[NAMES.length];

    public CandleHouseRenderer(BlockEntityRendererProvider.Context c) {
        looks = new Look[NAMES.length];
    }

    /** One of the things that stand still, drawn somewhere else than in its block; dim is a number of DIM. */
    static void card(int kind, PoseStack ps, int dim) {
        Look l = looks[kind] == null ? looks[kind] = new Look(kind) : looks[kind];
        l.still(l.stone, ps.last().pose(), dim);
    }

    private static final class Look {
        final ModelPart root;
        final RenderType stone, skin, glow;
        final VertexBuffer[] still = new VertexBuffer[DIM.length];

        Look(int kind) {
            LayerDefinition moving = switch (kind) {
                case 0 -> CandleHouseTallLiveMesh.create();
                case 1 -> CandleHouseStubLiveMesh.create();
                case 2 -> CandleHouseGooseLiveMesh.create();
                case 3 -> CandleHouseLampLiveMesh.create();
                case 4 -> CandleHeartLiveMesh.create();
                case 8 -> CandleTreeLiveMesh.create();
                case 9 -> CandleStallLiveMesh.create();
                case 10 -> CandleHivesLiveMesh.create();
                case 11 -> CandleCartLiveMesh.create();
                case 12 -> CandleLaundryLiveMesh.create();
                case 13 -> CandleGarlandLiveMesh.create();
                case 16 -> CandleFestoonLiveMesh.create();
                case 17 -> com.snowikss.fadedworld.client.model.mesh.DuskTree0LiveMesh.create();
                case 18 -> com.snowikss.fadedworld.client.model.mesh.DuskTree1LiveMesh.create();
                case 19 -> com.snowikss.fadedworld.client.model.mesh.DuskTree2LiveMesh.create();
                case 20 -> com.snowikss.fadedworld.client.model.mesh.DuskPorterLiveMesh.create();
                case 21 -> com.snowikss.fadedworld.client.model.mesh.DuskGardenerLiveMesh.create();
                case 22 -> com.snowikss.fadedworld.client.model.mesh.DuskScoutLiveMesh.create();
                case 25 -> com.snowikss.fadedworld.client.model.mesh.DuskLampLiveMesh.create();
                case 36 -> com.snowikss.fadedworld.client.model.mesh.DuskBoatLiveMesh.create();
                case 37 -> com.snowikss.fadedworld.client.model.mesh.CandleBeaconLiveMesh.create();
                case 38 -> com.snowikss.fadedworld.client.model.mesh.CandleBeaconOutLiveMesh.create();
                case 39 -> com.snowikss.fadedworld.client.model.mesh.DuskHearthLiveMesh.create();
                case 40 -> com.snowikss.fadedworld.client.model.mesh.CandleRoomTallLiveMesh.create();
                case 41 -> com.snowikss.fadedworld.client.model.mesh.CandleRoomStubLiveMesh.create();
                case 42 -> com.snowikss.fadedworld.client.model.mesh.CandleRoomGooseLiveMesh.create();
                case 43 -> com.snowikss.fadedworld.client.model.mesh.CandleWardrobeLiveMesh.create();
                case 44 -> com.snowikss.fadedworld.client.model.mesh.CandleWardrobeOpenLiveMesh.create();
                case 45 -> com.snowikss.fadedworld.client.model.mesh.CandleDresserLiveMesh.create();
                case 46 -> com.snowikss.fadedworld.client.model.mesh.CandleDresserOpenLiveMesh.create();
                case 47 -> com.snowikss.fadedworld.client.model.mesh.CandleLootHoneyLiveMesh.create();
                case 48 -> com.snowikss.fadedworld.client.model.mesh.CandleLootPieLiveMesh.create();
                case 49 -> com.snowikss.fadedworld.client.model.mesh.CandleLootEggLiveMesh.create();
                case 50 -> com.snowikss.fadedworld.client.model.mesh.CandleLootCandlestickLiveMesh.create();
                case 51 -> com.snowikss.fadedworld.client.model.mesh.CandleLootBellLiveMesh.create();
                case 52 -> com.snowikss.fadedworld.client.model.mesh.CandleLootClockLiveMesh.create();
                case 53 -> com.snowikss.fadedworld.client.model.mesh.CandleLootMirrorLiveMesh.create();
                case 54 -> com.snowikss.fadedworld.client.model.mesh.CandleLootMusicboxLiveMesh.create();
                case 55 -> com.snowikss.fadedworld.client.model.mesh.DuskPool1LiveMesh.create();
                case 56 -> com.snowikss.fadedworld.client.model.mesh.DuskPool2LiveMesh.create();
                case 57 -> com.snowikss.fadedworld.client.model.mesh.DuskPieceLiveMesh.create();
                default -> null;            // nothing on it moves
            };
            root = moving == null ? null : moving.bakeRoot();
            stone = RenderType.entityCutoutNoCull(FadedWorld.id("textures/block/" + NAMES[kind] + ".png"));
            skin = RenderType.entityCutoutNoCull(FadedWorld.id("textures/entity/" + NAMES[kind] + ".png"));
            glow = RenderType.eyes(FadedWorld.id("textures/entity/" + NAMES[kind] + "_eyes.png"));
            HouseQuads q;
            try (InputStream in = Minecraft.getInstance().getResourceManager().open(FadedWorld.id("houses/" + NAMES[kind] + ".bin"))) {
                q = HouseQuads.read(in);
            } catch (IOException ex) {
                throw new UncheckedIOException(ex);
            }
            for (int n = 0; n < DIM.length; n++) still[n] = card(q, DIM[n], sky(kind));
        }

        private static VertexBuffer card(HouseQuads q, int dim, int sky) {
            BufferBuilder b = new BufferBuilder(1 << 20);
            b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
            for (int i = 0; i < q.count; i++) {
                int o = i * HouseQuads.STRIDE, light = LightTexture.pack(Math.max(dim, q.light[i]), sky);
                for (int k = o; k < o + 20; k += 5) b.vertex(q.data[k], q.data[k + 1], q.data[k + 2], 1, 1, 1, 1, q.data[k + 3], q.data[k + 4], OverlayTexture.NO_OVERLAY, light, q.data[o + 20], q.data[o + 21], q.data[o + 22]);
            }
            VertexBuffer out = new VertexBuffer(VertexBuffer.Usage.STATIC);
            out.bind();
            out.upload(b.end());
            VertexBuffer.unbind();
            return out;
        }

        void still(RenderType type, Matrix4f at, int dim) {
            type.setupRenderState();
            still[dim].bind();
            still[dim].drawWithShader(new Matrix4f(RenderSystem.getModelViewMatrix()).mul(at), RenderSystem.getProjectionMatrix(), RenderSystem.getShader());
            VertexBuffer.unbind();
            type.clearRenderState();
        }
    }

    @Override
    public void render(CandleHouseBlock.Body e, float pt, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
        BlockState s = e.getBlockState();
        if (off || e.getLevel() == null || !s.hasProperty(CandleHouseBlock.KIND)) return;
        int kind = s.getValue(CandleHouseBlock.KIND);
        if ((CandleHouseBlock.inner(kind) || kind == CandleHouseBlock.PIECE) && Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(e.getBlockPos())) > (kind == CandleHouseBlock.PIECE ? 64 * 64 : 34 * 34)) return;
        boolean lamp = kind == CandleHouseBlock.LAMP, lit = !lamp || s.getValue(CandleHouseBlock.LIT);
        Look l = looks[kind] == null ? looks[kind] = new Look(kind) : looks[kind];
        Matrix3f eye = new Matrix3f(ps.last().pose());
        ps.pushPose();
        ps.translate(0.5 + e.dx, e.dy - CandleHouseBlock.height(kind), 0.5 + e.dz);
        // one that has just taken the place of another grows up out of the ground
        long clock = e.getLevel().getGameTime();
        if (e.seen != kind) {
            e.since = e.seen < 0 ? clock - 100 : clock;
            e.seen = kind;
        }
        float grown = Math.min(1, (clock - e.since + pt) / 16);
        if (grown < 1 && kind >= CandleHouseBlock.TREE_HOUSE && (kind < CandleHouseBlock.BEACON || kind == CandleHouseBlock.POOL || kind == CandleHouseBlock.POOL + 1)) ps.scale(0.8F + 0.2F * grown, 0.62F + 0.38F * (1 - (1 - grown) * (1 - grown)), 0.8F + 0.2F * grown);
        PoseStack own = new PoseStack(); // how the house itself is turned; its front looks north
        own.mulPose(Axis.YP.rotationDegrees(180 - s.getValue(CandleHouseBlock.FACING).toYRot()));
        ps.mulPose(Axis.YP.rotationDegrees(180 - s.getValue(CandleHouseBlock.FACING).toYRot()));

        // the quads lie in the card as they were made, so the light is turned to them
        Lighting.setupLevel(new Matrix4f(new Matrix3f(own.last().normal()).transpose()));
        if (!lit) RenderSystem.setShaderColor(0.42F, 0.42F, 0.5F, 1);    // a lamp somebody has put out
        int dim = dim(e, kind);
        l.still(l.stone, ps.last().pose(), dim);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        Lighting.setupLevel(new Matrix4f(eye)); // as the level itself had it

        if (lit && l.root != null) {
            ps.scale(-2, -2, 2);
            ps.translate(0, -1.5, 0);
            l.root.getAllParts().forEach(ModelPart::resetPose);
            float time = e.getLevel().getGameTime() % 100000 + pt + e.getBlockPos().getX() * 7 + e.getBlockPos().getZ() * 3;
            CandleHouse.live(l.root, time, StealthHud.alarm());
            if (kind == CandleHouseBlock.BEACON) {
                int i = Veil.land().beaconAt(e.getBlockPos().getX(), e.getBlockPos().getZ());
                if (i >= 0) l.root.getChild("house").getChild("turn").yRot = (float) (com.snowikss.fadedworld.act1.HomeLand.angle(i, 0, Beams.seconds(pt)) + Math.PI / 2);
            }
            l.root.render(ps, buffers.getBuffer(l.skin), LightTexture.pack(Math.max(DIM[dim], 4), sky(kind)), OverlayTexture.NO_OVERLAY);
            l.root.render(ps, buffers.getBuffer(l.glow), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        }
        ps.popPose();
    }

    /** What belongs to the night keeps its own colours in any light. */
    private static boolean cool(int kind) {
        return kind >= CandleHouseBlock.TREE_HOUSE && !CandleHouseBlock.inner(kind) && kind != CandleHouseBlock.BEACON && kind != CandleHouseBlock.BEACON_OUT && kind != com.snowikss.fadedworld.act1.HomeLand.SCORCHED && kind != com.snowikss.fadedworld.act1.HomeLand.MENHIR;
    }

    private static int sky(int kind) {
        return cool(kind) ? Veil.COOL : 5;
    }

    /** Which of DIM it is: by the light of the lamps on the two brightest of its four sides. */
    private static int dim(CandleHouseBlock.Body e, int kind) {
        if (cool(kind)) return kind == CandleHouseBlock.HEARTH ? 2 : 1;
        int wide = kind < 3 || kind >= CandleHouseBlock.TREE_HOUSE && kind < CandleHouseBlock.DUSK_LAMP ? 5 : 1, first = 0, second = 0;
        net.minecraft.core.BlockPos foot = e.getBlockPos().below(CandleHouseBlock.height(kind) - 1);
        if (kind >= 3) foot = e.getBlockPos().below(CandleHouseBlock.height(kind));
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            int n = e.getLevel().getBrightness(net.minecraft.world.level.LightLayer.BLOCK, foot.relative(d, wide));
            if (n > first) {
                second = first;
                first = n;
            } else second = Math.max(second, n);
        }
        int light = (first + second) / 2;
        return light < 4 ? CandleHouseBlock.inner(kind) ? 1 : 0 : light < 7 ? 1 : light < 10 ? 2 : 3;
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
