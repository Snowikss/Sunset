package com.snowikss.fadedworld.game;

import com.snowikss.fadedworld.FadedWorld;
import com.snowikss.fadedworld.network.MiniGamePacket;
import com.snowikss.fadedworld.network.Net;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Three short games of a Keeper's own hands, started by a crouching right click: strikes at the Forge, a chase at the Still,
 * a memory of lights at the Workshop. They are played by the client; the work itself is done here when the game ends,
 * so a game that was left costs nothing. The usual quick way of the Still and the Workshop stays.
 */
@Mod.EventBusSubscriber(modid = FadedWorld.MODID)
public final class MiniGames {
    public enum Kind {
        FORGE(2000), STILL(7000), LENS(3000);

        /** Nobody finishes faster than this, in milliseconds. */
        final int least;

        Kind(int least) {
            this.least = least;
        }
    }

    private record Game(Kind kind, long id, BlockPos pos, long began) {}

    private static final Map<UUID, Game> GAMES = new HashMap<>();
    private static final Set<String> HINTED = new HashSet<>();

    /** A crouching player with something in the hand would use the thing, not the block. */
    @SubscribeEvent
    public static void crouchUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !e.getEntity().isSecondaryUseActive()) return;
        BlockState at = e.getLevel().getBlockState(e.getPos());
        ItemStack in = e.getItemStack();
        if (at.getBlock() instanceof DistillerBlock && DistillerBlock.takes(in)
                || at.getBlock() instanceof CleansingWorkshopBlock && Distortion.get(in) > 0) {
            e.setUseBlock(Event.Result.ALLOW);
            e.setUseItem(Event.Result.DENY);
        }
    }

    @SubscribeEvent
    public static void left(PlayerEvent.PlayerLoggedOutEvent e) {
        GAMES.remove(e.getEntity().getUUID());
    }

    static boolean wants(Player p, InteractionHand hand) {
        return hand == InteractionHand.MAIN_HAND && p.isShiftKeyDown() && p instanceof ServerPlayer && !(p instanceof FakePlayer);
    }

    public static void start(ServerPlayer p, Kind kind, BlockPos pos, boolean light) {
        long id = p.getRandom().nextLong();
        GAMES.put(p.getUUID(), new Game(kind, id, pos.immutable(), System.currentTimeMillis()));
        Net.to(p, new MiniGamePacket(kind, id, light));
    }

    /** How the game went, 0-100; below zero the player left it. */
    public static void finish(ServerPlayer p, long id, int score) {
        Game g = GAMES.get(p.getUUID());
        if (g == null || g.id != id) return;
        GAMES.remove(p.getUUID());
        if (score < 0 || System.currentTimeMillis() - g.began < g.kind.least || !p.isAlive() || Rescue.isFallen(p.getUUID())
                || p.distanceToSqr(g.pos.getCenter()) > 64) return;
        int s = Math.min(100, score);
        var level = p.serverLevel();
        var block = level.getBlockState(g.pos).getBlock();
        ItemStack in = p.getMainHandItem();
        if (g.kind == Kind.FORGE && block instanceof EmberForgeBlock) EmberForgeBlock.struck(p, level, g.pos, s);
        if (g.kind == Kind.STILL && block instanceof DistillerBlock && DistillerBlock.takes(in)) DistillerBlock.distil(p, level, g.pos, in, s);
        if (g.kind == Kind.LENS && block instanceof CleansingWorkshopBlock && Distortion.get(in) > 0) CleansingWorkshopBlock.clean(p, level, g.pos, in, s >= 60 ? 1 : 0);
    }

    /** Once per block kind and visit: there is another way to do this. */
    static void hint(Player p, String key, String text) {
        if (p instanceof ServerPlayer && !(p instanceof FakePlayer) && HINTED.add(p.getUUID() + key))
            p.displayClientMessage(Component.literal(text).withStyle(ChatFormatting.GOLD), true);
    }

    private MiniGames() {}
}
