package com.ton618.entity;

import com.ton618.BlackHoleLogic;
import com.ton618.Dimensions;
import com.ton618.FrozenLogic;
import com.ton618.Travel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The mini ship. W flies where you look, S backs up, Shift gets out. */
public class ShipEntity extends Entity {
    private static final EntityDataAccessor<Boolean> FLIPPED =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.BOOLEAN);

    public ShipEntity(EntityType<? extends ShipEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(FLIPPED, false);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        setFlipped(tag.getBoolean("Flipped"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putBoolean("Flipped", isFlipped());
    }

    public boolean isFlipped() {
        return this.entityData.get(FLIPPED);
    }

    public void setFlipped(boolean flipped) {
        this.entityData.set(FLIPPED, flipped);
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved();
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return this.getPassengers().size() < 3;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer serverPlayer && !FrozenLogic.isFrozen(serverPlayer)) {
            setFlipped(false);
            serverPlayer.startRiding(this);
            Travel.sendMenu(serverPlayer);
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide());
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            return;
        }
        Vec3 motion = Vec3.ZERO;
        if (this.getFirstPassenger() instanceof ServerPlayer pilot && !FrozenLogic.isFrozen(pilot)) {
            this.setYRot(pilot.getYRot());
            if (pilot.zza > 0.0F) {
                motion = pilot.getLookAngle().scale(1.0);
            } else if (pilot.zza < 0.0F) {
                motion = pilot.getLookAngle().scale(-0.4);
            }
        }
        if (this.level().dimension().equals(Dimensions.SPACE)) {
            motion = motion.add(BlackHoleLogic.pullShip(this));
            if (this.isRemoved()) {
                return;
            }
        }
        this.setDeltaMovement(motion);
        this.move(MoverType.SELF, motion);
        for (Entity rider : this.getPassengers()) {
            rider.fallDistance = 0.0F;
        }
        if (this.getY() > 400.0 && this.getFirstPassenger() instanceof ServerPlayer
                && !this.level().dimension().equals(Dimensions.SPACE)
                && !this.level().dimension().equals(Dimensions.SINGULARITY)) {
            Travel.leaveAtmosphere(this);
        }
    }
}
