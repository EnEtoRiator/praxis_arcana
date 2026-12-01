package ru.enetoriator.praxis_arcana.item;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.ItemLore;
import org.jspecify.annotations.NonNull;
import ru.enetoriator.praxis_arcana.component.ModComponents;
import ru.enetoriator.praxis_arcana.gem.*;

import java.util.List;

public class ArcanaGemItem extends Item {

    public ArcanaGemItem(Properties properties) {
        super(properties
                .stacksTo(16)
                .component(ModComponents.GEM_DATA, GemData.DEFAULT)
                .component(DataComponents.LORE, buildLore(GemData.DEFAULT))
                .component(DataComponents.CUSTOM_MODEL_DATA, buildModelData(GemData.DEFAULT))
        );
    }

    public static GemData getGemData(ItemStack stack) {
        return stack.getOrDefault(ModComponents.GEM_DATA, GemData.DEFAULT);
    }

    public static ItemStack createStack(Identifier gemId, GemQuality quality) {
        ItemStack stack = new ItemStack(ModItems.ARCANA_GEM);
        applyGemData(stack, new GemData(gemId, quality));
        return stack;
    }

    public static void applyGemData(ItemStack stack, GemData data) {
        stack.set(ModComponents.GEM_DATA, data);
        stack.set(DataComponents.LORE, buildLore(data));
        stack.set(DataComponents.CUSTOM_MODEL_DATA, buildModelData(data));
    }

    public static ItemLore buildLore(GemData data) {
        GemDefinition def = GemManager.getGem(data.id());
        return new ItemLore(GemTooltipHelper.buildGemLore(data, def));
    }

    public static CustomModelData buildModelData(GemData data) {
        GemDefinition def = GemManager.getGem(data.id());
        String qualityKey = data.quality().getSerializedName();
        int fallback = def != null ? def.color() : 0xFFFFFF;
        int color = data.resolveColor(fallback);

        return new CustomModelData(
                List.of(),
                List.of(),
                List.of(qualityKey),
                List.of(color)
        );
    }

    @Override
    public @NonNull Component getName(@NonNull ItemStack stack) {
        GemData data = getGemData(stack);
        String gemKey = "gem." + data.id().getNamespace() + "." + data.id().getPath().replace('/', '.');
        return Component.translatable(data.quality().translationKey())
                .append(" ")
                .append(Component.translatable(gemKey))
                .withStyle(data.quality().getTextColor());
    }

    private static boolean isSinGem(Identifier gemId) {
        String path = gemId.getPath();
        return path.equals("ira")
                || path.equals("superbia")
                || path.equals("avaritia")
                || path.equals("luxuria")
                || path.equals("invidia")
                || path.equals("gula")
                || path.equals("acedia");
    }
}