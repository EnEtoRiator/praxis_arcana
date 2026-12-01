package ru.enetoriator.praxis_arcana.client.hud;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import ru.enetoriator.praxis_arcana.PraxisArcana;
import ru.enetoriator.praxis_arcana.client.ClientArcanaCache;
import ru.enetoriator.praxis_arcana.entity.RiftEntity;
import ru.enetoriator.praxis_arcana.warp.WarpManager;

public final class WarpHudOverlay {

    private static final int BAR_WIDTH = 144;
    private static final int BAR_HEIGHT = 5;
    private static final int TOP_Y = 6;

    private static float displayedWarp = 0.0f;

    private WarpHudOverlay() {}

    public static void initialize() {
        HudElementRegistry.attachElementAfter(
                VanillaHudElements.HOTBAR,
                PraxisArcana.id("warp_ticker"),
                WarpHudOverlay::render
        );
    }

    private static void render(GuiGraphicsExtractor graphics, DeltaTracker tickCounter) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.gui.hud.isHidden()) {
            displayedWarp = 0.0f;
            return;
        }

        // Рендерим шкалу ТОЛЬКО когда игрок находится в измерении разлома (Outer Lands)
        if (!mc.level.dimension().equals(RiftEntity.OUTER_LANDS_KEY)) {
            displayedWarp = 0.0f;
            return;
        }

        float targetWarp = ClientArcanaCache.getWarp();
        displayedWarp = Mth.lerp(0.15f, displayedWarp, targetWarp);
        if (Math.abs(targetWarp - displayedWarp) < 0.05f) {
            displayedWarp = targetWarp;
        }

        float ratio = Mth.clamp(displayedWarp / WarpManager.MAX_WARP, 0.0f, 1.0f);
        int screenWidth = graphics.guiWidth();
        int left = (screenWidth - BAR_WIDTH) / 2;
        int right = left + BAR_WIDTH;
        int bottom = TOP_Y + BAR_HEIGHT;

        int fillColor = resolveStageColor(displayedWarp);
        int borderColor = displayedWarp >= 75.0f ? 0xFFEF4444 : 0xFF475569;

        // Подложка и заполнение шкалы
        graphics.fill(left - 1, TOP_Y - 1, right + 1, bottom + 1, 0xCC090D16);
        int filledWidth = Math.round(BAR_WIDTH * ratio);
        if (filledWidth > 0) {
            graphics.fill(left, TOP_Y, left + filledWidth, bottom, fillColor);
        }
        graphics.outline(left - 1, TOP_Y - 1, BAR_WIDTH + 2, BAR_HEIGHT + 2, borderColor);

        // Подпись с процентом под шкалой
        int percent = Math.round(displayedWarp);
        Component label = Component.translatable("hud.praxis_arcana.warp", percent);
        graphics.centeredText(
                mc.font,
                label,
                screenWidth / 2,
                bottom + 3,
                displayedWarp >= 75.0f ? 0xFFFCA5A5 : 0xFFE2E8F0
        );
    }

    private static int resolveStageColor(float warp) {
        if (warp >= 90.0f) {
            double wave = 0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 160.0);
            int alpha = (int) (195 + 60 * wave);
            return (alpha << 24) | 0xFF1E56;
        }
        if (warp >= 65.0f) {
            return 0xFFEF4444; // Багровый
        }
        if (warp >= 30.0f) {
            return 0xFFD946EF; // Пурпурный
        }
        return 0xFFA855F7; // Фиолетовый
    }
}