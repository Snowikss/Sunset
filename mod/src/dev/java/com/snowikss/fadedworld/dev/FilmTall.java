package com.snowikss.fadedworld.dev;

import com.snowikss.fadedworld.dev.FilmActors.Actor;
import com.snowikss.fadedworld.game.ShardArmorItem;
import com.snowikss.fadedworld.network.FxPacket;
import com.snowikss.fadedworld.registry.ModEntities;
import com.snowikss.fadedworld.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** The takes of the short teaser for a phone. The picture is tall and the field of view is counted by its height, so every take has its own camera. */
final class FilmTall {
    /** A scene of the trailer seen through another camera. */
    private static class Again extends Film.Scene {
        private final Film.Scene from;

        Again(List<Film.Scene> all, String of, String name, double length, double[]... camera) {
            super(name, length, camera);
            from = all.stream().filter(x -> x.name.equals(of)).findFirst().orElseThrow();
            at = from.at;
        }

        @Override
        void build(ServerLevel l) {
            from.build(l);
        }

        @Override
        void begin() {
            from.begin();
        }

        @Override
        void tick(double t) {
            from.tick(t);
        }

        @Override
        void frame(double t) {
            from.frame(t);
        }
    }

    private static final FilmSet HOME = FilmScenes.HOME;

    /** Nine blocks in the middle of nothing. What was there is remembered, as with the bleak land. */
    private static void isle(ServerLevel l) {
        FilmScenes.green(l);
        BlockState black = Blocks.BLACK_CONCRETE.defaultBlockState(), air = Blocks.AIR.defaultBlockState();
        for (int x = -17; x <= 17; x++) for (int z = -17; z <= 17; z++) for (int y = -1; y <= 9; y++) {
            boolean mine = Math.abs(x) <= 1 && Math.abs(z) <= 1;
            if (x == 0 && z == 0 && y == 0) continue;
            BlockPos p = HOME.block(x, y, z);
            BlockState to = y >= 0 ? air : mine ? Blocks.GRASS_BLOCK.defaultBlockState() : black, was = l.getBlockState(p);
            if (was == to) continue;
            FilmScenes.GREEN.put(p.immutable(), was);
            l.setBlock(p, to, 2 | 16);
        }
        for (int[] g : new int[][]{{-1, 0}, {1, -1}}) {
            BlockPos p = HOME.block(g[0], 0, g[1]);
            FilmScenes.GREEN.putIfAbsent(p.immutable(), air);
            l.setBlock(p, (g[0] < 0 ? Blocks.DANDELION : Blocks.GRASS).defaultBlockState(), 2 | 16);
        }
        BlockPos lamp = HOME.block(1, 3, 1);
        FilmScenes.GREEN.putIfAbsent(lamp.immutable(), air);
        l.setBlock(lamp, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 9), 3);
        FilmScenes.core(l, 0);
    }

    private static void dress(Actor a, ShardArmorItem.Side side, Item weapon) {
        for (ArmorItem.Type t : ArmorItem.Type.values()) a.body.setItemSlot(t.getSlot(), new ItemStack(ModItems.armor(side, t)));
        FilmScenes.hold(a, weapon);
    }

    /** The two of them in the armour of Light and of Darkness. */
    private static void dressAll() {
        int i = 0;
        for (Actor a : FilmActors.ALL) if (a.body instanceof FilmActors.Keeper) {
            boolean first = i++ == 0;
            dress(a, ShardArmorItem.Side.values()[first ? 0 : 1], first ? ModItems.DAWN_GLAIVE.get() : ModItems.DARK_BLADE.get());
        }
    }

    static void add(List<Film.Scene> s) {
        s.add(new Again(s, "a4_wave", "t03_wave", 7.4, new double[]{0, 0.5, 1.6, 12.4, 0.5, 4.2, 0.5, 80}, new double[]{1.6, 0.6, 3.4, 14, 0.5, 4.4, -3, 82}, new double[]{3.6, 0.5, 11, 17.5, 0.5, 3.0, -3, 84}, new double[]{5, 0.5, 14, 19, 0.5, 4, -10, 84}, new double[]{7.4, 0.5, 17.5, 24, 0.5, 5, -24, 82}));

        s.add(new Film.Scene("t01_nine", 3.2, new double[]{0, 6.4, 7.0, 2.4, 0.5, 0.1, 0.6, 54}, new double[]{3.2, 5.6, 5.6, 2.2, 0.5, 0.2, 0.6, 54}) {
            Actor k;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                isle(l);
            }

            @Override
            void begin() {
                FilmScenes.coreNow(0);
                k = FilmActors.keeper(HOME, 1, 0.5, 0, 1.6, 180);
            }

            @Override
            void tick(double t) {
                k.look(180 + 45 * Math.sin(t * 1.9), 8);
                if (t > 1 && (int) (t * 20) % 7 == 0) FilmScenes.embers(1, 0.3);
            }

            @Override
            void frame(double t) {
                Film.day(18000);
                FilmScenes.light(HOME, 0, 0, 15, 0, false);
            }
        });

        s.add(new Film.Scene("t02_touch", 3, new double[]{0, 3.3, 1.5, 2.9, 0.5, 0.95, 1.15, 60}, new double[]{3, 2.8, 1.3, 2.6, 0.5, 0.85, 1.1, 58}) {
            Actor k;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                isle(l);
            }

            @Override
            void begin() {
                FilmScenes.coreNow(0);
                k = FilmActors.keeper(HOME, 1, 0.5, 0, 1.7, 180);
            }

            @Override
            void tick(double t) {
                k.face(180, 32 * FilmScenes.ease(t, 0, 0.6));
                if (FilmScenes.at(t, 0.8)) k.body.swing(InteractionHand.MAIN_HAND);
                if (FilmScenes.at(t, 1.1)) {
                    FilmScenes.coreNow(1);
                    FilmScenes.fx(HOME, FxPacket.Kind.LIGHT_RING, 0.5, 0.2, 0.5, 9);
                }
                if (FilmScenes.at(t, 1.8)) FilmScenes.coreNow(3);
                if (t > 1.1) FilmScenes.embers(t > 1.8 ? 8 : 3, 1.2);
            }

            @Override
            void frame(double t) {
                Film.day(18000);
                FilmScenes.light(HOME, 0, 0, 15, 0, t > 1.8);
            }
        });

        s.add(new Again(s, "b1_village", "t04_village", 4, new double[]{0, -1.4, 0.9, 30.2, 0.2, 1.5, 20, 62}, new double[]{4, 1.6, 1.1, 29.4, 0.2, 1.8, 20, 60}));
        s.add(new Again(s, "b2_hello", "t05_hello", 3, new double[]{0, 2.7, 0.62, 30.2, 1.9, 0.7, 27.8, 56}, new double[]{3, 2.3, 0.6, 29.7, 1.9, 0.72, 27.8, 52}));

        // The edge of the light, the moon over it. The circle stands to the west, so the Wall is between the camera and the rising moon.
        s.add(new Film.Scene("t07_edge", 6, new double[]{0, -29.2, 0.9, 1.0, -14, 7.2, 0.5, 80}, new double[]{6, -28.0, 0.8, 0.9, -14, 5.6, 0.5, 74}) {
            Actor k, w;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                FilmScenes.green(l);
                HOME.mow(l, -30, -6, -10, 7);
                FilmScenes.lamp(l, HOME, -19, 4, 2, 9);
                FilmScenes.lamp(l, HOME, -25, 3, 2, 7);
            }

            @Override
            void begin() {
                k = FilmActors.keeper(HOME, 1, -25.4, 0, 0.2, -90);
                FilmScenes.hold(k, ModItems.LIGHT_LANTERN.get());
                w = FilmActors.mob(HOME, ModEntities.WEEPER.get(), -11.5, 0, 1.6, 90);
            }

            @Override
            void tick(double t) {
                w.walk(t, 0, new double[]{1.6, -11.5, 1.6}, new double[]{3.4, -16.4, 1.5}).face(90, 0);
                if (FilmScenes.at(t, 5.2)) w.look(55, 0);
            }

            @Override
            void frame(double t) {
                Film.day(15700);
                FilmScenes.light(HOME, -34, 0, 20, 2, false);
            }
        });

        // The same night, through the eyes of the one with the lantern.
        s.add(new Film.Scene("t08_rush", 2, new double[]{0, -27.5, 1.6, 0.4, -14, 2.2, 1.2, 60}, new double[]{2, -27.7, 1.7, 0.4, -14, 2.4, 1.2, 76}) {
            Actor w;

            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                FilmScenes.green(l);
                HOME.mow(l, -30, -6, -10, 7);
                FilmScenes.lamp(l, HOME, -19, 4, 2, 9);
                FilmScenes.lamp(l, HOME, -25, 3, 2, 9);
            }

            @Override
            void begin() {
                w = FilmActors.mob(HOME, ModEntities.WEEPER.get(), -16.4, 0, 1.5, 90);
            }

            @Override
            void tick(double t) {
                w.walk(t, 0, new double[]{0.35, -16.4, 1.5}, new double[]{0.75, -20.4, 1.0}, new double[]{0.95, -20.4, 1.0}, new double[]{1.65, -27.0, 0.5});
            }

            @Override
            void frame(double t) {
                Film.day(15700);
                FilmScenes.light(HOME, -34, 0, 20, 2, false);
            }
        });

        s.add(new Film.Scene("t09_gear", 3, new double[]{0, 1.5, 0.35, 11.0, 0.5, 0.9, 7.4, 62}, new double[]{3, -0.3, 1.5, 11.2, 0.5, 1.35, 7.4, 58}) {
            { at = HOME; }

            @Override
            void build(ServerLevel l) {
                FilmScenes.green(l);
                FilmScenes.core(l, 4);
                HOME.fill(l, -3, 0, 8, 4, 1, 13, Blocks.AIR.defaultBlockState());
                FilmScenes.lamp(l, HOME, 1, 3, 10, 12);
            }

            @Override
            void begin() {
                FilmScenes.coreNow(4);
                FilmActors.keeper(HOME, 1, -0.2, 0, 7.4, 18);
                FilmActors.keeper(HOME, 3, 1.25, 0, 7.2, -18);
                dressAll();
            }

            @Override
            void tick(double t) {
                FilmScenes.embers(3, 6);
                if (FilmScenes.at(t, 1.9)) FilmActors.ALL.forEach(a -> a.body.swing(InteractionHand.MAIN_HAND));
            }

            @Override
            void frame(double t) {
                Film.day(18000);
                FilmScenes.light(HOME, 0, 0, 60, 4, false);
            }
        });

        s.add(new Again(s, "d2_horde", "t10_horde", 4, new double[]{0, 1.5, 0.9, -12, 1.5, 3.4, -30, 60}, new double[]{4, 1.2, 0.8, -10.5, 1.2, 3.2, -24, 64}));
        s.add(new Again(s, "d3_fight", "t11_fight", 5, new double[]{0, 3.8, 1.2, 10.6, -0.2, 1.6, 5.2, 72}, new double[]{5, 1.4, 1.0, 10.9, 0.1, 1.7, 5.0, 74}) {
            @Override
            void begin() {
                super.begin();
                dressAll();
            }
        });
        s.add(new Again(s, "d4_answer", "t12_answer", 4, new double[]{0, 1.0, 0.7, 17.5, 0.5, 4.0, 0.5, 80}, new double[]{4, 0.7, 0.8, 19.0, 0.5, 4.4, 0.5, 84}));
        s.add(new Again(s, "e1_together", "t13_together", 4, new double[]{0, 0.6, 0.9, 14.8, 0.5, 3.6, 0.5, 72}, new double[]{4, 0.5, 1.4, 16.8, 0.5, 4.4, 0.5, 72}));

        s.add(new Again(s, "b8_thief", "t06_thief", 5, new double[]{0, 13.6, 0.75, 14.6, 18.5, 0.75, 11.1, 56}, new double[]{2.5, 13.8, 0.75, 14.5, 18.4, 0.75, 11.2, 54}, new double[]{3.5, 13.6, 0.8, 14.8, 14.9, 0.85, 11.7, 60}, new double[]{5, 13.4, 0.9, 15.4, 12.6, 1.0, 11.9, 66}));
    }

    private FilmTall() {}
}
