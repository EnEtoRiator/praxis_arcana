package ru.enetoriator.praxis_arcana.gem;

import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import org.jspecify.annotations.Nullable;
import ru.enetoriator.praxis_arcana.aspect.Aspect;
import ru.enetoriator.praxis_arcana.modifier.ModifierAmount;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class GemCuttingRule {

    private static final double CONCENTRATION_BONUS_PER_LOST_ASPECT = 0.25;

    private GemCuttingRule() {}

    public static Optional<GemQuality> nextQuality(GemQuality current) {
        return switch (current) {
            case CRUDE -> Optional.of(GemQuality.FACETED);
            case FACETED -> Optional.of(GemQuality.JEWELED);
            case JEWELED -> Optional.empty();
        };
    }

    /**
     * Проверяет, можно ли огранить данный самоцвет указанным уровнем мастера.
     * Древние самоцветы (PRIMAL / SIN) не подлежат повторной огранке.
     */
    public static boolean canCut(GemData data, GemCutTier crafterTier) {
        if (crafterTier == GemCutTier.RAW) return true;
        if (nextQuality(data.quality()).isEmpty()) return true;

        GemDefinition def = GemManager.getGem(data.id());
        if (def != null && def.ancient()) {
            return true;
        }
        return !data.isMixed();
    }

    /**
     * Предпросмотр параметров будущего камня для интерфейса станка или торговца.
     */
    public static Optional<CutPreview> previewCut(GemData current, GemCutTier crafterTier) {
        if (canCut(current, crafterTier)) {
            return Optional.empty();
        }
        GemQuality targetQuality = nextQuality(current.quality()).orElseThrow();
        int currentBuffs = current.customBuffs().size();
        int maxAllowed = crafterTier.getMaxSurvivingBuffs(targetQuality);
        int expectedBuffs = Math.clamp(currentBuffs - 1, 1, maxAllowed);
        int lostAspects = current.infusedAspects().size() > 1 ? 1 : 0;

        return Optional.of(new CutPreview(
                targetQuality,
                crafterTier,
                lostAspects,
                expectedBuffs,
                crafterTier.getEfficiencyMultiplier()
        ));
    }

    /**
     * Выполняет шаг огранки:
     * 1. Повышает качество (CRUDE -> FACETED -> JEWELED).
     * 2. Удаляет 1 случайный аспект (кроме protectedAspect, если задан) и его бафф.
     * 3. Обрезает количество баффов до лимита мастерства огранщика (PLAYER хуже MASTER).
     * 4. Концентрирует энергию сгоревших аспектов в оставшихся баффах.
     */
    public static GemData applyCut(
            GemData current,
            GemCutTier crafterTier,
            RandomSource random,
            @Nullable Aspect protectedAspect,
            Map<Aspect, Identifier> aspectToModifierMap
    ) {
        if (canCut(current, crafterTier)) {
            return current;
        }

        GemQuality targetQuality = nextQuality(current.quality()).orElseThrow();
        Map<Aspect, Integer> aspects = new LinkedHashMap<>(current.infusedAspects());
        Map<Identifier, ModifierAmount> buffs = new LinkedHashMap<>(current.customBuffs());

        int lostCount = 0;

        // 1. Потеря одного случайного аспекта (если их больше одного)
        if (aspects.size() > 1) {
            List<Aspect> candidates = new ArrayList<>();
            for (Aspect aspect : aspects.keySet()) {
                if (!aspect.equals(protectedAspect)) {
                    candidates.add(aspect);
                }
            }
            if (candidates.isEmpty()) {
                candidates.addAll(aspects.keySet());
            }

            Aspect lostAspect = candidates.get(random.nextInt(candidates.size()));
            aspects.remove(lostAspect);
            lostCount++;

            Identifier lostMod = aspectToModifierMap.get(lostAspect);
            if (lostMod != null) {
                buffs.remove(lostMod);
            } else if (buffs.size() > 1) {
                List<Identifier> modKeys = new ArrayList<>(buffs.keySet());
                buffs.remove(modKeys.get(random.nextInt(modKeys.size())));
            }
        }

        // 2. Ограничение по мастерству огранщика (игрок теряет больше свойств, чем мастер-ювелир)
        int maxBuffs = crafterTier.getMaxSurvivingBuffs(targetQuality);
        while (buffs.size() > maxBuffs) {
            Identifier weakest = buffs.entrySet().stream()
                    .min(Comparator.comparingDouble(e -> Math.abs(e.getValue().value())))
                    .map(Map.Entry::getKey)
                    .orElse(null);
            if (weakest == null) break;
            buffs.remove(weakest);
            lostCount++;
        }

        // 3. Концентрация силы в оставшихся баффах за счёт сгоревших аспектов
        double concentrationMult = 1.0 + (lostCount * CONCENTRATION_BONUS_PER_LOST_ASPECT);
        Map<Identifier, ModifierAmount> concentratedBuffs = new LinkedHashMap<>();
        for (Map.Entry<Identifier, ModifierAmount> entry : buffs.entrySet()) {
            ModifierAmount old = entry.getValue();
            concentratedBuffs.put(
                    entry.getKey(),
                    new ModifierAmount(old.value() * concentrationMult, old.mode())
            );
        }

        int newColor = aspects.isEmpty()
                ? current.resolveColor(0xA855F7)
                : GemData.blendAspectColors(aspects);

        return new GemData(
                current.id(),
                targetQuality,
                crafterTier,
                Collections.unmodifiableMap(aspects),
                Collections.unmodifiableMap(concentratedBuffs),
                Optional.of(newColor)
        );
    }

    public record CutPreview(
            GemQuality targetQuality,
            GemCutTier crafterTier,
            int lostAspects,
            int maxSurvivingBuffs,
            double efficiencyMultiplier
    ) {}
}