package com.ruletas.entity;

import com.ruletas.RuletasMod;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, RuletasMod.ID);

    public static final RegistryObject<EntityType<NukeEntity>> NUKE = ENTITIES.register("nuke",
            () -> EntityType.Builder.<NukeEntity>of(NukeEntity::new, MobCategory.MISC).sized(1f, 1f)
                    .clientTrackingRange(32).updateInterval(Integer.MAX_VALUE).fireImmune().noSave().build("nuke"));

    /** El cuerpo de ceniza (se guarda en el mundo y se deshace con los días). */
    public static final RegistryObject<EntityType<AshBodyEntity>> ASH_BODY = ENTITIES.register("cuerpo_ceniza",
            () -> EntityType.Builder.<AshBodyEntity>of(AshBodyEntity::new, MobCategory.MISC).sized(0.8f, 1.2f)
                    .clientTrackingRange(10).updateInterval(20).fireImmune().build("cuerpo_ceniza"));

    public static final RegistryObject<EntityType<MeteorEntity>> METEOR = ENTITIES.register("meteoro",
            () -> EntityType.Builder.<MeteorEntity>of(MeteorEntity::new, MobCategory.MISC).sized(2f, 2f)
                    .clientTrackingRange(32).updateInterval(1).fireImmune().noSave().build("meteoro"));

    public static final RegistryObject<EntityType<SacBeamEntity>> SAC_BEAM = ENTITIES.register("rayo_sacrificio",
            () -> EntityType.Builder.<SacBeamEntity>of(SacBeamEntity::new, MobCategory.MISC).sized(1f, 1f)
                    .clientTrackingRange(16).updateInterval(Integer.MAX_VALUE).fireImmune().noSave().build("rayo_sacrificio"));

    private ModEntities() {}
}
