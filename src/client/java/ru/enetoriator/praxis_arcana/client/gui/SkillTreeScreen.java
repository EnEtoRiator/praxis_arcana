package ru.enetoriator.praxis_arcana.client.gui;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import ru.enetoriator.praxis_arcana.PraxisArcana;
import ru.enetoriator.praxis_arcana.aspect.Aspect;
import ru.enetoriator.praxis_arcana.aspect.ModAspects;
import ru.enetoriator.praxis_arcana.attachment.PlayerArcanaData;
import ru.enetoriator.praxis_arcana.client.ClientArcanaCache;
import ru.enetoriator.praxis_arcana.gem.GemData;
import ru.enetoriator.praxis_arcana.gem.GemDefinition;
import ru.enetoriator.praxis_arcana.gem.GemManager;
import ru.enetoriator.praxis_arcana.gem.GemTooltipHelper;
import ru.enetoriator.praxis_arcana.item.ArcanaGemItem;
import ru.enetoriator.praxis_arcana.modifier.ModModifiers;
import ru.enetoriator.praxis_arcana.modifier.ModifierHelper;
import ru.enetoriator.praxis_arcana.network.gem.SocketGemC2SPacket;
import ru.enetoriator.praxis_arcana.network.skill.UnlockSkillNodeC2SPacket;
import ru.enetoriator.praxis_arcana.skill.SkillAttributeHandler;
import ru.enetoriator.praxis_arcana.skill.SkillNode;
import ru.enetoriator.praxis_arcana.skill.SkillTreeManager;
import ru.enetoriator.praxis_arcana.skill.SocketResonance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import ru.enetoriator.praxis_arcana.modifier.ModifierAmount;
import ru.enetoriator.praxis_arcana.modifier.ModifierMode;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.*;

public class SkillTreeScreen extends Screen {

    private static final int MIN_POPUP_WIDTH = 168;
    private static final int POPUP_HEADER_HEIGHT = 18;
    private static final int POPUP_ROW_HEIGHT = 18;
    private static final int POPUP_ROW_GAP = 2;
    private static final int POPUP_PADDING = 4;

    private static final int SIDEBAR_WIDTH = 136;
    private static final int SIDEBAR_HEADER_HEIGHT = 38;
    private static final int SIDEBAR_BOTTOM_MARGIN = 6;
    private static final int SIDEBAR_ROW_HEIGHT = 14;

    private static final int SUMMARY_BTN_WIDTH = 98;
    private static final int SUMMARY_BTN_HEIGHT = 18;
    private static final int SUMMARY_ROW_HEIGHT = 15;
    private static final DecimalFormat STAT_FORMAT =
            new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.ROOT));

    private double panX = 0.0;
    private double panY = 0.0;
    private float zoom = 1.0f;

    private boolean dragging = false;
    private double dragDistance = 0.0;

    private @Nullable SkillNode hoveredNode = null;
    private @Nullable Identifier selectedSocketNodeId = null;

    private AspectFilter aspectFilter = AspectFilter.ALL;
    private SummaryFilter summaryFilter = SummaryFilter.ALL;
    private double sidebarScroll = 0.0;
    private boolean draggingSidebarScroll = false;

    private boolean showSummary = false;
    private final double[] summaryColumnScroll = new double[]{0.0, 0.0, 0.0};

    private static final Set<Identifier> MISSING_TEXTURES_LOGGED = new HashSet<>();

    public SkillTreeScreen() {
        super(Component.translatable("gui.praxis_arcana.skill_tree.title"));
    }

    private static final Set<String> KEYSTONE_MODIFIERS = Set.of(
            "arcane_swordsman",
            "divine_inquisitor",
            "void_channeler",
            "arcane_aegis"
    );

    private List<Component> formatNodeBonuses(SkillNode node) {
        List<Component> result = new ArrayList<>();

        // 1. Модификаторы из блока "modifiers" в JSON узла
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

        // 2. Прямые ванильные атрибуты из блока "attributes" (если используются в JSON)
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

    private void toggleSummary() {
        this.showSummary = !this.showSummary;
        this.selectedSocketNodeId = null;
        this.minecraft.getSoundManager().play(
                SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F)
        );
    }

    private int summaryButtonLeft() {
        return this.width - SUMMARY_BTN_WIDTH - 8;
    }

    private int summaryButtonTop() {
        return 6;
    }

    private boolean isSummaryButtonHovered(double mouseX, double mouseY) {
        int left = summaryButtonLeft();
        int top = summaryButtonTop();
        return mouseX >= left && mouseX < left + SUMMARY_BTN_WIDTH
                && mouseY >= top && mouseY < top + SUMMARY_BTN_HEIGHT;
    }

    private int canvasLeft() {
        return SIDEBAR_WIDTH;
    }

    private double canvasCenterX() {
        return canvasLeft() + (this.width - canvasLeft()) / 2.0 + this.panX;
    }

    private double canvasCenterY() {
        return this.height / 2.0 + this.panY;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private enum AspectFilter {
        ALL("gui.praxis_arcana.aspects.filter_all"),
        OWNED("gui.praxis_arcana.aspects.filter_owned"),
        NEEDED("gui.praxis_arcana.aspects.filter_needed");

        final String translationKey;

        AspectFilter(String translationKey) {
            this.translationKey = translationKey;
        }
    }

    private enum SummaryFilter {
        ALL("gui.praxis_arcana.summary.filter_all"),
        BUFFS("gui.praxis_arcana.summary.filter_buffs"),
        DEBUFFS("gui.praxis_arcana.summary.filter_debuffs");

        final String translationKey;

        SummaryFilter(String translationKey) {
            this.translationKey = translationKey;
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        updateCameraAnimation();
        // 1. Тёмный фон полотна
        renderCanvasBackdrop(graphics);
        renderManaMotes(graphics, Util.getMillis() / 1000.0);

        PlayerArcanaData data = ClientArcanaCache.getCachedData();
        Map<Identifier, SkillNode> tree = ClientArcanaCache.getSkilltree();

        // Проверяем, активна ли выбранная гем-нода
        SkillNode selectedSocketNode = this.selectedSocketNodeId != null ? tree.get(this.selectedSocketNodeId) : null;
        if (selectedSocketNode == null
                || selectedSocketNode.nodeType() != SkillNode.NodeType.SOCKET
                || !data.hasNode(selectedSocketNode.id())) {
            this.selectedSocketNodeId = null;
            selectedSocketNode = null;
        }

        List<SocketOption> socketOptions = selectedSocketNode != null
                ? collectSocketOptions(selectedSocketNode, data)
                : List.of();
        PopupBounds popupBounds = selectedSocketNode != null
                ? computePopupBounds(selectedSocketNode, socketOptions)
                : null;

        boolean pointerOverPopup = popupBounds != null && popupBounds.contains(mouseX, mouseY);
        boolean pointerOverSummaryBtn = isSummaryButtonHovered(mouseX, mouseY);
        this.hoveredNode = (this.showSummary || pointerOverPopup || pointerOverSummaryBtn)
                ? null
                : findHoveredNode(tree, mouseX, mouseY);

        // 2. Отрисовка связей и узлов графа


        // 2. Отрисовка фона, связей и узлов графа
        double timeSec = System.nanoTime() / 1_000_000_000.0;
        renderManaMotes(graphics, timeSec);
        renderAstrolabeRings(graphics, timeSec);
        renderConnections(graphics, tree, data);
        renderNodes(graphics, tree, data);
        renderUnlockEffects(graphics);

        // 3. Заголовок сверху (рисуем, если не пересекается с кнопкой сводки)
        int centerTitleX = canvasLeft() + (this.width - canvasLeft()) / 2;
        if (centerTitleX + this.font.width(this.title) / 2 < summaryButtonLeft() - 6) {
            graphics.centeredText(this.font, this.title, centerTitleX, 10, 0xFFE2E8F0);
        }

        if (tree.isEmpty() && !this.showSummary) {
            graphics.centeredText(
                    this.font,
                    Component.translatable("gui.praxis_arcana.skill_tree.empty").withStyle(ChatFormatting.GRAY),
                    centerTitleX,
                    this.height / 2 - 4,
                    0xFF94A3B8
            );
        }

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        // Кнопка сводки в правом верхнем углу
        renderSummaryButton(graphics, data, mouseX, mouseY);
        renderCenterButton(graphics, mouseX, mouseY);

        // Окно сводки ИЛИ попап/тултип узла
        if (this.showSummary) {
            renderSummaryOverlay(graphics, data, mouseX, mouseY);
        } else if (selectedSocketNode != null && popupBounds != null) {
            renderSocketPopup(graphics, selectedSocketNode, socketOptions, popupBounds, mouseX, mouseY);
        } else if (this.hoveredNode != null) {
            renderNodeTooltip(graphics, this.hoveredNode, data, mouseX, mouseY);
        }

        // Левая боковая панель аспектов поверх всего
        renderAspectSidebar(graphics, data, tree, this.showSummary ? null : this.hoveredNode, mouseX, mouseY);
    }

    private List<Aspect> collectFilteredAspects(
            PlayerArcanaData data,
            Map<Identifier, SkillNode> tree,
            @Nullable SkillNode targetNode
    ) {
        Set<Aspect> frontierAspects = new HashSet<>();
        if (this.aspectFilter == AspectFilter.NEEDED) {
            for (SkillNode node : tree.values()) {
                if (!data.hasNode(node.id()) && SkillTreeManager.canUnlock(data, node)) {
                    frontierAspects.addAll(node.cost().keySet());
                }
            }
        }

        List<Aspect> result = new ArrayList<>();
        for (Aspect aspect : ModAspects.REGISTRY) {
            int owned = data.getAspect(aspect);
            int required = targetNode != null ? targetNode.cost().getOrDefault(aspect, 0) : 0;

            boolean include = switch (this.aspectFilter) {
                case ALL -> true;
                case OWNED -> owned > 0 || required > 0;
                case NEEDED -> required > 0 || frontierAspects.contains(aspect);
            };
            if (include) {
                result.add(aspect);
            }
        }

        // Поднимаем наверх аспекты наведённого узла, затем те, что есть в наличии
        result.sort((a, b) -> {
            int reqA = targetNode != null && targetNode.cost().getOrDefault(a, 0) > 0 ? 1 : 0;
            int reqB = targetNode != null && targetNode.cost().getOrDefault(b, 0) > 0 ? 1 : 0;
            if (reqA != reqB) return Integer.compare(reqB, reqA);

            int ownA = data.getAspect(a) > 0 ? 1 : 0;
            int ownB = data.getAspect(b) > 0 ? 1 : 0;
            return Integer.compare(ownB, ownA);
        });
        return result;
    }

    private static int countNonZeroStats(Map<Identifier, ModifierHelper.StatTotals> stats) {
        int count = 0;
        for (Identifier modId : ModModifiers.REGISTRY.keySet()) {
            ModifierHelper.StatTotals t = stats.get(modId);
            if (t != null && (Math.abs(t.flat()) >= 1e-5 || Math.abs(t.percent()) >= 1e-6)) {
                count++;
            }
        }
        return count;
    }

    private void renderSummaryButton(GuiGraphicsExtractor graphics, PlayerArcanaData data, int mouseX, int mouseY) {
        int left = summaryButtonLeft();
        int top = summaryButtonTop();
        int right = left + SUMMARY_BTN_WIDTH;
        int bottom = top + SUMMARY_BTN_HEIGHT;
        boolean hovered = isSummaryButtonHovered(mouseX, mouseY);

        Map<Identifier, ModifierHelper.StatTotals> totalMap = mergeStatMaps(
                SkillAttributeHandler.collectNodeTotals(data),
                SkillAttributeHandler.collectGemTotals(data)
        );
        int activeCount = countNonZeroStats(totalMap);

        int bg;
        int border;
        int textColor;

        if (this.showSummary) {
            bg = hovered ? 0xFF1A365D : 0xFF132A46;
            border = 0xFF38BDF8;
            textColor = 0xFF38BDF8;
        } else if (hovered) {
            bg = 0xFF1E293B;
            border = 0xFF7DD3FC;
            textColor = 0xFFFFFFFF;
        } else {
            bg = 0xEE0F172A;
            border = 0xFF475569;
            textColor = 0xFFCBD5E1;
        }

        graphics.fill(left, top, right, bottom, bg);
        graphics.fill(left + 1, top + 1, right - 1, top + 2, hovered ? 0x33FFFFFF : 0x18FFFFFF);
        graphics.outline(left, top, SUMMARY_BTN_WIDTH, SUMMARY_BTN_HEIGHT, border);

        if (this.showSummary || hovered) {
            graphics.fill(left + 1, top + 2, left + 3, bottom - 2, this.showSummary ? 0xFFFBBF24 : 0xFF38BDF8);
        }

        Component rawLabel = Component.translatable(
                this.showSummary
                        ? "gui.praxis_arcana.summary.button_close"
                        : "gui.praxis_arcana.summary.button_open"
        );
        Component label = this.showSummary
                ? Component.literal("◀ ").append(rawLabel)
                : Component.literal("✦ ").append(rawLabel).append(" (" + activeCount + ")");

        graphics.centeredText(
                this.font,
                label,
                left + SUMMARY_BTN_WIDTH / 2 + 1,
                top + 5,
                textColor
        );
    }

    private static String formatStatTotals(ModifierHelper.@Nullable StatTotals totals) {
        if (totals == null) return "";
        double flat = totals.flat();
        double pct = totals.percent() * 100.0;
        if (Math.abs(flat) < 1e-5 && Math.abs(pct) < 1e-4) return "";

        StringBuilder sb = new StringBuilder();
        if (Math.abs(flat) >= 1e-5) {
            sb.append(flat > 0 ? "+" : "").append(STAT_FORMAT.format(flat));
        }
        if (Math.abs(pct) >= 1e-4) {
            if (!sb.isEmpty()) sb.append(" / ");
            sb.append(pct > 0 ? "+" : "").append(STAT_FORMAT.format(pct)).append("%");
        }
        return sb.toString();
    }

    private void renderSummaryOverlay(
            GuiGraphicsExtractor graphics,
            PlayerArcanaData data,
            int mouseX,
            int mouseY
    ) {
        int areaLeft = canvasLeft();
        graphics.fill(areaLeft, 25, this.width, this.height, 0xD8060913);

        int margin = 8;
        int panelLeft = areaLeft + margin;
        int panelRight = this.width - margin;
        int panelTop = 28;
        int panelBottom = this.height - margin;
        int panelWidth = panelRight - panelLeft;
        int panelHeight = panelBottom - panelTop;

        if (panelWidth < 110 || panelHeight < 64) return;

        // Двойная неоново-арканическая рамка окна
        graphics.fill(panelLeft, panelTop, panelRight, panelBottom, 0xFA0B111E);
        graphics.outline(panelLeft, panelTop, panelWidth, panelHeight, 0xFF38BDF8);
        graphics.outline(panelLeft + 1, panelTop + 1, panelWidth - 2, panelHeight - 2, 0x3338BDF8);

        int headerHeight = 20;
        graphics.fill(panelLeft + 2, panelTop + 2, panelRight - 2, panelTop + headerHeight, 0xFF131D31);
        graphics.fill(panelLeft + 2, panelTop + headerHeight, panelRight - 2, panelTop + headerHeight + 1, 0x8838BDF8);

        graphics.text(
                this.font,
                Component.literal("✦ ").append(Component.translatable("gui.praxis_arcana.summary.title"))
                        .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                panelLeft + 7,
                panelTop + 6,
                0xFF38BDF8
        );

        // Кнопка [×] справа в шапке окна
        boolean closeHovered = mouseX >= panelRight - 16 && mouseX <= panelRight - 2
                && mouseY >= panelTop + 2 && mouseY <= panelTop + headerHeight;
        graphics.text(
                this.font,
                "×",
                panelRight - 11,
                panelTop + 6,
                closeHovered ? 0xFFF87171 : 0xFF94A3B8
        );

        // Панель фильтр-вкладок (Все / Баффы / Дебаффы)
        int filterBarTop = panelTop + headerHeight + 1;
        int filterBarHeight = 18;
        graphics.fill(panelLeft + 2, filterBarTop, panelRight - 2, filterBarTop + filterBarHeight, 0xAA0F172A);
        graphics.fill(panelLeft + 2, filterBarTop + filterBarHeight, panelRight - 2, filterBarTop + filterBarHeight + 1, 0xFF1E293B);

        SummaryFilter[] sFilters = SummaryFilter.values();
        int tabX = panelLeft + 6;
        int tabY = filterBarTop + 3;
        int tabH = 13;
        for (SummaryFilter sf : sFilters) {
            Component sfComp = Component.translatable(sf.translationKey);
            int tabW = this.font.width(sfComp) + 12;
            boolean active = this.summaryFilter == sf;
            boolean hovered = mouseX >= tabX && mouseX < tabX + tabW && mouseY >= tabY && mouseY < tabY + tabH;

            int tabBg = active ? 0xFF1E3A5F : (hovered ? 0xFF1E293B : 0x660F172A);
            int tabBorder = active ? 0xFF38BDF8 : (hovered ? 0xFF64748B : 0xFF334155);
            int tabColor = active ? 0xFF38BDF8 : (hovered ? 0xFFFFFFFF : 0xFF94A3B8);

            graphics.fill(tabX, tabY, tabX + tabW, tabY + tabH, tabBg);
            graphics.outline(tabX, tabY, tabW, tabH, tabBorder);
            graphics.centeredText(this.font, sfComp, tabX + tabW / 2, tabY + 3, tabColor);

            tabX += tabW + 4;
        }

        // Собираем данные для трёх колонок
        Map<Identifier, ModifierHelper.StatTotals> skillMap = SkillAttributeHandler.collectNodeTotals(data);
        Map<Identifier, ModifierHelper.StatTotals> gemMap = SkillAttributeHandler.collectGemTotals(data);
        Map<Identifier, ModifierHelper.StatTotals> totalMap = mergeStatMaps(skillMap, gemMap);

        List<StatDisplayRow> skillRows = buildSortedRows(skillMap, this.summaryFilter);
        List<StatDisplayRow> gemRows = buildSortedRows(gemMap, this.summaryFilter);
        List<StatDisplayRow> totalRows = buildSortedRows(totalMap, this.summaryFilter);

        List<List<StatDisplayRow>> columnsData = List.of(skillRows, gemRows, totalRows);
        String[] colKeys = new String[]{
                "gui.praxis_arcana.summary.col_skills",
                "gui.praxis_arcana.summary.col_gems",
                "gui.praxis_arcana.summary.col_total"
        };
        int[] colAccentColors = new int[]{0xFFFBBF24, 0xFFC084FC, 0xFF4ADE80};

        int bodyTop = filterBarTop + filterBarHeight + 1;
        int bodyBottom = panelBottom - 2;
        int colHeaderHeight = 16;
        int listTop = bodyTop + colHeaderHeight + 2;
        int listBottom = bodyBottom - 3;
        int listHeight = Math.max(1, listBottom - listTop);
        int colWidth = (panelWidth - 4) / 3;

        StatDisplayRow hoveredRow = null;

        for (int col = 0; col < 3; col++) {
            int colLeft = panelLeft + 2 + col * colWidth;
            int colRight = (col == 2) ? (panelRight - 2) : (colLeft + colWidth);
            int innerWidth = colRight - colLeft;
            int accent = colAccentColors[col];

            if (col > 0) {
                graphics.fill(colLeft, bodyTop, colLeft + 1, bodyBottom, 0xFF334155);
            }

            List<StatDisplayRow> rows = columnsData.get(col);
            graphics.fill(colLeft + 1, bodyTop, colRight, bodyTop + colHeaderHeight, 0x88131D31);
            graphics.fill(colLeft + 4, bodyTop + colHeaderHeight, colRight - 4, bodyTop + colHeaderHeight + 1,
                    (accent & 0x00FFFFFF) | 0x66000000);

            Component colHeader = Component.translatable(colKeys[col])
                    .append(" (" + rows.size() + ")");
            String colTitleStr = this.font.plainSubstrByWidth(colHeader.getString(), Math.max(16, innerWidth - 6));
            graphics.centeredText(
                    this.font,
                    colTitleStr,
                    colLeft + innerWidth / 2,
                    bodyTop + 4,
                    accent
            );

            if (rows.isEmpty()) {
                String emptyStr = this.font.plainSubstrByWidth(
                        Component.translatable("gui.praxis_arcana.summary.empty").getString(),
                        Math.max(16, innerWidth - 6)
                );
                graphics.centeredText(
                        this.font,
                        Component.literal(emptyStr).withStyle(ChatFormatting.DARK_GRAY),
                        colLeft + innerWidth / 2,
                        listTop + 10,
                        0xFF64748B
                );
                continue;
            }

            int contentHeight = rows.size() * SUMMARY_ROW_HEIGHT;
            double maxScroll = Math.max(0.0, contentHeight - listHeight);
            this.summaryColumnScroll[col] = Mth.clamp(this.summaryColumnScroll[col], 0.0, maxScroll);

            int rowLeft = colLeft + 4;
            int rowRight = colRight - (maxScroll > 0.0 ? 7 : 4);

            for (int i = 0; i < rows.size(); i++) {
                int rowY = (int) Math.round(listTop - this.summaryColumnScroll[col]) + i * SUMMARY_ROW_HEIGHT;
                if (rowY + SUMMARY_ROW_HEIGHT <= listTop) continue;
                if (rowY >= listBottom) break;

                StatDisplayRow row = rows.get(i);
                boolean rowHovered = mouseX >= rowLeft && mouseX <= rowRight
                        && mouseY >= Math.max(listTop, rowY)
                        && mouseY < Math.min(listBottom, rowY + SUMMARY_ROW_HEIGHT);

                if (rowHovered) {
                    hoveredRow = row;
                    graphics.fill(rowLeft - 1, rowY, rowRight + 1, rowY + SUMMARY_ROW_HEIGHT - 1, 0x3838BDF8);
                    graphics.fill(rowLeft - 1, rowY, rowLeft + 1, rowY + SUMMARY_ROW_HEIGHT - 1, accent);
                } else if (i % 2 == 1) {
                    graphics.fill(rowLeft - 1, rowY, rowRight + 1, rowY + SUMMARY_ROW_HEIGHT - 1, 0x161E293B);
                }

                // Индикатор-точка типа стата
                int dotColor = row.positive ? 0xFF4ADE80 : 0xFFF87171;
                graphics.fill(rowLeft + 2, rowY + 5, rowLeft + 5, rowY + 8, dotColor);

                int valWidth = this.font.width(row.valueText);
                int maxNameWidth = Math.max(14, (rowRight - (rowLeft + 8)) - valWidth - 4);
                String trimmedName = this.font.plainSubstrByWidth(row.name.getString(), maxNameWidth);
                if (!trimmedName.equals(row.name.getString()) && trimmedName.length() > 2) {
                    trimmedName = trimmedName.substring(0, trimmedName.length() - 1) + "…";
                }

                graphics.text(this.font, trimmedName, rowLeft + 8, rowY + 3, rowHovered ? 0xFFFFFFFF : 0xFFCBD5E1);
                graphics.text(
                        this.font,
                        row.valueText,
                        rowRight - 2 - valWidth,
                        rowY + 3,
                        dotColor
                );
            }

            if (maxScroll > 0.0) {
                int trackX = colRight - 4;
                graphics.fill(trackX, listTop, trackX + 2, listBottom, 0x33334155);
                int thumbH = Math.max(12, (int) Math.round((double) listHeight * listHeight / contentHeight));
                int thumbY = listTop + (int) Math.round((this.summaryColumnScroll[col] / maxScroll) * (listHeight - thumbH));
                graphics.fill(trackX, thumbY, trackX + 2, thumbY + thumbH, 0xFF64748B);
            }
        }

        // Тултип-детализация источников при наведении на строку
        if (hoveredRow != null) {
            List<Component> breakdown = new ArrayList<>();
            breakdown.add(hoveredRow.name.copy().withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD));
            breakdown.add(Component.literal(hoveredRow.valueText)
                    .withStyle(hoveredRow.positive ? ChatFormatting.GREEN : ChatFormatting.RED));
            breakdown.add(Component.empty());

            String fromSkills = formatStatTotals(skillMap.get(hoveredRow.modId));
            String fromGems = formatStatTotals(gemMap.get(hoveredRow.modId));
            String fromTotal = formatStatTotals(totalMap.get(hoveredRow.modId));

            breakdown.add(Component.translatable("gui.praxis_arcana.summary.tip_skills",
                    fromSkills.isEmpty() ? "—" : fromSkills).withStyle(ChatFormatting.GOLD));
            breakdown.add(Component.translatable("gui.praxis_arcana.summary.tip_gems",
                    fromGems.isEmpty() ? "—" : fromGems).withStyle(ChatFormatting.LIGHT_PURPLE));
            breakdown.add(Component.translatable("gui.praxis_arcana.summary.tip_total",
                    fromTotal.isEmpty() ? "—" : fromTotal).withStyle(ChatFormatting.AQUA));

            graphics.setComponentTooltipForNextFrame(this.font, breakdown, mouseX, mouseY);
        }
    }

    private static Map<Identifier, ModifierHelper.StatTotals> mergeStatMaps(
            Map<Identifier, ModifierHelper.StatTotals> first,
            Map<Identifier, ModifierHelper.StatTotals> second
    ) {
        Map<Identifier, ModifierHelper.StatTotals> merged = new LinkedHashMap<>(first);
        for (Map.Entry<Identifier, ModifierHelper.StatTotals> entry : second.entrySet()) {
            merged.merge(
                    entry.getKey(),
                    entry.getValue(),
                    (a, b) -> new ModifierHelper.StatTotals(a.flat() + b.flat(), a.percent() + b.percent())
            );
        }
        return merged;
    }

    private List<StatDisplayRow> buildSortedRows(
            Map<Identifier, ModifierHelper.StatTotals> stats,
            SummaryFilter filter
    ) {
        List<StatDisplayRow> rows = new ArrayList<>();
        for (Identifier modId : ModModifiers.REGISTRY.keySet()) {
            ModifierHelper.StatTotals totals = stats.get(modId);
            String formatted = formatStatTotals(totals);
            if (totals == null || formatted.isEmpty()) continue;

            boolean positive = (totals.flat() + totals.percent()) >= 0.0;
            if (filter == SummaryFilter.BUFFS && !positive) continue;
            if (filter == SummaryFilter.DEBUFFS && positive) continue;

            Component name = Component.translatable("modifier." + modId.getNamespace() + "." + modId.getPath());
            rows.add(new StatDisplayRow(modId, name, formatted, positive));
        }
        return rows;
    }

    private record StatDisplayRow(Identifier modId, Component name, String valueText, boolean positive) {}

    private void renderCanvasBackdrop(GuiGraphicsExtractor graphics) {
        // Глубокий ночной фон + виньетка по краям
        graphics.fill(0, 0, this.width, this.height, 0xF5080B12);
        graphics.fill(canvasLeft(), 0, this.width, 28, 0x660F172A);
        graphics.fill(canvasLeft(), this.height - 24, this.width, this.height, 0x660F172A);

        // Координатная магическая сетка (двигается и масштабируется вместе с графом)
        double step = 64.0 * this.zoom;
        if (step >= 14.0) {
            double cx = canvasCenterX();
            double cy = canvasCenterY();

            double startX = cx - Math.ceil((cx - canvasLeft()) / step) * step;
            for (double gx = startX; gx < this.width; gx += step) {
                int ix = (int) Math.round(gx);
                if (ix <= canvasLeft()) continue;
                boolean isAxis = Math.abs(gx - cx) < 1.5;
                graphics.fill(ix, 0, ix + 1, this.height, isAxis ? 0x2638BDF8 : 0x1094A3B8);
            }

            double startY = cy - Math.ceil(cy / step) * step;
            for (double gy = startY; gy < this.height; gy += step) {
                int iy = (int) Math.round(gy);
                boolean isAxis = Math.abs(gy - cy) < 1.5;
                graphics.fill(canvasLeft(), iy, this.width, iy + 1, isAxis ? 0x2638BDF8 : 0x1094A3B8);
            }
        }
    }

    private void renderConnections(GuiGraphicsExtractor graphics, Map<Identifier, SkillNode> tree, PlayerArcanaData data) {
        double cx = canvasCenterX();
        double cy = canvasCenterY();
        Set<String> drawnPairs = new HashSet<>();
        double timeSec = (System.nanoTime() / 1_000_000L) / 1000.0;

        // Вычисляем маршрут до наведённого закрытого узла (если сводка закрыта)
        PathPlan activePath = this.showSummary ? null : resolvePathPlan(this.hoveredNode, tree, data);

        for (SkillNode node : tree.values()) {
            double x1 = cx + node.x() * this.zoom;
            double y1 = cy + node.y() * this.zoom;
            boolean unlockedA = data.hasNode(node.id());

            for (Identifier targetId : node.connections()) {
                SkillNode target = tree.get(targetId);
                if (target == null) continue;

                String pairKey = canonicalEdgeKey(node.id(), targetId);
                if (!drawnPairs.add(pairKey)) continue;

                double x2 = cx + target.x() * this.zoom;
                double y2 = cy + target.y() * this.zoom;
                boolean unlockedB = data.hasNode(targetId);

                boolean highlighted = this.hoveredNode != null
                        && (this.hoveredNode.id().equals(node.id()) || this.hoveredNode.id().equals(targetId));
                boolean inPath = activePath != null && activePath.reachable() && activePath.edgeKeys().contains(pairKey);

                double phaseSeed = (pairKey.hashCode() & 0xFFFF) * 0.01;

                int coreColor;
                int glowColor;
                double waveAmplitude;
                boolean animatePulse = false;
                boolean reversePulse = false;

                if (unlockedA && unlockedB) {
                    coreColor = highlighted ? 0xFF7DD3FC : 0xFF38BDF8;
                    glowColor = highlighted ? 0x5538BDF8 : 0x3838BDF8;
                    waveAmplitude = (highlighted ? 3.4 : 2.2) * this.zoom;
                } else if (unlockedA || unlockedB) {
                    boolean canUnlockTarget = unlockedA
                            ? SkillTreeManager.canUnlock(data, target)
                            : SkillTreeManager.canUnlock(data, node);
                    if (inPath) {
                        coreColor = 0xFFFBBF24;
                        glowColor = 0x44F59E0B;
                        waveAmplitude = 2.8 * this.zoom;
                        animatePulse = true;
                        reversePulse = unlockedB;
                    } else {
                        coreColor = canUnlockTarget ? 0xFF4ADE80 : 0xFF64748B;
                        glowColor = canUnlockTarget ? 0x3822C55E : 0x1E64748B;
                        waveAmplitude = (canUnlockTarget ? 2.8 : 1.0) * this.zoom;
                        animatePulse = canUnlockTarget;
                        reversePulse = unlockedB;
                    }
                } else if (inPath) {
                    // Подсветка закрытых звеньев маршрута до выбранного узла
                    coreColor = 0xFFFBBF24;
                    glowColor = 0x44F59E0B;
                    waveAmplitude = 2.6 * this.zoom;
                    animatePulse = true;
                } else {
                    coreColor = highlighted ? 0xFF475569 : 0xFF1E293B;
                    glowColor = 0x140F172A;
                    waveAmplitude = 0.0;
                }

                drawCurvedConduit(
                        graphics,
                        x1, y1, x2, y2,
                        coreColor, glowColor,
                        waveAmplitude, phaseSeed,
                        animatePulse, reversePulse,
                        timeSec
                );
            }
        }
    }

    private void drawCurvedConduit(
            GuiGraphicsExtractor graphics,
            double x1, double y1,
            double x2, double y2,
            int coreColor,
            int glowColor,
            double waveAmplitude,
            double phaseSeed,
            boolean animatePulse,
            boolean reversePulse,
            double timeSec
    ) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double dist = Math.hypot(dx, dy);
        if (dist < 1.0) return;

        double nx = -dy / dist;
        double ny = dx / dist;

        // Базовый изгиб + медленное покачивание контрольной точки
        double baseBend = Math.min(16.0 * this.zoom, dist * 0.11);
        double sway = waveAmplitude > 0.0
                ? Math.sin(timeSec * 1.7 + phaseSeed) * (waveAmplitude * 1.6)
                : 0.0;
        double ctrlX = (x1 + x2) * 0.5 + nx * (baseBend + sway);
        double ctrlY = (y1 + y2) * 0.5 + ny * (baseBend + sway);

        int steps = Math.max(16, (int) (dist / 1.8));
        double pulseT = (timeSec * 0.85) % 1.0;
        if (reversePulse) {
            pulseT = 1.0 - pulseT;
        }

        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            double inv = 1.0 - t;

            // Точка на квадратичной кривой Безье
            double bx = inv * inv * x1 + 2.0 * inv * t * ctrlX + t * t * x2;
            double by = inv * inv * y1 + 2.0 * inv * t * ctrlY + t * t * y2;

            // Гармоническая волна вдоль нити (sin(PI * t) фиксирует концы в центрах узлов)
            if (waveAmplitude > 0.0) {
                double envelope = Math.sin(Math.PI * t);
                double ripple = Math.sin(t * Math.PI * 3.0 - timeSec * 3.4 + phaseSeed) * waveAmplitude * envelope;
                bx += nx * ripple;
                by += ny * ripple;
            }

            int px = (int) Math.round(bx);
            int py = (int) Math.round(by);

            if (px < canvasLeft() || px > this.width || py < 0 || py > this.height) continue;

            // Внешнее свечение и ядро нити
            graphics.fill(px - 2, py - 2, px + 2, py + 2, glowColor);
            graphics.fill(px - 1, py - 1, px + 1, py + 1, coreColor);

            // Бегущая искра для доступных к изучению узлов
            if (animatePulse && Math.abs(t - pulseT) < 0.055) {
                graphics.fill(px - 2, py - 2, px + 3, py + 3, 0xDDBBF7D0);
            }
        }
    }

    private void renderNodes(GuiGraphicsExtractor graphics, Map<Identifier, SkillNode> tree, PlayerArcanaData data) {
        double cx = canvasCenterX();
        double cy = canvasCenterY();
        double pulse = 0.5 + 0.5 * Math.sin(Util.getMillis() / 260.0);

        for (SkillNode node : tree.values()) {
            int screenX = (int) Math.round(cx + node.x() * this.zoom);
            int screenY = (int) Math.round(cy + node.y() * this.zoom);
            int size = Math.max(12, Math.round(node.nodeType().getRenderSize() * this.zoom));
            int half = size / 2;

            if (screenX + half + 6 < canvasLeft()
                    || screenX - half - 6 > this.width
                    || screenY + half + 6 < 0
                    || screenY - half - 6 > this.height) {
                continue;
            }

            boolean unlocked = data.hasNode(node.id());
            boolean canUnlock = !unlocked && SkillTreeManager.canUnlock(data, node);
            boolean hovered = node == this.hoveredNode;

            renderNodeFrame(graphics, node, screenX, screenY, size, unlocked, canUnlock, hovered, pulse);
            renderNodeIcon(graphics, node, data, screenX, screenY, size);
        }
    }

    private void renderNodeFrame(
            GuiGraphicsExtractor graphics,
            SkillNode node,
            int centerX,
            int centerY,
            int size,
            boolean unlocked,
            boolean canUnlock,
            boolean hovered,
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
            fillColor = 0xFF172B46;
            outerBorder = (type == SkillNode.NodeType.LEGENDARY || type == SkillNode.NodeType.START)
                    ? 0xFFFDE047
                    : (0xFF000000 | rarityRgb);
            innerBorder = 0x99FBBF24;
            // Мягкий ореол вокруг изученного узла
            int auraAlpha = hovered ? 0x55 : 0x30;
            graphics.fill(left - 3, top - 3, left + size + 3, top + size + 3, (auraAlpha << 24) | rarityRgb);
        } else if (canUnlock) {
            fillColor = 0xFF162436;
            int glowAlpha = (int) (0x24 + pulse * 0x36);
            graphics.fill(left - 3, top - 3, left + size + 3, top + size + 3, (glowAlpha << 24) | 0x22C55E);
            outerBorder = hovered ? 0xFFFFFFFF : 0xFF4ADE80;
            innerBorder = (0x88 << 24) | rarityRgb;
        } else {
            fillColor = 0xFF0B111E;
            outerBorder = hovered ? 0xFF94A3B8 : ((0x77 << 24) | rarityRgb);
            innerBorder = 0x441E293B;
        }

        // Основная подложка и двойная рамка
        graphics.fill(left, top, left + size, top + size, fillColor);
        graphics.outline(left, top, size, size, outerBorder);
        if (size >= 18) {
            graphics.outline(left + 1, top + 1, size - 2, size - 2, innerBorder);
        }

        // Декоративные уголки / корона для редких, эпических, легендарных и гем-узлов
        if (type == SkillNode.NodeType.RARE || type == SkillNode.NodeType.EPIC
                || type == SkillNode.NodeType.LEGENDARY || type == SkillNode.NodeType.START) {
            int accent = unlocked || hovered ? 0xFFFDE047 : ((0xAA << 24) | rarityRgb);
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
        // Если это гем-нода со вставленным самоцветом — рендерим сам самоцвет
        if (node.nodeType() == SkillNode.NodeType.SOCKET) {
            ItemStack socketed = data.getSocketGem(node.id());
            if (!socketed.isEmpty()) {
                double gemSize = Math.max(5.0, nodeSize - 6.0 * this.zoom);
                drawScaledItem(graphics, socketed, centerX, centerY, gemSize);
                return;
            }
        }

        // Кастомная PNG-иконка любого разрешения (16x16 .. 256x256) масштабируется в размер узла
        if (node.iconTexture().isPresent()) {
            Identifier texId = node.iconTexture().get();
            if (this.minecraft != null && this.minecraft.getResourceManager().getResource(texId).isPresent()) {
                int iconSize = Math.max(6, nodeSize - 6);
                int iconX = centerX - iconSize / 2;
                int iconY = centerY - iconSize / 2;
                graphics.blit(
                        RenderPipelines.GUI_TEXTURED,
                        texId,
                        iconX, iconY,
                        0.0f, 0.0f,
                        iconSize, iconSize,
                        iconSize, iconSize
                );
                return;
            } else if (MISSING_TEXTURES_LOGGED.add(texId)) {
                PraxisArcana.LOGGER.warn("[SkillTreeScreen] Не найдена текстура иконки узла '{}': ожидается {}", node.id(), texId);
            }
        }

        // Стандартная предметная иконка узла — масштабируется на любом зуме без порога nodeSize >= 16
        double itemSize = Math.max(5.0, nodeSize - 6.0 * this.zoom);
        drawScaledItem(graphics, new ItemStack(node.icon()), centerX, centerY, itemSize);
    }

    private @Nullable SkillNode findHoveredNode(Map<Identifier, SkillNode> tree, int mouseX, int mouseY) {
        if (mouseX < canvasLeft()) return null;

        double cx = canvasCenterX();
        double cy = canvasCenterY();

        SkillNode best = null;
        for (SkillNode node : tree.values()) {
            int screenX = (int) Math.round(cx + node.x() * this.zoom);
            int screenY = (int) Math.round(cy + node.y() * this.zoom);
            int half = Math.max(7, Math.round(node.nodeType().getRenderSize() * this.zoom) / 2);

            if (mouseX >= screenX - half && mouseX <= screenX + half
                    && mouseY >= screenY - half && mouseY <= screenY + half) {
                best = node;
            }
        }
        return best;
    }

    private double getMaxSidebarScroll(int visibleCount) {
        int viewportHeight = Math.max(1, this.height - SIDEBAR_HEADER_HEIGHT - SIDEBAR_BOTTOM_MARGIN);
        int contentHeight = visibleCount * SIDEBAR_ROW_HEIGHT;
        return Math.max(0.0, contentHeight - viewportHeight);
    }

    private void setSidebarScrollFromMouseY(double mouseY, int visibleCount) {
        double maxScroll = getMaxSidebarScroll(visibleCount);
        if (maxScroll <= 0.0) {
            this.sidebarScroll = 0.0;
            return;
        }
        int viewportTop = SIDEBAR_HEADER_HEIGHT;
        int viewportBottom = this.height - SIDEBAR_BOTTOM_MARGIN;
        int viewportHeight = Math.max(1, viewportBottom - viewportTop);
        int contentHeight = visibleCount * SIDEBAR_ROW_HEIGHT;
        int thumbHeight = Math.max(16, (int) Math.round((double) viewportHeight * viewportHeight / contentHeight));
        int travel = Math.max(1, viewportHeight - thumbHeight);

        double ratio = Mth.clamp((mouseY - viewportTop - thumbHeight / 2.0) / travel, 0.0, 1.0);
        this.sidebarScroll = ratio * maxScroll;
    }

    private void renderAspectSidebar(
            GuiGraphicsExtractor graphics,
            PlayerArcanaData data,
            Map<Identifier, SkillNode> tree,
            @Nullable SkillNode targetNode,
            int mouseX,
            int mouseY
    ) {
        graphics.fill(0, 0, SIDEBAR_WIDTH, this.height, 0xFA0B111E);

        List<Aspect> visibleAspects = collectFilteredAspects(data, tree, targetNode);
        int viewportTop = SIDEBAR_HEADER_HEIGHT;
        int viewportBottom = this.height - SIDEBAR_BOTTOM_MARGIN;
        int viewportHeight = Math.max(1, viewportBottom - viewportTop);
        int contentHeight = visibleAspects.size() * SIDEBAR_ROW_HEIGHT;
        double maxScroll = Math.max(0.0, contentHeight - viewportHeight);
        this.sidebarScroll = Mth.clamp(this.sidebarScroll, 0.0, maxScroll);

        Aspect hoveredAspect = null;
        int rowLeft = 5;
        int rowRight = SIDEBAR_WIDTH - (maxScroll > 0.0 ? 8 : 5);

        if (visibleAspects.isEmpty()) {
            graphics.centeredText(
                    this.font,
                    Component.translatable("gui.praxis_arcana.aspects.empty").withStyle(ChatFormatting.DARK_GRAY),
                    SIDEBAR_WIDTH / 2,
                    viewportTop + 12,
                    0xFF64748B
            );
        }

        for (int i = 0; i < visibleAspects.size(); i++) {
            Aspect aspect = visibleAspects.get(i);
            int rowY = (int) Math.round(viewportTop - this.sidebarScroll) + i * SIDEBAR_ROW_HEIGHT;
            if (rowY + SIDEBAR_ROW_HEIGHT <= viewportTop) continue;
            if (rowY >= viewportBottom) break;

            int owned = data.getAspect(aspect);
            int required = targetNode != null ? targetNode.cost().getOrDefault(aspect, 0) : 0;
            boolean rowHovered = mouseX >= rowLeft && mouseX <= rowRight
                    && mouseY >= Math.max(viewportTop, rowY)
                    && mouseY < Math.min(viewportBottom, rowY + SIDEBAR_ROW_HEIGHT);

            if (rowHovered) {
                hoveredAspect = aspect;
            }

            // Фон строки и подсветка стоимости наведённого узла
            if (required > 0) {
                boolean enough = owned >= required;
                graphics.fill(rowLeft, rowY, rowRight, rowY + SIDEBAR_ROW_HEIGHT - 1, enough ? 0x2E22C55E : 0x2EEF4444);
                graphics.fill(rowLeft, rowY, rowLeft + 2, rowY + SIDEBAR_ROW_HEIGHT - 1, enough ? 0xFF4ADE80 : 0xFFF87171);

                // Полоска прогресса накопления внизу строки
                float ratio = Mth.clamp((float) owned / (float) required, 0.0f, 1.0f);
                int barW = Math.round((rowRight - rowLeft) * ratio);
                if (barW > 0) {
                    graphics.fill(rowLeft, rowY + SIDEBAR_ROW_HEIGHT - 2, rowLeft + barW, rowY + SIDEBAR_ROW_HEIGHT - 1,
                            enough ? 0xAA4ADE80 : 0xAAF87171);
                }
            } else if (rowHovered) {
                graphics.fill(rowLeft, rowY, rowRight, rowY + SIDEBAR_ROW_HEIGHT - 1, 0x3338BDF8);
            } else if (i % 2 == 1) {
                graphics.fill(rowLeft, rowY, rowRight, rowY + SIDEBAR_ROW_HEIGHT - 1, 0x141E293B);
            }

            // Многослойный кристаллический индикатор аспекта
            int rgb = aspect.color() & 0xFFFFFF;
            int sx = rowLeft + 4;
            int sy = rowY + 3;
            graphics.fill(sx - 1, sy - 1, sx + 7, sy + 7, 0xFF060913);
            graphics.fill(sx, sy, sx + 6, sy + 6, 0xFF000000 | rgb);
            graphics.fill(sx, sy, sx + 2, sy + 2, 0x55FFFFFF);

            String countText = required > 0 ? (owned + "/" + required) : String.valueOf(owned);
            int countWidth = this.font.width(countText);
            int countColor = required > 0
                    ? (owned >= required ? 0xFF4ADE80 : 0xFFF87171)
                    : (owned > 0 ? 0xFFE2E8F0 : 0xFF475569);

            Component name = Component.translatable(aspect.translationKey());
            int maxNameWidth = Math.max(16, (rowRight - (sx + 9)) - countWidth - 4);
            String trimmedName = this.font.plainSubstrByWidth(name.getString(), maxNameWidth);
            if (!trimmedName.equals(name.getString()) && trimmedName.length() > 2) {
                trimmedName = trimmedName.substring(0, trimmedName.length() - 1) + "…";
            }

            int nameColor = required > 0 ? 0xFFFFFFFF : (owned > 0 ? 0xFFCBD5E1 : 0xFF64748B);
            graphics.text(this.font, trimmedName, sx + 9, rowY + 2, nameColor);
            graphics.text(this.font, countText, rowRight - 3 - countWidth, rowY + 2, countColor);
        }

        // Шапка панели аспектов
        graphics.fill(0, 0, SIDEBAR_WIDTH - 1, viewportTop, 0xFF0F172A);
        graphics.fill(0, viewportBottom, SIDEBAR_WIDTH - 1, this.height, 0xFF0F172A);

        int unlockedAspectTypes = 0;
        for (Aspect a : ModAspects.REGISTRY) {
            if (data.getAspect(a) > 0) unlockedAspectTypes++;
        }

        graphics.text(
                this.font,
                Component.translatable("gui.praxis_arcana.aspects.header").withStyle(ChatFormatting.GOLD),
                7, 6, 0xFFFBBF24
        );
        String ratioBadge = unlockedAspectTypes + "/" + ModAspects.REGISTRY.size();
        graphics.text(
                this.font,
                ratioBadge,
                SIDEBAR_WIDTH - 7 - this.font.width(ratioBadge),
                6,
                0xFF64748B
        );

        // 3 кнопки-фильтра под заголовком
        AspectFilter[] filters = AspectFilter.values();
        int pillGap = 2;
        int pillAreaW = SIDEBAR_WIDTH - 12;
        int pillW = (pillAreaW - pillGap * (filters.length - 1)) / filters.length;
        int pillTop = 19;
        int pillHeight = 14;

        for (int i = 0; i < filters.length; i++) {
            AspectFilter f = filters[i];
            int px = 6 + i * (pillW + pillGap);
            boolean active = this.aspectFilter == f;
            boolean hovered = mouseX >= px && mouseX < px + pillW && mouseY >= pillTop && mouseY < pillTop + pillHeight;

            int pillBg = active ? 0xFF1E3A5F : (hovered ? 0xFF1E293B : 0xFF0B111E);
            int pillBorder = active ? 0xFF38BDF8 : (hovered ? 0xFF64748B : 0xFF1E293B);
            int pillText = active ? 0xFF38BDF8 : (hovered ? 0xFFE2E8F0 : 0xFF94A3B8);

            graphics.fill(px, pillTop, px + pillW, pillTop + pillHeight, pillBg);
            graphics.outline(px, pillTop, pillW, pillHeight, pillBorder);

            Component fLabel = Component.translatable(f.translationKey);
            graphics.centeredText(this.font, fLabel, px + pillW / 2, pillTop + 3, pillText);
        }

        graphics.fill(5, viewportTop - 2, SIDEBAR_WIDTH - 6, viewportTop - 1, 0x6638BDF8);
        graphics.fill(SIDEBAR_WIDTH - 1, 0, SIDEBAR_WIDTH, this.height, 0xFF334155);

        // Полоса прокрутки
        if (maxScroll > 0.0) {
            int trackX = SIDEBAR_WIDTH - 4;
            graphics.fill(trackX, viewportTop, trackX + 2, viewportBottom, 0x44334155);

            int thumbHeight = Math.max(16, (int) Math.round((double) viewportHeight * viewportHeight / contentHeight));
            int thumbY = viewportTop + (int) Math.round((this.sidebarScroll / maxScroll) * (viewportHeight - thumbHeight));
            boolean scrollHovered = this.draggingSidebarScroll
                    || (mouseX >= SIDEBAR_WIDTH - 7 && mouseX <= SIDEBAR_WIDTH - 1
                    && mouseY >= viewportTop && mouseY <= viewportBottom);

            graphics.fill(trackX, thumbY, trackX + 2, thumbY + thumbHeight, scrollHovered ? 0xFF38BDF8 : 0xFF64748B);
        }

        // Подробный тултип аспекта при наведении
        if (hoveredAspect != null) {
            final Aspect tipAspect = hoveredAspect;
            int owned = data.getAspect(tipAspect);
            int invested = 0;
            for (SkillNode node : tree.values()) {
                if (data.hasNode(node.id())) {
                    invested += node.cost().getOrDefault(tipAspect, 0);
                }
            }
            int required = targetNode != null ? targetNode.cost().getOrDefault(tipAspect, 0) : 0;

            List<Component> tip = new ArrayList<>();
            tip.add(Component.translatable(tipAspect.translationKey())
                    .withStyle(style -> style.withColor(tipAspect.color() & 0xFFFFFF).withBold(true)));
            tip.add(Component.translatable("gui.praxis_arcana.aspects.tip_owned", owned).withStyle(ChatFormatting.GRAY));
            if (invested > 0) {
                tip.add(Component.translatable("gui.praxis_arcana.aspects.tip_invested", invested)
                        .withStyle(ChatFormatting.AQUA));
            }
            if (required > 0) {
                tip.add(Component.translatable("gui.praxis_arcana.aspects.tip_required", owned, required)
                        .withStyle(owned >= required ? ChatFormatting.GREEN : ChatFormatting.RED));
            }
            graphics.setComponentTooltipForNextFrame(this.font, tip, mouseX, mouseY);
        }
    }

    private void renderNodeTooltip(GuiGraphicsExtractor graphics, SkillNode node, PlayerArcanaData data, int mouseX, int mouseY) {
        Map<Identifier, SkillNode> tree = ClientArcanaCache.getSkilltree();
        List<Component> lines = new ArrayList<>();

        lines.add(Component.translatable(node.titleKey()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        lines.add(Component.translatable("skill_type.praxis_arcana." + node.nodeType().getSerializedName())
                .withStyle(ChatFormatting.DARK_GRAY));
        lines.add(Component.translatable(node.descriptionKey()).withStyle(ChatFormatting.GRAY));

        // Точные цифры бонусов, которые даёт узел
        List<Component> bonuses = formatNodeBonuses(node);
        if (!bonuses.isEmpty()) {
            lines.add(Component.empty());
            lines.add(Component.translatable("gui.praxis_arcana.skill_tree.effects")
                    .withStyle(ChatFormatting.AQUA));
            lines.addAll(bonuses);
        }

        // Предупреждение, если узел относится к взаимоисключающим доктринам
        if (node.mutexGroup().isPresent()) {
            lines.add(Component.empty());
            lines.add(Component.translatable("gui.praxis_arcana.skill_tree.mutex_warning")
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

            if (isBlockedByMutex(node, tree, data)) {
                lines.add(Component.empty());
                lines.add(Component.translatable("gui.praxis_arcana.path.mutex_locked")
                        .withStyle(ChatFormatting.DARK_RED));
            } else if (SkillTreeManager.canUnlock(data, node)) {
                lines.add(Component.empty());
                lines.add(Component.translatable("gui.praxis_arcana.skill_tree.click_to_unlock")
                        .withStyle(ChatFormatting.GREEN));
            } else if (!isNodeReachable(node, data)) {
                appendPathCostToTooltip(lines, node, data, tree);
            }
        }

        graphics.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
    }

    private record UnlockFloatingText(
            double worldX,
            double worldY,
            long startMillis,
            List<Component> lines
    ) {}

    private final List<UnlockFloatingText> unlockFloatingTexts = new ArrayList<>();

    private void renderSocketPopup(
            GuiGraphicsExtractor graphics,
            SkillNode socketNode,
            List<SocketOption> options,
            PopupBounds bounds,
            int mouseX,
            int mouseY
    ) {
        graphics.fill(bounds.left, bounds.top, bounds.right, bounds.bottom, 0xFA0F172A);
        graphics.outline(bounds.left, bounds.top, bounds.width(), bounds.height(), 0xFF06B6D4);

        graphics.fill(bounds.left + 1, bounds.top + 1, bounds.right - 1, bounds.top + POPUP_HEADER_HEIGHT, 0xFF1E293B);
        graphics.fill(bounds.left + 1, bounds.top + POPUP_HEADER_HEIGHT, bounds.right - 1, bounds.top + POPUP_HEADER_HEIGHT + 1, 0x8806B6D4);

        graphics.text(
                this.font,
                Component.translatable("gui.praxis_arcana.socket.popup_title").withStyle(ChatFormatting.AQUA),
                bounds.left + 6,
                bounds.top + 5,
                0xFF38BDF8
        );

        boolean closeHovered = bounds.isCloseHovered(mouseX, mouseY);
        graphics.text(
                this.font,
                "×",
                bounds.right - 11,
                bounds.top + 5,
                closeHovered ? 0xFFF87171 : 0xFF94A3B8
        );

        if (options.isEmpty()) {
            graphics.text(
                    this.font,
                    Component.translatable("gui.praxis_arcana.socket.no_gems").withStyle(ChatFormatting.GRAY),
                    bounds.left + 6,
                    bounds.top + POPUP_HEADER_HEIGHT + 7,
                    0xFF94A3B8
            );
            return;
        }

        SocketOption hoveredOption = null;
        int rowLeft = bounds.left + POPUP_PADDING;
        int rowRight = bounds.right - POPUP_PADDING;
        int rowWidth = rowRight - rowLeft;
        int rowY = bounds.top + POPUP_HEADER_HEIGHT + 1 + POPUP_PADDING;

        for (int i = 0; i < options.size(); i++) {
            SocketOption option = options.get(i);
            boolean rowHovered = mouseX >= rowLeft && mouseX <= rowRight
                    && mouseY >= rowY && mouseY < rowY + POPUP_ROW_HEIGHT;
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

            graphics.fill(rowLeft, rowY, rowRight, rowY + POPUP_ROW_HEIGHT, rowBg);
            if (option.isExtract()) {
                graphics.outline(rowLeft, rowY, rowWidth, POPUP_ROW_HEIGHT, 0x88EF4444);
            } else if (option.resonates()) {
                graphics.outline(rowLeft, rowY, rowWidth, POPUP_ROW_HEIGHT, 0xFFFBBF24);
            }

            graphics.fakeItem(option.stack(), rowLeft + 2, rowY + 1);

            Component label = getOptionLabel(option);
            graphics.text(this.font, label, rowLeft + 21, rowY + 5, 0xFFF8FAFC);

            String badge = getOptionBadge(option);
            if (!badge.isEmpty()) {
                int bw = this.font.width(badge);
                int badgeColor = option.resonates() ? 0xFFFBBF24 : 0xFF94A3B8;
                graphics.text(this.font, badge, rowRight - 5 - bw, rowY + 5, badgeColor);
            }

            rowY += POPUP_ROW_HEIGHT;

            if (option.isExtract() && i + 1 < options.size()) {
                rowY += 2;
                graphics.fill(rowLeft + 2, rowY, rowRight - 2, rowY + 1, 0xFF334155);
                rowY += 3;
            } else if (i + 1 < options.size()) {
                rowY += POPUP_ROW_GAP;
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
            graphics.setComponentTooltipForNextFrame(this.font, preview, mouseX, mouseY);
        }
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

    private List<SocketOption> collectSocketOptions(SkillNode socketNode, PlayerArcanaData data) {
        List<SocketOption> list = new ArrayList<>();

        ItemStack existing = data.socketedGems().getOrDefault(socketNode.id(), ItemStack.EMPTY);
        if (!existing.isEmpty()) {
            list.add(new SocketOption(-1, existing, false, true));
        }

        if (this.minecraft.player != null) {
            Inventory inv = this.minecraft.player.getInventory();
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

    private PopupBounds computePopupBounds(SkillNode socketNode, List<SocketOption> options) {
        double cx = canvasCenterX();
        double cy = canvasCenterY();
        int screenX = (int) Math.round(cx + socketNode.x() * this.zoom);
        int screenY = (int) Math.round(cy + socketNode.y() * this.zoom);
        int half = Math.max(10, Math.round(socketNode.nodeType().getRenderSize() * this.zoom)) / 2;

        int headerNeeded = this.font.width(Component.translatable("gui.praxis_arcana.socket.popup_title")) + 24;
        int maxRowNeeded = MIN_POPUP_WIDTH;
        for (SocketOption opt : options) {
            int labelW = this.font.width(getOptionLabel(opt));
            String badge = getOptionBadge(opt);
            int badgeW = badge.isEmpty() ? 0 : this.font.width(badge) + 8;
            int total = POPUP_PADDING * 2 + 21 + labelW + badgeW + 6;
            if (total > maxRowNeeded) {
                maxRowNeeded = total;
            }
        }
        int maxAllowedWidth = Math.max(MIN_POPUP_WIDTH, this.width - canvasLeft() - 12);
        int popupWidth = Mth.clamp(Math.max(headerNeeded, maxRowNeeded), MIN_POPUP_WIDTH, maxAllowedWidth);

        int bodyHeight;
        if (options.isEmpty()) {
            bodyHeight = 22;
        } else {
            boolean hasExtractDivider = options.getFirst().isExtract() && options.size() > 1;
            bodyHeight = POPUP_PADDING * 2
                    + options.size() * POPUP_ROW_HEIGHT
                    + (options.size() - 1) * POPUP_ROW_GAP
                    + (hasExtractDivider ? 3 : 0);
        }
        int totalHeight = POPUP_HEADER_HEIGHT + 1 + bodyHeight;

        int left = Mth.clamp(screenX + half + 6, canvasLeft() + 4, Math.max(canvasLeft() + 4, this.width - popupWidth - 4));
        int top = Mth.clamp(screenY - 12, 4, Math.max(4, this.height - totalHeight - 4));
        return new PopupBounds(left, top, left + popupWidth, top + totalHeight);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        PlayerArcanaData data = ClientArcanaCache.getCachedData();
        Map<Identifier, SkillNode> tree = ClientArcanaCache.getSkilltree();
        int visibleAspectsCount = collectFilteredAspects(data, tree, this.showSummary ? null : this.hoveredNode).size();

        // 0. Клик ЛКМ по фильтр-вкладкам панели аспектов
        if (event.button() == 1 && event.x() >= 6 && event.x() < SIDEBAR_WIDTH - 6
                && event.y() >= 19 && event.y() < 33) {
            AspectFilter[] filters = AspectFilter.values();
            int pillGap = 2;
            int pillAreaW = SIDEBAR_WIDTH - 12;
            int pillW = (pillAreaW - pillGap * (filters.length - 1)) / filters.length;
            int idx = (int) ((event.x() - 6) / (pillW + pillGap));
            if (idx >= 0 && idx < filters.length && this.aspectFilter != filters[idx]) {
                this.aspectFilter = filters[idx];
                this.sidebarScroll = 0.0;
                this.minecraft.getSoundManager().play(
                        SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            }
            return true;
        }

        // 1. Клик ЛКМ по скроллбару левой панели аспектов
        if (event.button() == 1
                && event.x() >= SIDEBAR_WIDTH - 7 && event.x() <= SIDEBAR_WIDTH
                && event.y() >= SIDEBAR_HEADER_HEIGHT && event.y() <= this.height - SIDEBAR_BOTTOM_MARGIN
                && getMaxSidebarScroll(visibleAspectsCount) > 0.0) {
            this.draggingSidebarScroll = true;
            setSidebarScrollFromMouseY(event.y(), visibleAspectsCount);
            return true;
        }

        // 2. Клик ЛКМ по кнопке "Сводка"
        if (event.button() == 1 && isSummaryButtonHovered(event.x(), event.y())) {
            toggleSummary();
            return true;
        }

        if (event.button() == 1 && isCenterButtonHovered(event.x(), event.y())) {
            startCenterCamera();
            return true;
        }

        // 3. Обработка кликов внутри открытого окна сводки
        if (this.showSummary) {
            int panelLeft = canvasLeft() + 8;
            int panelRight = this.width - 8;
            int panelTop = 28;
            int panelBottom = this.height - 8;

            // Клик по вкладкам фильтра (Все / Баффы / Дебаффы)
            int tabX = panelLeft + 6;
            int tabY = panelTop + 24;
            int tabH = 13;
            if (event.button() == 1 && event.y() >= tabY && event.y() < tabY + tabH) {
                for (SummaryFilter sf : SummaryFilter.values()) {
                    Component sfComp = Component.translatable(sf.translationKey);
                    int tabW = this.font.width(sfComp) + 12;
                    if (event.x() >= tabX && event.x() < tabX + tabW) {
                        if (this.summaryFilter != sf) {
                            this.summaryFilter = sf;
                            this.summaryColumnScroll[0] = 0.0;
                            this.summaryColumnScroll[1] = 0.0;
                            this.summaryColumnScroll[2] = 0.0;
                            this.minecraft.getSoundManager().play(
                                    SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                        }
                        return true;
                    }
                    tabX += tabW + 4;
                }
            }

            boolean closeClicked = event.x() >= panelRight - 16 && event.x() <= panelRight - 2
                    && event.y() >= panelTop + 2 && event.y() <= panelTop + 20;
            boolean outsidePanel = event.x() >= canvasLeft()
                    && (event.x() < panelLeft || event.x() > panelRight
                    || event.y() < panelTop || event.y() > panelBottom);

            if (event.button() == 1 && (closeClicked || outsidePanel)) {
                toggleSummary();
            }
            return true;
        }

        // 3. Обработка клика (ЛКМ = 1 или ПКМ = 3) по открытому выпадающему меню самоцветов
        if (this.selectedSocketNodeId != null && (event.button() == 1 || event.button() == 3)) {
            SkillNode socketNode = tree.get(this.selectedSocketNodeId);
            if (socketNode != null) {
                List<SocketOption> options = collectSocketOptions(socketNode, data);
                PopupBounds bounds = computePopupBounds(socketNode, options);
                if (bounds.contains(event.x(), event.y())) {
                    if (bounds.isCloseHovered(event.x(), event.y())) {
                        this.selectedSocketNodeId = null;
                        return true;
                    }

                    int rowLeft = bounds.left + POPUP_PADDING;
                    int rowRight = bounds.right - POPUP_PADDING;
                    int rowY = bounds.top + POPUP_HEADER_HEIGHT + 1 + POPUP_PADDING;

                    for (int i = 0; i < options.size(); i++) {
                        SocketOption option = options.get(i);
                        if (event.x() >= rowLeft && event.x() <= rowRight
                                && event.y() >= rowY && event.y() < rowY + POPUP_ROW_HEIGHT) {
                            this.minecraft.getSoundManager().play(
                                    SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                            ClientPlayNetworking.send(new SocketGemC2SPacket(socketNode.id(), option.inventorySlot()));
                            this.selectedSocketNodeId = null;
                            return true;
                        }
                        rowY += POPUP_ROW_HEIGHT;
                        if (option.isExtract() && i + 1 < options.size()) {
                            rowY += 5;
                        } else if (i + 1 < options.size()) {
                            rowY += POPUP_ROW_GAP;
                        }
                    }
                    return true;
                }
            }
            this.selectedSocketNodeId = null;
        }

        // 4. Клик ЛКМ (button == 1) по узлу или перетаскивание полотна
        if (event.button() == 1 && event.x() >= canvasLeft()) {
            if (this.hoveredNode != null) {
                if (this.hoveredNode.nodeType() == SkillNode.NodeType.SOCKET && data.hasNode(this.hoveredNode.id())) {
                    this.minecraft.getSoundManager().play(
                            SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                    this.selectedSocketNodeId = this.hoveredNode.id();
                    return true;
                }

                if (SkillTreeManager.canUnlock(data, this.hoveredNode)) {
                    this.minecraft.getSoundManager().play(
                            SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                    ClientPlayNetworking.send(new UnlockSkillNodeC2SPacket(this.hoveredNode.id()));
                    spawnUnlockEffect(this.hoveredNode);
                }
                return true;
            }

            this.dragging = true;
            this.dragDistance = 0.0;
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(@NonNull MouseButtonEvent event, double dragX, double dragY) {
        if (this.draggingSidebarScroll && event.button() == 1) {
            int count = collectFilteredAspects(
                    ClientArcanaCache.getCachedData(),
                    ClientArcanaCache.getSkilltree(),
                    this.showSummary ? null : this.hoveredNode
            ).size();
            setSidebarScrollFromMouseY(event.y(), count);
            return true;
        }
        if (this.dragging && event.button() == 1) {
            this.centeringCamera = false; // Отменяем авто-возврат в центр, если игрок тянет полотно сам
            this.panX += dragX;
            this.panY += dragY;
            this.dragDistance += Math.hypot(dragX, dragY);
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == 1 && this.draggingSidebarScroll) {
            this.draggingSidebarScroll = false;
            return true;
        }
        if (event.button() == 1 && this.dragging) {
            this.dragging = false;
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseX < SIDEBAR_WIDTH) {
            int count = collectFilteredAspects(
                    ClientArcanaCache.getCachedData(),
                    ClientArcanaCache.getSkilltree(),
                    this.showSummary ? null : this.hoveredNode
            ).size();
            double maxScroll = getMaxSidebarScroll(count);
            if (maxScroll > 0.0) {
                this.sidebarScroll = Mth.clamp(
                        this.sidebarScroll - scrollY * (SIDEBAR_ROW_HEIGHT * 2.5),
                        0.0,
                        maxScroll
                );
            }
            return true;
        }
        if (this.showSummary && mouseX >= canvasLeft()) {
            int panelLeft = canvasLeft() + 8;
            int panelRight = this.width - 8;
            int panelWidth = panelRight - panelLeft;
            if (panelWidth > 0 && mouseX >= panelLeft && mouseX <= panelRight) {
                int colWidth = Math.max(1, (panelWidth - 2) / 3);
                int col = Mth.clamp((int) ((mouseX - (panelLeft + 1)) / colWidth), 0, 2);
                this.summaryColumnScroll[col] = Math.max(
                        0.0,
                        this.summaryColumnScroll[col] - scrollY * (SUMMARY_ROW_HEIGHT * 2.0)
                );
            }
            return true;
        }
        if (mouseX >= canvasLeft()) {
            this.centeringCamera = false; // Отменяем авто-возврат в центр, если игрок меняет масштаб
            float prevZoom = this.zoom;
            float nextZoom = Mth.clamp(prevZoom + (float) scrollY * 0.12f, 0.5f, 2.0f);
            if (nextZoom != prevZoom) {
                double ratio = nextZoom / prevZoom;
                double centerX = canvasLeft() + (this.width - canvasLeft()) / 2.0;
                double centerY = this.height / 2.0;
                this.panX = (this.panX - (mouseX - centerX)) * ratio + (mouseX - centerX);
                this.panY = (this.panY - (mouseY - centerY)) * ratio + (mouseY - centerY);
                this.zoom = nextZoom;
            }
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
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
                    && y >= this.top + 2 && y <= this.top + POPUP_HEADER_HEIGHT - 2;
        }
    }

    private static final int MOTE_COUNT = 44;
    private static final double MOTE_FIELD_W = 1400.0;
    private static final double MOTE_FIELD_H = 1000.0;

    private record ManaMote(
            double baseX,
            double baseY,
            double driftX,
            double driftY,
            double parallax,
            int size,
            int rgb,
            double phase
    ) {}

    private final List<ManaMote> manaMotes = createManaMotes();

    private static List<ManaMote> createManaMotes() {
        int[] palette = new int[]{
                0x5C8D3E, // Terra
                0xE85D2A, // Ignis
                0x2E8BC0, // Aqua
                0xFACC15, // Aer
                0xE2E8F0, // Ordo
                0xA855F7, // Praecantatio
                0x38BDF8  // Arcana cyan
        };
        Random rng = new Random(26032026L);
        List<ManaMote> list = new ArrayList<>(MOTE_COUNT);
        for (int i = 0; i < MOTE_COUNT; i++) {
            double bx = rng.nextDouble() * MOTE_FIELD_W;
            double by = rng.nextDouble() * MOTE_FIELD_H;
            double dx = (rng.nextDouble() - 0.5) * 9.0;
            double dy = -2.0 - rng.nextDouble() * 6.0; // Медленный восходящий дрейф
            double parallax = 0.18 + rng.nextDouble() * 0.27;
            int size = rng.nextDouble() > 0.72 ? 2 : 1;
            int rgb = palette[i % palette.length];
            double phase = rng.nextDouble() * Math.PI * 2.0;
            list.add(new ManaMote(bx, by, dx, dy, parallax, size, rgb, phase));
        }
        return List.copyOf(list);
    }

    private static double wrapMod(double value, double mod) {
        double r = value % mod;
        return r < 0.0 ? r + mod : r;
    }

    private void renderManaMotes(GuiGraphicsExtractor graphics, double timeSec) {
        int left = canvasLeft();
        int areaW = Math.max(1, this.width - left);
        double fieldW = Math.max(MOTE_FIELD_W, areaW + 80.0);
        double fieldH = Math.max(MOTE_FIELD_H, this.height + 80.0);

        for (ManaMote mote : this.manaMotes) {
            double sx = left + wrapMod(mote.baseX + this.panX * mote.parallax + timeSec * mote.driftX, fieldW) - 40.0;
            double sy = wrapMod(mote.baseY + this.panY * mote.parallax + timeSec * mote.driftY, fieldH) - 40.0;

            int px = (int) Math.round(sx);
            int py = (int) Math.round(sy);
            if (px < left || px >= this.width || py < 0 || py >= this.height) continue;

            double twinkle = 0.5 + 0.5 * Math.sin(timeSec * 2.1 + mote.phase);
            int alpha = 35 + (int) Math.round(twinkle * 95.0);
            int color = (alpha << 24) | mote.rgb;

            graphics.fill(px, py, px + mote.size, py + mote.size, color);
            if (mote.size > 1 && twinkle > 0.65) {
                int halo = ((alpha / 3) << 24) | mote.rgb;
                graphics.fill(px - 1, py, px + mote.size + 1, py + mote.size, halo);
                graphics.fill(px, py - 1, px + mote.size, py + mote.size + 1, halo);
            }
        }
    }

    private void renderAstrolabeRings(GuiGraphicsExtractor graphics, double timeSec) {
        double cx = canvasCenterX();
        double cy = canvasCenterY();
        int left = canvasLeft();

        // 6 лучей, разделяющих сектора древа
        double innerRay = 36.0 * this.zoom;
        double outerRay = 640.0 * this.zoom;
        for (int s = 0; s < 6; s++) {
            double angle = Math.toRadians(s * 60.0 + 30.0);
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            int raySteps = (int) ((outerRay - innerRay) / 6.0);
            for (int i = 0; i <= raySteps; i++) {
                double r = innerRay + i * 6.0;
                int px = (int) Math.round(cx + cos * r);
                int py = (int) Math.round(cy + sin * r);
                if (px < left || px >= this.width || py < 0 || py >= this.height) continue;
                graphics.fill(px, py, px + 1, py + 1, 0x1A38BDF8);
            }
        }

        // 4 концентрических кольца прогрессии
        double[] radii = new double[]{115.0, 245.0, 395.0, 560.0};
        double[] rotSpeeds = new double[]{0.08, -0.05, 0.035, -0.025};

        for (int ringIdx = 0; ringIdx < radii.length; ringIdx++) {
            double r = radii[ringIdx] * this.zoom;
            if (r < 12.0) continue;

            // Быстрая отсечка, если кольцо целиком за пределами экрана
            if (cx + r < left || cx - r > this.width || cy + r < 0 || cy - r > this.height) {
                continue;
            }

            int segments = Math.max(48, (int) (r * 0.85));
            double rotOffset = timeSec * rotSpeeds[ringIdx];
            int ringColor = (ringIdx == 0) ? 0x33FBBF24 : 0x2438BDF8;
            int tickColor = (ringIdx == 0) ? 0x66FBBF24 : 0x447DD3FC;

            for (int i = 0; i < segments; i++) {
                double a = rotOffset + (Math.PI * 2.0 * i) / segments;
                double cos = Math.cos(a);
                double sin = Math.sin(a);
                int px = (int) Math.round(cx + cos * r);
                int py = (int) Math.round(cy + sin * r);

                if (px < left || px >= this.width || py < 0 || py >= this.height) continue;

                // Каждая 12-я точка — крупная руническая засечка
                if (i % 12 == 0) {
                    graphics.fill(px - 1, py - 1, px + 2, py + 2, tickColor);
                } else {
                    graphics.fill(px, py, px + 1, py + 1, ringColor);
                }
            }
        }
    }

    private record UnlockShockwave(
            double worldX,
            double worldY,
            long startMillis,
            int primaryRgb,
            int secondaryRgb
    ) {}

    private record UnlockSpark(
            double worldX,
            double worldY,
            double vx,
            double vy,
            long startMillis,
            long durationMs,
            int rgb
    ) {}

    private final List<UnlockShockwave> unlockShockwaves = new ArrayList<>();
    private final List<UnlockSpark> unlockSparks = new ArrayList<>();

    private void spawnUnlockEffect(SkillNode node) {
        long now = Util.getMillis();
        List<Integer> colors = new ArrayList<>();
        for (Aspect aspect : node.cost().keySet()) {
            colors.add(aspect.color() & 0xFFFFFF);
        }
        if (colors.isEmpty()) {
            colors.add(0x38BDF8);
            colors.add(0xFBBF24);
        }

        int primary = colors.get(0);
        int secondary = colors.size() > 1 ? colors.get(1) : 0xFBBF24;
        this.unlockShockwaves.add(new UnlockShockwave(node.x(), node.y(), now, primary, secondary));

        Random rng = new Random(now ^ node.id().hashCode());
        int sparkCount = 14;
        for (int i = 0; i < sparkCount; i++) {
            double angle = (Math.PI * 2.0 * i) / sparkCount + (rng.nextDouble() - 0.5) * 0.35;
            double speed = 28.0 + rng.nextDouble() * 44.0;
            int color = colors.get(i % colors.size());
            long duration = 480L + rng.nextInt(240);
            this.unlockSparks.add(new UnlockSpark(
                    node.x(), node.y(),
                    Math.cos(angle) * speed,
                    Math.sin(angle) * speed,
                    now, duration, color
            ));
        }
        List<Component> gainedLines = formatNodeBonuses(node);
        if (!gainedLines.isEmpty()) {
            this.unlockFloatingTexts.add(new UnlockFloatingText(node.x(), node.y(), now, List.copyOf(gainedLines)));
        }
    }

    private void renderUnlockEffects(GuiGraphicsExtractor graphics) {
        if (this.unlockShockwaves.isEmpty() && this.unlockSparks.isEmpty()) return;

        long now = Util.getMillis();
        double cx = canvasCenterX();
        double cy = canvasCenterY();
        int left = canvasLeft();

        // 1. Расширяющиеся ударные волны
        Iterator<UnlockShockwave> waveIt = this.unlockShockwaves.iterator();
        while (waveIt.hasNext()) {
            UnlockShockwave wave = waveIt.next();
            double progress = (now - wave.startMillis) / 620.0;
            if (progress >= 1.0) {
                waveIt.remove();
                continue;
            }
            double eased = 1.0 - Math.pow(1.0 - progress, 3.0);
            double radius = (12.0 + eased * 48.0) * this.zoom;
            int alpha = (int) Math.round((1.0 - progress) * 210.0);
            int color = (alpha << 24) | wave.primaryRgb;
            int innerColor = ((alpha / 2) << 24) | wave.secondaryRgb;

            double sx = cx + wave.worldX * this.zoom;
            double sy = cy + wave.worldY * this.zoom;
            int points = Math.max(28, (int) (radius * 1.4));
            for (int i = 0; i < points; i++) {
                double a = (Math.PI * 2.0 * i) / points;
                int px = (int) Math.round(sx + Math.cos(a) * radius);
                int py = (int) Math.round(sy + Math.sin(a) * radius);
                if (px < left || px >= this.width || py < 0 || py >= this.height) continue;
                graphics.fill(px, py, px + 2, py + 2, color);
                if (i % 2 == 0) {
                    int ix = (int) Math.round(sx + Math.cos(a) * (radius * 0.72));
                    int iy = (int) Math.round(sy + Math.sin(a) * (radius * 0.72));
                    if (ix >= left && ix < this.width && iy >= 0 && iy < this.height) {
                        graphics.fill(ix, iy, ix + 1, iy + 1, innerColor);
                    }
                }
            }
        }

        // 2. Разлетающиеся искры аспектов
        Iterator<UnlockSpark> sparkIt = this.unlockSparks.iterator();
        while (sparkIt.hasNext()) {
            UnlockSpark spark = sparkIt.next();
            double progress = (now - spark.startMillis) / (double) spark.durationMs;
            if (progress >= 1.0) {
                sparkIt.remove();
                continue;
            }
            // Замедление полёта по квадратичной кривой
            double travelFactor = progress * (1.0 - 0.45 * progress);
            double wx = spark.worldX + spark.vx * travelFactor;
            double wy = spark.worldY + spark.vy * travelFactor;

            int px = (int) Math.round(cx + wx * this.zoom);
            int py = (int) Math.round(cy + wy * this.zoom);
            if (px < left || px >= this.width || py < 0 || py >= this.height) continue;

            int alpha = (int) Math.round((1.0 - progress) * 240.0);
            int color = (alpha << 24) | spark.rgb;
            int size = progress < 0.45 ? 2 : 1;
            graphics.fill(px, py, px + size, py + size, color);
        }

        // 3. Всплывающие цифры полученных характеристик при прокачке узла
        Iterator<UnlockFloatingText> textIt = this.unlockFloatingTexts.iterator();
        while (textIt.hasNext()) {
            UnlockFloatingText ft = textIt.next();
            double progress = (now - ft.startMillis) / 1450.0;
            if (progress >= 1.0) {
                textIt.remove();
                continue;
            }

            double rise = (16.0 + progress * 26.0) * this.zoom;
            int px = (int) Math.round(cx + ft.worldX * this.zoom);
            int basePy = (int) Math.round(cy + ft.worldY * this.zoom - rise);
            if (px < left || px > this.width) continue;

            // Альфа-канал не опускаем ниже 8, чтобы шрифт Minecraft не мигал в последнем кадре
            double fade = progress < 0.65 ? 1.0 : (1.0 - (progress - 0.65) / 0.35);
            int alpha = Math.max(8, (int) Math.round(fade * 255.0));
            int textColor = (alpha << 24) | 0x4ADE80;

            for (int i = 0; i < ft.lines.size(); i++) {
                int lineY = basePy - (ft.lines.size() - 1 - i) * 10;
                if (lineY < 24 || lineY > this.height - 8) continue;
                graphics.centeredText(this.font, ft.lines.get(i).getString(), px, lineY, textColor);
            }
        }
    }

    private record PathPlan(
            List<SkillNode> steps,
            Set<String> edgeKeys,
            Map<Aspect, Integer> totalCost,
            boolean reachable
    ) {}

    private @Nullable Identifier cachedPathTargetId = null;
    private int cachedUnlockedHash = 0;
    private @Nullable PathPlan cachedPathPlan = null;

    private static String canonicalEdgeKey(Identifier a, Identifier b) {
        String sa = a.toString();
        String sb = b.toString();
        return sa.compareTo(sb) < 0 ? sa + "|" + sb : sb + "|" + sa;
    }

    private @Nullable PathPlan resolvePathPlan(
            @Nullable SkillNode target,
            Map<Identifier, SkillNode> tree,
            PlayerArcanaData data
    ) {
        // Маршрут строим только для узлов, которые ещё не открыты, не заблокированы доктриной
        // и находятся минимум в 2 шагах от изученных узлов
        if (target == null
                || data.hasNode(target.id())
                || isBlockedByMutex(target, tree, data)
                || isNodeReachable(target, data)) {
            this.cachedPathTargetId = null;
            this.cachedPathPlan = null;
            return null;
        }

        int unlockedHash = data.unlockedNodes().hashCode();
        if (target.id().equals(this.cachedPathTargetId) && unlockedHash == this.cachedUnlockedHash) {
            return this.cachedPathPlan;
        }

        Map<Identifier, List<Identifier>> adj = new HashMap<>();
        for (SkillNode n : tree.values()) {
            adj.computeIfAbsent(n.id(), k -> new ArrayList<>());
            for (Identifier to : n.connections()) {
                if (tree.containsKey(to)) {
                    adj.get(n.id()).add(to);
                    adj.computeIfAbsent(to, k -> new ArrayList<>()).add(n.id());
                }
            }
        }

        Queue<Identifier> queue = new ArrayDeque<>();
        Map<Identifier, Identifier> parent = new HashMap<>();
        Set<Identifier> visited = new HashSet<>();

        for (SkillNode n : tree.values()) {
            if (data.hasNode(n.id())) {
                queue.add(n.id());
                visited.add(n.id());
            }
        }

        // Если ни один узел ещё не открыт, строим путь от стартовых узлов (START)
        if (queue.isEmpty()) {
            for (SkillNode n : tree.values()) {
                if (n.nodeType() == SkillNode.NodeType.START) {
                    queue.add(n.id());
                    visited.add(n.id());
                }
            }
        }

        boolean found = false;
        while (!queue.isEmpty()) {
            Identifier curr = queue.poll();
            if (curr.equals(target.id())) {
                found = true;
                break;
            }
            for (Identifier next : adj.getOrDefault(curr, List.of())) {
                SkillNode nextNode = tree.get(next);
                if (nextNode != null && !isBlockedByMutex(nextNode, tree, data) && visited.add(next)) {
                    parent.put(next, curr);
                    queue.add(next);
                }
            }
        }

        PathPlan plan;
        if (!found) {
            plan = new PathPlan(List.of(), Set.of(), Map.of(), false);
        } else {
            List<SkillNode> steps = new ArrayList<>();
            Set<String> edges = new HashSet<>();
            Map<Aspect, Integer> totalCost = new LinkedHashMap<>();

            Identifier stepId = target.id();
            while (stepId != null && !data.hasNode(stepId)) {
                SkillNode stepNode = tree.get(stepId);
                if (stepNode != null) {
                    steps.add(stepNode);
                    for (Map.Entry<Aspect, Integer> e : stepNode.cost().entrySet()) {
                        totalCost.merge(e.getKey(), e.getValue(), Integer::sum);
                    }
                }
                Identifier prevId = parent.get(stepId);
                if (prevId != null) {
                    edges.add(canonicalEdgeKey(prevId, stepId));
                }
                stepId = prevId;
            }
            Collections.reverse(steps);
            plan = new PathPlan(List.copyOf(steps), Set.copyOf(edges), Collections.unmodifiableMap(totalCost), true);
        }

        this.cachedPathTargetId = target.id();
        this.cachedUnlockedHash = unlockedHash;
        this.cachedPathPlan = plan;
        return plan;
    }

    private void appendPathCostToTooltip(
            List<Component> lines,
            SkillNode node,
            PlayerArcanaData data,
            Map<Identifier, SkillNode> tree
    ) {
        PathPlan plan = resolvePathPlan(node, tree, data);
        if (plan == null) return;

        lines.add(Component.empty());
        if (!plan.reachable()) {
            lines.add(Component.translatable("gui.praxis_arcana.path.unreachable")
                    .withStyle(ChatFormatting.DARK_RED));
            return;
        }

        lines.add(Component.translatable("gui.praxis_arcana.path.header", plan.steps().size())
                .withStyle(ChatFormatting.GOLD));
        for (Map.Entry<Aspect, Integer> entry : plan.totalCost().entrySet()) {
            Aspect aspect = entry.getKey();
            int totalReq = entry.getValue();
            int owned = data.getAspect(aspect);
            boolean enough = owned >= totalReq;

            Component line = Component.literal("  • ")
                    .withStyle(ChatFormatting.DARK_GRAY)
                    .append(Component.translatable(aspect.translationKey())
                            .withStyle(style -> style.withColor(aspect.color() & 0xFFFFFF)))
                    .append(Component.literal(": " + owned + "/" + totalReq)
                            .withStyle(enough ? ChatFormatting.GREEN : ChatFormatting.RED));
            lines.add(line);
        }
    }

    private static final int CENTER_BTN_SIZE = 18;

    private boolean centeringCamera = false;
    private double targetPanX = 0.0;
    private double targetPanY = 0.0;
    private double targetZoom = 1.0;
    private long lastCameraAnimMillis = 0L;

    private int centerButtonLeft() {
        return summaryButtonLeft() - CENTER_BTN_SIZE - 4;
    }

    private int centerButtonTop() {
        return summaryButtonTop();
    }

    private boolean isCenterButtonHovered(double mouseX, double mouseY) {
        int left = centerButtonLeft();
        int top = centerButtonTop();
        return mouseX >= left && mouseX < left + CENTER_BTN_SIZE
                && mouseY >= top && mouseY < top + CENTER_BTN_SIZE;
    }

    private boolean isCameraAwayFromOrigin() {
        return Math.hypot(this.panX, this.panY) > 3.0 || Math.abs(this.zoom - 1.0) > 0.03;
    }

    public void startCenterCamera() {
        this.centeringCamera = true;
        this.targetPanX = 0.0;
        this.targetPanY = 0.0;
        this.targetZoom = 1.0;
        this.lastCameraAnimMillis = Util.getMillis();
        if (this.minecraft != null) {
            this.minecraft.getSoundManager().play(
                    SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.15F));
        }
    }

    private void updateCameraAnimation() {
        if (!this.centeringCamera) return;

        long now = Util.getMillis();
        double dt = this.lastCameraAnimMillis > 0L
                ? Math.min(0.05, (now - this.lastCameraAnimMillis) / 1000.0)
                : 0.016;
        this.lastCameraAnimMillis = now;

        double alpha = 1.0 - Math.exp(-dt * 12.0);
        this.panX = Mth.lerp(alpha, this.panX, this.targetPanX);
        this.panY = Mth.lerp(alpha, this.panY, this.targetPanY);
        this.zoom = (float) Mth.lerp(alpha, this.zoom, this.targetZoom);

        if (Math.hypot(this.panX - this.targetPanX, this.panY - this.targetPanY) < 0.2
                && Math.abs(this.zoom - this.targetZoom) < 0.004) {
            this.panX = this.targetPanX;
            this.panY = this.targetPanY;
            this.zoom = (float) this.targetZoom;
            this.centeringCamera = false;
        }
    }

    private void renderCenterButton(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int left = centerButtonLeft();
        int top = centerButtonTop();
        int right = left + CENTER_BTN_SIZE;
        int bottom = top + CENTER_BTN_SIZE;
        boolean hovered = isCenterButtonHovered(mouseX, mouseY);
        boolean away = isCameraAwayFromOrigin();

        int bg = hovered ? 0xFF1E293B : 0xEE0F172A;
        int border = hovered ? 0xFF38BDF8 : (away ? 0xFFFBBF24 : 0xFF334155);
        int iconColor = hovered ? 0xFFFFFFFF : (away ? 0xFFFBBF24 : 0xFF64748B);

        graphics.fill(left, top, right, bottom, bg);
        graphics.outline(left, top, CENTER_BTN_SIZE, CENTER_BTN_SIZE, border);

        // Прицел/компас в центре кнопки
        int cx = left + CENTER_BTN_SIZE / 2;
        int cy = top + CENTER_BTN_SIZE / 2;
        graphics.fill(cx - 4, cy, cx + 5, cy + 1, iconColor);
        graphics.fill(cx, cy - 4, cx + 1, cy + 5, iconColor);
        graphics.fill(cx - 1, cy - 1, cx + 2, cy + 2, 0xFF0F172A);
        graphics.fill(cx, cy, cx + 1, cy + 1, iconColor);

        if (hovered) {
            graphics.setComponentTooltipForNextFrame(
                    this.font,
                    List.of(Component.translatable("gui.praxis_arcana.center_button.tooltip")
                            .withStyle(ChatFormatting.AQUA)),
                    mouseX,
                    mouseY
            );
        }
    }

    private void drawScaledItem(
            GuiGraphicsExtractor graphics,
            ItemStack stack,
            double centerX,
            double centerY,
            double targetSize
    ) {
        if (stack.isEmpty() || targetSize < 4.0) return;

        float scale = (float) (targetSize / 16.0);
        float drawX = (float) (centerX - targetSize * 0.5);
        float drawY = (float) (centerY - targetSize * 0.5);

        graphics.pose().pushMatrix();
        graphics.pose().translate(drawX, drawY);
        graphics.pose().scale(scale, scale);
        graphics.item(stack, 0, 0);
        graphics.pose().popMatrix();
    }

    private boolean isBlockedByMutex(SkillNode node, Map<Identifier, SkillNode> tree, PlayerArcanaData data) {
        if (node.mutexGroup().isEmpty()) return false;
        String targetGroup = node.mutexGroup().get();
        for (Identifier unlockedId : data.unlockedNodes()) {
            SkillNode unlocked = tree.get(unlockedId);
            if (unlocked != null && unlocked.mutexGroup().filter(targetGroup::equals).isPresent()) {
                return true;
            }
        }
        return false;
    }

    private boolean isNodeReachable(SkillNode node, PlayerArcanaData data) {
        if (node.nodeType() == SkillNode.NodeType.START) {
            return true;
        }
        for (Identifier neighborId : node.connections()) {
            if (data.hasNode(neighborId)) {
                return true;
            }
        }
        return false;
    }
}