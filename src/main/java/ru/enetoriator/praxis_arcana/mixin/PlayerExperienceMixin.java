package ru.enetoriator.praxis_arcana.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import ru.enetoriator.praxis_arcana.modifier.ModModifiers;
import ru.enetoriator.praxis_arcana.modifier.ModifierHelper;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Mixin(Player.class)
public abstract class PlayerExperienceMixin {

    @Unique
    private static final Map<UUID, Double> XP_FRACTIONAL_BUFFER = new ConcurrentHashMap<>();

    @ModifyVariable(
            method = "giveExperiencePoints(I)V",
            at = @At("HEAD"),
            argsOnly = true
    )
    private int praxisArcana$applyExperienceBonus(int amount) {
        if (amount <= 0 || !((Object) this instanceof ServerPlayer serverPlayer)) {
            return amount;
        }

        ModifierHelper.StatTotals totals = ModifierHelper.getTotals(serverPlayer, ModModifiers.EXPERIENCE_BONUS);
        double bonus = totals.flat() + totals.percent();
        if (Math.abs(bonus) < 1e-5) {
            return amount;
        }

        double multiplier = Mth.clamp(1.0 + bonus, 0.0, 10.0);
        double scaled = amount * multiplier;
        double buffered = XP_FRACTIONAL_BUFFER.getOrDefault(serverPlayer.getUUID(), 0.0) + scaled;

        int finalXp = (int) Math.floor(buffered);
        XP_FRACTIONAL_BUFFER.put(serverPlayer.getUUID(), buffered - finalXp);
        return Math.max(0, finalXp);
    }
}