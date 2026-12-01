package ru.enetoriator.praxis_arcana.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.enetoriator.praxis_arcana.aspect.AspectTriggerHandler;

@Mixin(RandomizableContainer.class)
public interface LootContainerMixin {

    @Inject(method = "unpackLootTable", at = @At("HEAD"))
    private void praxisArcana$onUnpackLoot(@Nullable Player player, CallbackInfo ci) {
        RandomizableContainer self = (RandomizableContainer) this;
        if (self.getLootTable() != null && player instanceof ServerPlayer serverPlayer) {
            BlockPos pos = self.getBlockPos() != null ? self.getBlockPos() : serverPlayer.blockPosition();
            AspectTriggerHandler.onLootChestOpened(serverPlayer, pos);
        }
    }
}