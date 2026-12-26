package com.ton618;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.SimpleChannel;

public final class ModNetwork {
    public static final SimpleChannel CHANNEL = ChannelBuilder
            .named(Ton618Mod.id("main"))
            .networkProtocolVersion(1)
            .simpleChannel();

    private ModNetwork() {
    }

    public static void register() {
        CHANNEL.messageBuilder(SyncPacket.class, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SyncPacket::encode)
                .decoder(SyncPacket::decode)
                .consumerMainThread(SyncPacket::handle)
                .add();
    }

    public static void sendTo(ServerPlayer player, SyncPacket packet) {
        CHANNEL.send(packet, PacketDistributor.PLAYER.with(player));
    }
}
