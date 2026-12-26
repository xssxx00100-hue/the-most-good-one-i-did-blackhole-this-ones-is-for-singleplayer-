package com.ton618;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.event.network.CustomPayloadEvent;

/** Server to client: what the black hole in the sky looks like right now. */
public record SyncPacket(int phase, int age, double x, double y, double z) {
    public static void encode(SyncPacket packet, FriendlyByteBuf buf) {
        buf.writeVarInt(packet.phase);
        buf.writeVarInt(packet.age);
        buf.writeDouble(packet.x);
        buf.writeDouble(packet.y);
        buf.writeDouble(packet.z);
    }

    public static SyncPacket decode(FriendlyByteBuf buf) {
        return new SyncPacket(buf.readVarInt(), buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble());
    }

    public static void handle(SyncPacket packet, CustomPayloadEvent.Context context) {
        ClientState.apply(packet);
        context.setPacketHandled(true);
    }
}
