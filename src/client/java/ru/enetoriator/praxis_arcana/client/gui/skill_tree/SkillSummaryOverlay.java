package ru.enetoriator.praxis_arcana.client.gui.skill_tree;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import ru.enetoriator.praxis_arcana.attachment.PlayerArcanaData;
import ru.enetoriator.praxis_arcana.modifier.ModModifiers;
import ru.enetoriator.praxis_arcana.modifier.ModifierHelper;
import ru.enetoriator.praxis_arcana.skill.SkillAttributeHandler;
import ru.enetoriator.praxis_arcana.skill.SkillNode;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class SkillSummaryOverlay {

    private static final int ROW_HEIGHT = 14;
    private static final DecimalFormat STAT_FORMAT =
            new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.ROOT));

    private boolean visible = false;
    private final double[] columnScroll = new double[]{0.0, 0.0, 0.0};

    public boolean isVisible() {
        return this.visible;
    }

    public void toggle() {
        this.visible = !this.visible;
    }

    public void close() {
        this.visible = false;
    }

    public void render(
            GuiGraphicsExtractor graphics,
            Font font,
            SkillTreeViewport viewport,
            PlayerArcanaData data,
            Map<Identifier, SkillNode> tree,
            int mouseX,
            int mouseY
    ) {
        if (!this.visible) return;

        int areaLeft = viewport.canvasLeft();
        int width = viewport.screenWidth();
        int height = viewport.screenHeight();

        graphics.fill(areaLeft, 25, width, height, 0xCC060913);

        int margin = 6;
        int panelLeft = areaLeft + margin;
        int panelRight = width - margin;
        int panelTop = 28;
        int panelBottom = height - margin;
        int panelWidth = panelRight - panelLeft;
        int panelHeight = panelBottom - panelTop;

        if (panelWidth < 90 || panelHeight < 50) return;

        graphics.fill(panelLeft, panelTop, panelRight, panelBottom, 0xFA0F172A);
        graphics.outline(panelLeft, panelTop, panelWidth, panelHeight, 0xFF38BDF8);

        int headerHeight = 18;
        graphics.fill(panelLeft + 1, panelTop + 1, panelRight - 1, panelTop + headerHeight, 0xFF1E293B);
        graphics.fill(panelLeft + 1, panelTop + headerHeight, panelRight - 1, panelTop + headerHeight + 1, 0x8838BDF8);

        graphics.text(
                font,
                Component.translatable("gui.praxis_arcana.summary.title").withStyle(ChatFormatting.AQUA),
                panelLeft + 6,
                panelTop + 5,
                0xFF38BDF8
        );

        boolean closeHovered = mouseX >= panelRight - 15 && mouseX <= panelRight - 2
                && mouseY >= panelTop + 2 && mouseY <= panelTop + headerHeight - 2;
        graphics.text(
                font,
                "×",
                panelRight - 11,
                panelTop + 5,
                closeHovered ? 0xFFF87171 : 0xFF94A3B8
        );

        Map<Identifier, ModifierHelper.StatTotals> skillMap = SkillAttributeHandler.collectNodeTotals(data, tree);
        Map<Identifier, ModifierHelper.StatTotals> gemMap = SkillAttributeHandler.collectGemTotals(data, tree);
        Map<Identifier, ModifierHelper.StatTotals> totalMap = mergeStatMaps(skillMap, gemMap);

        List<List<StatDisplayRow>> columnsData = List.of(
                buildSortedRows(skillMap),
                buildSortedRows(gemMap),
                buildSortedRows(totalMap)
        );
        Component[] columnTitles = new Component[]{
                Component.translatable("gui.praxis_arcana.summary.col_skills").withStyle(ChatFormatting.GOLD),
                Component.translatable("gui.praxis_arcana.summary.col_gems").withStyle(ChatFormatting.LIGHT_PURPLE),
                Component.translatable("gui.praxis_arcana.summary.col_total").withStyle(ChatFormatting.GREEN)
        };

        int bodyTop = panelTop + headerHeight + 1;
        int bodyBottom = panelBottom - 2;
        int colHeaderHeight = 15;
        int listTop = bodyTop + colHeaderHeight + 2;
        int listBottom = bodyBottom - 3;
        int listHeight = Math.max(1, listBottom - listTop);
        int colWidth = (panelWidth - 2) / 3;

        List<Component> hoveredTooltip = null;

        for (int col = 0; col < 3; col++) {
            int colLeft = panelLeft + 1 + col * colWidth;
            int colRight = (col == 2) ? (panelRight - 1) : (colLeft + colWidth);
            int innerWidth = colRight - colLeft;

            if (col > 0) {
                graphics.fill(colLeft, bodyTop, colLeft + 1, bodyBottom, 0xFF334155);
            }

            graphics.fill(colLeft + 1, bodyTop, colRight, bodyTop + colHeaderHeight, 0x661E293B);
            String colTitleStr = font.plainSubstrByWidth(columnTitles[col].getString(), Math.max(16, innerWidth - 4));
            graphics.centeredText(
                    font,
                    Component.literal(colTitleStr).withStyle(columnTitles[col].getStyle()),
                    colLeft + innerWidth / 2,
                    bodyTop + 4,
                    0xFFF8FAFC
            );
            graphics.fill(colLeft + 3, bodyTop + colHeaderHeight, colRight - 3, bodyTop + colHeaderHeight + 1, 0xFF1E293B);

            List<StatDisplayRow> rows = columnsData.get(col);
            if (rows.isEmpty()) {
                String emptyStr = font.plainSubstrByWidth(
                        Component.translatable("gui.praxis_arcana.summary.empty").getString(),
                        Math.max(16, innerWidth - 4)
                );
                graphics.centeredText(
                        font,
                        Component.literal(emptyStr).withStyle(ChatFormatting.DARK_GRAY),
                        colLeft + innerWidth / 2,
                        listTop + 8,
                        0xFF64748B
                );
                continue;
            }

            int contentHeight = rows.size() * ROW_HEIGHT;
            double maxScroll = Math.max(0.0, contentHeight - listHeight);
            this.columnScroll[col] = Mth.clamp(this.columnScroll[col], 0.0, maxScroll);

            int rowLeft = colLeft + 4;
            int rowRight = colRight - (maxScroll > 0.0 ? 7 : 4);

            for (int i = 0; i < rows.size(); i++) {
                int rowY = (int) Math.round(listTop - this.columnScroll[col]) + i * ROW_HEIGHT;
                if (rowY + ROW_HEIGHT <= listTop) continue;
                if (rowY >= listBottom) break;

                StatDisplayRow row = rows.get(i);
                boolean rowHovered = mouseX >= rowLeft && mouseX <= rowRight
                        && mouseY >= Math.max(listTop, rowY)
                        && mouseY < Math.min(listBottom, rowY + ROW_HEIGHT);

                if (rowHovered) {
                    graphics.fill(rowLeft - 2, rowY - 1, rowRight + 2, rowY + 11, 0x4438BDF8);
                    hoveredTooltip = List.of(
                            row.name.copy().withStyle(ChatFormatting.WHITE),
                            Component.literal(row.valueText).withStyle(row.positive ? ChatFormatting.GREEN : ChatFormatting.RED)
                    );
                }

                int valWidth = font.width(row.valueText);
                int maxNameWidth = Math.max(14, (rowRight - rowLeft) - valWidth - 4);
                String trimmedName = font.plainSubstrByWidth(row.name.getString(), maxNameWidth);
                if (!trimmedName.equals(row.name.getString()) && trimmedName.length() > 2) {
                    trimmedName = trimmedName.substring(0, trimmedName.length() - 1) + "…";
                }

                graphics.text(font, trimmedName, rowLeft, rowY + 1, 0xFFCBD5E1);
                graphics.text(
                        font,
                        row.valueText,
                        rowRight - valWidth,
                        rowY + 1,
                        row.positive ? 0xFF4ADE80 : 0xFFF87171
                );
            }

            if (maxScroll > 0.0) {
                int trackX = colRight - 4;
                graphics.fill(trackX, listTop, trackX + 2, listBottom, 0x33334155);
                int thumbH = Math.max(12, (int) Math.round((double) listHeight * listHeight / contentHeight));
                int thumbY = listTop + (int) Math.round((this.columnScroll[col] / maxScroll) * (listHeight - thumbH));
                graphics.fill(trackX, thumbY, trackX + 2, thumbY + thumbH, 0xFF64748B);
            }
        }

        if (hoveredTooltip != null) {
            graphics.setComponentTooltipForNextFrame(font, hoveredTooltip, mouseX, mouseY);
        }
    }

    public boolean mouseClicked(SkillTreeViewport viewport, double mouseX, double mouseY, int button) {
        if (!this.visible) return false;

        int panelLeft = viewport.canvasLeft() + 6;
        int panelRight = viewport.screenWidth() - 6;
        int panelTop = 28;
        int panelBottom = viewport.screenHeight() - 6;

        boolean closeClicked = mouseX >= panelRight - 15 && mouseX <= panelRight - 2
                && mouseY >= panelTop + 2 && mouseY <= panelTop + 18;
        boolean outsidePanel = mouseX >= viewport.canvasLeft()
                && (mouseX < panelLeft || mouseX > panelRight
                || mouseY < panelTop || mouseY > panelBottom);

        if (button == 0 && (closeClicked || outsidePanel)) {
            close();
        }
        return true;
    }

    public boolean mouseScrolled(SkillTreeViewport viewport, double mouseX, double scrollY) {
        if (!this.visible || mouseX < viewport.canvasLeft()) return false;

        int panelLeft = viewport.canvasLeft() + 6;
        int panelRight = viewport.screenWidth() - 6;
        int panelWidth = panelRight - panelLeft;
        if (panelWidth > 0 && mouseX >= panelLeft && mouseX <= panelRight) {
            int colWidth = Math.max(1, (panelWidth - 2) / 3);
            int col = Mth.clamp((int) ((mouseX - (panelLeft + 1)) / colWidth), 0, 2);
            this.columnScroll[col] = Math.max(0.0, this.columnScroll[col] - scrollY * (ROW_HEIGHT * 2.0));
        }
        return true;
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

    private static List<StatDisplayRow> buildSortedRows(Map<Identifier, ModifierHelper.StatTotals> stats) {
        List<StatDisplayRow> rows = new ArrayList<>();
        for (Identifier modId : ModModifiers.REGISTRY.keySet()) {
            ModifierHelper.StatTotals totals = stats.get(modId);
            if (totals == null) continue;

            double flat = totals.flat();
            double pct = totals.percent() * 100.0;
            if (Math.abs(flat) < 1e-5 && Math.abs(pct) < 1e-4) continue;

            StringBuilder sb = new StringBuilder();
            if (Math.abs(flat) >= 1e-5) {
                sb.append(flat > 0 ? "+" : "").append(STAT_FORMAT.format(flat));
            }
            if (Math.abs(pct) >= 1e-4) {
                if (!sb.isEmpty()) sb.append(" / ");
                sb.append(pct > 0 ? "+" : "").append(STAT_FORMAT.format(pct)).append("%");
            }

            boolean positive = (flat + totals.percent()) >= 0.0;
            Component name = Component.translatable("modifier." + modId.getNamespace() + "." + modId.getPath());
            rows.add(new StatDisplayRow(name, sb.toString(), positive));
        }
        return rows;
    }

    private record StatDisplayRow(Component name, String valueText, boolean positive) {}
}