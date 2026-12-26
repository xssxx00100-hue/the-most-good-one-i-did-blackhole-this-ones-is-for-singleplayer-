package com.ton618;

import com.ton618.entity.ShipEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Ships, destinations and getting from one world to another. */
@Mod.EventBusSubscriber(modid = Ton618Mod.MODID)
public final class Travel {
    public enum Destination {
        EARTH(Level.OVERWORLD, 0.5, 330.0, 0.5),
        MARS(Dimensions.MARS, 0.5, 330.0, 0.5),
        VENUS(Dimensions.VENUS, 0.5, 330.0, 0.5),
        ORBIT(Dimensions.SPACE, 0.5, 100.0, 0.5),
        FROZEN_EARTH(Dimensions.FROZEN_EARTH, 0.5, 330.0, 0.5),
        DEAD_VENUS(Dimensions.DEAD_VENUS, 0.5, 330.0, 0.5),
        WRECK(Dimensions.SINGULARITY, 6.5, 101.0, 0.5);

        private final ResourceKey<Level> dimension;
        private final Vec3 arrival;

        Destination(ResourceKey<Level> dimension, double x, double y, double z) {
            this.dimension = dimension;
            this.arrival = new Vec3(x, y, z);
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private record Mount(UUID player, ResourceKey<Level> dimension, UUID ship, int tick) {
    }

    private static final List<Mount> PENDING = new ArrayList<>();

    private Travel() {
    }

    static void clear() {
        PENDING.clear();
    }

    private static List<Destination> available(ResourceKey<Level> from, int phase) {
        List<Destination> all;
        if (Dimensions.isDeadWorld(from)) {
            all = List.of(Destination.FROZEN_EARTH, Destination.DEAD_VENUS, Destination.WRECK);
        } else if (phase == BlackHoleData.NONE) {
            all = List.of(Destination.EARTH, Destination.MARS, Destination.VENUS, Destination.ORBIT);
        } else {
            all = List.of(Destination.EARTH, Destination.ORBIT);
        }
        return all.stream().filter(d -> !d.dimension.equals(from)).toList();
    }

    /** Right-click with the Ship Key: call a ship, get in, and load frozen friends standing close. */
    public static void useShipKey(ServerPlayer player) {
        if (FrozenLogic.isFrozen(player)) {
            return;
        }
        if (player.getVehicle() instanceof ShipEntity) {
            sendMenu(player);
            return;
        }
        ServerLevel level = player.serverLevel();
        ShipEntity ship = nearestEmptyShip(level, player.position());
        if (ship == null) {
            ship = spawnShip(level, player.position(), player.getYRot(), false);
            if (ship == null) {
                return;
            }
        } else {
            ship.moveTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0.0F);
        }
        ship.setFlipped(false);
        player.startRiding(ship, true);
        for (ServerPlayer friend : level.players()) {
            if (friend != player && FrozenLogic.isFrozen(friend) && !friend.isPassenger()
                    && friend.distanceToSqr(player) < 64.0) {
                friend.startRiding(ship, true);
                player.sendSystemMessage(Component.translatable("ton618.ship.pickup", friend.getDisplayName())
                        .withStyle(ChatFormatting.AQUA));
            }
        }
        player.sendSystemMessage(Component.translatable("ton618.ship.controls").withStyle(ChatFormatting.GRAY));
        sendMenu(player);
    }

    /** Clickable list of places the pilot can fly to. */
    public static void sendMenu(ServerPlayer player) {
        if (player.getServer() == null) {
            return;
        }
        BlackHoleData data = BlackHoleData.get(player.getServer());
        MutableComponent line = Component.translatable("ton618.menu.title").withStyle(ChatFormatting.GOLD);
        for (Destination destination : available(player.level().dimension(), data.phase)) {
            String command = "/ton618 travel " + destination.id();
            line.append(" ").append(Component.translatable("ton618.dest." + destination.id())
                    .withStyle(style -> style.withColor(ChatFormatting.AQUA).withUnderlined(true)
                            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))));
        }
        player.sendSystemMessage(line);
    }

    public static void travel(ServerPlayer player, String where) {
        Destination target = null;
        for (Destination destination : Destination.values()) {
            if (destination.id().equals(where)) {
                target = destination;
            }
        }
        if (target == null || player.getServer() == null || FrozenLogic.isFrozen(player)) {
            return;
        }
        if (!(player.getVehicle() instanceof ShipEntity ship)) {
            tell(player, "ton618.msg.need_ship");
            return;
        }
        if (ship.getFirstPassenger() != player) {
            tell(player, "ton618.msg.not_pilot");
            return;
        }
        BlackHoleData data = BlackHoleData.get(player.getServer());
        if (!available(player.level().dimension(), data.phase).contains(target)) {
            tell(player, "ton618.msg.dest_gone");
            return;
        }
        moveShip(ship, target.dimension, target.arrival);
    }

    /** Flying very high leaves the planet. */
    public static void leaveAtmosphere(ShipEntity ship) {
        Destination target = Dimensions.isDeadWorld(ship.level().dimension()) ? Destination.WRECK : Destination.ORBIT;
        for (Entity rider : ship.getPassengers()) {
            if (rider instanceof ServerPlayer player) {
                tell(player, "ton618.msg.left_atmosphere");
            }
        }
        moveShip(ship, target.dimension, target.arrival);
    }

    private static void moveShip(ShipEntity ship, ResourceKey<Level> dimension, Vec3 pos) {
        MinecraftServer server = ship.getServer();
        if (server == null) {
            return;
        }
        ServerLevel target = server.getLevel(dimension);
        if (target == null) {
            return;
        }
        List<Entity> riders = new ArrayList<>(ship.getPassengers());
        ShipEntity copy = spawnShip(target, pos, ship.getYRot(), ship.isFlipped());
        if (copy == null) {
            return;
        }
        for (Entity rider : riders) {
            rider.stopRiding();
        }
        ship.discard();
        for (Entity rider : riders) {
            if (rider instanceof ServerPlayer player) {
                player.teleportTo(target, pos.x, pos.y + 0.5, pos.z, player.getYRot(), player.getXRot());
                FrozenLogic.moveAnchor(player);
                PENDING.add(new Mount(player.getUUID(), dimension, copy.getUUID(), server.getTickCount() + 10));
            }
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || PENDING.isEmpty()) {
            return;
        }
        MinecraftServer server = event.getServer();
        List<Mount> ready = PENDING.stream().filter(m -> server.getTickCount() >= m.tick()).toList();
        PENDING.removeAll(ready);
        for (Mount mount : ready) {
            ServerPlayer player = server.getPlayerList().getPlayer(mount.player());
            ServerLevel level = server.getLevel(mount.dimension());
            if (player != null && level != null && player.level() == level
                    && level.getEntity(mount.ship()) instanceof ShipEntity ship) {
                player.startRiding(ship, true);
                if (ship.getFirstPassenger() == player) {
                    sendMenu(player);
                }
            }
        }
    }

    private static ShipEntity spawnShip(ServerLevel level, Vec3 pos, float yaw, boolean flipped) {
        ShipEntity ship = ModContent.SHIP.get().create(level);
        if (ship != null) {
            ship.moveTo(pos.x, pos.y, pos.z, yaw, 0.0F);
            ship.setFlipped(flipped);
            level.addFreshEntity(ship);
        }
        return ship;
    }

    private static ShipEntity nearestEmptyShip(ServerLevel level, Vec3 near) {
        ShipEntity best = null;
        for (ShipEntity ship : level.getEntities(ModContent.SHIP.get(), s -> s.getPassengers().isEmpty())) {
            if (best == null || ship.distanceToSqr(near) < best.distanceToSqr(near)) {
                best = ship;
            }
        }
        return best;
    }

    // ---------------------------------------------------------- inside the black hole

    static void enterSingularity(ServerPlayer player, boolean withShip) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }
        ServerLevel level = server.getLevel(Dimensions.SINGULARITY);
        if (level == null) {
            return;
        }
        buildWreck(level, BlackHoleData.get(server));
        ShipEntity ship = player.getVehicle() instanceof ShipEntity riding ? riding : null;
        player.stopRiding();
        if (withShip && ship == null) {
            ServerLevel space = server.getLevel(Dimensions.SPACE);
            ship = space == null ? null : nearestEmptyShip(space, Vec3.ZERO);
        }
        player.teleportTo(level, withShip ? 2.5 : -3.5, 100.5, 2.5, 0.0F, 0.0F);
        FrozenLogic.moveAnchor(player);
        if (withShip && ship != null && !ship.isRemoved()) {
            moveShipToWreck(ship);
        }
    }

    /** The ship arrives upside down. */
    static void moveShipToWreck(ShipEntity ship) {
        MinecraftServer server = ship.getServer();
        if (server == null) {
            return;
        }
        ServerLevel level = server.getLevel(Dimensions.SINGULARITY);
        if (level == null || ship.level() == level) {
            return;
        }
        buildWreck(level, BlackHoleData.get(server));
        for (Entity rider : new ArrayList<>(ship.getPassengers())) {
            rider.stopRiding();
        }
        spawnShip(level, Destination.WRECK.arrival, ship.getYRot(), true);
        ship.discard();
    }

    /** A broken piece of the swallowed solar system, with scraps of planets floating around. */
    private static void buildWreck(ServerLevel level, BlackHoleData data) {
        if (data.wreckBuilt) {
            return;
        }
        data.wreckBuilt = true;
        data.setDirty();
        fill(level, -6, 98, -6, 10, 98, 6, Blocks.BLACKSTONE);
        fill(level, -7, 99, -7, 10, 99, 7, Blocks.POLISHED_BLACKSTONE);
        fill(level, -4, 99, -1, 3, 99, 5, Blocks.PACKED_ICE);
        fill(level, -7, 99, -7, -7, 99, -7, Blocks.SEA_LANTERN);
        fill(level, -7, 99, 7, -7, 99, 7, Blocks.SEA_LANTERN);
        fill(level, 10, 99, -7, 10, 99, -7, Blocks.SEA_LANTERN);
        fill(level, 10, 99, 7, 10, 99, 7, Blocks.SEA_LANTERN);
        fill(level, 18, 103, -6, 22, 105, -2, Blocks.DIRT);
        fill(level, 18, 106, -6, 22, 106, -2, Blocks.GRASS_BLOCK);
        fill(level, 20, 107, -4, 20, 110, -4, Blocks.OAK_LOG);
        fill(level, -22, 94, 8, -18, 97, 12, Blocks.STONE);
        fill(level, 6, 112, -22, 10, 113, -18, Blocks.RED_SAND);
        fill(level, -14, 108, -18, -11, 110, -15, Blocks.BASALT);
        fill(level, -4, 116, 18, 2, 117, 24, Blocks.SNOW_BLOCK);
    }

    private static void fill(ServerLevel level, int x1, int y1, int z1, int x2, int y2, int z2, Block block) {
        for (BlockPos pos : BlockPos.betweenClosed(x1, y1, z1, x2, y2, z2)) {
            level.setBlock(pos, block.defaultBlockState(), 2);
        }
    }

    private static void tell(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable(key).withStyle(ChatFormatting.YELLOW), true);
    }
}
