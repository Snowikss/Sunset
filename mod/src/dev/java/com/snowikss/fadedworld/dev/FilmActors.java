package com.snowikss.fadedworld.dev;

import com.mojang.authlib.GameProfile;
import com.snowikss.fadedworld.client.Gestures;
import com.snowikss.fadedworld.entity.Warmling;
import com.snowikss.fadedworld.entity.WeeperEntity;
import com.snowikss.fadedworld.registry.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.util.Mth;
import net.minecraft.nbt.TagParser;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Those who play in the scenes. They exist only on the client and go where they are told, with the walk the game gives them. */
final class FilmActors {
    static final List<Actor> ALL = new ArrayList<>();
    private static final List<Entity> THINGS = new ArrayList<>();
    private static int nextId = -1000;

    /** A Keeper: a player nobody controls. */
    static final class Keeper extends RemotePlayer {
        Keeper(ClientLevel level, int skin) {
            super(level, new GameProfile(new UUID(skin, 0), "Keeper"));
        }

        @Override
        public boolean isModelPartShown(PlayerModelPart part) {
            return true;
        }

        /** Running, a player throws the legs out like a doll; on film shorter steps look better. */
        @Override
        protected void updateWalkAnimation(float moved) {
            super.updateWalkAnimation(Math.min(moved, 0.13F));
        }

        /** The thread between partners starts at the camera otherwise. */
        @Override
        public double distanceToSqr(Entity e) {
            return e == Minecraft.getInstance().player ? 1e6 : super.distanceToSqr(e);
        }
    }

    static final class Actor {
        final LivingEntity body;
        private final FilmSet set;
        double x, y, z;
        private double yaw, look, pitch;

        Actor(FilmSet set, LivingEntity body, double x, double y, double z, double yaw) {
            this.set = set;
            this.body = body;
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = look = yaw;
            Vec3 p = set.at(x, y, z);
            float w = set.yaw(yaw);
            body.moveTo(p.x, p.y, p.z, w, 0);
            body.yBodyRot = body.yBodyRotO = body.yHeadRot = body.yHeadRotO = w;
            body.setOldPosAndRot();
        }

        Actor face(double yaw, double pitch) {
            this.yaw = look = yaw;
            this.pitch = pitch;
            return this;
        }

        /** Only the head turns. */
        Actor look(double yaw, double pitch) {
            look = yaw;
            this.pitch = pitch;
            return this;
        }

        /** Looks at a local point. */
        Actor lookAt(double tx, double ty, double tz) {
            look = Mth.atan2(tz - z, tx - x) * Mth.RAD_TO_DEG - 90;
            pitch = -Mth.atan2(ty - y - body.getEyeHeight(), Math.hypot(tx - x, tz - z)) * Mth.RAD_TO_DEG;
            return this;
        }

        Actor to(double x, double y, double z) {
            if (Math.hypot(x - this.x, z - this.z) > 0.004) yaw = look = Mth.atan2(z - this.z, x - this.x) * Mth.RAD_TO_DEG - 90;
            this.x = x;
            this.y = y;
            this.z = z;
            return this;
        }

        /** Goes along points {time, x, z}, standing before the first and after the last. */
        Actor walk(double t, double y, double[]... way) {
            int i = 0;
            while (i < way.length - 2 && t > way[i + 1][0]) i++;
            double k = Mth.clamp((t - way[i][0]) / (way[i + 1][0] - way[i][0]), 0, 1);
            return to(way[i][1] + (way[i + 1][1] - way[i][1]) * k, y, way[i][2] + (way[i + 1][2] - way[i][2]) * k);
        }

        private void send() {
            Vec3 p = set.at(x, y, z);
            body.lerpTo(p.x, p.y, p.z, set.yaw(yaw), (float) pitch, 1, false);
            body.lerpHeadTo(set.yaw(look), 2);
        }

        Warmling folk() {
            return (Warmling) body;
        }
    }

    static Actor keeper(FilmSet set, int skin, double x, double y, double z, double yaw) {
        ClientLevel l = Minecraft.getInstance().level;
        Keeper k = new Keeper(l, skin);
        k.setId(--nextId);
        Actor a = new Actor(set, k, x, y, z, yaw);
        l.addPlayer(k.getId(), k);
        ALL.add(a);
        return a;
    }

    static Actor mob(FilmSet set, EntityType<? extends Mob> type, double x, double y, double z, double yaw) {
        ClientLevel l = Minecraft.getInstance().level;
        Mob m = type.create(l);
        m.setId(--nextId);
        m.setNoAi(true);
        m.setSilent(true);
        Actor a = new Actor(set, m, x, y, z, yaw);
        l.putNonPlayerEntity(m.getId(), m);
        ALL.add(a);
        return a;
    }

    /** An item that hangs in the air, always as bright as by day. */
    static Entity thing(String item, double scale) {
        return thing(item, scale, 0, "brightness:{block:15,sky:15},");
    }

    /** An item with a light of its own, 0 to 15, whatever is around. */
    static Entity thing(String item, double scale, int bright) {
        return thing(item, scale, 0, "brightness:{block:" + bright + ",sky:" + bright + "},");
    }

    /** The same in the light of the air a block above it, so it may be sunk into the ground: put it one block higher than it should be. */
    static Entity lying(String item, double scale) {
        return thing(item, scale, -1, "");
    }

    private static Entity thing(String item, double scale, int down, String light) {
        ClientLevel l = Minecraft.getInstance().level;
        Entity e = EntityType.ITEM_DISPLAY.create(l);
        try {
            e.load(TagParser.parseTag("{item:{id:\"" + item + "\",Count:1b},item_display:\"none\"," + light + "transformation:{translation:[0f," + down + "f,0f],"
                    + "left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],scale:[" + scale + "f," + scale + "f," + scale + "f]}}"));
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException ex) {
            throw new IllegalStateException(ex);
        }
        e.setId(--nextId);
        l.putNonPlayerEntity(e.getId(), e);
        THINGS.add(e);
        return e;
    }

    /** Puts a Keeper on a small stool where it stands. */
    static void seat(FilmSet set, Actor a) {
        ClientLevel l = Minecraft.getInstance().level;
        var e = ModEntities.STOOL.get().create(l);
        e.setId(--nextId);
        e.put(set.at(a.x, a.y, a.z), set.yaw(a.yaw));
        e.setOldPosAndRot();
        l.putNonPlayerEntity(e.getId(), e);
        THINGS.add(e);
        a.body.startRiding(e, true);
    }

    static Actor folk(FilmSet set, int kind, double x, double y, double z, double yaw, int mood) {
        Actor a = mob(set, ModEntities.WARMLING.get(), x, y, z, yaw);
        a.folk().setKind(kind);
        a.folk().setMood(mood, 1000000);
        return a;
    }

    /** Sets a synched value that only the mob itself may touch in the game. */
    static <T> void flag(Actor a, Class<?> of, String name, T value) {
        try {
            var f = of.getDeclaredField(name);
            f.setAccessible(true);
            @SuppressWarnings("unchecked") var key = (EntityDataAccessor<T>) f.get(null);
            a.body.getEntityData().set(key, value);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    static void freeze(Actor weeper, boolean on) {
        try {
            var f = WeeperEntity.class.getDeclaredField("FROZEN");
            f.setAccessible(true);
            @SuppressWarnings("unchecked") var key = (EntityDataAccessor<Boolean>) f.get(null);
            weeper.body.getEntityData().set(key, on);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /** Hands the new places over right before the world ticks. */
    static void send() {
        for (Actor a : ALL) a.send();
    }

    static void clear() {
        ClientLevel l = Minecraft.getInstance().level;
        for (Actor a : ALL) if (l != null) l.removeEntity(a.body.getId(), Entity.RemovalReason.DISCARDED);
        ALL.clear();
        for (Entity e : THINGS) if (l != null) l.removeEntity(e.getId(), Entity.RemovalReason.DISCARDED);
        THINGS.clear();
        Gestures.frozen = -1;
    }

    private FilmActors() {}
}
