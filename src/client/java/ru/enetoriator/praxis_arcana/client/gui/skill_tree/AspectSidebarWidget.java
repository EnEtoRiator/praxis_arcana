package ru.enetoriator.praxis_arcana.client.gui.skill_tree;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;
import ru.enetoriator.praxis_arcana.aspect.Aspect;
import ru.enetoriator.praxis_arcana.aspect.ModAspects;
import ru.enetoriator.praxis_arcana.attachment.PlayerArcanaData;
import ru.enetoriator.praxis_arcana.skill.SkillNode;

import java.util.ArrayList;
import java.util.List;

public final class AspectSidebarWidget {

    public static final int WIDTH = 122;
    private static final int HEADER_HEIGHT = 20;
    private static final int FILTER_BAR_HEIGHT = 16;
    private static final int LIST_TOP = HEADER_HEIGHT + FILTER_BAR_HEIGHT + 2;
    private static final int BOTTOM_MARGIN = 6;
    private static final int ROW_HEIGHT = 12;

    public enum FilterMode {
        ALL("gui.praxis_arcana.aspects.filter_all", "Все"),
        OWNED("gui.praxis_arcana.aspects.filter_owned", "Есть"),
        NEEDED("gui.praxis_arcana.aspects.filter_needed", "Нужно");

        final String translationKey;
        final String fallback;

        FilterMode(String translationKey, String fallback) {
            this.translationKey = translationKey;
            this.fallback = fallback;
        }
    }

    private FilterMode filterMode = FilterMode.ALL;
    private double scrollOffset = 0.0;
    private boolean draggingScrollbar = false;

    public void render(
            GuiGraphicsExtractor graphics,
            Font font,
            int screenHeight,
            PlayerArcanaData data,
            @Nullable SkillNode targetNode,
            int mouseX,
            int mouseY
    ) {
        graphics.fill(0, 0, WIDTH, screenHeight, 0xF80F172A);

        List<Aspect> visibleAspects = collectFilteredAspects(data, targetNode);
        int viewportTop = LIST_TOP;
        int viewportBottom = screenHeight - BOTTOM_MARGIN;
        int viewportHeight = Math.max(1, viewportBottom - viewportTop);
        int contentHeight = visibleAspects.size() * ROW_HEIGHT;
        double maxScroll = Math.max(0.0, contentHeight - viewportHeight);
        this.scrollOffset = Mth.clamp(this.scrollOffset, 0.0, maxScroll);

        for (int i = 0; i < visibleAspects.size(); i++) {
            Aspect aspect = visibleAspects.get(i);
            int rowY = (int) Math.round(viewportTop - this.scrollOffset) + i * ROW_HEIGHT;
            if (rowY + ROW_HEIGHT <= viewportTop) continue;
            if (rowY >= viewportBottom) break;

            int owned = data.getAspect(aspect);
            int required = targetNode != null ? targetNode.cost().getOrDefault(aspect, 0) : 0;

            if (required > 0) {
                int highlight = owned >= required ? 0x3322C55E : 0x33EF4444;
                graphics.fill(4, rowY - 1, WIDTH - 6, rowY + 10, highlight);
            }

            int swatchColor = 0xFF000000 | (aspect.color() & 0xFFFFFF);
            graphics.fill(8, rowY + 1, 14, rowY + 7, swatchColor);

            Component name = Component.translatable(aspect.translationKey());
            int nameColor = required > 0 ? 0xFFFFFFFF : (owned > 0 ? 0xFFCBD5E1 : 0xFF64748B);
            graphics.text(font, name, 18, rowY, nameColor);

            String countText = required > 0 ? (owned + "/" + required) : String.valueOf(owned);
            int countWidth = font.width(countText);
            int countColor = required > 0
                    ? (owned >= required ? 0xFF4ADE80 : 0xFFF87171)
                    : (owned > 0 ? 0xFFE2E8F0 : 0xFF475569);
            graphics.text(font, countText, WIDTH - 8 - countWidth, rowY, countColor);
        }

        // Верхняя и нижняя маски поверх прокрученного списка
        graphics.fill(0, 0, WIDTH - 1, viewportTop, 0xFF0F172A);
        graphics.fill(0, viewportBottom, WIDTH - 1, screenHeight, 0xFF0F172A);

        // Заголовок и счётчик открытых аспектов (X/55)
        int totalTypes = ModAspects.REGISTRY.size();
        int discoveredTypes = 0;
        for (Aspect a : ModAspects.REGISTRY) {
            if (data.getAspect(a) > 0) discoveredTypes++;
        }

        graphics.text(
                font,
                Component.translatable("gui.praxis_arcana.aspects.header").withStyle(ChatFormatting.GOLD),
                8,
                6,
                0xFFFBBF24
        );
        String counterStr = discoveredTypes + "/" + totalTypes;
        graphics.text(
                font,
                counterStr,
                WIDTH - 7 - font.width(counterStr),
                6,
                discoveredTypes > 0 ? 0xFF94A3B8 : 0xFF475569
        );

        // Вкладки фильтров: [Все] [Есть] [Нужно]
        renderFilterTabs(graphics, font, mouseX, mouseY);
        graphics.fill(5, viewportTop - 2, WIDTH - 5, viewportTop - 1, 0xFF1E293B);

        // Правая граница панели
        graphics.fill(WIDTH - 1, 0, WIDTH, screenHeight, 0xFF334155);

        // Полоса прокрутки
        if (maxScroll > 0.0) {
            int trackX = WIDTH - 4;
            graphics.fill(trackX, viewportTop, trackX + 2, viewportBottom, 0x44334155);

            int thumbHeight = Math.max(16, (int) Math.round((double) viewportHeight * viewportHeight / contentHeight));
            int thumbY = viewportTop + (int) Math.round((this.scrollOffset / maxScroll) * (viewportHeight - thumbHeight));
            boolean scrollHovered = this.draggingScrollbar
                    || (mouseX >= WIDTH - 7 && mouseX <= WIDTH - 1
                    && mouseY >= viewportTop && mouseY <= viewportBottom);

            graphics.fill(trackX, thumbY, trackX + 2, thumbY + thumbHeight, scrollHovered ? 0xFF38BDF8 : 0xFF64748B);
        }
    }

    private void renderFilterTabs(GuiGraphicsExtractor graphics, Font font, int mouseX, int mouseY) {
        FilterMode[] modes = FilterMode.values();
        int barLeft = 5;
        int barRight = WIDTH - 5;
        int tabGap = 2;
        int tabWidth = (barRight - barLeft - tabGap * (modes.length - 1)) / modes.length;
        int tabTop = HEADER_HEIGHT;
        int tabBottom = tabTop + FILTER_BAR_HEIGHT - 2;

        for (int i = 0; i < modes.length; i++) {
            FilterMode mode = modes[i];
            int left = barLeft + i * (tabWidth + tabGap);
            int right = (i == modes.length - 1) ? barRight : (left + tabWidth);
            boolean active = this.filterMode == mode;
            boolean hovered = mouseX >= left && mouseX < right && mouseY >= tabTop && mouseY < tabBottom;

            int bg = active ? 0xFF132A46 : (hovered ? 0xFF1E293B : 0xFF0B111E);
            int border = active ? 0xFF38BDF8 : (hovered ? 0xFF64748B : 0xFF1E293B);
            int textColor = active ? 0xFF38BDF8 : (hovered ? 0xFFFFFFFF : 0xFF94A3B8);

            graphics.fill(left, tabTop, right, tabBottom, bg);
            graphics.outline(left, tabTop, right - left, tabBottom - tabTop, border);

            Component label = Component.translatableWithFallback(mode.translationKey, mode.fallback);
            graphics.centeredText(font, label, left + (right - left) / 2, tabTop + 3, textColor);
        }
    }

    public boolean mouseClicked(
            double mouseX,
            double mouseY,
            int button,
            int screenHeight,
            PlayerArcanaData data,
            @Nullable SkillNode targetNode
    ) {
        if (mouseX >= WIDTH) return false;
        if (button != 0) return true;

        // 1. Клик по вкладкам фильтров
        FilterMode[] modes = FilterMode.values();
        int barLeft = 5;
        int barRight = WIDTH - 5;
        int tabGap = 2;
        int tabWidth = (barRight - barLeft - tabGap * (modes.length - 1)) / modes.length;
        int tabTop = HEADER_HEIGHT;
        int tabBottom = tabTop + FILTER_BAR_HEIGHT - 2;

        if (mouseY >= tabTop && mouseY < tabBottom) {
            for (int i = 0; i < modes.length; i++) {
                int left = barLeft + i * (tabWidth + tabGap);
                int right = (i == modes.length - 1) ? barRight : (left + tabWidth);
                if (mouseX >= left && mouseX < right) {
                    this.filterMode = modes[i];
                    this.scrollOffset = 0.0;
                    return true;
                }
            }
        }

        // 2. Клик по треку скроллбара
        if (mouseX >= WIDTH - 7
                && mouseY >= LIST_TOP
                && mouseY <= screenHeight - BOTTOM_MARGIN
                && getMaxScroll(screenHeight, data, targetNode) > 0.0) {
            this.draggingScrollbar = true;
            setScrollFromMouseY(mouseY, screenHeight, data, targetNode);
            return true;
        }

        return true;
    }

    public boolean mouseDragged(
            double mouseY,
            int button,
            int screenHeight,
            PlayerArcanaData data,
            @Nullable SkillNode targetNode
    ) {
        if (this.draggingScrollbar && button == 0) {
            setScrollFromMouseY(mouseY, screenHeight, data, targetNode);
            return true;
        }
        return false;
    }

    public boolean mouseReleased(int button) {
        if (button == 0 && this.draggingScrollbar) {
            this.draggingScrollbar = false;
            return true;
        }
        return false;
    }

    public boolean mouseScrolled(
            double mouseX,
            double scrollY,
            int screenHeight,
            PlayerArcanaData data,
            @Nullable SkillNode targetNode
    ) {
        if (mouseX >= WIDTH) return false;
        double maxScroll = getMaxScroll(screenHeight, data, targetNode);
        if (maxScroll > 0.0) {
            this.scrollOffset = Mth.clamp(this.scrollOffset - scrollY * (ROW_HEIGHT * 2.5), 0.0, maxScroll);
        }
        return true;
    }

    private List<Aspect> collectFilteredAspects(PlayerArcanaData data, @Nullable SkillNode targetNode) {
        List<Aspect> result = new ArrayList<>();
        for (Aspect aspect : ModAspects.REGISTRY) {
            switch (this.filterMode) {
                case ALL -> result.add(aspect);
                case OWNED -> {
                    if (data.getAspect(aspect) > 0) result.add(aspect);
                }
                case NEEDED -> {
                    if (targetNode != null && targetNode.cost().getOrDefault(aspect, 0) > 0) {
                        result.add(aspect);
                    }
                }
            }
        }
        return result;
    }

    private double getMaxScroll(int screenHeight, PlayerArcanaData data, @Nullable SkillNode targetNode) {
        int viewportHeight = Math.max(1, screenHeight - LIST_TOP - BOTTOM_MARGIN);
        int contentHeight = collectFilteredAspects(data, targetNode).size() * ROW_HEIGHT;
        return Math.max(0.0, contentHeight - viewportHeight);
    }

    private void setScrollFromMouseY(
            double mouseY,
            int screenHeight,
            PlayerArcanaData data,
            @Nullable SkillNode targetNode
    ) {
        double maxScroll = getMaxScroll(screenHeight, data, targetNode);
        if (maxScroll <= 0.0) {
            this.scrollOffset = 0.0;
            return;
        }
        int viewportTop = LIST_TOP;
        int viewportBottom = screenHeight - BOTTOM_MARGIN;
        int viewportHeight = Math.max(1, viewportBottom - viewportTop);
        int contentHeight = collectFilteredAspects(data, targetNode).size() * ROW_HEIGHT;
        int thumbHeight = Math.max(16, (int) Math.round((double) viewportHeight * viewportHeight / contentHeight));
        int travel = Math.max(1, viewportHeight - thumbHeight);

        double ratio = Mth.clamp((mouseY - viewportTop - thumbHeight / 2.0) / travel, 0.0, 1.0);
        this.scrollOffset = ratio * maxScroll;
    }
}