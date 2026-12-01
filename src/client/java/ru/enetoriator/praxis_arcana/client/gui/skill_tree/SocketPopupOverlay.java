package ru.enetoriator.praxis_arcana.client.gui.skill_tree;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import ru.enetoriator.praxis_arcana.attachment.PlayerArcanaData;
import ru.enetoriator.praxis_arcana.gem.GemData;
import ru.enetoriator.praxis_arcana.gem.GemDefinition;
import ru.enetoriator.praxis_arcana.gem.GemManager;
import ru.enetoriator.praxis_arcana.gem.GemTooltipHelper;
import ru.enetoriator.praxis_arcana.item.ArcanaGemItem;
import ru.enetoriator.praxis_arcana.network.gem.SocketGemC2SPacket;
import ru.enetoriator.praxis_arcana.skill.SkillNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class SocketPopupOverlay {

    private static final int MIN_POPUP_WIDTH = 168;
    private static final int HEADER_HEIGHT = 18;
    private static final int ROW_HEIGHT = 18;
    private static final int ROW_GAP = 2;
    private static final int PADDING = 4;

    private @Nullable Identifier selectedNodeId = null;

    public @Nullable Identifier selectedNodeId() {
        return this.selectedNodeId;
    }

    public boolean isOpen() {
        return this.selectedNodeId != null;
    }

    public void open(Identifier nodeId) {
        this.selectedNodeId = nodeId;
    }

    public void close() {
        this.selectedNodeId = null;
    }

    public @Nullable SkillNode resolveActiveSocket(Map<Identifier, SkillNode> tree, PlayerArcanaData data) {
        if (this.selectedNodeId == null) return null;
        SkillNode node = tree.get(this.selectedNodeId);
        if (node == null || node.nodeType() != SkillNode.NodeType.SOCKET || !data.hasNode(node.id())) {
            this.selectedNodeId = null;
            return null;
        }
        return node;
    }

    public boolean isPointerOver(
            Font font,
            SkillTreeViewport viewport,
            Minecraft minecraft,
            Map<Identifier, SkillNode> tree,
            PlayerArcanaData data,
            int mouseX,
            int mouseY
    ) {
        SkillNode node = resolveActiveSocket(tree, data);
        if (node == null) return false;
        List<SocketOption> options = collectOptions(minecraft, node, data);
        PopupBounds bounds = computeBounds(font, viewport, node, options);
        return bounds.contains(mouseX, mouseY);
    }

    public void render(
            GuiGraphicsExtractor graphics,
            Font font,
            SkillTreeViewport viewport,
            Minecraft minecraft,
            SkillNode socketNode,
            PlayerArcanaData data,
            int mouseX,
            int mouseY
    ) {
        List<SocketOption> options = collectOptions(minecraft, socketNode, data);
        PopupBounds bounds = computeBounds(font, viewport, socketNode, options);

        graphics.fill(bounds.left, bounds.top, bounds.right, bounds.bottom, 0xFA0F172A);
        graphics.outline(bounds.left, bounds.top, bounds.width(), bounds.height(), 0xFF06B6D4);

        graphics.fill(bounds.left + 1, bounds.top + 1, bounds.right - 1, bounds.top + HEADER_HEIGHT, 0xFF1E293B);
        graphics.fill(bounds.left + 1, bounds.top + HEADER_HEIGHT, bounds.right - 1, bounds.top + HEADER_HEIGHT + 1, 0x8806B6D4);

        graphics.text(
                font,
                Component.translatable("gui.praxis_arcana.socket.popup_title").withStyle(ChatFormatting.AQUA),
                bounds.left + 6,
                bounds.top + 5,
                0xFF38BDF8
        );

        boolean closeHovered = bounds.isCloseHovered(mouseX, mouseY);
        graphics.text(
                font,
                "×",
                bounds.right - 11,
                bounds.top + 5,
                closeHovered ? 0xFFF87171 : 0xFF94A3B8
        );

        if (options.isEmpty()) {
            graphics.text(
                    font,
                    Component.translatable("gui.praxis_arcana.socket.no_gems").withStyle(ChatFormatting.GRAY),
                    bounds.left + 6,
                    bounds.top + HEADER_HEIGHT + 7,
                    0xFF94A3B8
            );
            return;
        }

        SocketOption hoveredOption = null;
        int rowLeft = bounds.left + PADDING;
        int rowRight = bounds.right - PADDING;
        int rowWidth = rowRight - rowLeft;
        int rowY = bounds.top + HEADER_HEIGHT + 1 + PADDING;

        for (int i = 0; i < options.size(); i++) {
            SocketOption option = options.get(i);
            boolean rowHovered = mouseX >= rowLeft && mouseX <= rowRight
                    && mouseY >= rowY && mouseY < rowY + ROW_HEIGHT;
            if (rowHovered) {
                hoveredOption = option;
            }

            int rowBg;
            if (option.isExtract()) {
                rowBg = rowHovered ? 0x66EF4444 : 0x33EF4444;
            } else if (option.resonates()) {
                rowBg = rowHovered ? 0x55F59E0B : 0x28F59E0B;
            } else {
                rowBg = rowHovered ? 0xFF334155 : 0xFF1E293B;
            }

            graphics.fill(rowLeft, rowY, rowRight, rowY + ROW_HEIGHT, rowBg);
            if (option.isExtract()) {
                graphics.outline(rowLeft, rowY, rowWidth, ROW_HEIGHT, 0x88EF4444);
            } else if (option.resonates()) {
                graphics.outline(rowLeft, rowY, rowWidth, ROW_HEIGHT, 0xFFFBBF24);
            }

            graphics.fakeItem(option.stack(), rowLeft + 2, rowY + 1);

            Component label = getOptionLabel(option);
            graphics.text(font, label, rowLeft + 21, rowY + 5, 0xFFF8FAFC);

            String badge = getOptionBadge(option);
            if (!badge.isEmpty()) {
                int bw = font.width(badge);
                int badgeColor = option.resonates() ? 0xFFFBBF24 : 0xFF94A3B8;
                graphics.text(font, badge, rowRight - 5 - bw, rowY + 5, badgeColor);
            }

            rowY += ROW_HEIGHT;

            if (option.isExtract() && i + 1 < options.size()) {
                rowY += 2;
                graphics.fill(rowLeft + 2, rowY, rowRight - 2, rowY + 1, 0xFF334155);
                rowY += 3;
            } else if (i + 1 < options.size()) {
                rowY += ROW_GAP;
            }
        }

        if (hoveredOption != null) {
            List<Component> preview = new ArrayList<>();
            preview.add(hoveredOption.stack().getHoverName());
            GemData gemData = ArcanaGemItem.getGemData(hoveredOption.stack());
            GemDefinition gemDef = GemManager.getGem(gemData.id());
            double resBonus = socketNode.getResonanceBonus(gemData.id());
            if (resBonus > 0.0) {
                int pct = (int) Math.round(resBonus * 100.0);
                preview.add(Component.translatable("gui.praxis_arcana.socket.resonance_active", pct)
                        .withStyle(ChatFormatting.GOLD));
            }
            preview.addAll(GemTooltipHelper.buildGemLore(gemData, gemDef, resBonus));
            graphics.setComponentTooltipForNextFrame(font, preview, mouseX, mouseY);
        }
    }

    public boolean mouseClicked(
            Font font,
            SkillTreeViewport viewport,
            Minecraft minecraft,
            Map<Identifier, SkillNode> tree,
            PlayerArcanaData data,
            double mouseX,
            double mouseY,
            int button
    ) {
        if (this.selectedNodeId == null) return false;
        if (button != 0 && button != 1) return false;

        SkillNode socketNode = resolveActiveSocket(tree, data);
        if (socketNode == null) {
            close();
            return false;
        }

        List<SocketOption> options = collectOptions(minecraft, socketNode, data);
        PopupBounds bounds = computeBounds(font, viewport, socketNode, options);

        if (bounds.contains(mouseX, mouseY)) {
            if (bounds.isCloseHovered(mouseX, mouseY)) {
                close();
                return true;
            }

            int rowLeft = bounds.left + PADDING;
            int rowRight = bounds.right - PADDING;
            int rowY = bounds.top + HEADER_HEIGHT + 1 + PADDING;

            for (int i = 0; i < options.size(); i++) {
                SocketOption option = options.get(i);
                if (mouseX >= rowLeft && mouseX <= rowRight
                        && mouseY >= rowY && mouseY < rowY + ROW_HEIGHT) {
                    minecraft.getSoundManager().play(
                            SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F)
                    );
                    ClientPlayNetworking.send(new SocketGemC2SPacket(socketNode.id(), option.inventorySlot()));
                    close();
                    return true;
                }
                rowY += ROW_HEIGHT;
                if (option.isExtract() && i + 1 < options.size()) {
                    rowY += 5;
                } else if (i + 1 < options.size()) {
                    rowY += ROW_GAP;
                }
            }
            return true;
        }

        close();
        return false;
    }

    private Component getOptionLabel(SocketOption option) {
        return option.isExtract()
                ? Component.translatable("gui.praxis_arcana.socket.extract").withStyle(ChatFormatting.RED)
                : option.stack().getHoverName();
    }

    private String getOptionBadge(SocketOption option) {
        if (option.isExtract()) return "";
        if (option.stack().getCount() > 1) return "x" + option.stack().getCount();
        if (option.resonates()) return "✦";
        return "";
    }

    private List<SocketOption> collectOptions(Minecraft minecraft, SkillNode socketNode, PlayerArcanaData data) {
        List<SocketOption> list = new ArrayList<>();

        ItemStack existing = data.socketedGems().getOrDefault(socketNode.id(), ItemStack.EMPTY);
        if (!existing.isEmpty()) {
            list.add(new SocketOption(-1, existing, false, true));
        }

        if (minecraft.player != null) {
            Inventory inv = minecraft.player.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack stack = inv.getItem(i);
                if (!stack.isEmpty() && stack.getItem() instanceof ArcanaGemItem) {
                    GemData gemData = ArcanaGemItem.getGemData(stack);
                    boolean resonates = socketNode.getResonanceBonus(gemData.id()) > 0.0;
                    list.add(new SocketOption(i, stack, resonates, false));
                }
            }
        }
        return list;
    }

    private PopupBounds computeBounds(
            Font font,
            SkillTreeViewport viewport,
            SkillNode socketNode,
            List<SocketOption> options
    ) {
        int screenX = viewport.worldToScreenX(socketNode.x());
        int screenY = viewport.worldToScreenY(socketNode.y());
        int half = Math.max(10, Math.round(socketNode.nodeType().getRenderSize() * viewport.zoom())) / 2;

        int headerNeeded = font.width(Component.translatable("gui.praxis_arcana.socket.popup_title")) + 24;
        int maxRowNeeded = MIN_POPUP_WIDTH;
        for (SocketOption opt : options) {
            int labelW = font.width(getOptionLabel(opt));
            String badge = getOptionBadge(opt);
            int badgeW = badge.isEmpty() ? 0 : font.width(badge) + 8;
            int total = PADDING * 2 + 21 + labelW + badgeW + 6;
            if (total > maxRowNeeded) {
                maxRowNeeded = total;
            }
        }
        int maxAllowedWidth = Math.max(MIN_POPUP_WIDTH, viewport.screenWidth() - viewport.canvasLeft() - 12);
        int popupWidth = Mth.clamp(Math.max(headerNeeded, maxRowNeeded), MIN_POPUP_WIDTH, maxAllowedWidth);

        int bodyHeight;
        if (options.isEmpty()) {
            bodyHeight = 22;
        } else {
            boolean hasExtractDivider = options.getFirst().isExtract() && options.size() > 1;
            bodyHeight = PADDING * 2
                    + options.size() * ROW_HEIGHT
                    + (options.size() - 1) * ROW_GAP
                    + (hasExtractDivider ? 3 : 0);
        }
        int totalHeight = HEADER_HEIGHT + 1 + bodyHeight;

        int left = Mth.clamp(
                screenX + half + 6,
                viewport.canvasLeft() + 4,
                Math.max(viewport.canvasLeft() + 4, viewport.screenWidth() - popupWidth - 4)
        );
        int top = Mth.clamp(screenY - 12, 4, Math.max(4, viewport.screenHeight() - totalHeight - 4));
        return new PopupBounds(left, top, left + popupWidth, top + totalHeight);
    }

    private record SocketOption(int inventorySlot, ItemStack stack, boolean resonates, boolean isExtract) {}

    private record PopupBounds(int left, int top, int right, int bottom) {
        int width() {
            return this.right - this.left;
        }

        int height() {
            return this.bottom - this.top;
        }

        boolean contains(double x, double y) {
            return x >= this.left && x <= this.right && y >= this.top && y <= this.bottom;
        }

        boolean isCloseHovered(double x, double y) {
            return x >= this.right - 15 && x <= this.right - 2
                    && y >= this.top + 2 && y <= this.top + HEADER_HEIGHT - 2;
        }
    }
}