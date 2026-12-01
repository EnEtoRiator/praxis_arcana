package ru.enetoriator.praxis_arcana.client.gui.skill_tree;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;
import ru.enetoriator.praxis_arcana.attachment.PlayerArcanaData;
import ru.enetoriator.praxis_arcana.skill.SkillNode;
import ru.enetoriator.praxis_arcana.skill.SkillTreeManager;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public final class SkillTreeConnectionRenderer {

    private record UnlockShockwave(double worldX, double worldY, long startMillis, int rgb) {}

    private record UnlockSpark(
            double worldX,
            double worldY,
            double vx,
            double vy,
            long startMillis,
            long durationMillis,
            int rgb
    ) {}

    private record UnlockFloatingText(
            double worldX,
            double worldY,
            long startMillis,
            List<Component> lines
    ) {}

    private final List<UnlockShockwave> shockwaves = new ArrayList<>();
    private final List<UnlockSpark> sparks = new ArrayList<>();
    private final List<UnlockFloatingText> floatingTexts = new ArrayList<>();
    private final Random random = new Random();

    public void renderConnections(
            GuiGraphicsExtractor graphics,
            SkillTreeViewport viewport,
            Map<Identifier, SkillNode> tree,
            PlayerArcanaData data,
            @Nullable SkillNode hoveredNode,
            SkillTreePathfinder.@Nullable PathPlan pathPlan
    ) {
        double cx = viewport.centerX();
        double cy = viewport.centerY();
        float zoom = viewport.zoom();
        Set<String> drawnPairs = new HashSet<>();
        double timeSec = Util.getMillis() / 1000.0;

        Set<String> plannedEdges = (pathPlan != null && pathPlan.reachable()) ? pathPlan.edgeKeys() : Set.of();

        for (SkillNode node : tree.values()) {
            double x1 = cx + node.x() * zoom;
            double y1 = cy + node.y() * zoom;
            boolean unlockedA = data.hasNode(node.id());

            for (Identifier targetId : node.connections()) {
                SkillNode target = tree.get(targetId);
                if (target == null) continue;

                String pairKey = SkillTreePathfinder.canonicalEdgeKey(node.id(), targetId);
                if (!drawnPairs.add(pairKey)) continue;

                double x2 = cx + target.x() * zoom;
                double y2 = cy + target.y() * zoom;
                boolean unlockedB = data.hasNode(targetId);

                boolean onPlannedPath = plannedEdges.contains(pairKey);
                boolean highlighted = hoveredNode != null
                        && (hoveredNode.id().equals(node.id()) || hoveredNode.id().equals(targetId));

                int coreColor;
                int glowColor;
                boolean animatePulse = false;
                boolean reversePulse = false;

                if (onPlannedPath) {
                    coreColor = 0xFFFBBF24;
                    glowColor = 0x44F59E0B;
                    animatePulse = true;
                    reversePulse = unlockedB && !unlockedA;
                } else if (unlockedA && unlockedB) {
                    coreColor = highlighted ? 0xFF7DD3FC : 0xFF38BDF8;
                    glowColor = 0x3838BDF8;
                } else if (unlockedA || unlockedB) {
                    boolean canUnlockTarget = unlockedA
                            ? SkillTreeManager.canUnlock(data, target)
                            : SkillTreeManager.canUnlock(data, node);
                    coreColor = canUnlockTarget ? 0xFF4ADE80 : 0xFF64748B;
                    glowColor = canUnlockTarget ? 0x3322C55E : 0x1E64748B;
                    animatePulse = canUnlockTarget;
                    reversePulse = unlockedB;
                } else {
                    coreColor = highlighted ? 0xFF475569 : 0xFF1E293B;
                    glowColor = 0x140F172A;
                }

                drawCurvedConduit(graphics, viewport, x1, y1, x2, y2, coreColor, glowColor, animatePulse, reversePulse, timeSec);
            }
        }
    }

    private void drawCurvedConduit(
            GuiGraphicsExtractor graphics,
            SkillTreeViewport viewport,
            double x1,
            double y1,
            double x2,
            double y2,
            int coreColor,
            int glowColor,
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
        double bend = Math.min(18.0 * viewport.zoom(), dist * 0.12);
        double ctrlX = (x1 + x2) * 0.5 + nx * bend;
        double ctrlY = (y1 + y2) * 0.5 + ny * bend;

        int steps = Math.max(12, (int) (dist / 2.0));
        double pulseT = (timeSec * 0.85) % 1.0;
        if (reversePulse) {
            pulseT = 1.0 - pulseT;
        }

        int left = viewport.canvasLeft();
        int width = viewport.screenWidth();
        int height = viewport.screenHeight();

        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            double inv = 1.0 - t;
            int px = (int) Math.round(inv * inv * x1 + 2.0 * inv * t * ctrlX + t * t * x2);
            int py = (int) Math.round(inv * inv * y1 + 2.0 * inv * t * ctrlY + t * t * y2);

            if (px < left || px > width || py < 0 || py > height) continue;

            graphics.fill(px - 2, py - 2, px + 2, py + 2, glowColor);
            graphics.fill(px - 1, py - 1, px + 1, py + 1, coreColor);

            if (animatePulse && Math.abs(t - pulseT) < 0.06) {
                graphics.fill(px - 2, py - 2, px + 3, py + 3, 0xCCBBF7D0);
            }
        }
    }

    public void spawnUnlockEffect(SkillNode node, List<Component> gainedBonuses) {
        long now = Util.getMillis();
        int rarityRgb = node.nodeType().getFrameColor() & 0x00FFFFFF;

        this.shockwaves.add(new UnlockShockwave(node.x(), node.y(), now, rarityRgb));

        for (int i = 0; i < 18; i++) {
            double angle = (2.0 * Math.PI * i) / 18.0 + (this.random.nextDouble() - 0.5) * 0.25;
            double speed = 28.0 + this.random.nextDouble() * 44.0;
            int sparkRgb = (i % 2 == 0) ? 0xFBBF24 : rarityRgb;
            this.sparks.add(new UnlockSpark(
                    node.x(),
                    node.y(),
                    Math.cos(angle) * speed,
                    Math.sin(angle) * speed,
                    now,
                    550L + this.random.nextInt(250),
                    sparkRgb
            ));
        }

        if (!gainedBonuses.isEmpty()) {
            this.floatingTexts.add(new UnlockFloatingText(node.x(), node.y(), now, List.copyOf(gainedBonuses)));
        }
    }

    public void renderUnlockEffects(GuiGraphicsExtractor graphics, Font font, SkillTreeViewport viewport) {
        if (this.shockwaves.isEmpty() && this.sparks.isEmpty() && this.floatingTexts.isEmpty()) {
            return;
        }

        long now = Util.getMillis();
        double cx = viewport.centerX();
        double cy = viewport.centerY();
        float zoom = viewport.zoom();
        int left = viewport.canvasLeft();
        int width = viewport.screenWidth();
        int height = viewport.screenHeight();

        // 1. Расходящееся кольцо ударной волны
        Iterator<UnlockShockwave> waveIt = this.shockwaves.iterator();
        while (waveIt.hasNext()) {
            UnlockShockwave wave = waveIt.next();
            double progress = (now - wave.startMillis) / 520.0;
            if (progress >= 1.0) {
                waveIt.remove();
                continue;
            }

            double radius = (12.0 + progress * 38.0) * zoom;
            int alpha = Math.max(8, (int) Math.round((1.0 - progress) * 210.0));
            int color = (alpha << 24) | wave.rgb;
            int sx = (int) Math.round(cx + wave.worldX * zoom);
            int sy = (int) Math.round(cy + wave.worldY * zoom);

            int segments = 32;
            for (int i = 0; i < segments; i++) {
                double a = (2.0 * Math.PI * i) / segments;
                int px = (int) Math.round(sx + Math.cos(a) * radius);
                int py = (int) Math.round(sy + Math.sin(a) * radius);
                if (px < left || px >= width || py < 0 || py >= height) continue;
                graphics.fill(px - 1, py - 1, px + 1, py + 1, color);
            }
        }

        // 2. Разлетающиеся искры
        Iterator<UnlockSpark> sparkIt = this.sparks.iterator();
        while (sparkIt.hasNext()) {
            UnlockSpark spark = sparkIt.next();
            double elapsedSec = (now - spark.startMillis) / 1000.0;
            double progress = (now - spark.startMillis) / (double) spark.durationMillis;
            if (progress >= 1.0) {
                sparkIt.remove();
                continue;
            }

            double drag = 1.0 - progress * 0.45;
            double wx = spark.worldX + spark.vx * elapsedSec * drag;
            double wy = spark.worldY + spark.vy * elapsedSec * drag;
            int px = (int) Math.round(cx + wx * zoom);
            int py = (int) Math.round(cy + wy * zoom);
            if (px < left || px >= width || py < 0 || py >= height) continue;

            int alpha = Math.max(8, (int) Math.round((1.0 - progress) * 255.0));
            int color = (alpha << 24) | spark.rgb;
            graphics.fill(px - 1, py - 1, px + 1, py + 1, color);
        }

        // 3. Всплывающие цифры полученных характеристик
        Iterator<UnlockFloatingText> textIt = this.floatingTexts.iterator();
        while (textIt.hasNext()) {
            UnlockFloatingText ft = textIt.next();
            double progress = (now - ft.startMillis) / 1450.0;
            if (progress >= 1.0) {
                textIt.remove();
                continue;
            }

            double rise = (16.0 + progress * 26.0) * zoom;
            int px = (int) Math.round(cx + ft.worldX * zoom);
            int basePy = (int) Math.round(cy + ft.worldY * zoom - rise);
            if (px < left || px > width) continue;

            double fade = progress < 0.65 ? 1.0 : (1.0 - (progress - 0.65) / 0.35);
            int alpha = Math.max(8, (int) Math.round(fade * 255.0));
            int textColor = (alpha << 24) | 0x4ADE80;

            for (int i = 0; i < ft.lines.size(); i++) {
                int lineY = basePy - (ft.lines.size() - 1 - i) * 10;
                if (lineY < 24 || lineY > height - 8) continue;
                graphics.centeredText(font, ft.lines.get(i).getString(), px, lineY, textColor);
            }
        }
    }
}