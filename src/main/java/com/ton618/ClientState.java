package com.ton618;

/** Latest black hole info from the server. Plain data, so it is safe to load anywhere. */
public final class ClientState {
    public static int phase;
    public static int age;
    public static double x;
    public static double y;
    public static double z;

    private ClientState() {
    }

    public static void apply(SyncPacket packet) {
        phase = packet.phase();
        age = packet.age();
        x = packet.x();
        y = packet.y();
        z = packet.z();
    }

    public static void reset() {
        phase = 0;
        age = 0;
    }
}
