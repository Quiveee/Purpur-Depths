package com.qitb.qitbcommand;

import com.qitb.qitbcommand.entity.AbyssalMawEntity;
import com.qitb.qitbcommand.entity.RiftPiranhaEntity;
import com.qitb.qitbcommand.entity.RiftSharkEntity;
import com.qitb.qitbcommand.entity.RiftKrakenEntity;
import com.qitb.qitbcommand.entity.RiftArenaTentacleEntity;
import com.qitb.qitbcommand.entity.KelpGrazerEntity;
import com.qitb.qitbcommand.entity.LuminaRayEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, QitBCommandMod.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<LuminaRayEntity>> LUMINA_RAY =
            ENTITIES.register("lumina_ray", () ->
                    EntityType.Builder.of(LuminaRayEntity::new, MobCategory.WATER_CREATURE)
                            .sized(1.6f, 0.55f)
                            .clientTrackingRange(8)
                            .build("lumina_ray"));

    public static final DeferredHolder<EntityType<?>, EntityType<AbyssalMawEntity>> ABYSSAL_MAW =
            ENTITIES.register("abyssal_maw", () ->
                    EntityType.Builder.of(AbyssalMawEntity::new, MobCategory.MONSTER)
                            .sized(1.1f, 0.95f)
                            .clientTrackingRange(8)
                            .build("abyssal_maw"));

    public static final DeferredHolder<EntityType<?>, EntityType<RiftSharkEntity>> RIFT_SHARK =
            ENTITIES.register("rift_shark", () ->
                    EntityType.Builder.of(RiftSharkEntity::new, MobCategory.MONSTER)
                            .sized(1.9f, 1.3f)
                            .clientTrackingRange(10)
                            .build("rift_shark"));

    public static final DeferredHolder<EntityType<?>, EntityType<RiftKrakenEntity>> RIFT_KRAKEN =
            ENTITIES.register("rift_kraken",
                    () -> EntityType.Builder.of(RiftKrakenEntity::new, MobCategory.MONSTER)
                            .sized(3.0F, 3.6F)
                            .clientTrackingRange(12)
                            .build("rift_kraken"));

    public static final DeferredHolder<EntityType<?>, EntityType<RiftArenaTentacleEntity>> RIFT_ARENA_TENTACLE =
            ENTITIES.register("rift_arena_tentacle",
                    () -> EntityType.Builder.of(RiftArenaTentacleEntity::new, MobCategory.MONSTER)
                            .sized(2.0F, 3.2F)
                            .clientTrackingRange(10)
                            .fireImmune()
                            .build("rift_arena_tentacle"));

    public static final DeferredHolder<EntityType<?>, EntityType<RiftPiranhaEntity>> RIFT_PIRANHA =
            ENTITIES.register("rift_piranha", () -> EntityType.Builder.of(RiftPiranhaEntity::new, MobCategory.MONSTER)
                    .sized(0.65F, 0.55F)
                    .clientTrackingRange(8)
                    .build("rift_piranha"));

    public static final DeferredHolder<EntityType<?>, EntityType<KelpGrazerEntity>> KELP_GRAZER =
            ENTITIES.register("kelp_grazer", () ->
                    EntityType.Builder.of(KelpGrazerEntity::new, MobCategory.WATER_CREATURE)
                            .sized(0.85F, 0.55F)
                            .clientTrackingRange(8)
                            .build("kelp_grazer"));
}
