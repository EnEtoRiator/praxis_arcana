package ru.enetoriator.praxis_arcana.client.render;

import mod.azure.azurelib.animation.AzAnimatorConfig;
import mod.azure.azurelib.animation.controller.AzAnimationController;
import mod.azure.azurelib.animation.controller.AzAnimationControllerContainer;
import mod.azure.azurelib.animation.impl.AzEntityAnimator;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;
import ru.enetoriator.praxis_arcana.PraxisArcana;
import ru.enetoriator.praxis_arcana.entity.ArcanistEntity;

public class ArcanistAnimator extends AzEntityAnimator<ArcanistEntity> {

    private static final Identifier ANIMATIONS =
            PraxisArcana.id("animations/entity/arcanist.animation.json");

    public ArcanistAnimator() {
        super(AzAnimatorConfig.defaultConfig());
    }

    @Override
    public void registerControllers(AzAnimationControllerContainer<ArcanistEntity> container) {
        container.add(
                AzAnimationController.builder(this, "base_controller")
                        .setTransitionLength(4)
                        .build()
        );
        container.add(
                AzAnimationController.builder(this, "action_controller")
                        .setTransitionLength(2)
                        .build()
        );
    }

    @Override
    public @NotNull Identifier getAnimationLocation(ArcanistEntity animatable) {
        return ANIMATIONS;
    }

    @Override
    public void setCustomAnimations(ArcanistEntity animatable, float partialTicks) {
        super.setCustomAnimations(animatable, partialTicks);

        context().boneCache().getBakedModel().getBone("head").ifPresent(head -> {
            float bodyYaw = Mth.rotLerp(partialTicks, animatable.yBodyRotO, animatable.yBodyRot);
            float headYaw = Mth.rotLerp(partialTicks, animatable.yHeadRotO, animatable.yHeadRot);
            float netYaw = Mth.clamp(Mth.wrapDegrees(headYaw - bodyYaw), -55.0F, 55.0F);
            float headPitch = Mth.clamp(Mth.lerp(partialTicks, animatable.xRotO, animatable.getXRot()), -45.0F, 45.0F);

            head.setRotY(head.getRotY() - netYaw * Mth.DEG_TO_RAD);
            head.setRotX(head.getRotX() - headPitch * Mth.DEG_TO_RAD);
        });
    }
}