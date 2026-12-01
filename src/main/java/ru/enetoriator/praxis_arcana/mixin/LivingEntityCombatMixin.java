package ru.enetoriator.praxis_arcana.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.enetoriator.praxis_arcana.combat.CombatCalculator;

@Mixin(LivingEntity.class)
public abstract class LivingEntityCombatMixin {

    @Shadow
    protected abstract void hurtArmor(DamageSource source, float damage);

    @Unique
    private static final ThreadLocal<CombatCalculator.HitContext> PRAXIS_ACTIVE_HIT = new ThreadLocal<>();

    @Unique
    private static final ThreadLocal<Boolean> PRAXIS_IN_CALC = ThreadLocal.withInitial(() -> false);

    @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
    private void praxisArcana$onHurtHead(
            ServerLevel level,
            DamageSource source,
            float amount,
            CallbackInfoReturnable<Boolean> cir
    ) {
        PRAXIS_ACTIVE_HIT.remove();
        if (PRAXIS_IN_CALC.get() || amount <= 0.0f) return;

        LivingEntity self = (LivingEntity) (Object) this;
        if (CombatCalculator.tryDodge(self, level, source)) {
            cir.setReturnValue(false);
        }
    }

    @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
    private float praxisArcana$modifyIncomingDamage(float amount, ServerLevel level, DamageSource source) {
        if (PRAXIS_IN_CALC.get() || amount <= 0.0f) return amount;

        PRAXIS_IN_CALC.set(true);
        try {
            LivingEntity self = (LivingEntity) (Object) this;
            CombatCalculator.HitContext ctx = CombatCalculator.calculateDamage(self, level, source, amount);
            PRAXIS_ACTIVE_HIT.set(ctx);
            return ctx.finalDamage();
        } finally {
            PRAXIS_IN_CALC.set(false);
        }
    }

    @Inject(method = "getDamageAfterArmorAbsorb", at = @At("HEAD"), cancellable = true)
    private void praxisArcana$skipDoubleArmor(
            DamageSource source,
            float damage,
            CallbackInfoReturnable<Float> cir
    ) {
        CombatCalculator.HitContext ctx = PRAXIS_ACTIVE_HIT.get();
        if (ctx != null && ctx.handledArmor()) {
            if (!source.is(DamageTypeTags.BYPASSES_ARMOR) && ctx.physicalComponent() > 0.0f) {
                this.hurtArmor(source, ctx.physicalComponent());
            }
            cir.setReturnValue(damage);
        }
    }

    @Inject(method = "hurtServer", at = @At("RETURN"))
    private void praxisArcana$onHurtReturn(
            ServerLevel level,
            DamageSource source,
            float amount,
            CallbackInfoReturnable<Boolean> cir
    ) {
        CombatCalculator.HitContext ctx = PRAXIS_ACTIVE_HIT.get();
        PRAXIS_ACTIVE_HIT.remove();

        if (cir.getReturnValue() && ctx != null) {
            CombatCalculator.applyPostHitEffects(source, ctx.finalDamage());
        }
    }
}