package ru.enetoriator.praxis_arcana.client.gui.skill_tree;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import ru.enetoriator.praxis_arcana.attachment.PlayerArcanaData;
import ru.enetoriator.praxis_arcana.gem.GemData;
import ru.enetoriator.praxis_arcana.gem.GemDefinition;
import ru.enetoriator.praxis_arcana.gem.GemManager;
import ru.enetoriator.praxis_arcana.item.ArcanaGemItem;
import ru.enetoriator.praxis_arcana.skill.SkillNode;
import ru.enetoriator.praxis_arcana.skill.SkillTreeManager;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class SkillTreeNodeRenderer {

    public void renderNodes(
            GuiGraphicsExtractor graphics,
            SkillTreeViewport viewport,
            Map<Identifier, SkillNode> tree,
            PlayerArcanaData data,
            @Nullable SkillNode hoveredNode,
            @Nullable Identifier selectedSocketNodeId,
            SkillTreePathfinder.@Nullable PathPlan pathPlan
    ) {
        double cx = viewport.centerX();
        double cy = viewport.centerY();
        float zoom = viewport.zoom();
        double pulse = 0.5 + 0.5 * Math.sin(Util.getMillis() / 260.0);

        Set<Identifier> plannedNodeIds = new HashSet<>();
        if (pathPlan != null && pathPlan.reachable()) {
            for (SkillNode step : pathPlan.steps()) {
                plannedNodeIds.add(step.id());
            }
        }

        for (SkillNode node : tree.values()) {
            int screenX = (int) Math.round(cx + node.x() * zoom);
            int screenY = (int) Math.round(cy + node.y() * zoom);
            int size = Math.max(12, Math.round(node.nodeType().getRenderSize() * zoom));
            int half = size / 2;

            if (!viewport.isRectVisible(screenX, screenY, half + 6)) {
                continue;
            }

            boolean unlocked = data.hasNode(node.id());
            boolean canUnlock = !unlocked && SkillTreeManager.canUnlock(data, node);
            boolean hovered = node == hoveredNode;
            boolean onPath = plannedNodeIds.contains(node.id());
            boolean isSelectedSocket = node.nodeType() == SkillNode.NodeType.SOCKET
                    && node.id().equals(selectedSocketNodeId);

            renderNodeFrame(graphics, node, data, screenX, screenY, size, unlocked, canUnlock, hovered, onPath, isSelectedSocket, pulse);
            renderNodeIcon(graphics, node, data, screenX, screenY, size);
        }
    }

    private void renderNodeFrame(
            GuiGraphicsExtractor graphics,
            SkillNode node,
            PlayerArcanaData data,
            int centerX,
            int centerY,
            int size,
            boolean unlocked,
            boolean canUnlock,
            boolean hovered,
            boolean onPath,
            boolean isSelectedSocket,
            double pulse
    ) {
        int half = size / 2;
        int left = centerX - half;
        int top = centerY - half;
        SkillNode.NodeType type = node.nodeType();
        int rarityRgb = type.getFrameColor() & 0x00FFFFFF;

        int fillColor;
        int outerBorder;
        int innerBorder;

        if (unlocked) {
            if (type == SkillNode.NodeType.SOCKET) {
                ItemStack socketed = data.socketedGems().getOrDefault(node.id(), ItemStack.EMPTY);
                if (!socketed.isEmpty()) {
                    GemData gemData = ArcanaGemItem.getGemData(socketed);
                    GemDefinition gemDef = GemManager.getGem(gemData.id());
                    int fallbackRgb = gemDef != null ? gemDef.color() : 0x06B6D4;
                    int gemRgb = gemData.resolveColor(fallbackRgb);

                    fillColor = 0xFF132238;
                    outerBorder = isSelectedSocket ? 0xFFFFFFFF : (0xFF000000 | gemRgb);
                    innerBorder = (0x88 << 24) | gemRgb;

                    if (node.getResonanceBonus(gemData.id()) > 0.0) {
                        graphics.outline(left - 2, top - 2, size + 4, size + 4, 0xFFFBBF24);
                    }
                } else {
                    fillColor = 0xFF112A3A;
                    outerBorder = isSelectedSocket ? 0xFFFFFFFF : 0xFF06B6D4;
                    innerBorder = 0x6606B6D4;
                }
            } else {
                fillColor = 0xFF172B46;
                outerBorder = (type == SkillNode.NodeType.LEGENDARY || type == SkillNode.NodeType.START)
                        ? 0xFFFDE047
                        : (0xFF000000 | rarityRgb);
                innerBorder = 0x99FBBF24;
                int auraAlpha = hovered ? 0x55 : 0x30;
                graphics.fill(left - 3, top - 3, left + size + 3, top + size + 3, (auraAlpha << 24) | rarityRgb);
            }
        } else if (canUnlock) {
            fillColor = 0xFF162436;
            int glowAlpha = (int) (0x24 + pulse * 0x36);
            graphics.fill(left - 3, top - 3, left + size + 3, top + size + 3, (glowAlpha << 24) | 0x22C55E);
            outerBorder = hovered ? 0xFFFFFFFF : 0xFF4ADE80;
            innerBorder = (0x88 << 24) | rarityRgb;
        } else if (onPath) {
            fillColor = 0xFF1C1917;
            outerBorder = hovered ? 0xFFFFFFFF : 0xFFFBBF24;
            innerBorder = 0x88F59E0B;
        } else {
            fillColor = 0xFF0B111E;
            outerBorder = hovered ? 0xFF94A3B8 : ((0x77 << 24) | rarityRgb);
            innerBorder = 0x441E293B;
        }

        graphics.fill(left, top, left + size, top + size, fillColor);
        graphics.outline(left, top, size, size, outerBorder);
        if (size >= 18) {
            graphics.outline(left + 1, top + 1, size - 2, size - 2, innerBorder);
        }

        if (type == SkillNode.NodeType.RARE || type == SkillNode.NodeType.EPIC
                || type == SkillNode.NodeType.LEGENDARY || type == SkillNode.NodeType.START) {
            int accent = (unlocked || hovered || onPath) ? 0xFFFDE047 : ((0xAA << 24) | rarityRgb);
            graphics.fill(left - 1, top - 1, left + 2, top + 2, accent);
            graphics.fill(left + size - 2, top - 1, left + size + 1, top + 2, accent);
            graphics.fill(left - 1, top + size - 2, left + 2, top + size + 1, accent);
            graphics.fill(left + size - 2, top + size - 2, left + size + 1, top + size + 1, accent);
        } else if (type == SkillNode.NodeType.SOCKET) {
            int diamond = unlocked ? 0xFF22D3EE : 0x8806B6D4;
            graphics.fill(centerX - 2, top - 2, centerX + 2, top, diamond);
            graphics.fill(centerX - 2, top + size, centerX + 2, top + size + 2, diamond);
            graphics.fill(left - 2, centerY - 2, left, centerY + 2, diamond);
            graphics.fill(left + size, centerY - 2, left + size + 2, centerY + 2, diamond);
        }
    }

    private void renderNodeIcon(
            GuiGraphicsExtractor graphics,
            SkillNode node,
            PlayerArcanaData data,
            int centerX,
            int centerY,
            int nodeSize
    ) {
        if (node.nodeType() == SkillNode.NodeType.SOCKET) {
            ItemStack socketed = data.socketedGems().getOrDefault(node.id(), ItemStack.EMPTY);
            if (!socketed.isEmpty()) {
                graphics.fakeItem(socketed, centerX - 8, centerY - 8);
                return;
            }
        }

        if (node.iconTexture().isPresent()) {
            int iconSize = Math.max(10, nodeSize - 6);
            int iconX = centerX - iconSize / 2;
            int iconY = centerY - iconSize / 2;
            graphics.blit(
                    RenderPipelines.GUI_TEXTURED,
                    node.iconTexture().get(),
                    iconX,
                    iconY,
                    0.0f,
                    0.0f,
                    iconSize,
                    iconSize,
                    iconSize,
                    iconSize
            );
            return;
        }

        if (nodeSize >= 16) {
            graphics.fakeItem(new ItemStack(node.icon()), centerX - 8, centerY - 8);
        }
    }

    public @Nullable SkillNode findHoveredNode(
            SkillTreeViewport viewport,
            Map<Identifier, SkillNode> tree,
            int mouseX,
            int mouseY
    ) {
        if (mouseX < viewport.canvasLeft()) return null;

        double cx = viewport.centerX();
        double cy = viewport.centerY();
        float zoom = viewport.zoom();

        SkillNode best = null;
        for (SkillNode node : tree.values()) {
            int screenX = (int) Math.round(cx + node.x() * zoom);
            int screenY = (int) Math.round(cy + node.y() * zoom);
            int half = Math.max(7, Math.round(node.nodeType().getRenderSize() * zoom) / 2);

            if (mouseX >= screenX - half && mouseX <= screenX + half
                    && mouseY >= screenY - half && mouseY <= screenY + half) {
                best = node;
            }
        }
        return best;
    }
}