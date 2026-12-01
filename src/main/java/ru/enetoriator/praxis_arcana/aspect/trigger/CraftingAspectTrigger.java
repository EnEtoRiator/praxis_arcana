package ru.enetoriator.praxis_arcana.aspect.trigger;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import ru.enetoriator.praxis_arcana.aspect.ArcanaHelper;
import ru.enetoriator.praxis_arcana.aspect.ModAspects;

public final class CraftingAspectTrigger {

    private CraftingAspectTrigger() {}

    public static void onItemCrafted(ServerPlayer player, ItemStack stack, int uniqueIngredients) {
        if (player.isCreative() || stack.isEmpty()) return;

        Identifier itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        RandomSource random = player.getRandom();
        Vec3 pos = player.position();

        // Первооткрыватель предмета -> Cognitio + Fabrico + профильный аспект категории
        if (ArcanaHelper.tryDiscoverItem(player, itemId)) {
            ArcanaHelper.grantAspect(player, ModAspects.COGNITIO, 2, pos);
            ArcanaHelper.grantAspect(player, ModAspects.FABRICO, 2, pos);
            grantCraftCategoryAspect(player, stack, 1);
            return;
        }

        float chance = switch (uniqueIngredients) {
            case 0, 1 -> 0.03f;
            case 2 -> 0.15f;
            default -> 0.35f;
        };

        if (random.nextFloat() < chance) {
            ArcanaHelper.grantAspect(player, ModAspects.FABRICO, 1, pos);
            if (uniqueIngredients >= 4 && random.nextFloat() < 0.25f) {
                ArcanaHelper.grantAspect(player, ModAspects.ORDO, 1, pos);
            }
            if (random.nextFloat() < 0.30f) {
                grantCraftCategoryAspect(player, stack, 1);
            }
        }
    }

    private static void grantCraftCategoryAspect(ServerPlayer player, ItemStack stack, int amount) {
        Vec3 pos = player.position();
        if (stack.is(ItemTags.SWORDS) || stack.is(ItemTags.BOW_ENCHANTABLE) || stack.is(ItemTags.CROSSBOW_ENCHANTABLE) || stack.is(Items.MACE)) {
            ArcanaHelper.grantAspect(player, ModAspects.TELUM, amount, pos);
        } else if (stack.is(ItemTags.ARMOR_ENCHANTABLE) || stack.is(Items.SHIELD)) {
            ArcanaHelper.grantAspect(player, ModAspects.TUTAMEN, amount, pos);
        } else if (stack.is(ItemTags.PICKAXES) || stack.is(ItemTags.AXES) || stack.is(ItemTags.SHOVELS) || stack.is(ItemTags.HOES) || stack.is(Items.SHEARS)) {
            ArcanaHelper.grantAspect(player, ModAspects.INSTRUMENTUM, amount, pos);
        } else if (stack.is(ItemTags.WOOL) || stack.is(ItemTags.WOOL_CARPETS) || stack.is(ItemTags.BANNERS) || stack.is(Items.LEATHER)) {
            ArcanaHelper.grantAspect(player, ModAspects.PANNUS, amount, pos);
        } else if (stack.is(Items.PISTON) || stack.is(Items.STICKY_PISTON) || stack.is(Items.HOPPER)
                || stack.is(Items.OBSERVER) || stack.is(Items.COMPARATOR) || stack.is(Items.REPEATER)
                || stack.is(Items.DISPENSER) || stack.is(Items.DROPPER) || stack.is(Items.REDSTONE_TORCH)) {
            ArcanaHelper.grantAspect(player, ModAspects.MACHINA, amount, pos);
        }
    }

    public static void onItemSmelted(ServerPlayer player, ItemStack stack) {
        if (player.isCreative() || stack.isEmpty()) return;

        RandomSource random = player.getRandom();
        int count = Math.min(8, stack.getCount());
        float chance = Math.min(0.85f, 0.10f * count);

        if (random.nextFloat() < chance) {
            ArcanaHelper.grantAspect(player, ModAspects.IGNIS, 1, player.position());
            if (stack.is(Items.IRON_INGOT) || stack.is(Items.GOLD_INGOT) || stack.is(Items.COPPER_INGOT) || stack.is(Items.NETHERITE_SCRAP)) {
                ArcanaHelper.grantAspect(player, ModAspects.METALLUM, 1, player.position());
            } else if (stack.is(Items.GLASS) || stack.is(Items.SMOOTH_QUARTZ)) {
                ArcanaHelper.grantAspect(player, ModAspects.VITREUS, 1, player.position());
            }
        }
    }

    public static void onItemEnchanted(ServerPlayer player, int tier) {
        if (player.isCreative()) return;
        int amount = Math.max(1, tier);
        ArcanaHelper.grantAspect(player, ModAspects.PRAECANTATIO, amount, player.position());
        ArcanaHelper.grantAspect(player, ModAspects.COGNITIO, 1, player.position());
        if (tier >= 2) {
            ArcanaHelper.grantAspect(player, ModAspects.AURAM, 1, player.position());
        }
    }

    public static void onVillagerTrade(ServerPlayer player, ItemStack resultStack) {
        if (player.isCreative() || resultStack.isEmpty()) return;

        RandomSource random = player.getRandom();
        ArcanaHelper.grantAspect(player, ModAspects.PERMUTATIO, 1, player.position());
        if (random.nextFloat() < 0.65f) {
            ArcanaHelper.grantAspect(player, ModAspects.HUMANUS, 1, player.position());
        }
        if (resultStack.is(Items.EMERALD) || random.nextFloat() < 0.35f) {
            ArcanaHelper.grantAspect(player, ModAspects.AVARITIA, 1, player.position());
        }
    }

    public static void onItemConsumed(ServerPlayer player, ItemStack stack) {
        if (player.isCreative() || stack.isEmpty()) return;

        RandomSource random = player.getRandom();
        Vec3 pos = player.position();

        if (stack.has(DataComponents.POTION_CONTENTS) || stack.is(Items.MILK_BUCKET) || stack.is(Items.HONEY_BOTTLE)) {
            ArcanaHelper.grantAspect(player, ModAspects.PRAECANTATIO, 1, pos);
            if (random.nextFloat() < 0.45f) {
                ArcanaHelper.grantAspect(player, ModAspects.SANO, 1, pos);
            }
            return;
        }

        if (stack.is(Items.GOLDEN_APPLE) || stack.is(Items.ENCHANTED_GOLDEN_APPLE) || stack.is(Items.GLISTERING_MELON_SLICE)) {
            ArcanaHelper.grantAspect(player, ModAspects.SANO, 2, pos);
            return;
        }

        if (stack.has(DataComponents.FOOD)) {
            int foodLevel = player.getFoodData().getFoodLevel();
            if (foodLevel <= 8 && random.nextFloat() < 0.40f) {
                ArcanaHelper.grantAspect(player, ModAspects.FAMES, 1, pos);
            } else if (foodLevel >= 18 && random.nextFloat() < 0.35f) {
                ArcanaHelper.grantAspect(player, ModAspects.GULA, 1, pos);
            }
        }
    }

    public static void onLootChestOpened(ServerPlayer player, BlockPos pos) {
        if (player.isCreative()) return;

        Vec3 center = AspectTriggerUtils.blockCenter(pos);
        ArcanaHelper.grantAspect(player, ModAspects.INVIDIA, 1, center);
        if (player.getRandom().nextFloat() < 0.50f) {
            ArcanaHelper.grantAspect(player, ModAspects.AVARITIA, 1, center);
        }
    }
}