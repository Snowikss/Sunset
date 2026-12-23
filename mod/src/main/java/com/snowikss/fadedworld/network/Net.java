package com.snowikss.fadedworld.network;

import com.snowikss.fadedworld.FadedWorld;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class Net {
    private static final String VERSION = "8";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            FadedWorld.id("main"), () -> VERSION, VERSION::equals, VERSION::equals);

    public static void register() {
        int id = 0;
        CHANNEL.messageBuilder(SubtitlePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SubtitlePacket::encode).decoder(SubtitlePacket::decode)
                .consumerMainThread(SubtitlePacket::handle).add();
        CHANNEL.messageBuilder(FadePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(FadePacket::encode).decoder(FadePacket::decode)
                .consumerMainThread(FadePacket::handle).add();
        CHANNEL.messageBuilder(StatePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(StatePacket::encode).decoder(StatePacket::decode)
                .consumerMainThread(StatePacket::handle).add();
        CHANNEL.messageBuilder(RaysStatePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(RaysStatePacket::encode).decoder(RaysStatePacket::decode)
                .consumerMainThread(RaysStatePacket::handle).add();
        CHANNEL.messageBuilder(RaysActionPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(RaysActionPacket::encode).decoder(RaysActionPacket::decode)
                .consumerMainThread(RaysActionPacket::handle).add();
        CHANNEL.messageBuilder(HudPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(HudPacket::encode).decoder(HudPacket::decode)
                .consumerMainThread(HudPacket::handle).add();
        CHANNEL.messageBuilder(FightPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(FightPacket::encode).decoder(FightPacket::decode)
                .consumerMainThread(FightPacket::handle).add();
        CHANNEL.messageBuilder(InvActionPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(InvActionPacket::encode).decoder(InvActionPacket::decode)
                .consumerMainThread(InvActionPacket::handle).add();
        CHANNEL.messageBuilder(RelicsPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(RelicsPacket::encode).decoder(RelicsPacket::decode)
                .consumerMainThread(RelicsPacket::handle).add();
        CHANNEL.messageBuilder(FallenPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(FallenPacket::encode).decoder(FallenPacket::decode)
                .consumerMainThread(FallenPacket::handle).add();
        CHANNEL.messageBuilder(TradeStatePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(TradeStatePacket::encode).decoder(TradeStatePacket::decode)
                .consumerMainThread(TradeStatePacket::handle).add();
        CHANNEL.messageBuilder(TradeActionPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(TradeActionPacket::encode).decoder(TradeActionPacket::decode)
                .consumerMainThread(TradeActionPacket::handle).add();
    }

    public static void to(ServerPlayer player, Object msg) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), msg);
    }

    public static void toAll(Object msg) {
        CHANNEL.send(PacketDistributor.ALL.noArg(), msg);
    }

    private Net() {}
}
