package ru.enetoriator.praxis_arcana.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.enetoriator.praxis_arcana.aspect.AspectTriggerHandler;

import java.util.HashSet;
import java.util.Set;

@Mixin(ResultSlot.class)
public abstract class ResultSlotMixin {

    @Shadow
    @Final
    private CraftingContainer craftSlots;

    @Inject(method = "onTake", at = @At("HEAD"))
    private void praxisArcana$onTakeCrafted(Player player, ItemStack stack, CallbackInfo ci) {
        if (player instanceof ServerPlayer serverPlayer && !stack.isEmpty()) {
            AspectTriggerHandler.onItemCrafted(serverPlayer, stack, praxisArcana$countUniqueIngredients());
        }
    }

    @Unique
    private int praxisArcana$countUniqueIngredients() {
        Set<Item> unique = new HashSet<>();
        for (int i = 0; i < this.craftSlots.getContainerSize(); i++) {
            ItemStack ingredient = this.craftSlots.getItem(i);
            if (!ingredient.isEmpty()) {
                unique.add(ingredient.getItem());
            }
        }
        return unique.size();
    }
}