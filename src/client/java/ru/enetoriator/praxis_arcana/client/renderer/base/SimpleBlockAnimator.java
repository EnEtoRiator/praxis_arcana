package ru.enetoriator.praxis_arcana.client.renderer.base;

import mod.azure.azurelib.animation.AzAnimatorConfig;
import mod.azure.azurelib.animation.controller.AzAnimationController;
import mod.azure.azurelib.animation.controller.AzAnimationControllerContainer;
import mod.azure.azurelib.animation.impl.AzBlockAnimator;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.NotNull;
import ru.enetoriator.praxis_arcana.PraxisArcana;

import java.util.List;

public class SimpleBlockAnimator<T extends BlockEntity> extends AzBlockAnimator<T> {
    private final Identifier animationLocation;
    private final List<String> controllers;

    public SimpleBlockAnimator(String name, String... controllers) {
        super(AzAnimatorConfig.builder().build());
        this.animationLocation = PraxisArcana.id("animations/block/" + name + ".animation.json");
        this.controllers = controllers.length > 0 ? List.of(controllers) : List.of("base_controller");
    }

    @Override
    public void registerControllers(AzAnimationControllerContainer<T> azAnimationControllerContainer) {
        for (String controller : controllers) {
            azAnimationControllerContainer.add(AzAnimationController.builder(this, controller).build());
        }
    }

    @Override
    public @NotNull Identifier getAnimationLocation(T animatable) {
        return animationLocation;
    }
}
