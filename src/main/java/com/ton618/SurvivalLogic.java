package com.ton618;

import com.ton618.entity.ShipEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Oxygen (Mars, Venus, space, and Earth as the black hole steals the air) and cold. */
@Mod.EventBusSubscriber(modid = Ton618Mod.MODID)
public final class SurvivalLogic {
    private static final String OXYGEN = "ton618_oxygen";
    private static final String COLD = "ton618_cold";
    private static final double MAX_COLD = 1000.0;

    private SurvivalLogic() {
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || player.isSpectator() || player.getServer() == null) {
            return;
        }
        oxygen(player, BlackHoleData.get(player.getServer()));
        cold(player);
    }

    private static boolean nearShip(ServerPlayer player, double range) {
        return player.getVehicle() instanceof ShipEntity || !player.level()
                .getEntitiesOfClass(ShipEntity.class, player.getBoundingBox().inflate(range)).isEmpty();
    }

    private static void oxygen(ServerPlayer player, BlackHoleData data) {
        ResourceKey<Level> dim = player.level().dimension();
        double drain = 0.0; // air per tick, a full bar is 300
        if (Dimensions.isAirless(dim)) {
            drain = 0.15;
        } else if (dim.equals(Level.OVERWORLD) && data.phase != BlackHoleData.NONE && data.age >= 3600) {
            drain = 0.05 + 0.2 * Math.min(1.0, (data.age - 3600) / 20400.0);
        }
        CompoundTag tag = player.getPersistentData();
        if (drain == 0.0 || player.isCreative() || FrozenLogic.isFrozen(player)) {
            tag.remove(OXYGEN);
            return;
        }
        double air = tag.contains(OXYGEN) ? tag.getDouble(OXYGEN) : player.getMaxAirSupply();
        air = nearShip(player, 6.0)
                ? Math.min(player.getMaxAirSupply(), air + 3.0)
                : Math.max(0.0, air - drain);
        tag.putDouble(OXYGEN, air);
        player.setAirSupply((int) air); // shows the normal bubble bar
        if (air <= 0.0 && player.tickCount % 20 == 0) {
            player.displayClientMessage(Component.translatable("ton618.msg.no_air")
                    .withStyle(ChatFormatting.RED), true);
            player.hurt(player.damageSources().drown(), 2.0F);
        }
    }

    private static void cold(ServerPlayer player) {
        CompoundTag tag = player.getPersistentData();
        if (FrozenLogic.isFrozen(player)) {
            player.setTicksFrozen(player.getTicksRequiredToFreeze() - 1);
            return;
        }
        if (!Dimensions.isDeadWorld(player.level().dimension())) {
            tag.remove(COLD);
            return;
        }
        boolean warm = nearShip(player, 10.0);
        double cold = tag.getDouble(COLD);
        cold = warm ? Math.max(0.0, cold - 3.0) : Math.min(MAX_COLD, cold + 0.45);
        tag.putDouble(COLD, cold);
        player.setTicksFrozen((int) (cold / MAX_COLD * (player.getTicksRequiredToFreeze() - 1)));
        if (cold >= MAX_COLD) {
            FrozenLogic.freeze(player); // lost in the dark
            return;
        }
        if (cold > 0.0 && player.tickCount % 20 == 0) {
            player.displayClientMessage(Component.translatable("ton618.msg.cold", (int) (cold / 10.0))
                    .withStyle(ChatFormatting.AQUA), true);
        }
    }

    static void resetCold(ServerPlayer player) {
        player.getPersistentData().remove(COLD);
    }
}
