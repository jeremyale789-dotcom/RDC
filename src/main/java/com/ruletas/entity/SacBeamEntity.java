package com.ruletas.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * Los rayos que lanza el sacrificado por los ojos. Existe del segundo 2,0 al 29,0 del evento; BeamRenderer dibuja los dos haces
 * con geometría y textura propias y los hace "latir" en cada golpe del audio. Su rotación (yRot) es hacia donde mira el jugador.
 */
public class SacBeamEntity extends Entity {
    /** Duración en ticks (2,0 s -> 29,0 s). */
    public static final int LIFE = 540;
    /** Golpes del audio, en ticks desde que nace el haz (la muestra del audio los tiene a 3,0 / 6,0 / 8,5 / 11,5 / 14,5 / 17,5 / 20 / 23 / 26 s). */
    public static final int[] PULSES = {20, 80, 130, 190, 250, 310, 360, 420, 480};

    public SacBeamEntity(EntityType<? extends SacBeamEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }

    @Override
    public void tick() {
        super.tick();
        if (tickCount > LIFE + 5 && !level().isClientSide) discard();
    }

    @Override public boolean shouldRenderAtSqrDistance(double d) { return true; }
    @Override public boolean isPickable() { return false; }
}
