package ru.enetoriator.praxis_arcana.entity;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import ru.enetoriator.praxis_arcana.PraxisArcana;

public final class ModEntities {

    public static final ResourceKey<EntityType<?>> RIFT_KEY =
            ResourceKey.create(Registries.ENTITY_TYPE, PraxisArcana.id("rift"));

    public static final EntityType<RiftEntity> RIFT = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            RIFT_KEY,
            EntityType.Builder.<RiftEntity>of(RiftEntity::new, MobCategory.MISC)
                    .sized(1.1f, 2.5f)
                    .clientTrackingRange(12)
                    .updateInterval(10)
                    .fireImmune()
                    .build(RIFT_KEY)
    );

    public static final ResourceKey<EntityType<?>> ARCANIST_KEY =
            ResourceKey.create(Registries.ENTITY_TYPE, PraxisArcana.id("arcanist"));

    public static final EntityType<ArcanistEntity> ARCANIST = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ARCANIST_KEY,
            EntityType.Builder.<ArcanistEntity>of(ArcanistEntity::new, MobCategory.CREATURE)
                    .sized(0.6f, 1.95f)
                    .clientTrackingRange(10)
                    .build(ARCANIST_KEY)
    );

    private ModEntities() {}

    public static void initialize() {
        FabricDefaultAttributeRegistry.register(ARCANIST, ArcanistEntity.createAttributes());
        PraxisArcana.LOGGER.info("[ModEntities] Сущности Praxis Arcana зарегистрированы.");
    }
}