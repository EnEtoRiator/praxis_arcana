package ru.enetoriator.praxis_arcana.block.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class GemInfuserBlockEntity extends BlockEntity {

    public GemInfuserBlockEntity(BlockPos worldPosition, BlockState blockState) {
        super(ModBlockEntities.GEM_INFUSER, worldPosition, blockState);
    }
}