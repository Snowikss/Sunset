package com.snowikss.fadedworld.dev;

import com.snowikss.fadedworld.client.model.PackRenderer;
import com.snowikss.fadedworld.dev.FilmActors.Actor;
import com.snowikss.fadedworld.entity.Warmling;
import com.snowikss.fadedworld.game.WarmNestBlock;
import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.network.PackPacket;
import com.snowikss.fadedworld.registry.ModBlocks;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModItems;
import com.snowikss.fadedworld.registry.ModParticles;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** A sketch: somebody is bitten in the dark, comes back at the Core and finds the small ones at their own funeral. The words are written in the cut (tools/farewell_cut.py). */
final class FilmFarewell {
    private static final FilmSet HOME = FilmScenes.HOME;
    private static final int HERO = 6;
    /** kind, x, z of those who mourn */
    private static final double[][] CROWD = {{3, -0.7, 11.6}, {0, -0.25, 10.8}, {7, -0.8, 10.1}, {4, 1.25, 10.7}, {5, 1.7, 11.6}, {2, 1.9, 10.1}, {6, 1.3, 9.7}};
    private static final int NEAREST = 1, OWNER = 4;
    private static final double STAND = 8.75;

    private static Actor hero(double x, double z, double yaw) {
        Actor k = FilmActors.keeper(HOME, HERO, x, 0, z, yaw);
        PackRenderer.onPacket(new PackPacket(false, Map.of(k.body.getUUID(), 9)));
        return k;
    }

    private static double toward(double x, double z, double tx, double tz) {
        return Mth.atan2(tz - z, tx - x) * Mth.RAD_TO_DEG - 90;
    }

    private static Entity lay(Entity e, double x, double y, double z) {
        return lay(e, x, y, z, 0);
    }

    private static Entity lay(Entity e, double x, double y, double z, float turn) {
        Vec3 p = HOME.at(x, y + 1, z);
        e.moveTo(p.x, p.y, p.z, turn, 0);
        e.setOldPosAndRot();
        return e;
    }

    private static void meadow(ServerLevel l) {
        FilmScenes.green(l);
        FilmScenes.core(l, 4);
        if (!HOME.need("farewell")) return;
        HOME.fill(l, -6, 0, 4, 7, 2, 20, Blocks.AIR.defaultBlockState());
        int[][] homes = {{-3, 8}, {4, 7}, {-5, 11}};
        for (int[] h : homes) HOME.set(l, h[0], 0, h[1], ModBlocks.WARM_NEST.get().defaultBlockState().setValue(WarmNestBlock.STEP, 2).setValue(WarmNestBlock.LIT, true)
                .setValue(WarmNestBlock.FACING, Direction.SOUTH));
        for (int[] c : new int[][]{{-1, 12, 3}, {2, 12, 2}}) HOME.set(l, c[0], 0, c[1], Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, c[2]).setValue(CandleBlock.LIT, true));
        FilmScenes.lamp(l, HOME, 0, 3, 13, 15);
        FilmScenes.lamp(l, HOME, 1, 3, 9, 15);
    }

    /** A little hill with a stone, a likeness of the one who is gone, and what is owed. @return the carrot */
    private static Entity grave() {
        lay(FilmActors.lying("minecraft:coarse_dirt", 0.9), 0.5, -0.22, 12.35);
        lay(FilmActors.lying("minecraft:coarse_dirt", 0.75), 0.5, -0.17, 12.95);
        lay(FilmActors.lying("minecraft:coarse_dirt", 0.55), 0.5, 0.06, 12.45);
        lay(FilmActors.lying("minecraft:mossy_cobblestone", 0.42), 0.5, 0.45, 12.1);
        lay(FilmActors.lying("minecraft:player_head", 0.62), 0.5, 0.82, 12.1, 180);
        lay(FilmActors.lying("minecraft:poppy", 0.4), 0.2, 0.42, 12.75);
        return lay(FilmActors.lying("minecraft:carrot", 0.5), 0.78, 0.4, 12.75);
    }

    private static List<Actor> crowd(int mood) {
        List<Actor> all = new ArrayList<>();
        for (double[] c : CROWD) all.add(FilmActors.folk(HOME, (int) c[0], c[1], 0, c[2], toward(c[1], c[2], 0.5, 12.6), mood));
        return all;
    }

    private static void evening() {
        Film.day(11900);
        FilmScenes.light(HOME, 0, 0, 120, 4, false);
    }

    static void add(List<Film.Scene> s) {
        // 1. Nobody is there. Almost.
        s.add(new Film.Scene("w1_nobody", 6.2, new double[]{0, 9.6, 1.6, 0.6, 14, 1.35, 0, 56}, new double[]{4.4, 10.3, 1.6, 0.5, 14, 1.4, 0, 50}, new double[]{6.2, 10.8, 1.6, 0.4, 14, 1.45, 0, 48}) {
            Actor k, beast;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                FilmLights.murk(l);
            }

            @Override
            void begin() {
                k = hero(18, 0, 90);
                FilmScenes.hold(k, ModItems.LIGHT_LANTERN.get());
                beast = FilmActors.mob(HOME, ModEntities.SKULKER.get(), 80, 0, 0.9, 90);
            }

            @Override
            void tick(double t) {
                Film.sight(0.6F);
                k.walk(t, 0, new double[]{0, 18, 0}, new double[]{2.6, 13.6, 0});
                if (t > 2.65) k.face(90, 0).look(90 + 55 * (FilmScenes.ease(t, 2.8, 3.2) - 2 * FilmScenes.ease(t, 3.5, 4.0) + FilmScenes.ease(t, 4.3, 4.6)), 0);
                // it waits whenever the head turns to its side
                if (t > 2.2) beast.walk(t, 0, new double[]{2.2, 20.5, 1.0}, new double[]{4.9, 16.6, 0.75}, new double[]{5.3, 14.5, 0.35});
                if (FilmScenes.at(t, 5.15)) beast.body.swing(InteractionHand.MAIN_HAND);
                if (FilmScenes.at(t, 5.35)) {
                    FilmScenes.hit(k.body);
                    k.look(140, -20);
                }
            }

            @Override
            void frame(double t) {
                FilmTales.night();
            }
        });

        // 2. The farewell. Behind the crowd somebody comes back.
        s.add(new Film.Scene("w2_farewell", 19, new double[]{0, 0.5, 1.0, 16.4, 0.5, 1.45, 8, 50}, new double[]{6, 0.5, 1.05, 16.9, 0.5, 1.5, 8, 50}, new double[]{12, 0.5, 1.15, 16.3, 0.5, 1.45, 8, 47}, new double[]{19, 0.5, 1.2, 15.7, 0.5, 1.4, 8, 45}) {
            Actor k;
            List<Actor> all;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                meadow(l);
            }

            @Override
            void begin() {
                FilmScenes.coreNow(4);
                grave();
                all = crowd(Warmling.SORRY);
                k = hero(80, 4.2, 0);
            }

            @Override
            void tick(double t) {
                if (FilmScenes.at(t, 6.4)) FilmScenes.fx(HOME, FxPacket.Kind.LIGHT_RING, 0.5, 0.3, 4.2, 5);
                if (FilmScenes.at(t, 6.6)) {
                    k.to(0.5, 0, 4.2).face(0, 0);
                    FilmScenes.puff(HOME, ModParticles.LIGHT_MOTE.get(), 50, 0.5, 1.1, 4.2, 1.2, 0.08);
                }
                if (t > 6.7 && t < 7.7) k.look(35 * Math.sin((t - 6.7) * Math.PI * 2), 25);       // whole again
                if (t >= 7.7 && t < 11.1) k.walk(t, 0, new double[]{7.7, 0.5, 4.2}, new double[]{11, 0.5, STAND});
                if (t >= 11.1) {
                    double down = 38 * FilmScenes.ease(t, 12.3, 12.9), over = 28 * (FilmScenes.ease(t, 11.3, 11.6) - 2 * FilmScenes.ease(t, 11.8, 12.1) + FilmScenes.ease(t, 12.3, 12.6));
                    double side = 30 * FilmScenes.ease(t, 14.4, 14.7) * (1 - FilmScenes.ease(t, 16.6, 16.9));
                    double nod = t > 15.0 && t < 15.7 ? 14 * Math.sin((t - 15.0) / 0.7 * Math.PI * 2) : 0;
                    k.face(0, 0).look(over + side, down + nod);
                }
                Actor n = all.get(NEAREST);
                double grave = toward(n.x, n.z, 0.5, 12.6), him = toward(n.x, n.z, 0.5, STAND);
                if (FilmScenes.at(t, 13.4)) {
                    n.folk().setMood(Warmling.CALM, 100000);
                    n.face(him, -30);
                }
                if (FilmScenes.at(t, 16.4)) n.face(grave, 25);
                if (FilmScenes.at(t, 17.8)) {
                    n.face(him, -40);
                    n.folk().setMood(Warmling.WONDER, 100000);
                }
            }

            @Override
            void frame(double t) {
                evening();
            }
        });

        // 3. Seen from above: one face after another turns round.
        s.add(new Film.Scene("w3_faces", 3.4, new double[]{0, 0.5, 2.0, 8.1, 0.5, 0.45, 10.9, 74}, new double[]{3.4, 0.5, 1.85, 8.4, 0.5, 0.45, 10.9, 68}) {
            List<Actor> all;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                meadow(l);
            }

            @Override
            void begin() {
                FilmScenes.coreNow(4);
                grave();
                all = crowd(Warmling.SORRY);
                Actor n = all.get(NEAREST);
                n.folk().setMood(Warmling.WONDER, 100000);
                n.face(toward(n.x, n.z, 0.5, 8.2), -38);
            }

            @Override
            void tick(double t) {
                int[] order = {5, 2, 6, 3, 0, 4};
                for (int i = 0; i < order.length; i++) if (FilmScenes.at(t, 0.5 + 0.27 * i)) {
                    Actor a = all.get(order[i]);
                    a.folk().setMood(Warmling.WONDER, 100000);
                    a.face(toward(a.x, a.z, 0.5, 8.2), -35);
                }
            }

            @Override
            void frame(double t) {
                evening();
            }
        });

        // 4. All directions at once. One of them has something to come back for.
        s.add(new Film.Scene("w4_run", 9.5, new double[]{0, 0.5, 1.2, 15.7, 0.5, 1.35, 8, 48}, new double[]{4, 0.5, 1.15, 16.2, 0.5, 1.35, 8, 50}, new double[]{9.5, 0.5, 1.1, 15.6, 0.5, 1.4, 8, 46}) {
            private final double[][] away = {{-7, 13.5}, {-7, 9.5}, {-5.5, 5}, {7, 9}, {7.5, 13}, {-4, 4}, {6, 4.5}};
            Actor k;
            List<Actor> all;
            Entity carrot;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                meadow(l);
            }

            @Override
            void begin() {
                FilmScenes.coreNow(4);
                carrot = grave();
                all = crowd(Warmling.WONDER);
                for (Actor a : all) a.face(toward(a.x, a.z, 0.5, STAND), -35);
                k = hero(0.5, STAND, 0);
                k.look(0, 35);
            }

            @Override
            void tick(double t) {
                if (FilmScenes.at(t, 0.7)) k.body.swing(InteractionHand.MAIN_HAND);       // hello
                for (int i = 0; i < all.size(); i++) {
                    Actor a = all.get(i);
                    double from = 1.15 + 0.05 * (i * 3 % 7), x = CROWD[i][1], z = CROWD[i][2];
                    if (FilmScenes.at(t, from)) {
                        a.folk().setMood(Warmling.CALM, 100000);
                        FilmScenes.puff(HOME, ParticleTypes.POOF, 5, x, 0.1, z, 0.25, 0.02);
                    }
                    double far = Math.hypot(away[i][0] - x, away[i][1] - z) / 5.2;
                    if (t > from && (i != OWNER || t < 4.0)) a.walk(t, 0, new double[]{from, x, z}, new double[]{from + far, away[i][0], away[i][1]});
                }
                Actor o = all.get(OWNER);
                if (t >= 4.0 && t < 5.45) o.walk(t, 0, new double[]{4.0, 7.5, 13}, new double[]{5.4, 1.15, 12.1});
                if (t >= 5.45 && t < 6.9) o.face(toward(o.x, o.z, 0.7, 12.75), 10);
                if (FilmScenes.at(t, 5.6)) o.body.swing(InteractionHand.MAIN_HAND);
                if (FilmScenes.at(t, 5.75)) {
                    lay(carrot, 80, -20, 0);
                    o.folk().setIcon(net.minecraft.world.item.Items.CARROT.getDefaultInstance());
                }
                if (t >= 6.1 && t < 6.9) o.face(toward(o.x, o.z, 0.5, STAND), -20);
                if (t >= 6.9) o.walk(t, 0, new double[]{6.9, 1.15, 12.1}, new double[]{8.1, 7.5, 13.2});
                double after = FilmScenes.ease(t, 1.4, 1.8) - 2 * FilmScenes.ease(t, 2.2, 2.7) + FilmScenes.ease(t, 3.1, 3.5);
                k.look(-45 * after - 14 * FilmScenes.ease(t, 5.0, 5.3) * (1 - FilmScenes.ease(t, 7.6, 7.9)), 35 - 25 * FilmScenes.ease(t, 1.3, 1.6) + 18 * FilmScenes.ease(t, 3.4, 3.8) - 28 * FilmScenes.ease(t, 8.0, 8.4));
            }

            @Override
            void frame(double t) {
                evening();
            }
        });
    }

    private FilmFarewell() {}
}
