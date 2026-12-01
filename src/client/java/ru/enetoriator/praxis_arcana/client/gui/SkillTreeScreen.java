package ru.enetoriator.praxis_arcana.client.gui;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import ru.enetoriator.praxis_arcana.attachment.PlayerArcanaData;
import ru.enetoriator.praxis_arcana.client.ClientArcanaCache;
import ru.enetoriator.praxis_arcana.client.gui.skill_tree.AspectSidebarWidget;
import ru.enetoriator.praxis_arcana.client.gui.skill_tree.SkillSummaryOverlay;
import ru.enetoriator.praxis_arcana.client.gui.skill_tree.SkillTreeBackgroundRenderer;
import ru.enetoriator.praxis_arcana.client.gui.skill_tree.SkillTreeConnectionRenderer;
import ru.enetoriator.praxis_arcana.client.gui.skill_tree.SkillTreeNodeRenderer;
import ru.enetoriator.praxis_arcana.client.gui.skill_tree.SkillTreePathfinder;
import ru.enetoriator.praxis_arcana.client.gui.skill_tree.SkillTreeTooltipBuilder;
import ru.enetoriator.praxis_arcana.client.gui.skill_tree.SkillTreeViewport;
import ru.enetoriator.praxis_arcana.client.gui.skill_tree.SocketPopupOverlay;
import ru.enetoriator.praxis_arcana.network.skill.UnlockSkillNodeC2SPacket;
import ru.enetoriator.praxis_arcana.skill.SkillNode;
import ru.enetoriator.praxis_arcana.skill.SkillTreeManager;

import java.util.Map;

public class SkillTreeScreen extends Screen {

    private static final int TOP_BTN_HEIGHT = 18;
    private static final int TOP_BTN_TOP = 6;
    private static final int CENTER_BTN_SIZE = 18;
    private static final int SUMMARY_BTN_WIDTH = 96;

    private final SkillTreeViewport viewport = new SkillTreeViewport(AspectSidebarWidget.WIDTH);
    private final SkillTreeBackgroundRenderer backgroundRenderer = new SkillTreeBackgroundRenderer();
    private final SkillTreePathfinder pathfinder = new SkillTreePathfinder();
    private final SkillTreeConnectionRenderer connectionRenderer = new SkillTreeConnectionRenderer();
    private final SkillTreeNodeRenderer nodeRenderer = new SkillTreeNodeRenderer();
    private final AspectSidebarWidget aspectSidebar = new AspectSidebarWidget();
    private final SocketPopupOverlay socketPopup = new SocketPopupOverlay();
    private final SkillSummaryOverlay summaryOverlay = new SkillSummaryOverlay();

    private @Nullable SkillNode hoveredNode = null;

    public SkillTreeScreen() {
        super(Component.translatable("gui.praxis_arcana.skill_tree.title"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.viewport.updateBounds(this.width, this.height);

        PlayerArcanaData data = ClientArcanaCache.getCachedData();
        Map<Identifier, SkillNode> tree = ClientArcanaCache.getSkilltree();

        SkillNode activeSocketNode = this.socketPopup.resolveActiveSocket(tree, data);
        boolean overPopup = this.socketPopup.isPointerOver(
                this.font, this.viewport, this.minecraft, tree, data, mouseX, mouseY
        );
        boolean overTopButtons = isCenterButtonHovered(mouseX, mouseY) || isSummaryButtonHovered(mouseX, mouseY);

        this.hoveredNode = (this.summaryOverlay.isVisible() || overPopup || overTopButtons)
                ? null
                : this.nodeRenderer.findHoveredNode(this.viewport, tree, mouseX, mouseY);

        SkillTreePathfinder.PathPlan pathPlan = this.pathfinder.resolvePathPlan(this.hoveredNode, tree, data);

        // 1. Фон, звёзды, сетка и астролябия
        this.backgroundRenderer.render(graphics, this.viewport);

        // 2. Связи графа и узлы
        this.connectionRenderer.renderConnections(graphics, this.viewport, tree, data, this.hoveredNode, pathPlan);
        this.nodeRenderer.renderNodes(
                graphics,
                this.viewport,
                tree,
                data,
                this.hoveredNode,
                this.socketPopup.selectedNodeId(),
                pathPlan
        );
        this.connectionRenderer.renderUnlockEffects(graphics, this.font, this.viewport);

        // 3. Верхняя шапка экрана и кнопки
        renderTopHud(graphics, data, mouseX, mouseY);

        if (tree.isEmpty() && !this.summaryOverlay.isVisible()) {
            int centerTitleX = this.viewport.canvasLeft() + (this.width - this.viewport.canvasLeft()) / 2;
            graphics.centeredText(
                    this.font,
                    Component.translatable("gui.praxis_arcana.skill_tree.empty").withStyle(ChatFormatting.GRAY),
                    centerTitleX,
                    this.height / 2 - 4,
                    0xFF94A3B8
            );
        }

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        // 4. Модальные окна и тултипы поверх полотна
        if (this.summaryOverlay.isVisible()) {
            this.summaryOverlay.render(graphics, this.font, this.viewport, data, tree, mouseX, mouseY);
        } else if (activeSocketNode != null) {
            this.socketPopup.render(
                    graphics, this.font, this.viewport, this.minecraft, activeSocketNode, data, mouseX, mouseY
            );
        } else if (this.hoveredNode != null) {
            SkillTreeTooltipBuilder.renderNodeTooltip(
                    graphics, this.font, this.hoveredNode, data, tree, this.pathfinder, pathPlan, mouseX, mouseY
            );
        }

        // 5. Левая боковая панель аспектов поверх всего
        this.aspectSidebar.render(
                graphics,
                this.font,
                this.height,
                data,
                this.summaryOverlay.isVisible() ? null : this.hoveredNode,
                mouseX,
                mouseY
        );
    }

    private void renderTopHud(GuiGraphicsExtractor graphics, PlayerArcanaData data, int mouseX, int mouseY) {
        int centerTitleX = this.viewport.canvasLeft() + (this.width - this.viewport.canvasLeft()) / 2;
        if (centerTitleX + this.font.width(this.title) / 2 < centerButtonLeft() - 6) {
            graphics.centeredText(this.font, this.title, centerTitleX, 10, 0xFFE2E8F0);
        }

        // Кнопка центрирования камеры [+]
        int cLeft = centerButtonLeft();
        boolean cHovered = isCenterButtonHovered(mouseX, mouseY);
        graphics.fill(cLeft, TOP_BTN_TOP, cLeft + CENTER_BTN_SIZE, TOP_BTN_TOP + TOP_BTN_HEIGHT,
                cHovered ? 0xFF1E293B : 0xEE0F172A);
        graphics.outline(cLeft, TOP_BTN_TOP, CENTER_BTN_SIZE, TOP_BTN_HEIGHT,
                cHovered ? 0xFFFBBF24 : 0xFF475569);
        graphics.centeredText(
                this.font,
                "+",
                cLeft + CENTER_BTN_SIZE / 2,
                TOP_BTN_TOP + 5,
                cHovered ? 0xFFFDE047 : 0xFFCBD5E1
        );

        // Кнопка сводки характеристик
        int sLeft = summaryButtonLeft();
        boolean sOpen = this.summaryOverlay.isVisible();
        boolean sHovered = isSummaryButtonHovered(mouseX, mouseY);

        int bg = sOpen ? (sHovered ? 0xFF1A365D : 0xFF132A46) : (sHovered ? 0xFF1E293B : 0xEE0F172A);
        int border = sOpen ? 0xFF38BDF8 : (sHovered ? 0xFF7DD3FC : 0xFF475569);
        int textColor = sOpen ? 0xFF38BDF8 : (sHovered ? 0xFFFFFFFF : 0xFFCBD5E1);

        graphics.fill(sLeft, TOP_BTN_TOP, sLeft + SUMMARY_BTN_WIDTH, TOP_BTN_TOP + TOP_BTN_HEIGHT, bg);
        graphics.outline(sLeft, TOP_BTN_TOP, SUMMARY_BTN_WIDTH, TOP_BTN_HEIGHT, border);

        Component baseLabel = Component.translatable(
                sOpen ? "gui.praxis_arcana.summary.button_close" : "gui.praxis_arcana.summary.button_open"
        );
        Component fullLabel = sOpen
                ? Component.literal("◀ ").append(baseLabel)
                : Component.literal("✦ ").append(baseLabel).append(" (" + data.unlockedNodes().size() + ")");

        graphics.centeredText(
                this.font,
                fullLabel,
                sLeft + SUMMARY_BTN_WIDTH / 2,
                TOP_BTN_TOP + 5,
                textColor
        );
    }

    private int summaryButtonLeft() {
        return this.width - SUMMARY_BTN_WIDTH - 8;
    }

    private int centerButtonLeft() {
        return summaryButtonLeft() - CENTER_BTN_SIZE - 4;
    }

    private boolean isSummaryButtonHovered(double mouseX, double mouseY) {
        int left = summaryButtonLeft();
        return mouseX >= left && mouseX < left + SUMMARY_BTN_WIDTH
                && mouseY >= TOP_BTN_TOP && mouseY < TOP_BTN_TOP + TOP_BTN_HEIGHT;
    }

    private boolean isCenterButtonHovered(double mouseX, double mouseY) {
        int left = centerButtonLeft();
        return mouseX >= left && mouseX < left + CENTER_BTN_SIZE
                && mouseY >= TOP_BTN_TOP && mouseY < TOP_BTN_TOP + TOP_BTN_HEIGHT;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        PlayerArcanaData data = ClientArcanaCache.getCachedData();
        Map<Identifier, SkillNode> tree = ClientArcanaCache.getSkilltree();
        int button = event.button();

        // 1. Левая панель аспектов
        if (this.aspectSidebar.mouseClicked(event.x(), event.y(), button, this.height, data, this.hoveredNode)) {
            playClickSound();
            return true;
        }

        // 2. Верхние кнопки управления
        if (button == 0 && isCenterButtonHovered(event.x(), event.y())) {
            playClickSound();
            this.viewport.resetView();
            return true;
        }
        if (button == 0 && isSummaryButtonHovered(event.x(), event.y())) {
            playClickSound();
            this.summaryOverlay.toggle();
            this.socketPopup.close();
            return true;
        }

        // 3. Окно сводки
        if (this.summaryOverlay.mouseClicked(this.viewport, event.x(), event.y(), button)) {
            return true;
        }

        // 4. Всплывающее меню самоцветов
        if (this.socketPopup.mouseClicked(
                this.font, this.viewport, this.minecraft, tree, data, event.x(), event.y(), button
        )) {
            return true;
        }

        // 5. Взаимодействие с полотном графа
        if (event.x() >= this.viewport.canvasLeft()) {
            if (button == 0 || button == 1) {
                this.viewport.beginDrag(button);
                return true;
            }
        }

        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(@NonNull MouseButtonEvent event, double dragX, double dragY) {
        PlayerArcanaData data = ClientArcanaCache.getCachedData();
        if (this.aspectSidebar.mouseDragged(event.y(), event.button(), this.height, data, this.hoveredNode)) {
            return true;
        }
        if (this.viewport.isDragging(event.button())) {
            this.viewport.panBy(dragX, dragY);
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        int button = event.button();
        if (this.aspectSidebar.mouseReleased(button)) {
            return true;
        }

        if (this.viewport.isDragging(button)) {
            boolean wasDragged = this.viewport.endDrag();
            if (!wasDragged && this.hoveredNode != null) {
                handleNodeActivation(this.hoveredNode);
            }
            return true;
        }

        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        PlayerArcanaData data = ClientArcanaCache.getCachedData();
        if (this.aspectSidebar.mouseScrolled(mouseX, scrollY, this.height, data, this.hoveredNode)) {
            return true;
        }
        if (this.summaryOverlay.mouseScrolled(this.viewport, mouseX, scrollY)) {
            return true;
        }
        if (mouseX >= this.viewport.canvasLeft()) {
            this.viewport.zoomAt(mouseX, mouseY, scrollY);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private void handleNodeActivation(SkillNode node) {
        PlayerArcanaData data = ClientArcanaCache.getCachedData();

        if (node.nodeType() == SkillNode.NodeType.SOCKET && data.hasNode(node.id())) {
            playClickSound();
            this.socketPopup.open(node.id());
            return;
        }

        if (SkillTreeManager.canUnlock(data, node)) {
            playClickSound();
            this.connectionRenderer.spawnUnlockEffect(node, SkillTreeTooltipBuilder.formatNodeBonuses(node));
            ClientPlayNetworking.send(new UnlockSkillNodeC2SPacket(node.id()));
        }
    }

    private void playClickSound() {
        this.minecraft.getSoundManager().play(
                SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F)
        );
    }
}