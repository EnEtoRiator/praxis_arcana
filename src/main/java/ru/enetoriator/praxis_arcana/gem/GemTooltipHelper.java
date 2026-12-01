package ru.enetoriator.praxis_arcana.gem;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import ru.enetoriator.praxis_arcana.aspect.Aspect;
import ru.enetoriator.praxis_arcana.modifier.ArcanaModifier;
import ru.enetoriator.praxis_arcana.modifier.ModModifiers;
import ru.enetoriator.praxis_arcana.modifier.ModifierAmount;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class GemTooltipHelper {

    private GemTooltipHelper() {}

    public static List<Component> buildGemLore(GemData data, @Nullable GemDefinition def) {
        return buildGemLore(data, def, 0.0);
    }

    public static List<Component> buildGemLore(GemData data, @Nullable GemDefinition def, double resonanceBonus) {
        List<Component> lines = new ArrayList<>();
        GemQuality quality = data.quality();

        // 1. Дикий кристалл-смесь: читаем баффы и аспекты прямо из GemData
        if (data.isMixed()) {
            double mult = quality.getBuffMultiplier()
                    * data.cutTier().getEfficiencyMultiplier()
                    * (1.0 + resonanceBonus);

            for (Map.Entry<Identifier, ModifierAmount> entry : data.customBuffs().entrySet()) {
                ArcanaModifier mod = ModModifiers.REGISTRY.getValue(entry.getKey());
                if (mod != null) {
                    ModifierAmount base = entry.getValue();
                    ModifierAmount scaled = new ModifierAmount(Math.abs(base.value()) * mult, base.mode());
                    lines.add(mod.formatTooltip(scaled, false));
                }
            }

            if (!data.infusedAspects().isEmpty()) {
                MutableComponent aspectsLine = Component.translatable("tooltip.praxis_arcana.gem.aspects")
                        .withStyle(ChatFormatting.GRAY);
                boolean first = true;
                for (Aspect aspect : data.infusedAspects().keySet()) {
                    if (!first) {
                        aspectsLine.append(Component.literal(", ").withStyle(ChatFormatting.DARK_GRAY));
                    }
                    aspectsLine.append(Component.translatable(aspect.translationKey())
                            .withColor(aspect.color() & 0xFFFFFF));
                    first = false;
                }
                lines.add(aspectsLine);
            }

            if (data.cutTier() != GemCutTier.RAW) {
                lines.add(Component.translatable("tooltip.praxis_arcana.gem.cut_tier." + data.cutTier().getSerializedName())
                        .withStyle(ChatFormatting.AQUA));
            }

            lines.add(Component.translatable("tooltip.praxis_arcana.gem.hint")
                    .withStyle(ChatFormatting.DARK_GRAY));
            return lines;
        }

        // 2. Запасной вариант, если JSON самоцвета ещё не синхронизирован
        if (def == null) {
            int buffPct = (int) Math.round(quality.getBuffMultiplier() * (1.0 + resonanceBonus) * 100.0);
            lines.add(Component.translatable("tooltip.praxis_arcana.gem.buff_power", buffPct)
                    .withStyle(ChatFormatting.GREEN));
            lines.add(Component.translatable("tooltip.praxis_arcana.gem.hint")
                    .withStyle(ChatFormatting.DARK_GRAY));
            return lines;
        }

        // 3. Древние самоцветы из JSON (Первоэлементы и Смертные Грехи)
        for (Map.Entry<Identifier, ModifierAmount> entry : def.buffs().entrySet()) {
            ArcanaModifier mod = ModModifiers.REGISTRY.getValue(entry.getKey());
            if (mod != null) {
                ModifierAmount scaled = def.computeBuff(entry.getValue(), quality, resonanceBonus);
                lines.add(mod.formatTooltip(scaled, false));
            }
        }

        for (Map.Entry<Identifier, ModifierAmount> entry : def.debuffs().entrySet()) {
            ArcanaModifier mod = ModModifiers.REGISTRY.getValue(entry.getKey());
            if (mod != null) {
                ModifierAmount scaled = def.computeDebuff(entry.getValue(), quality);
                lines.add(mod.formatTooltip(scaled, true));
            }
        }

        lines.add(Component.translatable("tooltip.praxis_arcana.gem.hint")
                .withStyle(ChatFormatting.DARK_GRAY));
        return lines;
    }
}