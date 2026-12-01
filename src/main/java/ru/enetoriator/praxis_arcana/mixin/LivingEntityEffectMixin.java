package ru.enetoriator.praxis_arcana.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import ru.enetoriator.praxis_arcana.modifier.ModModifiers;
import ru.enetoriator.praxis_arcana.modifier.ModifierHelper;

@Mixin(LivingEntity.class)
public abstract class LivingEntityEffectMixin {

    @ModifyVariable(
            method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",
            at = @At("HEAD"),
            argsOnly = true
    )
    private MobEffectInstance praxisArcana$scaleBeneficialEffectDuration(MobEffectInstance effectInstance) {
        if (!((Object) this instanceof ServerPlayer serverPlayer)) {
            return effectInstance;
        }
        if (effectInstance.isInfiniteDuration()
                || effectInstance.getEffect().value().isInstantaneous()
                || !effectInstance.getEffect().value().isBeneficial()) {
            return effectInstance;
        }

        ModifierHelper.StatTotals totals = ModifierHelper.getTotals(serverPlayer, ModModifiers.POTION_DURATION);
        double bonus = totals.flat() + totals.percent();
        if (Math.abs(bonus) < 1e-5) {
            return effectInstance;
        }

        double multiplier = Mth.clamp(1.0 + bonus, 0.10, 4.0);
        int scaledDuration = Math.max(1, (int) Math.round(effectInstance.getDuration() * multiplier));
        if (scaledDuration == effectInstance.getDuration()) {
            return effectInstance;
        }

        return new MobEffectInstance(
                effectInstance.getEffect(),
                scaledDuration,
                effectInstance.getAmplifier(),
                effectInstance.isAmbient(),
                effectInstance.isVisible(),
                effectInstance.showIcon()
        );
    }
}