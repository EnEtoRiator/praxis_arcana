package ru.enetoriator.praxis_arcana.gem;

import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import ru.enetoriator.praxis_arcana.aspect.Aspect;
import ru.enetoriator.praxis_arcana.aspect.AspectModifierPool;
import ru.enetoriator.praxis_arcana.aspect.ModAspects;
import ru.enetoriator.praxis_arcana.item.ArcanaGemItem;
import ru.enetoriator.praxis_arcana.item.ModItems;
import ru.enetoriator.praxis_arcana.modifier.ModifierAmount;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class MixedGemGenerator {

    public enum OreTier {
        SURFACE,
        DEEPSLATE,
        OUTER_LANDS
    }

    private static final List<Aspect> SURFACE_POOL = List.of(
            ModAspects.TERRA, ModAspects.PERDITIO, ModAspects.IGNIS, ModAspects.AQUA, ModAspects.AER,
            ModAspects.HERBA, ModAspects.ARBOR, ModAspects.VICTUS, ModAspects.BESTIA, ModAspects.MOTUS,
            ModAspects.GELUM, ModAspects.LUX, ModAspects.LIMUS, ModAspects.SANO, ModAspects.PANNUS,
            ModAspects.PERFODIO, ModAspects.INSTRUMENTUM, ModAspects.METO, ModAspects.MESSIS
    );

    private static final List<Aspect> DEEPSLATE_POOL = List.of(
            ModAspects.METALLUM, ModAspects.FABRICO, ModAspects.ORDO, ModAspects.COGNITIO,
            ModAspects.PRAECANTATIO, ModAspects.ITER, ModAspects.TELUM, ModAspects.TUTAMEN,
            ModAspects.POTENTIA, ModAspects.VITREUS, ModAspects.MACHINA, ModAspects.SENSUS,
            ModAspects.AURAM, ModAspects.SPIRITUS, ModAspects.VINCULUM, ModAspects.PERMUTATIO,
            ModAspects.VENENUM, ModAspects.INFERNUS
    );

    private static final List<Aspect> OUTER_POOL = List.of(
            ModAspects.ALIENIS, ModAspects.TENEBRAE, ModAspects.VACUOS, ModAspects.VITIUM,
            ModAspects.EXANIMIS, ModAspects.MORTUUS, ModAspects.PRAECANTATIO, ModAspects.POTENTIA,
            ModAspects.AURAM, ModAspects.SPIRITUS, ModAspects.AVARITIA, ModAspects.SUPERBIA,
            ModAspects.IRA, ModAspects.INVIDIA, ModAspects.ACEDIA, ModAspects.LUXURIA, ModAspects.GULA
    );

    private MixedGemGenerator() {}

    public static ItemStack generateWildGem(RandomSource random, OreTier tier) {
        int aspectCount = random.nextIntBetweenInclusive(3, 4);
        List<Aspect> primaryPool = switch (tier) {
            case SURFACE -> SURFACE_POOL;
            case DEEPSLATE -> DEEPSLATE_POOL;
            case OUTER_LANDS -> OUTER_POOL;
        };

        Map<Aspect, Integer> aspects = new LinkedHashMap<>();
        Map<Identifier, ModifierAmount> buffs = new LinkedHashMap<>();

        List<Aspect> candidates = new ArrayList<>(primaryPool);
        // Для разнообразия добавляем 20% случайных аспектов из общего реестра
        List<Aspect> allAspects = new ArrayList<>();
        ModAspects.REGISTRY.forEach(allAspects::add);

        int guard = 0;
        while (aspects.size() < aspectCount && guard < 40) {
            guard++;
            Aspect chosen;
            if (random.nextFloat() < 0.80f && !candidates.isEmpty()) {
                chosen = candidates.get(random.nextInt(candidates.size()));
            } else {
                chosen = allAspects.get(random.nextInt(allAspects.size()));
            }

            if (aspects.containsKey(chosen)) continue;

            Optional<AspectModifierPool.AspectStat> statOpt = AspectModifierPool.get(chosen);
            if (statOpt.isEmpty()) continue;

            AspectModifierPool.AspectStat stat = statOpt.get();
            Identifier modId = stat.modifier().id();

            int concentration = random.nextIntBetweenInclusive(1, 3);
            aspects.put(chosen, concentration);

            // Небольшой разброс ролла от 0.85 до 1.15
            double roll = 0.85 + random.nextDouble() * 0.30;
            double rolledVal = Math.round(stat.baseAmount().value() * roll * 100.0) / 100.0;
            ModifierAmount rolledAmount = new ModifierAmount(rolledVal, stat.baseAmount().mode());

            buffs.merge(modId, rolledAmount, (prev, next) ->
                    prev.mode() == next.mode()
                            ? new ModifierAmount(prev.value() + next.value(), prev.mode())
                            : prev
            );
        }

        int blendedColor = GemData.blendAspectColors(aspects);
        GemData data = new GemData(
                GemData.MIXED_GEM_ID,
                GemQuality.CRUDE,
                GemCutTier.RAW,
                Collections.unmodifiableMap(aspects),
                Collections.unmodifiableMap(buffs),
                Optional.of(blendedColor)
        );

        ItemStack stack = new ItemStack(ModItems.ARCANA_GEM);
        ArcanaGemItem.applyGemData(stack, data);
        return stack;
    }
}