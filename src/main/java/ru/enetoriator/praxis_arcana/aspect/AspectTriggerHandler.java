package ru.enetoriator.praxis_arcana.aspect;

import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import ru.enetoriator.praxis_arcana.PraxisArcana;
import ru.enetoriator.praxis_arcana.aspect.trigger.AspectTriggerUtils;
import ru.enetoriator.praxis_arcana.aspect.trigger.BlockAspectTrigger;
import ru.enetoriator.praxis_arcana.aspect.trigger.CombatAspectTrigger;
import ru.enetoriator.praxis_arcana.aspect.trigger.CraftingAspectTrigger;
import ru.enetoriator.praxis_arcana.aspect.trigger.ExplorationAspectTrigger;

import java.util.UUID;

public final class AspectTriggerHandler {

    private AspectTriggerHandler() {}

    public static void initialize() {
        BlockAspectTrigger.register();
        CombatAspectTrigger.register();
        ExplorationAspectTrigger.register();

        ServerPlayConnectionEvents.DISCONNECT.register((listener, server) -> {
            UUID playerId = listener.getPlayer().getUUID();
            BlockAspectTrigger.clearPlayer(playerId);
            CombatAspectTrigger.clearPlayer(playerId);
            ExplorationAspectTrigger.clearPlayer(playerId);
        });

        PraxisArcana.LOGGER.info("[AspectTriggerHandler] Модули триггеров аспектов инициализированы.");
    }

    public static boolean hasSilkTouch(ItemStack tool, ServerLevel level) {
        return AspectTriggerUtils.hasSilkTouch(tool, level);
    }

    public static void onItemCrafted(ServerPlayer player, ItemStack stack, int uniqueIngredients) {
        CraftingAspectTrigger.onItemCrafted(player, stack, uniqueIngredients);
    }

    public static void onItemSmelted(ServerPlayer player, ItemStack stack) {
        CraftingAspectTrigger.onItemSmelted(player, stack);
    }

    public static void onItemEnchanted(ServerPlayer player, int tier) {
        CraftingAspectTrigger.onItemEnchanted(player, tier);
    }

    public static void onVillagerTrade(ServerPlayer player, ItemStack resultStack) {
        CraftingAspectTrigger.onVillagerTrade(player, resultStack);
    }

    public static void onItemConsumed(ServerPlayer player, ItemStack stack) {
        CraftingAspectTrigger.onItemConsumed(player, stack);
    }

    public static void onLootChestOpened(ServerPlayer player, BlockPos pos) {
        CraftingAspectTrigger.onLootChestOpened(player, pos);
    }
}