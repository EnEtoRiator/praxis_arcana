package ru.enetoriator.praxis_arcana.client;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import ru.enetoriator.praxis_arcana.PraxisArcana;
import ru.enetoriator.praxis_arcana.aspect.Aspect;

import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

public final class ArcanaHudOverlay {

    private static final long DISPLAY_DURATION_MS = 2500L;
    private static final long FADE_DURATION_MS = 500L;
    private static final int MAX_VISIBLE_ENTRIES = 4;

    private static final Map<Aspect, GainEntry> ACTIVE_GAINS = new LinkedHashMap<>();

    private ArcanaHudOverlay() {}

    public static void initialize() {
        HudElementRegistry.attachElementAfter(
                VanillaHudElements.HOTBAR,
                PraxisArcana.id("aspect_ticker"),
                ArcanaHudOverlay::render
        );
    }

    public static void pushAspectGain(Aspect aspect, int amount) {
        if (amount <= 0) return;
        long now = System.currentTimeMillis();

        GainEntry existing = ACTIVE_GAINS.remove(aspect);
        int total = (existing != null && now - existing.updatedAtMs < DISPLAY_DURATION_MS)
                ? existing.amount + amount
                : amount;

        ACTIVE_GAINS.put(aspect, new GainEntry(total, now));

        while (ACTIVE_GAINS.size() > MAX_VISIBLE_ENTRIES) {
            Iterator<Aspect> it = ACTIVE_GAINS.keySet().iterator();
            if (it.hasNext()) {
                it.next();
                it.remove();
            }
        }
    }

    private static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        if (ACTIVE_GAINS.isEmpty()) return;

        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.gui.hud.isHidden()|| client.gui.screen() != null) {
            return;
        }

        long now = System.currentTimeMillis();
        // Помолился чтобы это работало. Аминь.
        Iterator<Map.Entry<Aspect, GainEntry>> iterator = ACTIVE_GAINS.entrySet().iterator();
        while (iterator.hasNext()) {
            if (now - iterator.next().getValue().updatedAtMs >= DISPLAY_DURATION_MS) {
                iterator.remove();
            }
        }
        if (ACTIVE_GAINS.isEmpty()) return;

        int screenWidth = graphics.guiWidth();
        int screenHeight = graphics.guiHeight();
        int y = screenHeight - 28;

        for (Map.Entry<Aspect, GainEntry> entry : ACTIVE_GAINS.entrySet()) {
            Aspect aspect = entry.getKey();
            GainEntry gain = entry.getValue();

            long age = now - gain.updatedAtMs;
            float alpha = 1.0f;
            if (age > DISPLAY_DURATION_MS - FADE_DURATION_MS) {
                alpha = Mth.clamp((DISPLAY_DURATION_MS - age) / (float) FADE_DURATION_MS, 0.0f, 1.0f);
            }
            int alphaInt = (int) (alpha * 255.0f);
            if (alphaInt <= 8) continue;

            Component label = Component.translatable(aspect.translationKey())
                    .append(" +" + gain.amount);

            int textWidth = client.font.width(label);
            int boxWidth = textWidth + 16;
            int left = screenWidth - 8 - boxWidth;

            int bgColor = ((int) (alpha * 140.0f) << 24) | 0x0F172A;
            int swatchColor = (alphaInt << 24) | (aspect.color() & 0xFFFFFF);
            int textColor = (alphaInt << 24) | 0xF8FAFC;

            graphics.fill(left, y - 2, left + boxWidth, y + 10, bgColor);
            graphics.fill(left + 3, y + 1, left + 9, y + 7, swatchColor);
            graphics.text(client.font, label, left + 13, y, textColor);

            y -= 14;
        }
    }

    private record GainEntry(int amount, long updatedAtMs) {}
}