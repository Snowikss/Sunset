package com.snowikss.fadedworld.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.entity.CandlerEntity;
import com.snowikss.fadedworld.entity.EmberWisp;
import com.snowikss.fadedworld.entity.FoldedEntity;
import com.snowikss.fadedworld.entity.GluttonEntity;
import com.snowikss.fadedworld.entity.GuideEntity;
import com.snowikss.fadedworld.entity.MothEntity;
import com.snowikss.fadedworld.entity.RingerEntity;
import com.snowikss.fadedworld.entity.ShadowEcho;
import com.snowikss.fadedworld.entity.WeeperEntity;
import com.snowikss.fadedworld.entity.WhispererEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

public final class DarkMobRenderers {

    public static final class Whisperer extends MobRenderer<WhispererEntity, WhispererModel> {
        private static final ResourceLocation TEX = FadedWorld.id("textures/entity/whisperer.png");
        private static final RenderType EYES = RenderType.eyes(FadedWorld.id("textures/entity/whisperer_eyes.png"));

        public Whisperer(EntityRendererProvider.Context ctx) {
            super(ctx, new WhispererModel(ctx.bakeLayer(WhispererModel.LAYER)), 0.0F);
            addLayer(new EyesLayer<>(this) {
                @Override
                public RenderType renderType() {
                    return EYES;
                }
            });
        }

        @Override
        public ResourceLocation getTextureLocation(WhispererEntity e) {
            return TEX;
        }
    }

    public static final class Weeper extends MobRenderer<WeeperEntity, WeeperModel> {
        private static final ResourceLocation TEX = FadedWorld.id("textures/entity/weeper.png");
        private static final RenderType EYES = RenderType.eyes(FadedWorld.id("textures/entity/weeper_eyes.png"));

        public Weeper(EntityRendererProvider.Context ctx) {
            super(ctx, new WeeperModel(ctx.bakeLayer(WeeperModel.LAYER)), 0.5F);
            addLayer(new EyesLayer<>(this) {
                @Override
                public RenderType renderType() {
                    return EYES;
                }
            });
        }

        @Override
        protected void scale(WeeperEntity e, PoseStack ps, float partial) {
            float k = e.isGuardian() ? 1.25F : 1;
            ps.scale(k, k, k);
        }

        @Override
        public ResourceLocation getTextureLocation(WeeperEntity e) {
            return TEX;
        }
    }

    public static final class Glutton extends MobRenderer<GluttonEntity, GluttonModel> {
        private static final ResourceLocation TEX = FadedWorld.id("textures/entity/glutton.png");
        private static final RenderType EYES = RenderType.eyes(FadedWorld.id("textures/entity/glutton_eyes.png"));

        public Glutton(EntityRendererProvider.Context ctx) {
            super(ctx, new GluttonModel(ctx.bakeLayer(GluttonModel.LAYER)), 1.1F);
            addLayer(new EyesLayer<>(this) {
                @Override
                public RenderType renderType() {
                    return EYES;
                }
            });
        }

        @Override
        public ResourceLocation getTextureLocation(GluttonEntity e) {
            return TEX;
        }
    }

    public static final class Folded extends MobRenderer<FoldedEntity, FoldedModel> {
        private static final ResourceLocation TEX = FadedWorld.id("textures/entity/folded.png");
        private static final RenderType EYES = RenderType.eyes(FadedWorld.id("textures/entity/folded_eyes.png"));

        public Folded(EntityRendererProvider.Context ctx) {
            super(ctx, new FoldedModel(ctx.bakeLayer(FoldedModel.LAYER)), 0.4F);
            addLayer(new EyesLayer<>(this) {
                @Override
                public RenderType renderType() {
                    return EYES;
                }
            });
        }

        @Override
        public ResourceLocation getTextureLocation(FoldedEntity e) {
            return TEX;
        }
    }

    public static final class Guide extends MobRenderer<GuideEntity, GuideModel> {
        private static final ResourceLocation TEX = FadedWorld.id("textures/entity/guide.png");
        private static final RenderType EYES = RenderType.eyes(FadedWorld.id("textures/entity/guide_eyes.png"));

        public Guide(EntityRendererProvider.Context ctx) {
            super(ctx, new GuideModel(ctx.bakeLayer(GuideModel.LAYER)), 0.8F);
            addLayer(new EyesLayer<>(this) {
                @Override
                public RenderType renderType() {
                    return EYES;
                }
            });
        }

        @Override
        public ResourceLocation getTextureLocation(GuideEntity e) {
            return TEX;
        }
    }

    public static final class Candler extends MobRenderer<CandlerEntity, CandlerModel> {
        private static final ResourceLocation TEX = FadedWorld.id("textures/entity/candler.png");
        private static final RenderType EYES = RenderType.eyes(FadedWorld.id("textures/entity/candler_eyes.png"));

        public Candler(EntityRendererProvider.Context ctx) {
            super(ctx, new CandlerModel(ctx.bakeLayer(CandlerModel.LAYER)), 0.6F);
            addLayer(new EyesLayer<>(this) {
                @Override
                public RenderType renderType() {
                    return EYES;
                }
            });
        }

        @Override
        public ResourceLocation getTextureLocation(CandlerEntity e) {
            return TEX;
        }
    }

    public static final class Moth extends MobRenderer<MothEntity, MothModel> {
        private static final ResourceLocation TEX = FadedWorld.id("textures/entity/moth.png");
        private static final RenderType EYES = RenderType.eyes(FadedWorld.id("textures/entity/moth_eyes.png"));

        public Moth(EntityRendererProvider.Context ctx) {
            super(ctx, new MothModel(ctx.bakeLayer(MothModel.LAYER)), 1.4F);
            addLayer(new EyesLayer<>(this) {
                @Override
                public RenderType renderType() {
                    return EYES;
                }
            });
        }

        @Override
        public ResourceLocation getTextureLocation(MothEntity e) {
            return TEX;
        }
    }

    public static final class Ringer extends MobRenderer<RingerEntity, RingerModel> {
        private static final ResourceLocation TEX = FadedWorld.id("textures/entity/ringer.png");
        private static final RenderType EYES = RenderType.eyes(FadedWorld.id("textures/entity/ringer_eyes.png"));

        public Ringer(EntityRendererProvider.Context ctx) {
            super(ctx, new RingerModel(ctx.bakeLayer(RingerModel.LAYER)), 0.9F);
            addLayer(new EyesLayer<>(this) {
                @Override
                public RenderType renderType() {
                    return EYES;
                }
            });
        }

        @Override
        public ResourceLocation getTextureLocation(RingerEntity e) {
            return TEX;
        }
    }

    /** The small light. It looks at whoever is near. */
    public static final class Wisp extends EntityRenderer<EmberWisp> {
        public Wisp(EntityRendererProvider.Context ctx) {
            super(ctx);
        }

        @Override
        public void render(EmberWisp e, float yaw, float partial, PoseStack ps, MultiBufferSource buffers, int light) {
            float time = e.level().getGameTime() % 720000 + partial;
            Vec3 at = e.getPosition(partial).add(0, 0.15, 0);
            Vec3 face = e.gazeOld.lerp(e.gaze, partial).normalize();
            float grown = Math.max(1, e.grownOld + (e.grown - e.grownOld) * partial);
            Vec3 cam = entityRenderDispatcher.camera.getPosition().subtract(at);
            boolean pale = e.isPale();
            ps.pushPose();
            ps.translate(0, 0.15, 0);
            GlowTypes.Painter painter = new GlowTypes.Painter(ps, buffers, LightTexture.FULL_BRIGHT, pale ? Wisp::pale : c -> c);
            float own = time + e.getId() * 37 % 1000;
            float[] sway = vec(e.swayOld.lerp(e.sway, partial));
            WispShape.draw(painter, grown, e.learned(), pale, e.wear(), own, vec(face), sway, vec(cam));
            painter.flush();
            if (e.wear() != 0) {
                GlowTypes.Painter cloth = new GlowTypes.Painter(ps, buffers, LightTexture.FULL_BRIGHT, c -> c);
                WispWear.draw(cloth, e.wear(), grown, own, vec(face), sway);
                cloth.flush();
            }
            ps.popPose();
            if (!e.carried().isEmpty()) {
                ps.pushPose();
                ps.translate(0, -0.42 + 0.03 * Math.sin(time * 0.15), 0);
                ps.mulPose(com.mojang.math.Axis.YP.rotation(time * 0.06F));
                net.minecraft.client.Minecraft.getInstance().getItemRenderer().renderStatic(e.carried(), net.minecraft.world.item.ItemDisplayContext.GROUND,
                        LightTexture.FULL_BRIGHT, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, ps, buffers, e.level(), e.getId());
                ps.popPose();
            }
            super.render(e, yaw, partial, ps, buffers, light);
        }

        private static float[] vec(Vec3 v) {
            return new float[]{(float) v.x, (float) v.y, (float) v.z};
        }

        /** The same fire, but cold and white. */
        static int pale(int c) {
            return (c >> 8 & 255) << 16 | ((c >> 16 & 255) * 2 + (c >> 8 & 255)) / 3 << 8 | c >> 16 & 255;
        }

        @Override
        public ResourceLocation getTextureLocation(EmberWisp e) {
            return FadedWorld.id("textures/entity/white.png");
        }
    }

    /** A see-through dark figure with faint eyes. */
    public static final class Echo extends HumanoidMobRenderer<ShadowEcho, EchoModel> {
        private static final ResourceLocation TEX = FadedWorld.id("textures/entity/shadow_echo.png");
        private static final RenderType EYES = RenderType.eyes(FadedWorld.id("textures/entity/shadow_echo_eyes.png"));

        public Echo(EntityRendererProvider.Context ctx) {
            super(ctx, new EchoModel(ctx.bakeLayer(EchoModel.LAYER)), 0.0F);
            addLayer(new EyesLayer<>(this) {
                @Override
                public RenderType renderType() {
                    return EYES;
                }
            });
        }

        @Override
        protected void scale(ShadowEcho e, PoseStack ps, float partial) {
            ps.scale(0.9375F, 0.9375F, 0.9375F);
        }

        @Override
        public ResourceLocation getTextureLocation(ShadowEcho e) {
            return TEX;
        }
    }

    private DarkMobRenderers() {}
}
