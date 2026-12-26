package com.ton618;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

public final class Dimensions {
    public static final ResourceKey<Level> SPACE = create("space");
    public static final ResourceKey<Level> SINGULARITY = create("singularity");
    public static final ResourceKey<Level> MARS = create("mars");
    public static final ResourceKey<Level> VENUS = create("venus");
    public static final ResourceKey<Level> FROZEN_EARTH = create("frozen_earth");
    public static final ResourceKey<Level> DEAD_VENUS = create("dead_venus");

    private Dimensions() {
    }

    private static ResourceKey<Level> create(String name) {
        return ResourceKey.create(Registries.DIMENSION, Ton618Mod.id(name));
    }

    /** Mars, Venus and open space have no air. */
    public static boolean isAirless(ResourceKey<Level> dim) {
        return dim.equals(MARS) || dim.equals(VENUS) || dim.equals(SPACE);
    }

    /** The dead places inside the black hole, where you slowly freeze. */
    public static boolean isDeadWorld(ResourceKey<Level> dim) {
        return dim.equals(SINGULARITY) || dim.equals(FROZEN_EARTH) || dim.equals(DEAD_VENUS);
    }

    /** Worlds with the black hole in their sky. */
    public static boolean seesBlackHole(ResourceKey<Level> dim) {
        return dim.equals(Level.OVERWORLD) || isAirless(dim);
    }
}
