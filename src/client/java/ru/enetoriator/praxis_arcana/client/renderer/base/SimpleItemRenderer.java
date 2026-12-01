package ru.enetoriator.praxis_arcana.client.renderer.base;

import mod.azure.azurelib.render.item.AzItemRenderer;
import mod.azure.azurelib.render.item.AzItemRendererConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import ru.enetoriator.praxis_arcana.PraxisArcana;

public class SimpleItemRenderer extends AzItemRenderer {

    public SimpleItemRenderer(Identifier geoLocation, Identifier textureLocation) {
        super(AzItemRendererConfig.builder(geoLocation, textureLocation).build());
    }

    public static SimpleItemRenderer of(String folder, String name) {
        return new SimpleItemRenderer(
                PraxisArcana.id("geo/" + folder + "/" + name + ".geo.json"),
                PraxisArcana.id("textures/" + folder + "/" + name + ".png")
        );
    }

    public static SimpleItemRenderer of(ItemLike target) {
        boolean isBlock = target instanceof Block || target.asItem() instanceof BlockItem;
        String folder = isBlock ? "block/" : "item/";
        String name = BuiltInRegistries.ITEM.getKey(target.asItem()).getPath();

        return new SimpleItemRenderer(
                PraxisArcana.id("geo/" + folder + name + ".geo.json"),
                PraxisArcana.id("textures/" + folder + name + ".png")
        );
    }
}
