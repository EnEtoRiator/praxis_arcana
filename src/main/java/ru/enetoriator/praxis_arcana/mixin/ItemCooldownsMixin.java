package ru.enetoriator.praxis_arcana.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemCooldowns;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import ru.enetoriator.praxis_arcana.modifier.ModModifiers;
import ru.enetoriator.praxis_arcana.modifier.ModifierHelper;

@Mixin(ItemCooldowns.class)
public abstract class ItemCooldownsMixin {

    @ModifyVariable(
            method = "addCooldown(Lnet/minecraft/resources/Identifier;I)V",
            at = @At("HEAD"),
            argsOnly = true
    )
    private int praxisArcana$applyCooldownReduction(int time) {
        if (time <= 1 || !((Object) this instanceof ServerItemCooldownsAccessor accessor)) {
            return time;
        }

        ServerPlayer player = accessor.praxisArcana$getPlayer();
        if (player == null) {
            return time;
        }

        ModifierHelper.StatTotals totals = ModifierHelper.getTotals(player, ModModifiers.COOLDOWN_REDUCTION);
        double cdr = Mth.clamp(totals.flat() + totals.percent(), 0.0, 0.75);
        if (cdr <= 0.0) {
            return time;
        }

        return Math.max(1, (int) Math.round(time * (1.0 - cdr)));
    }
}