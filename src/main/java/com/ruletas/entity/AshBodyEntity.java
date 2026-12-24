package com.ruletas.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * El cuerpo de ceniza que deja el sacrificado: una figura arrodillada, de ceniza, que se queda en el mundo (se guarda con él)
 * y se va deshaciendo con los días de Minecraft: 5 días enteros de "tiempo del día" (se cuentan con getDayTime, así que dormir
 * para saltar la noche o usar /time también la deshacen). El renderizador lo hace más transparente conforme avanza el desgaste.
 */
public class AshBodyEntity extends Entity {
    public static final long LIFE_DAYS = 5;
    public static final long LIFE_TICKS = LIFE_DAYS * 24000L;
    private static final EntityDataAccessor<Integer> DECAY = SynchedEntityData.defineId(AshBodyEntity.class, EntityDataSerializers.INT);

    private long birth = Long.MIN_VALUE;

    public AshBodyEntity(EntityType<? extends AshBodyEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** Desgaste 0..1000 (1000 = se deshizo del todo). */
    public int decay() { return entityData.get(DECAY); }

    public void start(long dayTime) { birth = dayTime; }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(DECAY, 0); }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("Birth")) birth = tag.getLong("Birth");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putLong("Birth", birth);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;
        if (birth == Long.MIN_VALUE) birth = level().getDayTime();
        if (tickCount % 100 != 0) return;
        long elapsed = Math.max(0L, level().getDayTime() - birth);
        int d = (int) Math.min(1000L, elapsed * 1000L / LIFE_TICKS);
        entityData.set(DECAY, d);
        ServerLevel sl = (ServerLevel) level();
        if (d >= 1000) {
            sl.sendParticles(ParticleTypes.ASH, getX(), getY() + 0.8, getZ(), 60, 0.5, 0.8, 0.5, 0.05);
            discard();
        } else if (random.nextInt(3) == 0) {                      // va soltando ceniza al aire mientras se deshace
            sl.sendParticles(ParticleTypes.ASH, getX(), getY() + 1.0, getZ(), 3 + d / 200, 0.3, 0.6, 0.3, 0.02);
        }
    }

    @Override public boolean isPickable() { return false; }
    @Override public boolean isPushable() { return false; }
}
