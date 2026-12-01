package ru.enetoriator.praxis_arcana.client.gui.skill_tree;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Util;

public final class SkillTreeBackgroundRenderer {

    private static final int[] ASTROLABE_RINGS = {115, 245, 395, 560};
    private static final int STAR_COUNT = 96;

    private final double[] starNormX = new double[STAR_COUNT];
    private final double[] starNormY = new double[STAR_COUNT];
    private final double[] starParallax = new double[STAR_COUNT];
    private final int[] starColor = new int[STAR_COUNT];
    private final boolean[] starLarge = new boolean[STAR_COUNT];

    public SkillTreeBackgroundRenderer() {
        long seed = 0x5EED_A7C4_19B3L;
        for (int i = 0; i < STAR_COUNT; i++) {
            seed = seed * 6364136223846793005L + 1442695040888963407L;
            this.starNormX[i] = ((seed >>> 16) & 0xFFFF) / 65535.0;
            seed = seed * 6364136223846793005L + 1442695040888963407L;
            this.starNormY[i] = ((seed >>> 16) & 0xFFFF) / 65535.0;

            int layer = i % 3;
            this.starParallax[i] = layer == 0 ? 0.08 : (layer == 1 ? 0.16 : 0.28);
            this.starLarge[i] = (i % 7 == 0);
            this.starColor[i] = switch (i % 4) {
                case 0 -> 0x44E2E8F0;
                case 1 -> 0x3838BDF8;
                case 2 -> 0x33A855F7;
                default -> 0x2EFBBF24;
            };
        }
    }

    public void render(GuiGraphicsExtractor graphics, SkillTreeViewport viewport) {
        int left = viewport.canvasLeft();
        int width = viewport.screenWidth();
        int height = viewport.screenHeight();

        // 1. Базовый глубокий ночной фон и мягкая виньетка сверху/снизу
        graphics.fill(0, 0, width, height, 0xF5070A12);
        graphics.fill(left, 0, width, 30, 0x770F172A);
        graphics.fill(left, height - 24, width, height, 0x660F172A);

        // 2. Многослойное звёздное поле с параллаксом при панорамировании
        renderStarfield(graphics, viewport, left, width, height);

        // 3. Масштабируемая координатная сетка
        renderGrid(graphics, viewport, left, width, height);

        // 4. Руническая астролябия (4 концентрических кольца + 6 лучей секторов)
        renderAstrolabe(graphics, viewport, left, width, height);
    }

    private void renderStarfield(
            GuiGraphicsExtractor graphics,
            SkillTreeViewport viewport,
            int left,
            int width,
            int height
    ) {
        int spanX = Math.max(1, width - left);
        int spanY = Math.max(1, height);

        for (int i = 0; i < STAR_COUNT; i++) {
            double rawX = this.starNormX[i] * spanX + viewport.panX() * this.starParallax[i];
            double rawY = this.starNormY[i] * spanY + viewport.panY() * this.starParallax[i];

            int sx = left + (int) Math.floorMod(Math.round(rawX), spanX);
            int sy = (int) Math.floorMod(Math.round(rawY), spanY);

            if (this.starLarge[i]) {
                graphics.fill(sx, sy, sx + 2, sy + 2, this.starColor[i]);
            } else {
                graphics.fill(sx, sy, sx + 1, sy + 1, this.starColor[i]);
            }
        }
    }

    private void renderGrid(
            GuiGraphicsExtractor graphics,
            SkillTreeViewport viewport,
            int left,
            int width,
            int height
    ) {
        double step = 64.0 * viewport.zoom();
        if (step < 14.0) return;

        double cx = viewport.centerX();
        double cy = viewport.centerY();

        double startX = cx - Math.ceil((cx - left) / step) * step;
        for (double gx = startX; gx < width; gx += step) {
            int ix = (int) Math.round(gx);
            if (ix <= left) continue;
            boolean isAxis = Math.abs(gx - cx) < 1.5;
            graphics.fill(ix, 0, ix + 1, height, isAxis ? 0x2238BDF8 : 0x0D94A3B8);
        }

        double startY = cy - Math.ceil(cy / step) * step;
        for (double gy = startY; gy < height; gy += step) {
            int iy = (int) Math.round(gy);
            boolean isAxis = Math.abs(gy - cy) < 1.5;
            graphics.fill(left, iy, width, iy + 1, isAxis ? 0x2238BDF8 : 0x0D94A3B8);
        }
    }

    private void renderAstrolabe(
            GuiGraphicsExtractor graphics,
            SkillTreeViewport viewport,
            int left,
            int width,
            int height
    ) {
        double cx = viewport.centerX();
        double cy = viewport.centerY();
        float zoom = viewport.zoom();
        double pulse = 0.5 + 0.5 * Math.sin(Util.getMillis() / 900.0);

        // 6 биссектрис секторов (0°, 60°, 120°, 180°, 240°, 300°) и 6 границ секторов (+30°)
        double outerRadius = 610.0 * zoom;
        for (int s = 0; s < 12; s++) {
            boolean isSectorAxis = (s % 2 == 0);
            double angle = Math.toRadians(s * 30.0);
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);

            int rayColor = isSectorAxis ? 0x1638BDF8 : 0x10FBBF24;
            int stepPx = isSectorAxis ? 4 : 7;

            for (double r = 24.0 * zoom; r <= outerRadius; r += stepPx) {
                int px = (int) Math.round(cx + cos * r);
                int py = (int) Math.round(cy + sin * r);
                if (px < left || px >= width || py < 0 || py >= height) continue;
                graphics.fill(px, py, px + 1, py + 1, rayColor);
            }
        }

        // 4 концентрических кольца тиров астролябии
        int ringAlpha = (int) (0x18 + pulse * 0x0A);
        int ringColor = (ringAlpha << 24) | 0x38BDF8;
        int outerRingColor = ((ringAlpha + 6) << 24) | 0xFBBF24;

        for (int idx = 0; idx < ASTROLABE_RINGS.length; idx++) {
            double radius = ASTROLABE_RINGS[idx] * zoom;
            if (radius < 12.0) continue;

            double circumference = 2.0 * Math.PI * radius;
            int segments = Math.max(48, (int) (circumference / 5.0));
            int color = (idx == ASTROLABE_RINGS.length - 1) ? outerRingColor : ringColor;

            for (int i = 0; i < segments; i++) {
                // Пунктирный ритм для эстетики астролябии
                if ((i % 4) == 3) continue;
                double theta = (2.0 * Math.PI * i) / segments;
                int px = (int) Math.round(cx + Math.cos(theta) * radius);
                int py = (int) Math.round(cy + Math.sin(theta) * radius);
                if (px < left || px >= width || py < 0 || py >= height) continue;
                graphics.fill(px, py, px + 1, py + 1, color);
            }
        }
    }
}