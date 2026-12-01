package ru.enetoriator.praxis_arcana.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.enetoriator.praxis_arcana.attribute.ModAttributes;

@Mixin(LivingEntity.class)
public abstract class LivingEntityAttributesMixin {

    @Inject(method = "createLivingAttributes", at = @At("RETURN"))
    private static void praxisArcana$addCustomAttributes(CallbackInfoReturnable<AttributeSupplier.Builder> cir) {
        ModAttributes.registerToBuilder(cir.getReturnValue());
    }
}