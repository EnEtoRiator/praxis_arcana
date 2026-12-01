package ru.enetoriator.praxis_arcana.aspect.trigger;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.phys.Vec3;
import ru.enetoriator.praxis_arcana.aspect.data.AspectSourceRule;

public final class AspectTriggerUtils {

    private AspectTriggerUtils() {}

    public static boolean hasSilkTouch(ItemStack tool, ServerLevel level) {
        return getEnchantmentLevel(tool, level, Enchantments.SILK_TOUCH) > 0;
    }

    public static int getFortuneLevel(ItemStack tool, ServerLevel level) {
        return getEnchantmentLevel(tool, level, Enchantments.FORTUNE);
    }

    private static int getEnchantmentLevel(ItemStack tool, ServerLevel level, ResourceKey<Enchantment> enchantmentKey) {
        if (tool.isEmpty()) return 0;
        ItemEnchantments enchantments = tool.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        if (enchantments.isEmpty()) return 0;

        return level.registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT)
                .get(enchantmentKey)
                .map(enchantments::getLevel)
                .orElse(0);
    }

    public static int rollRuleAmount(RandomSource random, AspectSourceRule rule) {
        return Mth.nextInt(random, rule.minAmount(), rule.maxAmount());
    }

    public static Vec3 blockCenter(BlockPos pos) {
        return new Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
    }
}