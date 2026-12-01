package ru.enetoriator.praxis_arcana.item;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import ru.enetoriator.praxis_arcana.PraxisArcana;
import ru.enetoriator.praxis_arcana.block.ModBlocks;
import ru.enetoriator.praxis_arcana.gem.GemDefinition;
import ru.enetoriator.praxis_arcana.gem.GemManager;
import ru.enetoriator.praxis_arcana.gem.GemQuality;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class ModCreativeTabs {

    public static final CreativeModeTab MAIN_TAB = Registry.register(
            BuiltInRegistries.CREATIVE_MODE_TAB,
            PraxisArcana.id("main"),
            CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0)
                    .icon(() -> ArcanaGemItem.createStack(PraxisArcana.id("ignis"), GemQuality.JEWELED))
                    .title(Component.translatable("itemGroup.praxis_arcana.main"))
                    .displayItems((context, entries) -> {

                        entries.accept(ModBlocks.ARCANE_GEM_ORE);
                        entries.accept(ModBlocks.DEEPSLATE_ARCANE_GEM_ORE);
                        entries.accept(ModBlocks.OUTER_GEM_ORE);
                        entries.accept(ModBlocks.RIFT_VEIN);
                        entries.accept(ModBlocks.DENSE_RIFT_VEIN);
                        entries.accept(ModBlocks.GEM_INFUSER);

                        entries.accept(ModBlocks.EREBIUM_ORE);
                        entries.accept(ModBlocks.OUTER_COBBLE);
                        entries.accept(ModBlocks.OUTER_GRAVEL);
                        entries.accept(ModBlocks.OUTER_PILLAR);
                        entries.accept(ModBlocks.OUTER_POLISHED_STONE);
                        entries.accept(ModBlocks.OUTER_STONE);

                        List<GemDefinition> gems = new ArrayList<>(GemManager.getAllGems());
                        if (gems.isEmpty()) {
                            for (GemQuality quality : GemQuality.values()) {
                                entries.accept(ArcanaGemItem.createStack(PraxisArcana.id("ignis"), quality));
                            }
                            return;
                        }

                        gems.sort(Comparator
                                .comparing(GemDefinition::category)
                                .thenComparing(def -> def.id().toString()));

                        for (GemDefinition def : gems) {
                            for (GemQuality quality : GemQuality.values()) {
                                entries.accept(ArcanaGemItem.createStack(def.id(), quality));
                            }
                        }

                    })
                    .build()
    );

    private ModCreativeTabs() {}

    public static void initialize() {
        PraxisArcana.LOGGER.info("[ModCreativeTabs] Вкладка креатива Praxis Arcana зарегистрирована.");
    }
}