package ru.enetoriator.praxis_arcana.client.renderer.base;

import mod.azure.azurelib.render.block.AzBlockEntityRenderer;
import mod.azure.azurelib.render.block.AzBlockEntityRendererConfig;
import net.minecraft.world.level.block.entity.BlockEntity;
import ru.enetoriator.praxis_arcana.PraxisArcana;

public class SimpleBlockRenderer<T extends BlockEntity> extends AzBlockEntityRenderer<T> {
    public SimpleBlockRenderer(String name, String... controllers) {
        super(AzBlockEntityRendererConfig.<T>builder(
                PraxisArcana.id("geo/block/" + name + ".geo.json"),
                PraxisArcana.id("textures/block/" + name + ".png")
        ).setAnimatorProvider(() -> new SimpleBlockAnimator<>(name, controllers)).build());
    }
}
