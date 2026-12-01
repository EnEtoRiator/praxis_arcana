package ru.enetoriator.praxis_arcana.client.render;

import mod.azure.azurelib.animation.AzAnimator;
import mod.azure.azurelib.animation.AzAnimatorAccessor;
import mod.azure.azurelib.render.entity.AzEntityRenderer;
import mod.azure.azurelib.render.entity.AzEntityRendererConfig;
import mod.azure.azurelib.render.lod.AzLodConfig;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.Identifier;
import ru.enetoriator.praxis_arcana.PraxisArcana;
import ru.enetoriator.praxis_arcana.entity.ArcanistEntity;

public class ArcanistRenderer extends AzEntityRenderer<ArcanistEntity> {

    private static final Identifier MODEL =
            PraxisArcana.id("geo/entity/arcanist.geo.json");
    private static final Identifier TEXTURE =
            PraxisArcana.id("textures/entity/arcanist.png");

    public ArcanistRenderer(EntityRendererProvider.Context context) {
        super(
                AzEntityRendererConfig.<ArcanistEntity>builder(MODEL, TEXTURE)
                        .setAnimatorProvider(ArcanistAnimator::new)
                        .withLodConfig(AzLodConfig.DISABLED)
                        .setPrerenderEntry(ctx -> {
                            ArcanistEntity entity = ctx.animatable();
                            AzAnimator<?, ArcanistEntity> animator = AzAnimatorAccessor.getOrNull(entity);
                            if (animator != null) {
                                animator.animate(entity, ctx.partialTick());
                            }
                            return ctx;
                        })
                        .setShadowRadius(0.5F)
                        .build(),
                context
        );
    }
}