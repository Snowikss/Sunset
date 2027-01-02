package com.snowikss.fadedworld.network;

import com.snowikss.fadedworld.FadedWorld;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class Net {
    private static final String VERSION = "39";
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
        CHANNEL.messageBuilder(AmbiencePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(AmbiencePacket::encode).decoder(AmbiencePacket::decode)
                .consumerMainThread(AmbiencePacket::handle).add();
        CHANNEL.messageBuilder(FxPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(FxPacket::encode).decoder(FxPacket::decode)
                .consumerMainThread(FxPacket::handle).add();
        CHANNEL.messageBuilder(HudPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(HudPacket::encode).decoder(HudPacket::decode)
                .consumerMainThread(HudPacket::handle).add();
        CHANNEL.messageBuilder(FightPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(FightPacket::encode).decoder(FightPacket::decode)
                .consumerMainThread(FightPacket::handle).add();
        CHANNEL.messageBuilder(GesturePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(GesturePacket::encode).decoder(GesturePacket::decode)
                .consumerMainThread(GesturePacket::handle).add();
        CHANNEL.messageBuilder(ChoicePacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ChoicePacket::encode).decoder(ChoicePacket::decode)
                .consumerMainThread(ChoicePacket::handle).add();
        CHANNEL.messageBuilder(QuietPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(QuietPacket::encode).decoder(QuietPacket::decode)
                .consumerMainThread(QuietPacket::handle).add();
        CHANNEL.messageBuilder(QuietHudPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(QuietHudPacket::encode).decoder(QuietHudPacket::decode)
                .consumerMainThread(QuietHudPacket::handle).add();
        CHANNEL.messageBuilder(InvActionPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(InvActionPacket::encode).decoder(InvActionPacket::decode)
                .consumerMainThread(InvActionPacket::handle).add();
        CHANNEL.messageBuilder(RelicsPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(RelicsPacket::encode).decoder(RelicsPacket::decode)
                .consumerMainThread(RelicsPacket::handle).add();
        CHANNEL.messageBuilder(WispPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(WispPacket::encode).decoder(WispPacket::decode)
                .consumerMainThread(WispPacket::handle).add();
        CHANNEL.messageBuilder(FallenPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(FallenPacket::encode).decoder(FallenPacket::decode)
                .consumerMainThread(FallenPacket::handle).add();
        CHANNEL.messageBuilder(TradeStatePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(TradeStatePacket::encode).decoder(TradeStatePacket::decode)
                .consumerMainThread(TradeStatePacket::handle).add();
        CHANNEL.messageBuilder(TradeActionPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(TradeActionPacket::encode).decoder(TradeActionPacket::decode)
                .consumerMainThread(TradeActionPacket::handle).add();
        CHANNEL.messageBuilder(WispActionPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(WispActionPacket::encode).decoder(WispActionPacket::decode)
                .consumerMainThread(WispActionPacket::handle).add();
        CHANNEL.messageBuilder(OrePointPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(OrePointPacket::encode).decoder(OrePointPacket::decode)
                .consumerMainThread(OrePointPacket::handle).add();
        CHANNEL.messageBuilder(NotePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(NotePacket::encode).decoder(NotePacket::decode)
                .consumerMainThread(NotePacket::handle).add();
        CHANNEL.messageBuilder(CirclePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(CirclePacket::encode).decoder(CirclePacket::decode)
                .consumerMainThread(CirclePacket::handle).add();
        CHANNEL.messageBuilder(TaskPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(TaskPacket::encode).decoder(TaskPacket::decode)
                .consumerMainThread(TaskPacket::handle).add();
        CHANNEL.messageBuilder(CinemaPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(CinemaPacket::encode).decoder(CinemaPacket::decode)
                .consumerMainThread(CinemaPacket::handle).add();
        CHANNEL.messageBuilder(CinemaPacket.Skip.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(CinemaPacket.Skip::encode).decoder(CinemaPacket.Skip::decode)
                .consumerMainThread(CinemaPacket.Skip::handle).add();
        CHANNEL.messageBuilder(GarbPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(GarbPacket::encode).decoder(GarbPacket::decode)
                .consumerMainThread(GarbPacket::handle).add();
        CHANNEL.messageBuilder(MiniGamePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(MiniGamePacket::encode).decoder(MiniGamePacket::decode)
                .consumerMainThread(MiniGamePacket::handle).add();
        CHANNEL.messageBuilder(MiniGamePacket.Result.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(MiniGamePacket.Result::encode).decoder(MiniGamePacket.Result::decode)
                .consumerMainThread(MiniGamePacket.Result::handle).add();
        CHANNEL.messageBuilder(QuestsPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(QuestsPacket::encode).decoder(QuestsPacket::decode)
                .consumerMainThread(QuestsPacket::handle).add();
        CHANNEL.messageBuilder(QuestsPacket.Pin.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(QuestsPacket.Pin::encode).decoder(QuestsPacket.Pin::decode)
                .consumerMainThread(QuestsPacket.Pin::handle).add();
        CHANNEL.messageBuilder(PassagePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(PassagePacket::encode).decoder(PassagePacket::decode)
                .consumerMainThread(PassagePacket::handle).add();
        CHANNEL.messageBuilder(CallingPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(CallingPacket::encode).decoder(CallingPacket::decode)
                .consumerMainThread(CallingPacket::handle).add();
        CHANNEL.messageBuilder(CallingActionPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(CallingActionPacket::encode).decoder(CallingActionPacket::decode)
                .consumerMainThread(CallingActionPacket::handle).add();
        CHANNEL.messageBuilder(WispGuardPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(WispGuardPacket::encode).decoder(WispGuardPacket::decode)
                .consumerMainThread(WispGuardPacket::handle).add();
        CHANNEL.messageBuilder(PackPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(PackPacket::encode).decoder(PackPacket::decode)
                .consumerMainThread(PackPacket::handle).add();
        CHANNEL.messageBuilder(QuestsPacket.Mark.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(QuestsPacket.Mark::encode).decoder(QuestsPacket.Mark::decode)
                .consumerMainThread(QuestsPacket.Mark::handle).add();
        CHANNEL.messageBuilder(FoesPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(FoesPacket::encode).decoder(FoesPacket::decode)
                .consumerMainThread(FoesPacket::handle).add();
        CHANNEL.messageBuilder(StealthPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(StealthPacket::encode).decoder(StealthPacket::decode)
                .consumerMainThread(StealthPacket::handle).add();
        CHANNEL.messageBuilder(TalkPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(TalkPacket::encode).decoder(TalkPacket::decode)
                .consumerMainThread(TalkPacket::handle).add();
        CHANNEL.messageBuilder(TalkActionPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(TalkActionPacket::encode).decoder(TalkActionPacket::decode)
                .consumerMainThread(TalkActionPacket::handle).add();
        CHANNEL.messageBuilder(ArtPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ArtPacket::encode).decoder(ArtPacket::decode)
                .consumerMainThread(ArtPacket::handle).add();
    }

    public static void to(ServerPlayer player, Object msg) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), msg);
    }

    public static void toAll(Object msg) {
        CHANNEL.send(PacketDistributor.ALL.noArg(), msg);
    }

    private Net() {}
}
