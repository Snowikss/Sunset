package com.snowikss.fadedworld.dev;

import com.snowikss.fadedworld.game.WarmNestBlock;
import com.snowikss.fadedworld.dev.FilmActors.Actor;
import com.snowikss.fadedworld.entity.EmberWisp;
import com.snowikss.fadedworld.entity.FaunaEntity;
import com.snowikss.fadedworld.entity.HillockEntity;
import com.snowikss.fadedworld.entity.MenderEntity;
import com.snowikss.fadedworld.entity.Warmling;
import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.registry.ModBlocks;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModItems;
import com.snowikss.fadedworld.registry.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.List;

/** The trailer for a phone that says what is new and that the pack is ready: the world wakes up. */
final class FilmAwake {
    private static final FilmSet HOME = FilmScenes.HOME;
    private static final int HERO = 1;

    private static Actor beast(int kind, double x, double z, double yaw, boolean young) {
        Actor a = FilmActors.mob(HOME, ModEntities.FAUNA.get(kind).get(), x, 0, z, yaw);
        ((FaunaEntity) a.body).setBaby(young);
        return a;
    }

    /** A likeness is gone in smoke. */
    private static void gone(Actor d) {
        FilmScenes.puff(HOME, ParticleTypes.ASH, 30, d.x, 1.4, d.z, 1.4, 0.05);
        FilmScenes.puff(HOME, ModParticles.DARK_WISP.get(), 20, d.x, 1.4, d.z, 1.3, 0.08);
        FilmScenes.puff(HOME, ModParticles.LIGHT_MOTE.get(), 18, d.x, 1.2, d.z, 1.3, 0.1);
        Minecraft.getInstance().level.removeEntity(d.body.getId(), Entity.RemovalReason.DISCARDED);
    }

    /** The green land before the Core, mown, with a few small homes. */
    private static void meadow(ServerLevel l) {
        FilmScenes.green(l);
        FilmScenes.core(l, 4);
        if (!HOME.need("awake")) return;
        HOME.fill(l, -9, 0, 3, 10, 4, 24, Blocks.AIR.defaultBlockState());
        for (int[] h : new int[][]{{-6, 5}, {7, 4}}) HOME.set(l, h[0], 0, h[1], ModBlocks.WARM_NEST.get().defaultBlockState().setValue(WarmNestBlock.STEP, 2).setValue(WarmNestBlock.LIT, true)
                .setValue(WarmNestBlock.FACING, Direction.SOUTH));
        FilmScenes.lamp(l, HOME, 0, 4, 14, 13);
        FilmScenes.lamp(l, HOME, 1, 4, 8, 13);
    }

    private static void golden() {
        Film.day(11700);
        FilmScenes.light(HOME, 0, 0, 120, 4, false);
    }

    static void add(List<Film.Scene> s) {
        // 1. Something huge and quiet comes over from the moon.
        s.add(new Film.Scene("n1_ray", 6, new double[]{0, -5.6, 1.0, 0.7, 8, 4.0, 0, 64}, new double[]{2.5, -5.2, 1.0, 0.6, 8, 5.6, 0, 66}, new double[]{6, -4.6, 0.9, 0.5, 5, 7.6, 0, 72}) {
            Actor k, ray;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                FilmLights.murk(l);
                for (int x = 0; x <= 30; x += 6) FilmScenes.lamp(l, HOME, x, 15, 0, 14);
                FilmScenes.lamp(l, HOME, -2, 3, 1, 9);
            }

            @Override
            void begin() {
                k = FilmActors.keeper(HOME, HERO, -1, 0, 0, -90);
                FilmScenes.hold(k, ModItems.LIGHT_LANTERN.get());
                ray = FilmActors.mob(HOME, ModEntities.SKY_RAY.get(), 32, 17, 2.5, 90);
            }

            @Override
            void tick(double t) {
                Film.sight(0.1F);
                double x = 32 - 5.0 * t;
                ray.to(x, 17 - 1.1 * t, 2.5 * Math.cos(t * 0.8));
                k.look(-90 + 8 * Math.sin(t), -6 - 46 * FilmScenes.ease(t, 0.6, 5.5));
                FilmScenes.puff(HOME, ModParticles.LIGHT_MOTE.get(), 4, ray.x + 2, ray.y, ray.z, 6, 0.0);
            }

            @Override
            void frame(double t) {
                FilmTales.night();
            }
        });

        // 2. A hill gets up.
        s.add(new Film.Scene("n2_hill", 4.2, new double[]{0, 0.6, 1.0, 21.5, -0.1, 1.5, 12, 54}, new double[]{4.2, 0.9, 0.8, 20.2, -0.1, 1.8, 12, 56}) {
            Actor hill, k;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                meadow(l);
            }

            @Override
            void begin() {
                FilmScenes.coreNow(4);
                hill = FilmActors.mob(HOME, ModEntities.HILLOCK.get(), -0.9, 0, 11.5, 28);
                HillockEntity h = (HillockEntity) hill.body;
                h.setGarden(63);
                h.setRests(true);
                for (int i = 0; i < 60; i++) h.tick();       // it has slept here for long
                k = FilmActors.keeper(HOME, HERO, 2.1, 0, 13.4, 110);
            }

            @Override
            void tick(double t) {
                if (FilmScenes.at(t, 0.5)) ((HillockEntity) hill.body).setRests(false);
                if (t > 0.7) k.to(2.1 + 0.55 * FilmScenes.ease(t, 0.9, 1.7), 0, 13.4 + 0.5 * FilmScenes.ease(t, 0.9, 1.7)).face(110, 0);
                k.look(110, 8 - 26 * FilmScenes.ease(t, 1.0, 3.0));
                if (t > 0.5 && t < 2.6) FilmScenes.puff(HOME, ParticleTypes.POOF, 1, -0.9, 0.2, 11.8, 3.2, 0.02);
                FilmScenes.puff(HOME, ModParticles.LIGHT_MOTE.get(), 1, -0.9, 2.6, 11.5, 3, 0.03);
                if (t > 2.8) hill.look(28 - 30 * FilmScenes.ease(t, 2.8, 3.6), 5);
            }

            @Override
            void frame(double t) {
                golden();
            }
        });

        // 3. Somebody with many hands is at work.
        s.add(new Film.Scene("n3_mender", 3.6, new double[]{0, 2.0, 1.3, 17.2, 0.7, 1.55, 12, 52}, new double[]{3.6, 1.0, 1.4, 16.4, 0.6, 1.65, 12, 50}) {
            Actor m, k;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                meadow(l);
            }

            @Override
            void begin() {
                FilmScenes.coreNow(4);
                m = FilmActors.mob(HOME, ModEntities.MENDER.get(), 0.1, 0, 12, -18);
                ((MenderEntity) m.body).setPatches(3);
                ((MenderEntity) m.body).setWorks(true);
                for (int i = 0; i < 30; i++) m.body.tick();
                k = FilmActors.keeper(HOME, HERO, 1.75, 0, 12.2, 80);
            }

            @Override
            void tick(double t) {
                k.lookAt(0.1, 1.9 - 0.5 * FilmScenes.ease(t, 1.2, 1.9), 12.3);
                m.face(-18, 0).look(-18 - 25 * FilmScenes.ease(t, 1.6, 2.2), 12);
                if (Math.floorMod((int) (t * 20), 6) == 0) FilmScenes.puff(HOME, ParticleTypes.CRIT, 2, 0.25, 1.2, 12.7, 0.3, 0.05);
                FilmScenes.puff(HOME, ModParticles.LIGHT_MOTE.get(), 1, 0.2, 1.3, 12.6, 1.4, 0.03);
            }

            @Override
            void frame(double t) {
                golden();
            }
        });

        // 4. The herds are back.
        s.add(new Film.Scene("n4_herd", 4.2, new double[]{0, 1.4, 0.75, 20.6, 0.4, 1.35, 10, 58}, new double[]{4.2, 0.2, 0.9, 20.0, 0.5, 1.4, 10, 58}) {
            // kind, x, z, blocks in a second, young
            private final double[][] who = {{0, -2.6, 13.4, 1.0, 0}, {0, -4.3, 14.0, 1.05, 1}, {0, -5.4, 12.4, 1.0, 0}, {1, 0.6, 10.2, 0.75, 0}, {1, -3.2, 9.4, 0.75, 0}, {2, -5.2, 16.4, 2.2, 0}, {2, -7.0, 15.6, 2.2, 0}, {2, -8.0, 16.8, 2.2, 0}};
            private final List<Actor> herd = new ArrayList<>();

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                meadow(l);
            }

            @Override
            void begin() {
                FilmScenes.coreNow(4);
                herd.clear();
                for (double[] w : who) herd.add(beast((int) w[0], w[1], w[2], -90, w[4] > 0));
            }

            @Override
            void tick(double t) {
                for (int i = 0; i < who.length; i++) {
                    double[] w = who[i];
                    herd.get(i).to(w[1] + w[3] * t, 0, w[2] + 0.12 * Math.sin(t * 0.9 + i));
                }
                FilmScenes.puff(HOME, ModParticles.LIGHT_MOTE.get(), 1, 0.5, 1.2, 12, 9, 0.03);
            }

            @Override
            void frame(double t) {
                Film.day(24300);
                FilmScenes.light(HOME, 0, 0, 120, 4, false);
            }
        });

        // 5. The dark has its own quiet ones.
        s.add(new Film.Scene("n5_pale", 4.2, new double[]{0, 11.2, 1.0, 0.5, 18, 1.75, -0.2, 52}, new double[]{4.2, 12.4, 1.1, 0.4, 18, 1.85, -0.2, 50}) {
            Actor a, b;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                FilmLights.murk(l);
            }

            @Override
            void begin() {
                a = beast(3, 17.6, -0.6, 160, false);
                b = beast(3, 20.6, 1.5, 60, false);
                ((FaunaEntity) b.body).setGrazing(true);
                for (int i = 0; i < 40; i++) b.body.tick();
            }

            @Override
            void tick(double t) {
                Film.sight(0.1F);
                a.look(160 - 65 * FilmScenes.ease(t, 1.0, 1.9), 0);
                FilmScenes.puff(HOME, ModParticles.LIGHT_MOTE.get(), 1, 18.5, 1.5, 0.3, 4, 0.02);
            }

            @Override
            void frame(double t) {
                FilmTales.night();
            }
        });

        // 6. The lantern is a weapon now.
        s.add(new Film.Scene("n6a_beam", 3, new double[]{0, 7.4, 1.75, 1.15, 16, 1.25, -0.5, 58}, new double[]{3, 7.9, 1.65, 1.0, 16, 1.3, -0.4, 54}) {
            Actor k;
            final List<Actor> dark = new ArrayList<>();
            private final double[][] by = {{17.5, 0.2}, {19, -2.2}, {20, 2.2}};

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                FilmLights.murk(l);
                FilmScenes.lamp(l, HOME, 15, 3, 0, 10);
            }

            @Override
            void begin() {
                k = FilmActors.keeper(HOME, HERO, 10, 0, 0.1, -90);
                FilmScenes.hold(k, ModItems.LIGHT_LANTERN.get());
                dark.clear();
                for (int i = 0; i < by.length; i++) dark.add(FilmActors.mob(HOME, i == 0 ? ModEntities.WEEPER.get() : ModEntities.WHISPERER.get(), by[i][0], 0, by[i][1], 90));
            }

            @Override
            void tick(double t) {
                Film.sight(0.1F);
                double[] shot = {0.7, 1.55, 2.2};
                for (int i = 0; i < 3; i++) {
                    Actor d = dark.get(i);
                    double x = by[i][0] - 2.4 * Math.min(t, shot[i]) + 1.2 * FilmScenes.ease(t, shot[i], shot[i] + 0.25);
                    d.to(x, 0, by[i][1]).face(90, 0);
                    if (t >= shot[i] - 0.25 && t < shot[i]) k.lookAt(x, 1.5, by[i][1]);
                    if (FilmScenes.at(t, shot[i])) {
                        k.body.swing(InteractionHand.MAIN_HAND);
                        FilmScenes.hit(d.body);
                    }
                    if (t >= shot[i] && t < shot[i] + 0.3) for (int n = 0; n <= 30; n++) {
                        double q = n / 30.0;
                        FilmScenes.puff(HOME, ModParticles.LIGHT_MOTE.get(), 1, Mth.lerp(q, 10.5, x), Mth.lerp(q, 1.25, 1.6), Mth.lerp(q, 0.3, by[i][1]), 0.08, 0);
                    }
                    if (FilmScenes.at(t, shot[i] + 0.3)) gone(d);
                }
            }

            @Override
            void frame(double t) {
                FilmTales.night();
            }
        });

        // 7. A big one, and two who are not afraid of it.
        s.add(new Film.Scene("n6b_big", 3.6, new double[]{0, 9.6, 0.9, 5.2, 12.0, 1.7, 0, 62}, new double[]{3.6, 11.6, 0.8, 5.3, 12.2, 1.7, 0, 60}) {
            FilmLights.Friend a, b;
            Actor big;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                FilmLights.murk(l);
                FilmScenes.lamp(l, HOME, 12, 3, 2, 11);
            }

            @Override
            void begin() {
                a = new FilmLights.Friend(0, 6.5, 0.9, -90);
                b = new FilmLights.Friend(1, 17.5, 1.2, 90);
                big = FilmActors.mob(HOME, ModEntities.GLUTTON.get(), 12.4, 0, -0.4, 40);
            }

            @Override
            void tick(double t) {
                Film.sight(0.1F);
                a.body.walk(t, 0, new double[]{0, 6.5, 0.9}, new double[]{0.8, 10.7, 0.7}).face(-90, 0).lookAt(12.4, 1.7, -0.2);
                b.body.walk(t, 0, new double[]{0.5, 17.5, 1.2}, new double[]{1.3, 14.0, 0.8}).face(90, 0).lookAt(12.4, 1.7, -0.2);
                a.follow(t, -0.5, 0.4);
                b.follow(t, 0.5, 0.4);
                double[] cuts = {0.95, 1.5, 2.0, 2.45, 2.85};
                double push = 0;
                for (int i = 0; i < cuts.length; i++) {
                    FilmLights.Friend who = i % 2 == 0 ? a : b;
                    if (FilmScenes.at(t, cuts[i] - 0.1)) who.body.body.swing(InteractionHand.MAIN_HAND);
                    if (FilmScenes.at(t, cuts[i])) {
                        FilmScenes.hit(big.body);
                        FilmScenes.puff(HOME, ParticleTypes.CRIT, 14, 12.4, 1.7, 0.3, 1.3, 0.25);
                        FilmScenes.puff(HOME, ModParticles.LIGHT_MOTE.get(), 14, 12.4, 1.6, 0.3, 1.3, 0.1);
                    }
                    push += (i % 2 == 0 ? 0.35 : -0.35) * FilmScenes.ease(t, cuts[i], cuts[i] + 0.2);
                }
                big.to(12.4 + push, 0, -0.4).face(40 + 25 * Math.sin(t * 2), 0);
                if (FilmScenes.at(t, 3.05)) {
                    gone(big);
                    FilmScenes.fx(HOME, FxPacket.Kind.LIGHT_RING, 12.4, 0.3, 0, 7);
                }
            }

            @Override
            void frame(double t) {
                FilmTales.night();
            }
        });

        // 8. The four of them, the moon behind.
        s.add(new Film.Scene("n7_four", 4, new double[]{0, 6.2, 0.55, 0, 14, 2.1, 0, 60}, new double[]{4, 5.8, 0.6, 0, 14, 2.3, 0, 60}) {
            final List<FilmLights.Friend> friends = new ArrayList<>();
            final double[] side = {-0.5, 0.55, -1.45, 1.5}, back = {0, 0.2, 1.0, 1.1};

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                FilmLights.murk(l);
                FilmScenes.lamp(l, HOME, 9, 3, 0, 12);
            }

            @Override
            void begin() {
                friends.clear();
                for (int i = 0; i < 4; i++) friends.add(new FilmLights.Friend(i, 14.5 + back[i], side[i], 90));
            }

            @Override
            void tick(double t) {
                Film.sight(0.1F);
                for (int i = 0; i < 4; i++) {
                    FilmLights.Friend f = friends.get(i);
                    f.body.to(14.5 + back[i] - 1.35 * t, 0, side[i]).face(90, 0);
                    f.follow(t, 0.1, side[i] > 0 ? 0.5 : -0.5);
                    ((EmberWisp) f.flame.body).setGlow(6);
                }
                FilmScenes.puff(HOME, ModParticles.LIGHT_MOTE.get(), 2, 11, 0.8, 0, 5, 0.06);
            }

            @Override
            void frame(double t) {
                FilmTales.night();
            }
        });

        // 9. A place at the table. In a job of its own: the village takes the whole land.
        s.add(new Film.Scene("n8_table", 4, new double[]{0, -10.3, 1.9, 23.9, -4.5, 0.75, 23.5, 54}, new double[]{4, -9.7, 1.75, 23.7, -4.3, 0.8, 23.5, 50}) {
            Actor k;
            final List<Actor> folk = new ArrayList<>();

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                FilmScenes.village(l);
                FilmScenes.core(l, 4);
                HOME.set(l, -4, 0, 23, Blocks.AIR.defaultBlockState());
                FilmScenes.lamp(l, HOME, -6, 3, 23, 14);
            }

            @Override
            void begin() {
                folk.clear();
                int[] kinds = {0, 1, 2, 3, 4, 5};
                for (int i = 0; i < 6; i++) {
                    Actor f = FilmActors.folk(HOME, kinds[i], -6.5 + i / 2, 5 / 16.0, i % 2 == 0 ? 22.5 : 24.5, i % 2 == 0 ? 0 : 180, Warmling.EAT);
                    for (int n = 0; n < 20 + 7 * i; n++) f.folk().tick();
                    folk.add(f);
                }
                k = FilmActors.keeper(HOME, HERO, -3.5, 0, 23.5, 90);
                FilmScenes.hold(k, Items.BREAD);
                FilmActors.seat(HOME, k);
            }

            @Override
            void tick(double t) {
                k.look(90 + 28 * (FilmScenes.ease(t, 0.6, 1.0) - 2 * FilmScenes.ease(t, 1.9, 2.4) + FilmScenes.ease(t, 3.1, 3.5)), 14);
                if (FilmScenes.at(t, 1.4) || FilmScenes.at(t, 2.8)) k.body.swing(InteractionHand.MAIN_HAND);
                if (FilmScenes.at(t, 0.8)) folk.get(4).look(-60, -12);
                if (FilmScenes.at(t, 2.2)) folk.get(5).look(-120, -12);
                FilmScenes.puff(HOME, ModParticles.LIGHT_MOTE.get(), 1, -5.5, 1.4, 23.5, 4, 0.03);
            }

            @Override
            void frame(double t) {
                Film.day(12300);
                FilmScenes.light(HOME, 0, 0, 120, 4, false);
            }
        });

        // 10. Everybody, and the morning.
        s.add(new Film.Scene("n9_all", 9, new double[]{0, 0.5, 1.0, 12.2, 0.5, 2.6, 0.5, 66}, new double[]{2.2, 0.5, 1.5, 14.4, 0.5, 3.0, 0.5, 68}, new double[]{5.5, 0.5, 3.6, 19.5, 0.5, 4.2, 0.5, 70}, new double[]{9, 0.5, 4.4, 21.5, 0.5, 5.4, 0.5, 70}) {
            private Actor ray;
            private final List<FilmLights.Friend> friends = new ArrayList<>();
            private final List<Actor> folk = new ArrayList<>();

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                meadow(l);
                for (int x = -18; x <= 18; x += 6) FilmScenes.lamp(l, HOME, x, 13, -4, 14);
            }

            @Override
            void begin() {
                FilmScenes.coreNow(4);
                friends.clear();
                folk.clear();
                double[] x = {-0.35, 1.35, -1.75, 2.75}, z = {8.6, 8.6, 9.0, 9.0};
                for (int i = 0; i < 4; i++) {
                    FilmLights.Friend f = new FilmLights.Friend(i, x[i], z[i], 180);
                    f.body.lookAt(0.5, 4, 0.5);
                    friends.add(f);
                }
                Actor hill = FilmActors.mob(HOME, ModEntities.HILLOCK.get(), -4.2, 0, 7.6, 205);
                ((HillockEntity) hill.body).setGarden(63);
                Actor m = FilmActors.mob(HOME, ModEntities.MENDER.get(), 4.6, 0, 8.2, 155);
                ((MenderEntity) m.body).setPatches(3);
                beast(0, 3.9, 11.6, 170, false);
                beast(0, 4.9, 12.6, 160, true);
                beast(2, -3.6, 12.2, 190, false);
                double[][] small = {{0, -0.9, 10.6}, {1, 1.9, 10.8}, {2, 0.5, 10.3}, {3, -2.2, 11.1}, {4, 3.0, 10.6}};
                for (double[] f : small) folk.add(FilmActors.folk(HOME, (int) f[0], f[1], 0, f[2], 180, Warmling.CALM));
                ray = FilmActors.mob(HOME, ModEntities.SKY_RAY.get(), -30, 14, -10, -90);
            }

            @Override
            void tick(double t) {
                for (FilmLights.Friend f : friends) f.follow(t, f.body.x > 0.5 ? 0.45 : -0.45, 0);
                if (FilmScenes.at(t, 0.9)) FilmScenes.fx(HOME, FxPacket.Kind.LIGHT_WAVE, 0.5, 0.3, 0.5, 60);
                if (FilmScenes.at(t, 1.4)) for (Actor f : folk) f.folk().setMood(Warmling.JOY, 100000);
                ray.to(-15 + 4.2 * t, 13.5 + 1.2 * Math.sin(t * 0.7), -7 + 5 * Math.sin(t * 0.5));
                FilmScenes.puff(HOME, ModParticles.LIGHT_MOTE.get(), 3, ray.x - 2, ray.y, ray.z, 5, 0);
                FilmScenes.embers(4, 8);
            }

            @Override
            void frame(double t) {
                Film.day(22700 + 1500 * FilmScenes.ease(t, 0.8, 8.0));
                FilmScenes.light(HOME, 0, 0, 160, 4, false);
            }
        });
    }

    private FilmAwake() {}
}
