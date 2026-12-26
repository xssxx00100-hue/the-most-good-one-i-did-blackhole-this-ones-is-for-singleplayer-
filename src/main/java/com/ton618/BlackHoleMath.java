package com.ton618;

/** Numbers shared by the server (physics) and the client (sky drawing). */
public final class BlackHoleMath {
    /** One Minecraft day (20 real minutes) to reach full size. */
    public static final int FULL_SIZE_TICKS = 24000;
    /** Where the black hole appears, relative to where TON 618 was used. */
    public static final double OFFSET_X = 600.0;
    public static final double OFFSET_Y = 1400.0;
    public static final double OFFSET_Z = 0.0;
    /** Fixed position in the space dimension. */
    public static final double SPACE_X = 0.0;
    public static final double SPACE_Y = 900.0;
    public static final double SPACE_Z = 0.0;

    private BlackHoleMath() {
    }

    public static double radius(int age) {
        double t = Math.min(1.0, age / (double) FULL_SIZE_TICKS);
        return 100.0 + 950.0 * Math.pow(t, 1.3);
    }

    public static double spaceRadius(int age) {
        double t = Math.min(1.0, age / (double) FULL_SIZE_TICKS);
        return 150.0 + 150.0 * t;
    }
}
