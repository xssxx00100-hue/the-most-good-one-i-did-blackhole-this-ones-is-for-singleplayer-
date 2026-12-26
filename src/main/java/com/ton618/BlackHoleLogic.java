package com.ton618;

import com.ton618.entity.ShipEntity;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** TON 618 itself: activation, growth, gravity, time dilation and the event horizon. */
@Mod.EventBusSubscriber(modid = Ton618Mod.MODID)
public final class BlackHoleLogic {
    private static final String HORIZON = "ton618_horizon";
    private static final String CHOSEN_TICKS = "ton618_chosenTicks";
    private static final String CROSSED = "ton618_crossed";
    private static final String HAS_SHIP = "ton618_hasShip";
    private static final String NO_GRAVITY = "ton618_noGravity";
    private static final String LYING = "ton618_lying";
    private static final String RED = "ton618_red";
    private static final String RED_TEAM = "ton618_red";

    private static final List<FallingBlockEntity> SUCKED = new ArrayList<>();

    private BlackHoleLogic() {
    }

    // ------------------------------------------------------------------ activation

    public static void activate(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }
        BlackHoleData data = BlackHoleData.get(server);
        if (data.phase != BlackHoleData.NONE) {
            player.displayClientMessage(Component.translatable("ton618.msg.already_dead")
                    .withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC), false);
            player.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.MASTER, 2.0F, 0.6F);
            return;
        }
        data.phase = BlackHoleData.ACTIVE;
        data.age = 0;
        // alone: nobody is taken first, you live through the whole story yourself
        data.chosen = server.getPlayerCount() > 1 ? player.getUUID() : null;
        ResourceKey<Level> dim = player.level().dimension();
        boolean planet = Dimensions.seesBlackHole(dim) && !dim.equals(Dimensions.SPACE);
        data.x = (planet ? player.getX() : 0.0) + BlackHoleMath.OFFSET_X;
        data.y = (planet ? player.getY() : 64.0) + BlackHoleMath.OFFSET_Y;
        data.z = (planet ? player.getZ() : 0.0) + BlackHoleMath.OFFSET_Z;
        data.setDirty();
        player.getPersistentData().remove(CROSSED);
        player.getPersistentData().putInt(CHOSEN_TICKS, 0);

        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            title(p, Component.translatable("ton618.msg.activated_title")
                            .withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD),
                    Component.translatable("ton618.msg.activated_sub")
                            .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            p.playNotifySound(SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.MASTER, 4.0F, 0.5F);
            p.playNotifySound(SoundEvents.END_PORTAL_SPAWN, SoundSource.MASTER, 1.0F, 0.5F);
        }
        sync(server, data);
    }

    // ------------------------------------------------------------------ world tick

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        MinecraftServer server = event.getServer();
        BlackHoleData data = BlackHoleData.get(server);
        if (data.phase == BlackHoleData.NONE) {
            return;
        }
        data.age++;
        data.setDirty();
        story(server, data.age);
        if (data.age % 20 == 0) {
            sync(server, data);
        }
        suckBlocks(server, data);
        moveSuckedBlocks(data);
    }

    private static void story(MinecraftServer server, int age) {
        String key = switch (age) {
            case 60 -> "ton618.story.forming";
            case 160 -> "ton618.story.ring";
            case 280 -> "ton618.story.blackhole";
            case 3600 -> "ton618.story.oxygen";
            case 9600 -> "ton618.story.lifting";
            case 20000 -> "ton618.story.sky";
            case 24000 -> "ton618.story.nosky";
            default -> null;
        };
        if (key != null) {
            server.getPlayerList().broadcastSystemMessage(
                    Component.translatable(key).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC), false);
        }
    }

    /** Rips blocks off the surface around players and drags them into the sky. */
    private static void suckBlocks(MinecraftServer server, BlackHoleData data) {
        int every = data.age < 6000 ? 4 : 2;
        if (data.age < 200 || data.age % every != 0 || data.phase != BlackHoleData.ACTIVE) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ServerLevel level = player.serverLevel();
            if (!level.dimension().equals(Level.OVERWORLD) || player.isSpectator()
                    || !level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
                continue;
            }
            RandomSource random = level.getRandom();
            int x = player.getBlockX() + random.nextInt(49) - 24;
            int z = player.getBlockZ() + random.nextInt(49) - 24;
            if (!level.hasChunkAt(new BlockPos(x, player.getBlockY(), z))) {
                continue;
            }
            BlockPos pos = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1, z);
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || !state.getFluidState().isEmpty() || state.hasBlockEntity()
                    || state.getDestroySpeed(level, pos) < 0.0F) {
                continue;
            }
            FallingBlockEntity block = FallingBlockEntity.fall(level, pos, state);
            block.setNoGravity(true);
            SUCKED.add(block);
        }
    }

    private static void moveSuckedBlocks(BlackHoleData data) {
        Vec3 center = new Vec3(data.x, data.y, data.z);
        Iterator<FallingBlockEntity> iterator = SUCKED.iterator();
        while (iterator.hasNext()) {
            FallingBlockEntity block = iterator.next();
            if (block.isRemoved()) {
                iterator.remove();
                continue;
            }
            if (block.tickCount > 90) {
                block.discard();
                iterator.remove();
                continue;
            }
            double speed = Math.min(1.2, 0.15 + block.tickCount * 0.02);
            block.setDeltaMovement(center.subtract(block.position()).normalize().scale(speed));
            block.hurtMarked = true;
        }
    }

    // ------------------------------------------------------------------ players

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        MinecraftServer server = player.getServer();
        if (server == null || player.isSpectator()) {
            return;
        }
        BlackHoleData data = BlackHoleData.get(server);
        CompoundTag tag = player.getPersistentData();
        if (data.phase == BlackHoleData.NONE) {
            release(player);
            return;
        }
        if (tag.getInt(HORIZON) > 0) {
            holdAtHorizon(player, data);
            return;
        }
        ResourceKey<Level> dim = player.level().dimension();
        if (!Dimensions.seesBlackHole(dim) || FrozenLogic.isFrozen(player) || !player.isAlive()) {
            release(player);
            return;
        }
        boolean inSpace = dim.equals(Dimensions.SPACE);
        boolean inShip = player.getVehicle() instanceof ShipEntity;
        if (inShip && inSpace) {
            tag.putBoolean(HAS_SHIP, true);
        }
        if (data.phase == BlackHoleData.CONSUMED && !inSpace) {
            startHorizon(player); // the whole solar system is being swallowed
            return;
        }
        if (inShip) {
            release(player); // the ship protects you
            return;
        }
        if (!inSpace && player.isFallFlying() && !player.getUUID().equals(data.chosen)) {
            release(player); // an elytra with fireworks can still escape
            return;
        }
        pull(player, data, inSpace);
    }

    private static void pull(ServerPlayer player, BlackHoleData data, boolean inSpace) {
        CompoundTag tag = player.getPersistentData();
        Vec3 center = inSpace
                ? new Vec3(BlackHoleMath.SPACE_X, BlackHoleMath.SPACE_Y, BlackHoleMath.SPACE_Z)
                : new Vec3(data.x, data.y, data.z);
        double radius = inSpace ? BlackHoleMath.spaceRadius(data.age) : BlackHoleMath.radius(data.age);
        Vec3 toCenter = center.subtract(player.position());
        double gap = toCenter.length() - radius;
        if (gap <= 10.0) {
            startHorizon(player);
            return;
        }

        boolean chosen = player.getUUID().equals(data.chosen) && !tag.getBoolean(CROSSED);
        double speed;
        double slowZone;
        if (chosen) {
            // whoever used TON 618 is taken first
            int ticks = tag.getInt(CHOSEN_TICKS) + 1;
            tag.putInt(CHOSEN_TICKS, ticks);
            if (ticks == 40) {
                player.displayClientMessage(Component.translatable("ton618.msg.lighter")
                        .withStyle(ChatFormatting.GRAY), true);
            }
            speed = ticks < 100 ? 0.0 : ticks < 160 ? 0.1 : Math.min(2.2, 0.2 + (ticks - 160) * 0.012);
            slowZone = 300.0;
        } else if (inSpace) {
            speed = 0.12 + Mth.clamp(1.0 - gap / 700.0, 0.0, 1.0);
            slowZone = 100.0;
        } else {
            // everyone else: only under open sky, only once it has grown big
            boolean openSky = player.level().canSeeSky(player.blockPosition().above());
            double ratio = radius / toCenter.length();
            speed = openSky ? Math.max(0.0, ratio - 0.25) * 1.6 : 0.0;
            slowZone = 150.0;
        }
        setLying(player, inSpace && gap < 250.0);
        if (speed <= 0.001) {
            release(player);
            return;
        }
        if (gap < slowZone) { // time dilation: the closer you get, the slower you move
            speed *= Mth.clamp(gap / slowZone, 0.06, 1.0);
            redGlow(player);
        }
        setNoGravity(player, true);
        player.setDeltaMovement(toCenter.normalize().scale(speed));
        player.hurtMarked = true;
        player.fallDistance = 0.0F;
        if (player.tickCount % 60 == 0) {
            player.displayClientMessage(Component.translatable("ton618.msg.pulled")
                    .withStyle(ChatFormatting.RED), true);
        }
    }

    private static void startHorizon(ServerPlayer player) {
        player.getPersistentData().putInt(HORIZON, 1);
        title(player, Component.translatable("ton618.msg.time_slow").withStyle(ChatFormatting.RED), Component.empty());
        player.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.MASTER, 3.0F, 0.5F);
        redGlow(player);
    }

    /** Stuck at the horizon, glowing red, for a few seconds. */
    private static void holdAtHorizon(ServerPlayer player, BlackHoleData data) {
        CompoundTag tag = player.getPersistentData();
        int ticks = tag.getInt(HORIZON) + 1;
        tag.putInt(HORIZON, ticks);
        if (!(player.getVehicle() instanceof ShipEntity)) {
            setNoGravity(player, true);
            player.setDeltaMovement(Vec3.ZERO);
            player.hurtMarked = true;
        }
        player.fallDistance = 0.0F;
        redGlow(player);
        if (ticks == 60) {
            player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 200, 0, false, false, false));
        }
        if (ticks == 120) {
            player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80, 0, false, false, false));
        }
        if (ticks >= 160) {
            cross(player, data);
        }
    }

    private static void cross(ServerPlayer player, BlackHoleData data) {
        CompoundTag tag = player.getPersistentData();
        boolean chosen = player.getUUID().equals(data.chosen) && !tag.getBoolean(CROSSED);
        boolean hasShip = !chosen && (tag.getBoolean(HAS_SHIP) || player.getVehicle() instanceof ShipEntity);
        tag.remove(HORIZON);
        tag.remove(HAS_SHIP);
        if (chosen) {
            tag.putBoolean(CROSSED, true);
        } else {
            data.phase = BlackHoleData.CONSUMED;
            data.setDirty();
        }
        player.removeEffect(MobEffects.DARKNESS);
        player.removeEffect(MobEffects.BLINDNESS);
        setNoGravity(player, false);
        setLying(player, false);
        removeRed(player);
        Travel.enterSingularity(player, hasShip);
        if (hasShip) {
            title(player, Component.translatable("ton618.msg.wake_title"),
                    Component.translatable("ton618.msg.wake_sub").withStyle(ChatFormatting.DARK_GRAY));
            player.sendSystemMessage(Component.translatable("ton618.msg.wake").withStyle(ChatFormatting.GRAY));
        } else {
            FrozenLogic.freeze(player); // without a ship you arrive frozen solid
        }
        sync(player.getServer(), data);
    }

    /** Called by a ship flying in space: how hard the black hole drags it this tick. */
    public static Vec3 pullShip(ShipEntity ship) {
        MinecraftServer server = ship.getServer();
        if (server == null) {
            return Vec3.ZERO;
        }
        BlackHoleData data = BlackHoleData.get(server);
        if (data.phase == BlackHoleData.NONE) {
            return Vec3.ZERO;
        }
        Vec3 toCenter = new Vec3(BlackHoleMath.SPACE_X, BlackHoleMath.SPACE_Y, BlackHoleMath.SPACE_Z)
                .subtract(ship.position());
        double gap = toCenter.length() - BlackHoleMath.spaceRadius(data.age);
        if (gap <= 14.0) {
            shipReachedHorizon(ship);
            return Vec3.ZERO;
        }
        double speed = 0.1 + 1.2 * Mth.clamp(1.0 - gap / 600.0, 0.0, 1.0);
        if (gap < 120.0) {
            speed *= Mth.clamp(gap / 120.0, 0.1, 1.0);
        }
        if (gap < 450.0 && ship.tickCount % 60 == 0) {
            for (Entity rider : ship.getPassengers()) {
                if (rider instanceof ServerPlayer p) {
                    p.displayClientMessage(Component.translatable("ton618.msg.jump")
                            .withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
                }
            }
        }
        return toCenter.normalize().scale(speed);
    }

    private static void shipReachedHorizon(ShipEntity ship) {
        List<Entity> riders = new ArrayList<>(ship.getPassengers());
        if (riders.isEmpty()) {
            Travel.moveShipToWreck(ship);
            return;
        }
        for (Entity rider : riders) {
            if (rider instanceof ServerPlayer p && p.getPersistentData().getInt(HORIZON) == 0) {
                p.getPersistentData().putBoolean(HAS_SHIP, true);
                startHorizon(p);
            }
        }
    }

    // ------------------------------------------------------------------ helpers

    private static void release(ServerPlayer player) {
        boolean floating = player.level().dimension().equals(Dimensions.SPACE)
                && !(player.getVehicle() instanceof ShipEntity);
        setNoGravity(player, floating);
        setLying(player, false);
        removeRed(player);
    }

    private static void setNoGravity(ServerPlayer player, boolean value) {
        CompoundTag tag = player.getPersistentData();
        if (value) {
            player.setNoGravity(true);
            tag.putBoolean(NO_GRAVITY, true);
        } else if (tag.getBoolean(NO_GRAVITY)) {
            player.setNoGravity(false);
            tag.remove(NO_GRAVITY);
        }
    }

    /** Lying on your back while the black hole pulls you in. */
    private static void setLying(ServerPlayer player, boolean lying) {
        CompoundTag tag = player.getPersistentData();
        if (lying) {
            player.setForcedPose(Pose.SLEEPING);
            tag.putBoolean(LYING, true);
        } else if (tag.getBoolean(LYING)) {
            player.setForcedPose(null);
            tag.remove(LYING);
        }
    }

    private static void redGlow(ServerPlayer player) {
        Scoreboard board = player.getScoreboard();
        PlayerTeam team = board.getPlayerTeam(RED_TEAM);
        if (team == null) {
            team = board.addPlayerTeam(RED_TEAM);
            team.setColor(ChatFormatting.RED);
        }
        if (player.getTeam() == null) {
            board.addPlayerToTeam(player.getScoreboardName(), team);
            player.getPersistentData().putBoolean(RED, true);
        }
        player.addEffect(new MobEffectInstance(MobEffects.GLOWING, 40, 0, false, false, false));
    }

    private static void removeRed(ServerPlayer player) {
        CompoundTag tag = player.getPersistentData();
        if (tag.getBoolean(RED)) {
            player.getScoreboard().removePlayerFromTeam(player.getScoreboardName());
            player.removeEffect(MobEffects.GLOWING);
            tag.remove(RED);
        }
    }

    static void title(ServerPlayer player, Component title, Component subtitle) {
        player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 20));
        player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
        player.connection.send(new ClientboundSetTitleTextPacket(title));
    }

    /** Used by /ton618 reset. */
    static void clearPlayer(ServerPlayer player) {
        CompoundTag tag = player.getPersistentData();
        tag.remove(HORIZON);
        tag.remove(CHOSEN_TICKS);
        tag.remove(CROSSED);
        tag.remove(HAS_SHIP);
        release(player);
    }

    public static void sync(MinecraftServer server, BlackHoleData data) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            sync(player, data);
        }
    }

    private static void sync(ServerPlayer player, BlackHoleData data) {
        ModNetwork.sendTo(player, new SyncPacket(data.phase, data.age, data.x, data.y, data.z));
    }

    private static void syncPlayer(Player player) {
        if (player instanceof ServerPlayer serverPlayer && serverPlayer.getServer() != null) {
            sync(serverPlayer, BlackHoleData.get(serverPlayer.getServer()));
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        syncPlayer(event.getEntity());
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        syncPlayer(event.getEntity());
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        syncPlayer(event.getEntity());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        SUCKED.clear();
        Travel.clear();
    }
}
