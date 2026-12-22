package com.snowikss.fadedworld.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.List;
import java.util.function.Supplier;

/** Server -> client: worn relics as "KIND:level", for the Keeper panel of the inventory. */
public record RelicsPacket(List<String> worn) {
    public static void encode(RelicsPacket p, FriendlyByteBuf buf) {
        buf.writeCollection(p.worn, (b, s) -> b.writeUtf(s, 64));
    }

    public static RelicsPacket decode(FriendlyByteBuf buf) {
        return new RelicsPacket(buf.readList(b -> b.readUtf(64)));
    }

    public static void handle(RelicsPacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.snowikss.fadedworld.client.ui.KeeperInventoryScreen.relics = p.worn());
    }
}
