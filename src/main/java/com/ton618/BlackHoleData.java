package com.ton618;

import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Saved with the world: is the black hole here, how old is it, who used TON 618. */
public class BlackHoleData extends SavedData {
    public static final int NONE = 0;
    public static final int ACTIVE = 1;
    /** The solar system has been swallowed. */
    public static final int CONSUMED = 2;

    public int phase = NONE;
    public int age = 0;
    public UUID chosen;
    public double x;
    public double y;
    public double z;
    public boolean wreckBuilt;

    public static BlackHoleData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(BlackHoleData::new, BlackHoleData::load, null), "ton618_black_hole");
    }

    private static BlackHoleData load(CompoundTag tag, HolderLookup.Provider provider) {
        BlackHoleData data = new BlackHoleData();
        data.phase = tag.getInt("phase");
        data.age = tag.getInt("age");
        data.x = tag.getDouble("x");
        data.y = tag.getDouble("y");
        data.z = tag.getDouble("z");
        data.wreckBuilt = tag.getBoolean("wreckBuilt");
        if (tag.hasUUID("chosen")) {
            data.chosen = tag.getUUID("chosen");
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        tag.putInt("phase", phase);
        tag.putInt("age", age);
        tag.putDouble("x", x);
        tag.putDouble("y", y);
        tag.putDouble("z", z);
        tag.putBoolean("wreckBuilt", wreckBuilt);
        if (chosen != null) {
            tag.putUUID("chosen", chosen);
        }
        return tag;
    }
}
