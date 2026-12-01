package ru.enetoriator.praxis_arcana.block.entity;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import ru.enetoriator.praxis_arcana.PraxisArcana;
import ru.enetoriator.praxis_arcana.block.ModBlocks;

public final class ModBlockEntities {

    private ModBlockEntities() {}

    public static final BlockEntityType<GemInfuserBlockEntity> GEM_INFUSER = register(
            "gem_infuser",
            GemInfuserBlockEntity::new,
            ModBlocks.GEM_INFUSER
    );

    private static <T extends BlockEntity> BlockEntityType<T> register(
            String name,
            FabricBlockEntityTypeBuilder.Factory<T> factory,
            Block... blocks
    ) {
        return Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                PraxisArcana.id(name),
                FabricBlockEntityTypeBuilder.create(factory, blocks).build()
        );
    }

    public static void initialize() {
        PraxisArcana.LOGGER.info("[ModBlockEntities] registering");
    }
}
