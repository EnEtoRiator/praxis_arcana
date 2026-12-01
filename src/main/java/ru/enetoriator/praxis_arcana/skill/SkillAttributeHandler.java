package ru.enetoriator.praxis_arcana.skill;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import ru.enetoriator.praxis_arcana.PraxisArcana;
import ru.enetoriator.praxis_arcana.aspect.ArcanaHelper;
import ru.enetoriator.praxis_arcana.attachment.PlayerArcanaData;
import ru.enetoriator.praxis_arcana.gem.GemCutTier;
import ru.enetoriator.praxis_arcana.gem.GemData;
import ru.enetoriator.praxis_arcana.gem.GemDefinition;
import ru.enetoriator.praxis_arcana.gem.GemManager;
import ru.enetoriator.praxis_arcana.gem.GemQuality;
import ru.enetoriator.praxis_arcana.item.ArcanaGemItem;
import ru.enetoriator.praxis_arcana.modifier.ArcanaModifier;
import ru.enetoriator.praxis_arcana.modifier.ModModifiers;
import ru.enetoriator.praxis_arcana.modifier.ModifierAmount;
import ru.enetoriator.praxis_arcana.modifier.ModifierHelper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class SkillAttributeHandler {

    private static final String SKILL_MODIFIER_PREFIX = "skill/";

    private SkillAttributeHandler() {}

    /**
     * Полный пересчёт всех ванильных атрибутов и кастомных модификаторов игрока
     * от открытых узлов древа, инкрустированных самоцветов и внешних источников.
     */
    public static void recalculate(ServerPlayer player) {
        clearSkillModifiers(player);

        Map<Identifier, ModifierHelper.StatTotals> customStats = new HashMap<>();
        PlayerArcanaData data = ArcanaHelper.getData(player);

        // 1. Бонусы от открытых узлов древа навыков
        for (Identifier nodeId : data.unlockedNodes()) {
            SkillNode node = SkillTreeManager.getNode(nodeId);
            if (node == null) continue;

            // Прямые ванильные атрибуты (обратная совместимость)
            List<SkillNode.AttributeEntry> entries = node.attributes();
            for (int i = 0; i < entries.size(); i++) {
                SkillNode.AttributeEntry entry = entries.get(i);
                AttributeInstance instance = player.getAttribute(entry.attribute());
                if (instance == null) continue;

                Identifier modifierId = buildNodeAttrId(nodeId, i);
                instance.addPermanentModifier(new AttributeModifier(modifierId, entry.amount(), entry.operation()));
            }

            // Глобальные модификаторы из пула ModModifiers
            for (Map.Entry<Identifier, ModifierAmount> modEntry : node.modifiers().entrySet()) {
                applyGlobalModifier(
                        player,
                        customStats,
                        modEntry.getKey(),
                        modEntry.getValue(),
                        buildNodeModId(nodeId, modEntry.getKey())
                );
            }
        }

        // 2. Бонусы и дебаффы от инкрустированных самоцветов (древних и диких смесей)
        for (Map.Entry<Identifier, ItemStack> socketEntry : data.socketedGems().entrySet()) {
            Identifier nodeId = socketEntry.getKey();
            if (!data.unlockedNodes().contains(nodeId)) continue;

            SkillNode socketNode = SkillTreeManager.getNode(nodeId);
            if (socketNode == null || socketNode.nodeType() != SkillNode.NodeType.SOCKET) continue;

            ItemStack gemStack = socketEntry.getValue();
            if (gemStack.isEmpty() || !(gemStack.getItem() instanceof ArcanaGemItem)) continue;

            GemData gemData = ArcanaGemItem.getGemData(gemStack);
            GemDefinition gemDef = GemManager.getGem(gemData.id());
            if (gemDef == null && !gemData.isMixed()) continue;

            double resonanceBonus = socketNode.getResonanceBonus(gemData.id());

            if (gemData.isMixed()) {
                // Дикий кристалл-смесь: баффы хранятся внутри самого камня и зависят от мастерства огранки
                for (Map.Entry<Identifier, ModifierAmount> buffEntry : gemData.customBuffs().entrySet()) {
                    ModifierAmount scaled = computeMixedBuff(
                            buffEntry.getValue(),
                            gemData.quality(),
                            gemData.cutTier(),
                            resonanceBonus
                    );
                    applyGlobalModifier(
                            player,
                            customStats,
                            buffEntry.getKey(),
                            scaled,
                            buildGemModId("gem_buff", nodeId, buffEntry.getKey())
                    );
                }
            } else if (gemDef != null) {
                // Древний самоцвет (Первоэлемент или Грех)
                for (Map.Entry<Identifier, ModifierAmount> buffEntry : gemDef.buffs().entrySet()) {
                    ModifierAmount scaled = gemDef.computeBuff(
                            buffEntry.getValue(),
                            gemData.quality(),
                            gemData.cutTier(),
                            resonanceBonus
                    );
                    applyGlobalModifier(
                            player,
                            customStats,
                            buffEntry.getKey(),
                            scaled,
                            buildGemModId("gem_buff", nodeId, buffEntry.getKey())
                    );
                }
            }

            // Дебаффы (если определены в GemDefinition)
            if (gemDef != null) {
                for (Map.Entry<Identifier, ModifierAmount> debuffEntry : gemDef.debuffs().entrySet()) {
                    ModifierAmount scaled = gemDef.computeDebuff(debuffEntry.getValue(), gemData.quality());
                    ModifierAmount negative = new ModifierAmount(-Math.abs(scaled.value()), scaled.mode());
                    applyGlobalModifier(
                            player,
                            customStats,
                            debuffEntry.getKey(),
                            negative,
                            buildGemModId("gem_debuff", nodeId, debuffEntry.getKey())
                    );
                }
            }
        }

        // 3. Внешние источники (ауры, реликвии, временные эффекты)
        for (ModifierHelper.ExternalModifierProvider provider : ModifierHelper.getExternalProviders()) {
            provider.collect(player, customStats);
        }

        ModifierHelper.setPlayerCustomStats(player, customStats);

        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
    }

    public static Map<Identifier, ModifierHelper.StatTotals> collectNodeTotals(PlayerArcanaData data) {
        return collectNodeTotals(data, Map.of());
    }

    /**
     * Собирает сводку всех модификаторов (и из node.modifiers(), и из node.attributes()),
     * полученных от открытых узлов древа.
     */
    public static Map<Identifier, ModifierHelper.StatTotals> collectNodeTotals(
            PlayerArcanaData data,
            Map<Identifier, SkillNode> treeOverride
    ) {
        Map<Identifier, ModifierHelper.StatTotals> totals = new LinkedHashMap<>();

        for (Identifier nodeId : data.unlockedNodes()) {
            SkillNode node = !treeOverride.isEmpty() ? treeOverride.get(nodeId) : SkillTreeManager.getNode(nodeId);
            if (node == null) continue;

            // 1. Прямые ванильные атрибуты из блока "attributes" в JSON узла
            for (SkillNode.AttributeEntry entry : node.attributes()) {
                Identifier statId = resolveAttributeStatId(entry);
                if (statId == null) continue;

                ModifierAmount converted = switch (entry.operation()) {
                    case ADD_VALUE -> ModifierAmount.flat(entry.amount());
                    case ADD_MULTIPLIED_BASE, ADD_MULTIPLIED_TOTAL -> ModifierAmount.percent(entry.amount());
                };
                totals.compute(statId, (id, cur) ->
                        (cur == null ? ModifierHelper.StatTotals.ZERO : cur).add(converted)
                );
            }

            // 2. Модификаторы из блока "modifiers" в JSON узла
            for (Map.Entry<Identifier, ModifierAmount> entry : node.modifiers().entrySet()) {
                totals.compute(entry.getKey(), (id, cur) ->
                        (cur == null ? ModifierHelper.StatTotals.ZERO : cur).add(entry.getValue())
                );
            }
        }
        return totals;
    }

    public static Map<Identifier, ModifierHelper.StatTotals> collectGemTotals(PlayerArcanaData data) {
        return collectGemTotals(data, Map.of());
    }

    /**
     * Собирает сводку всех модификаторов (баффов и дебаффов), полученных только от инкрустированных самоцветов.
     */
    public static Map<Identifier, ModifierHelper.StatTotals> collectGemTotals(
            PlayerArcanaData data,
            Map<Identifier, SkillNode> treeOverride
    ) {
        Map<Identifier, ModifierHelper.StatTotals> totals = new LinkedHashMap<>();

        for (Map.Entry<Identifier, ItemStack> socketEntry : data.socketedGems().entrySet()) {
            Identifier nodeId = socketEntry.getKey();
            if (!data.unlockedNodes().contains(nodeId)) continue;

            SkillNode socketNode = !treeOverride.isEmpty() ? treeOverride.get(nodeId) : SkillTreeManager.getNode(nodeId);
            if (socketNode == null || socketNode.nodeType() != SkillNode.NodeType.SOCKET) continue;

            ItemStack gemStack = socketEntry.getValue();
            if (gemStack.isEmpty() || !(gemStack.getItem() instanceof ArcanaGemItem)) continue;

            GemData gemData = ArcanaGemItem.getGemData(gemStack);
            GemDefinition gemDef = GemManager.getGem(gemData.id());
            if (gemDef == null && !gemData.isMixed()) continue;

            double resonanceBonus = socketNode.getResonanceBonus(gemData.id());

            if (gemData.isMixed()) {
                for (Map.Entry<Identifier, ModifierAmount> buffEntry : gemData.customBuffs().entrySet()) {
                    ModifierAmount scaled = computeMixedBuff(
                            buffEntry.getValue(),
                            gemData.quality(),
                            gemData.cutTier(),
                            resonanceBonus
                    );
                    totals.compute(buffEntry.getKey(), (id, cur) ->
                            (cur == null ? ModifierHelper.StatTotals.ZERO : cur).add(scaled)
                    );
                }
            } else if (gemDef != null) {
                for (Map.Entry<Identifier, ModifierAmount> buffEntry : gemDef.buffs().entrySet()) {
                    ModifierAmount scaled = gemDef.computeBuff(
                            buffEntry.getValue(),
                            gemData.quality(),
                            gemData.cutTier(),
                            resonanceBonus
                    );
                    totals.compute(buffEntry.getKey(), (id, cur) ->
                            (cur == null ? ModifierHelper.StatTotals.ZERO : cur).add(scaled)
                    );
                }
            }

            if (gemDef != null) {
                for (Map.Entry<Identifier, ModifierAmount> debuffEntry : gemDef.debuffs().entrySet()) {
                    ModifierAmount scaled = gemDef.computeDebuff(debuffEntry.getValue(), gemData.quality());
                    ModifierAmount negative = new ModifierAmount(-Math.abs(scaled.value()), scaled.mode());
                    totals.compute(debuffEntry.getKey(), (id, cur) ->
                            (cur == null ? ModifierHelper.StatTotals.ZERO : cur).add(negative)
                    );
                }
            }
        }
        return totals;
    }

    private static @Nullable Identifier resolveAttributeStatId(SkillNode.AttributeEntry entry) {
        for (ArcanaModifier mod : ModModifiers.REGISTRY) {
            if (mod.isVanillaAttribute() && mod.attributeHolder() != null && mod.attributeHolder().equals(entry.attribute())) {
                return mod.id();
            }
        }
        return entry.attribute().unwrapKey().map(ResourceKey::identifier).orElse(null);
    }

    public static ModifierAmount computeMixedBuff(
            ModifierAmount base,
            GemQuality quality,
            GemCutTier cutTier,
            double resonanceBonus
    ) {
        double mult = quality.getBuffMultiplier() * cutTier.getEfficiencyMultiplier() * (1.0 + resonanceBonus);
        return new ModifierAmount(Math.abs(base.value()) * mult, base.mode());
    }

    private static void applyGlobalModifier(
            ServerPlayer player,
            Map<Identifier, ModifierHelper.StatTotals> customStats,
            Identifier modifierId,
            ModifierAmount amount,
            Identifier uniqueInstanceId
    ) {
        ArcanaModifier modifier = ModModifiers.REGISTRY.getValue(modifierId);
        if (modifier == null) return;

        if (modifier.isVanillaAttribute() && modifier.attributeHolder() != null) {
            AttributeInstance instance = player.getAttribute(modifier.attributeHolder());
            if (instance != null) {
                instance.addPermanentModifier(new AttributeModifier(
                        uniqueInstanceId,
                        amount.value(),
                        amount.mode().getOperation()
                ));
            }
        } else {
            customStats.compute(modifierId, (id, current) ->
                    (current == null ? ModifierHelper.StatTotals.ZERO : current).add(amount)
            );
        }
    }

    public static double getCustomModifier(ServerPlayer player, Identifier modifierId) {
        ModifierHelper.StatTotals totals = ModifierHelper.getTotals(player, modifierId);
        return totals.flat() + totals.percent();
    }

    private static void clearSkillModifiers(ServerPlayer player) {
        BuiltInRegistries.ATTRIBUTE.listElements().forEach(holder -> {
            AttributeInstance instance = player.getAttribute(holder);
            if (instance == null) return;

            List<Identifier> toRemove = new ArrayList<>();
            for (AttributeModifier modifier : instance.getModifiers()) {
                Identifier id = modifier.id();
                if (id.getNamespace().equals(PraxisArcana.MOD_ID) && id.getPath().startsWith(SKILL_MODIFIER_PREFIX)) {
                    toRemove.add(id);
                }
            }
            for (Identifier id : toRemove) {
                instance.removeModifier(id);
            }
        });
    }

    private static Identifier buildNodeAttrId(Identifier nodeId, int index) {
        return PraxisArcana.id(SKILL_MODIFIER_PREFIX + "node_attr/" + nodeId.getNamespace() + "/" + nodeId.getPath() + "/" + index);
    }

    private static Identifier buildNodeModId(Identifier nodeId, Identifier modId) {
        return PraxisArcana.id(SKILL_MODIFIER_PREFIX + "node_mod/" + nodeId.getNamespace() + "/" + nodeId.getPath() + "/" + modId.getNamespace() + "/" + modId.getPath());
    }

    private static Identifier buildGemModId(String category, Identifier nodeId, Identifier modId) {
        return PraxisArcana.id(SKILL_MODIFIER_PREFIX + category + "/" + nodeId.getNamespace() + "/" + nodeId.getPath() + "/" + modId.getNamespace() + "/" + modId.getPath());
    }
}