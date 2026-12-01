package ru.enetoriator.praxis_arcana.client.gui.skill_tree;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import ru.enetoriator.praxis_arcana.aspect.Aspect;
import ru.enetoriator.praxis_arcana.attachment.PlayerArcanaData;
import ru.enetoriator.praxis_arcana.gem.GemData;
import ru.enetoriator.praxis_arcana.gem.GemDefinition;
import ru.enetoriator.praxis_arcana.gem.GemManager;
import ru.enetoriator.praxis_arcana.gem.GemTooltipHelper;
import ru.enetoriator.praxis_arcana.item.ArcanaGemItem;
import ru.enetoriator.praxis_arcana.modifier.ModifierAmount;
import ru.enetoriator.praxis_arcana.modifier.ModifierMode;
import ru.enetoriator.praxis_arcana.skill.SkillNode;
import ru.enetoriator.praxis_arcana.skill.SkillTreeManager;
import ru.enetoriator.praxis_arcana.skill.SocketResonance;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class SkillTreeTooltipBuilder {

    private static final DecimalFormat STAT_FORMAT =
            new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.ROOT));

    private static final Set<String> KEYSTONE_MODIFIERS = Set.of(
            "arcane_swordsman",
            "divine_inquisitor",
            "void_channeler",
            "arcane_aegis"
    );

    private SkillTreeTooltipBuilder() {}

    public static List<Component> formatNodeBonuses(SkillNode node) {
        List<Component> result = new ArrayList<>();

        for (Map.Entry<Identifier, ModifierAmount> entry : node.modifiers().entrySet()) {
            Identifier modId = entry.getKey();
            ModifierAmount amount = entry.getValue();
            if (Math.abs(amount.value()) < 1e-5) continue;

            Component statName = Component.translatable("modifier." + modId.getNamespace() + "." + modId.getPath());

            if ("praxis_arcana".equals(modId.getNamespace()) && KEYSTONE_MODIFIERS.contains(modId.getPath())) {
                result.add(Component.literal(" ✦ ")
                        .withStyle(ChatFormatting.GOLD)
                        .append(statName.copy().withStyle(ChatFormatting.YELLOW)));
                continue;
            }

            double val = amount.value();
            String formatted = amount.mode() == ModifierMode.PERCENT
                    ? (val > 0 ? "+" : "") + STAT_FORMAT.format(val * 100.0) + "%"
                    : (val > 0 ? "+" : "") + STAT_FORMAT.format(val);

            ChatFormatting valColor = val >= 0 ? ChatFormatting.GREEN : ChatFormatting.RED;
            result.add(Component.literal(" • ")
                    .withStyle(ChatFormatting.DARK_GRAY)
                    .append(Component.literal(formatted + " ").withStyle(valColor))
                    .append(statName.copy().withStyle(ChatFormatting.GRAY)));
        }

        for (SkillNode.AttributeEntry entry : node.attributes()) {
            double val = entry.amount();
            if (Math.abs(val) < 1e-5) continue;

            boolean isPct = entry.operation() != AttributeModifier.Operation.ADD_VALUE;
            String formatted = isPct
                    ? (val > 0 ? "+" : "") + STAT_FORMAT.format(val * 100.0) + "%"
                    : (val > 0 ? "+" : "") + STAT_FORMAT.format(val);

            ChatFormatting valColor = val >= 0 ? ChatFormatting.GREEN : ChatFormatting.RED;
            Component attrName = Component.translatable(entry.attribute().value().getDescriptionId());
            result.add(Component.literal(" • ")
                    .withStyle(ChatFormatting.DARK_GRAY)
                    .append(Component.literal(formatted + " ").withStyle(valColor))
                    .append(attrName.copy().withStyle(ChatFormatting.GRAY)));
        }

        return result;
    }

    public static void renderNodeTooltip(
            GuiGraphicsExtractor graphics,
            Font font,
            SkillNode node,
            PlayerArcanaData data,
            Map<Identifier, SkillNode> tree,
            SkillTreePathfinder pathfinder,
            SkillTreePathfinder.@Nullable PathPlan pathPlan,
            int mouseX,
            int mouseY
    ) {
        List<Component> lines = new ArrayList<>();

        lines.add(Component.translatable(node.titleKey()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        lines.add(Component.translatable("skill_type.praxis_arcana." + node.nodeType().getSerializedName())
                .withStyle(ChatFormatting.DARK_GRAY));
        lines.add(Component.translatable(node.descriptionKey()).withStyle(ChatFormatting.GRAY));

        List<Component> bonuses = formatNodeBonuses(node);
        if (!bonuses.isEmpty()) {
            lines.add(Component.empty());
            lines.add(Component.translatableWithFallback("gui.praxis_arcana.skill_tree.effects", "Даёт характеристики:")
                    .withStyle(ChatFormatting.AQUA));
            lines.addAll(bonuses);
        }

        if (node.mutexGroup().isPresent()) {
            lines.add(Component.empty());
            lines.add(Component.translatableWithFallback(
                            "gui.praxis_arcana.skill_tree.mutex_warning",
                            "⚠ Взаимоисключающая доктрина (закроет альтернативу)")
                    .withStyle(ChatFormatting.GOLD));
        }

        if (node.nodeType() == SkillNode.NodeType.SOCKET && node.socketResonance().isPresent()) {
            SocketResonance resonance = node.socketResonance().get();
            int pct = (int) Math.round(resonance.bonusMultiplier() * 100.0);
            lines.add(Component.empty());
            lines.add(Component.translatable("gui.praxis_arcana.socket.resonance_header", pct)
                    .withStyle(ChatFormatting.GOLD));
            for (Identifier gemId : resonance.gems()) {
                String gemKey = "gem." + gemId.getNamespace() + "." + gemId.getPath().replace('/', '.');
                lines.add(Component.literal(" ✦ ")
                        .append(Component.translatable(gemKey))
                        .withStyle(ChatFormatting.YELLOW));
            }
        }

        boolean unlocked = data.hasNode(node.id());
        if (unlocked) {
            lines.add(Component.empty());
            lines.add(Component.translatable("gui.praxis_arcana.skill_tree.unlocked").withStyle(ChatFormatting.AQUA));

            if (node.nodeType() == SkillNode.NodeType.SOCKET) {
                ItemStack socketed = data.socketedGems().getOrDefault(node.id(), ItemStack.EMPTY);
                if (!socketed.isEmpty()) {
                    GemData gemData = ArcanaGemItem.getGemData(socketed);
                    GemDefinition gemDef = GemManager.getGem(gemData.id());
                    double resonanceBonus = node.getResonanceBonus(gemData.id());

                    lines.add(Component.empty());
                    lines.add(socketed.getHoverName());
                    if (resonanceBonus > 0.0) {
                        int pct = (int) Math.round(resonanceBonus * 100.0);
                        lines.add(Component.translatable("gui.praxis_arcana.socket.resonance_active", pct)
                                .withStyle(ChatFormatting.GOLD));
                    }
                    lines.addAll(GemTooltipHelper.buildGemLore(gemData, gemDef, resonanceBonus));
                    lines.add(Component.translatable("gui.praxis_arcana.socket.click_manage")
                            .withStyle(ChatFormatting.AQUA));
                } else {
                    lines.add(Component.translatable("gui.praxis_arcana.socket.click_insert")
                            .withStyle(ChatFormatting.GREEN));
                }
            }
        } else {
            if (!node.cost().isEmpty()) {
                lines.add(Component.empty());
                lines.add(Component.translatable("gui.praxis_arcana.skill_tree.cost").withStyle(ChatFormatting.YELLOW));
                for (Map.Entry<Aspect, Integer> entry : node.cost().entrySet()) {
                    Aspect aspect = entry.getKey();
                    int need = entry.getValue();
                    int have = data.getAspect(aspect);
                    ChatFormatting color = have >= need ? ChatFormatting.GREEN : ChatFormatting.RED;

                    lines.add(Component.literal(" • ")
                            .append(Component.translatable(aspect.translationKey()))
                            .append(": " + have + "/" + need)
                            .withStyle(color));
                }
            }

            if (pathfinder.isBlockedByMutex(node, tree, data)) {
                lines.add(Component.empty());
                lines.add(Component.translatableWithFallback(
                                "gui.praxis_arcana.path.mutex_locked",
                                "Заблокировано выбранной доктриной")
                        .withStyle(ChatFormatting.DARK_RED));
            } else if (SkillTreeManager.canUnlock(data, node)) {
                lines.add(Component.empty());
                lines.add(Component.translatable("gui.praxis_arcana.skill_tree.click_to_unlock")
                        .withStyle(ChatFormatting.GREEN));
            } else if (!pathfinder.isNodeReachable(node, data)) {
                appendPathCost(lines, data, pathPlan);
            }
        }

        graphics.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
    }

    private static void appendPathCost(
            List<Component> lines,
            PlayerArcanaData data,
            SkillTreePathfinder.@Nullable PathPlan plan
    ) {
        if (plan == null || !plan.reachable()) {
            lines.add(Component.empty());
            lines.add(Component.translatableWithFallback(
                            "gui.praxis_arcana.path.unreachable",
                            "Путь к узлу заблокирован")
                    .withStyle(ChatFormatting.RED));
            return;
        }

        lines.add(Component.empty());
        lines.add(Component.translatableWithFallback(
                        "gui.praxis_arcana.path.header",
                        "Путь до узла (шагов: %s):",
                        plan.steps().size())
                .withStyle(ChatFormatting.GOLD));

        for (Map.Entry<Aspect, Integer> entry : plan.totalCost().entrySet()) {
            Aspect aspect = entry.getKey();
            int need = entry.getValue();
            int have = data.getAspect(aspect);
            ChatFormatting color = have >= need ? ChatFormatting.GREEN : ChatFormatting.RED;

            lines.add(Component.literal(" • ")
                    .append(Component.translatable(aspect.translationKey()))
                    .append(": " + have + "/" + need)
                    .withStyle(color));
        }
    }
}