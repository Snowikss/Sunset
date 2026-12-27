package com.snowikss.fadedworld.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.entity.CandlerEntity;
import com.snowikss.fadedworld.entity.EmberWisp;
import com.snowikss.fadedworld.entity.FoldedEntity;
import com.snowikss.fadedworld.entity.GluttonEntity;
import com.snowikss.fadedworld.entity.GuideEntity;
import com.snowikss.fadedworld.entity.MothEntity;
import com.snowikss.fadedworld.entity.ExtinctEntity;
import com.snowikss.fadedworld.entity.RingerEntity;
import com.snowikss.fadedworld.entity.ShadowEcho;
import com.snowikss.fadedworld.entity.SlumbererEntity;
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
import net.minecraft.util.Mth;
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

    public static final class Dustling extends MobRenderer<com.snowikss.fadedworld.entity.DustlingEntity, DustlingModel> {
        private static final ResourceLocation TEX = FadedWorld.id("textures/entity/dustling.png");
        private static final RenderType EYES = RenderType.eyes(FadedWorld.id("textures/entity/dustling_eyes.png"));

        public Dustling(EntityRendererProvider.Context ctx) {
            super(ctx, new DustlingModel(ctx.bakeLayer(DustlingModel.LAYER)), 0.6F);
            addLayer(new EyesLayer<>(this) {
                @Override
                public RenderType renderType() {
                    return EYES;
                }
            });
        }

        @Override
        public ResourceLocation getTextureLocation(com.snowikss.fadedworld.entity.DustlingEntity e) {
            return TEX;
        }
    }

    public static final class Skulker extends MobRenderer<com.snowikss.fadedworld.entity.SkulkerEntity, SkulkerModel> {
        private static final ResourceLocation TEX = FadedWorld.id("textures/entity/skulker.png");
        private static final RenderType EYES = RenderType.eyes(FadedWorld.id("textures/entity/skulker_eyes.png"));

        public Skulker(EntityRendererProvider.Context ctx) {
            super(ctx, new SkulkerModel(ctx.bakeLayer(SkulkerModel.LAYER)), 0.6F);
            addLayer(new EyesLayer<>(this) {
                @Override
                public RenderType renderType() {
                    return EYES;
                }
            });
        }

        @Override
        public ResourceLocation getTextureLocation(com.snowikss.fadedworld.entity.SkulkerEntity e) {
            return TEX;
        }
    }

    public static final class Sooter extends MobRenderer<com.snowikss.fadedworld.entity.SooterEntity, SooterModel> {
        private static final ResourceLocation TEX = FadedWorld.id("textures/entity/sooter.png");
        private static final RenderType EYES = RenderType.eyes(FadedWorld.id("textures/entity/sooter_eyes.png"));

        public Sooter(EntityRendererProvider.Context ctx) {
            super(ctx, new SooterModel(ctx.bakeLayer(SooterModel.LAYER)), 0.5F);
            addLayer(new EyesLayer<>(this) {
                @Override
                public RenderType renderType() {
                    return EYES;
                }
            });
        }

        @Override
        public ResourceLocation getTextureLocation(com.snowikss.fadedworld.entity.SooterEntity e) {
            return TEX;
        }
    }

    public static final class Knocker extends MobRenderer<com.snowikss.fadedworld.entity.KnockerEntity, KnockerModel> {
        private static final ResourceLocation TEX = FadedWorld.id("textures/entity/knocker.png");
        private static final RenderType EYES = RenderType.eyes(FadedWorld.id("textures/entity/knocker_eyes.png"));

        public Knocker(EntityRendererProvider.Context ctx) {
            super(ctx, new KnockerModel(ctx.bakeLayer(KnockerModel.LAYER)), 0.4F);
            addLayer(new EyesLayer<>(this) {
                @Override
                public RenderType renderType() {
                    return EYES;
                }
            });
        }

        @Override
        public boolean shouldRender(com.snowikss.fadedworld.entity.KnockerEntity e, net.minecraft.client.renderer.culling.Frustum f, double x, double y, double z) {
            return !e.isAway() && super.shouldRender(e, f, x, y, z);
        }

        @Override
        public ResourceLocation getTextureLocation(com.snowikss.fadedworld.entity.KnockerEntity e) {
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

    public static final class Mender extends MobRenderer<com.snowikss.fadedworld.entity.MenderEntity, MenderModel> {
        private static final ResourceLocation TEX = FadedWorld.id("textures/entity/mender.png");
        private static final RenderType EYES = RenderType.eyes(FadedWorld.id("textures/entity/mender_eyes.png"));

        public Mender(EntityRendererProvider.Context ctx) {
            super(ctx, new MenderModel(ctx.bakeLayer(MenderModel.LAYER)), 0.6F);
            addLayer(new EyesLayer<>(this) {
                @Override
                public RenderType renderType() {
                    return EYES;
                }
            });
        }

        @Override
        protected void scale(com.snowikss.fadedworld.entity.MenderEntity e, PoseStack s, float partial) {
            s.scale(1.1F, 1.1F, 1.1F);
        }

        @Override
        public ResourceLocation getTextureLocation(com.snowikss.fadedworld.entity.MenderEntity e) {
            return TEX;
        }
    }

    public static final class Hillock extends MobRenderer<com.snowikss.fadedworld.entity.HillockEntity, HillockModel> {
        private static final ResourceLocation TEX = FadedWorld.id("textures/entity/hillock.png");
        private static final RenderType EYES = RenderType.eyes(FadedWorld.id("textures/entity/hillock_eyes.png"));

        public Hillock(EntityRendererProvider.Context ctx) {
            super(ctx, new HillockModel(ctx.bakeLayer(HillockModel.LAYER)), 1.5F);
            addLayer(new EyesLayer<>(this) {
                @Override
                public RenderType renderType() {
                    return EYES;
                }
            });
        }

        @Override
        protected void scale(com.snowikss.fadedworld.entity.HillockEntity e, PoseStack s, float partial) {
            s.scale(1.4F, 1.4F, 1.4F);
        }

        @Override
        public ResourceLocation getTextureLocation(com.snowikss.fadedworld.entity.HillockEntity e) {
            return TEX;
        }
    }

    public static final class SkyRay extends MobRenderer<com.snowikss.fadedworld.entity.SkyRayEntity, SkyRayModel> {
        private static final ResourceLocation TEX = FadedWorld.id("textures/entity/sky_ray.png");
        private static final RenderType EYES = RenderType.eyes(FadedWorld.id("textures/entity/sky_ray_eyes.png"));

        public SkyRay(EntityRendererProvider.Context ctx) {
            super(ctx, new SkyRayModel(ctx.bakeLayer(SkyRayModel.LAYER)), 0F);
            addLayer(new EyesLayer<>(this) {
                @Override
                public RenderType renderType() {
                    return EYES;
                }
            });
        }

        @Override
        protected void scale(com.snowikss.fadedworld.entity.SkyRayEntity e, PoseStack s, float partial) {
            float k = e.young() ? 0.4F : 1.9F;
            s.scale(k, k, k);
        }

        @Override
        public ResourceLocation getTextureLocation(com.snowikss.fadedworld.entity.SkyRayEntity e) {
            return TEX;
        }
    }

    /** The ordinary animals: one renderer, the kind says which body and which skin. */
    public static final class Fauna extends MobRenderer<com.snowikss.fadedworld.entity.FaunaEntity, FaunaModel> {
        private static final float[] SHADOW = {0.5F, 0.7F, 0.3F, 0.5F, 0.6F};
        private final ResourceLocation skin;

        public Fauna(EntityRendererProvider.Context ctx, int kind) {
            super(ctx, new FaunaModel(ctx.bakeLayer(FaunaModel.LAYER[kind]), kind), SHADOW[kind]);
            skin = FadedWorld.id("textures/entity/" + FaunaModel.NAME[kind] + ".png");
            if (kind < FaunaModel.PALEHORN) return;
            RenderType eyes = RenderType.eyes(FadedWorld.id("textures/entity/" + FaunaModel.NAME[kind] + "_eyes.png"));
            addLayer(new EyesLayer<>(this) {
                @Override
                public RenderType renderType() {
                    return eyes;
                }
            });
        }

        @Override
        protected void scale(com.snowikss.fadedworld.entity.FaunaEntity e, PoseStack s, float partial) {
            if (e.isBaby()) s.scale(0.55F, 0.55F, 0.55F);
        }

        @Override
        public ResourceLocation getTextureLocation(com.snowikss.fadedworld.entity.FaunaEntity e) {
            return skin;
        }
    }

    public static final class Surveyor extends MobRenderer<com.snowikss.fadedworld.entity.SurveyorEntity, SurveyorModel> {
        private static final ResourceLocation TEX = FadedWorld.id("textures/entity/surveyor.png");
        private static final RenderType EYES = RenderType.eyes(FadedWorld.id("textures/entity/surveyor_eyes.png"));

        public Surveyor(EntityRendererProvider.Context ctx) {
            super(ctx, new SurveyorModel(ctx.bakeLayer(SurveyorModel.LAYER)), 0.5F);
            addLayer(new EyesLayer<>(this) {
                @Override
                public RenderType renderType() {
                    return EYES;
                }
            });
        }

        @Override
        public ResourceLocation getTextureLocation(com.snowikss.fadedworld.entity.SurveyorEntity e) {
            return TEX;
        }
    }

    /** Comes out of the dark and goes back into it: smaller, thinner, gone. */
    public static final class Umbra extends MobRenderer<com.snowikss.fadedworld.entity.UmbraEntity, UmbraModel> {
        private static final ResourceLocation TEX = FadedWorld.id("textures/entity/umbra.png");
        private static final RenderType EYES = RenderType.eyes(FadedWorld.id("textures/entity/umbra_eyes.png"));

        public Umbra(EntityRendererProvider.Context ctx) {
            super(ctx, new UmbraModel(ctx.bakeLayer(UmbraModel.LAYER)), 0.4F);
            addLayer(new EyesLayer<>(this) {
                @Override
                public RenderType renderType() {
                    return EYES;
                }
            });
        }

        @Override
        protected void scale(com.snowikss.fadedworld.entity.UmbraEntity e, com.mojang.blaze3d.vertex.PoseStack pose, float partial) {
            float g = e.gone(partial), k = g * g * (3 - 2 * g);
            pose.scale(1 - k * 0.98F, 1 - k * 0.35F, 1 - k * 0.98F);
        }

        @Override
        public ResourceLocation getTextureLocation(com.snowikss.fadedworld.entity.UmbraEntity e) {
            return TEX;
        }
    }

    /** What stands beyond the Wall. Both sides of a piece are drawn: a player may look at the cast from within. */
    public static final class Wonder extends MobRenderer<com.snowikss.fadedworld.entity.WonderEntity, WonderModel> {
        private final ResourceLocation tex;

        public Wonder(EntityRendererProvider.Context ctx, int kind) {
            super(ctx, new WonderModel(ctx.bakeLayer(WonderModel.LAYER[kind]), kind), 0);
            String name = "textures/entity/" + com.snowikss.fadedworld.entity.WonderEntity.NAME[kind];
            tex = FadedWorld.id(name + ".png");
            RenderType eyes = RenderType.eyes(FadedWorld.id(name + "_eyes.png"));
            addLayer(new EyesLayer<>(this) {
                @Override
                public RenderType renderType() {
                    return eyes;
                }
            });
        }

        @Override
        protected RenderType getRenderType(com.snowikss.fadedworld.entity.WonderEntity e, boolean visible, boolean ghost, boolean glowing) {
            return visible ? RenderType.entityCutoutNoCull(tex) : super.getRenderType(e, visible, ghost, glowing);
        }

        @Override
        public ResourceLocation getTextureLocation(com.snowikss.fadedworld.entity.WonderEntity e) {
            return tex;
        }
    }

    public static final class Slumberer extends MobRenderer<SlumbererEntity, SlumbererModel> {
        private static final ResourceLocation TEX = FadedWorld.id("textures/entity/slumberer.png");
        private static final RenderType EYES = RenderType.eyes(FadedWorld.id("textures/entity/slumberer_eyes.png"));

        public Slumberer(EntityRendererProvider.Context ctx) {
            super(ctx, new SlumbererModel(ctx.bakeLayer(SlumbererModel.LAYER)), 0);
            addLayer(new EyesLayer<>(this) {
                @Override
                public RenderType renderType() {
                    return EYES;
                }
            });
        }

        @Override
        protected void scale(SlumbererEntity e, PoseStack ps, float partial) {
            ps.scale(SlumbererEntity.SIZE, SlumbererEntity.SIZE, SlumbererEntity.SIZE);
        }

        @Override
        public ResourceLocation getTextureLocation(SlumbererEntity e) {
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
            addLayer(new BeastFallRenderer<>(this));
        }

        @Override
        protected RenderType getRenderType(MothEntity e, boolean seen, boolean pale, boolean glows) {
            return e.falls() ? null : super.getRenderType(e, seen, pale, glows);      // then BeastFallRenderer draws the body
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
            addLayer(new BeastFallRenderer<>(this));
        }

        @Override
        protected RenderType getRenderType(RingerEntity e, boolean seen, boolean pale, boolean glows) {
            return e.falls() ? null : super.getRenderType(e, seen, pale, glows);      // then BeastFallRenderer draws the body
        }

        @Override
        public ResourceLocation getTextureLocation(RingerEntity e) {
            return TEX;
        }
    }

    public static final class Extinct extends MobRenderer<ExtinctEntity, ExtinctModel> {
        private static final ResourceLocation TEX = FadedWorld.id("textures/entity/extinct.png");
        private static final RenderType EYES = RenderType.eyes(FadedWorld.id("textures/entity/extinct_eyes.png"));

        public Extinct(EntityRendererProvider.Context ctx) {
            super(ctx, new ExtinctModel(ctx.bakeLayer(ExtinctModel.LAYER)), 1.5F);
            addLayer(new EyesLayer<>(this) {
                @Override
                public RenderType renderType() {
                    return EYES;
                }
            });
            addLayer(new BeastFallRenderer<>(this));
        }

        @Override
        protected RenderType getRenderType(ExtinctEntity e, boolean seen, boolean pale, boolean glows) {
            return e.falls() ? null : super.getRenderType(e, seen, pale, glows);      // then BeastFallRenderer draws the body
        }

        @Override
        protected void scale(ExtinctEntity e, PoseStack ps, float partial) {
            ps.scale(e.drawn(), e.drawn(), e.drawn());
        }

        @Override
        public ResourceLocation getTextureLocation(ExtinctEntity e) {
            return TEX;
        }
    }

    /** The small light. It looks at whoever is near. */
    public static final class Wisp extends EntityRenderer<EmberWisp> {
        /** Its fire is a little darker than on the pictures: at full strength it blinds under a shader (Alex, 2026-12-27). */
        private static final float DIM = 0.2F;

        public Wisp(EntityRendererProvider.Context ctx) {
            super(ctx);
        }

        @Override
        public void render(EmberWisp e, float yaw, float partial, PoseStack ps, MultiBufferSource buffers, int light) {
            float time = e.level().getGameTime() % 720000 + partial;
            Vec3 at = e.getPosition(partial).add(0, 0.15, 0);
            Vec3 face = e.faceOld.lerp(e.face, partial).normalize(), look = e.gazeOld.lerp(e.gaze, partial).normalize();
            WispFace feels = e.feelsOld.to(e.feels, partial);
            float grown = Math.max(1, e.grownOld + (e.grown - e.grownOld) * partial);
            // turned low: for a hand held out to it, from weariness, or from fear
            float low = e.lowOld + (e.low - e.lowOld) * partial;
            float body = Math.max(1, grown - 1.4F * low);
            Vec3 cam = entityRenderDispatcher.camera.getPosition().subtract(at);
            // On the way past its Keeper's eyes in a fight it must not cover the foe.
            if (e.mood() == EmberWisp.FIGHT && cam.lengthSqr() < 1.2 * 1.2) return;
            int hue = e.hue();
            boolean classy = hue >= WispHue.SHADOW, pale = e.isPale(), grey = e.isGrey();
            ps.pushPose();
            float own = time + e.getId() * 37 % 1000, tall = feels.tall(own), wide = (float) Math.sqrt(1 / tall);
            // the way it carries itself: hops, trembles, stretches or sinks
            ps.translate(-face.z * feels.shake(own), 0.15 + feels.hop(own), face.x * feels.shake(own));
            ps.scale(wide, tall, wide);
            float doze = e.dozeOld + (e.doze - e.dozeOld) * partial;
            float cold = e.chillOld + (e.chill - e.chillOld) * partial, hot = e.angerOld + (e.anger - e.angerOld) * partial;
            // Near a lair the fire loses its warmth; a light that is cold already turns violet. In a fight it reddens.
            java.util.function.IntUnaryOperator tint = c -> {
                if (grey) return WispHue.ash(c);
                // A class keeps its colour at the last step too: then the fire is only whiter.
                int base = classy ? pale ? CoreShape.mix(WispHue.at(hue, c), 0xFFFFFF, 0.22F) : WispHue.at(hue, c) : pale ? pale(c) : WispHue.at(hue, c);
                if (cold > 0.02F) base = CoreShape.mix(base, pale || classy ? violet(c) : pale(c), cold * 0.85F);
                if (doze > 0.02F) base = CoreShape.mix(base, 0x401810, doze * 0.3F);
                if (low > 0.02F) base = CoreShape.mix(base, classy ? WispHue.at(hue, 0x7A2A14) : 0x7A2A14, low * 0.5F);
                return hot > 0.02F ? CoreShape.mix(base, red(c), hot * (classy ? 0.25F : 0.55F)) : base;
            };
            GlowTypes.Painter painter = new GlowTypes.Painter(ps, buffers, LightTexture.FULL_BRIGHT, c -> CoreShape.mix(tint.applyAsInt(c), 0x1A0A04, DIM));
            // tilted is the flame alone, to the side of the face
            float bow = feels.tilt(own) * WispShape.height(body, own) * 1.1F;
            float[] sway = vec(e.swayOld.lerp(e.sway, partial).add(new Vec3(-face.z, 0, face.x).normalize().scale(bow)));
            // what it brings lies in its palms
            if (!e.carried().isEmpty()) feels = feels.holding();
            WispShape.draw(painter, body, e.learned(), pale, e.wear(), own, vec(face), vec(look), feels, sway, vec(cam));
            painter.flush();
            if (e.wear() != 0) {
                GlowTypes.Painter cloth = new GlowTypes.Painter(ps, buffers, LightTexture.FULL_BRIGHT, c -> c);
                WispWear.draw(cloth, e.wear(), body, own, vec(face), sway);
                cloth.flush();
            }
            ps.popPose();
            if (!e.carried().isEmpty()) {
                ps.pushPose();
                float r = WispShape.size(body);
                Vec3 fore = new Vec3(face.x, 0, face.z).normalize().scale(r * 1.15);
                ps.translate(fore.x, 0.15 - r * 1.25 + 0.01 * Math.sin(time * 0.15), fore.z);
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

        private static int violet(int c) {
            return (c >> 16 & 255) * 3 / 4 << 16 | (c >> 8 & 255) / 3 << 8 | c >> 16 & 255;
        }

        private static int red(int c) {
            return (c >> 16 & 255) << 16 | (c >> 8 & 255) * 2 / 5 << 8 | (c & 255) / 3;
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

    /** What the small light throws: a drop of the same fire with its tail behind it. */
    public static final class Bolt extends EntityRenderer<com.snowikss.fadedworld.entity.EmberBolt> {
        public Bolt(EntityRendererProvider.Context ctx) {
            super(ctx);
        }

        @Override
        public void render(com.snowikss.fadedworld.entity.EmberBolt e, float yaw, float partial, PoseStack ps, MultiBufferSource buffers, int light) {
            Vec3 cam = entityRenderDispatcher.camera.getPosition().subtract(e.getPosition(partial));
            Vec3 back = new Vec3(e.xo - e.getX(), e.yo - e.getY(), e.zo - e.getZ());
            back = back.lengthSqr() < 1.0E-4 ? new Vec3(0, 0.2, 0) : back.normalize().scale(0.35);
            GlowTypes.Painter painter = new GlowTypes.Painter(ps, buffers, LightTexture.FULL_BRIGHT, c -> WispHue.at(e.hue(), c));
            WispShape.bolt(painter, 0.09F, e.tickCount + partial, Wisp.vec(back), Wisp.vec(cam));
            painter.flush();
            super.render(e, yaw, partial, ps, buffers, light);
        }

        @Override
        public ResourceLocation getTextureLocation(com.snowikss.fadedworld.entity.EmberBolt e) {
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

        /** Never in the way: thin from three blocks to the eye, not there at all from a block and a half. */
        @Override
        public void render(ShadowEcho e, float yaw, float partial, PoseStack ps, MultiBufferSource buffers, int light) {
            Vec3 cam = entityRenderDispatcher.camera.getPosition();
            Vec3 at = e.getPosition(partial);
            double dx = cam.x - at.x, dz = cam.z - at.z, dy = Math.max(0, Math.max(at.y - cam.y, cam.y - at.y - 1.9));
            float fade = Mth.clamp((float) (Math.sqrt(dx * dx + dy * dy + dz * dz) - 1.5) / 1.5F, 0, 1);
            if (fade < 0.05F) return;
            model.fade = fade;
            super.render(e, yaw, partial, ps, buffers, light);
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
