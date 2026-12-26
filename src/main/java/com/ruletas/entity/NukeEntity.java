package com.ruletas.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * La explosión de un meteorito: una entidad sin lógica que existe unos segundos en el punto del impacto. Su renderizador
 * (NukeRenderer) dibuja con geometría 3D y texturas propias la bola de fuego, el tallo, el hongo y la onda expansiva.
 * Se anima con tickCount, que avanza igual en servidor y cliente.
 */
public class NukeEntity extends Entity {
    public static final int LIFE = 320;     // 16 s

    public NukeEntity(EntityType<? extends NukeEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** Factor de tamaño (1 = el inicial). Crece 1,5 bloques de radio por cada minuto del evento. */
    private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(NukeEntity.class, EntityDataSerializers.FLOAT);

    public float size() { return entityData.get(SIZE); }
    public void setSize(float f) { entityData.set(SIZE, f); }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(SIZE, 1f); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }

    @Override
    public void tick() {
        super.tick();
        if (tickCount > LIFE && !level().isClientSide) discard();
    }

    @Override public boolean shouldRenderAtSqrDistance(double d) { return true; }
    @Override public boolean isPickable() { return false; }
}
