package ru.enetoriator.praxis_arcana.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.FurnaceResultSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.enetoriator.praxis_arcana.aspect.AspectTriggerHandler;

@Mixin(FurnaceResultSlot.class)
public abstract class FurnaceResultSlotMixin {

    @Inject(method = "onTake", at = @At("HEAD"))
    private void praxisArcana$onTakeSmelted(Player player, ItemStack stack, CallbackInfo ci) {
        if (player instanceof ServerPlayer serverPlayer && !stack.isEmpty()) {
            AspectTriggerHandler.onItemSmelted(serverPlayer, stack);
        }
    }
}