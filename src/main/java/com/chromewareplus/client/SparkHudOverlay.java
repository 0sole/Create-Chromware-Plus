package com.chromewareplus.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.network.chat.Component;

/**
 * Lightweight Kiroshi optical glitch & alert overlay rendered purely on the client.
 */
public final class SparkHudOverlay implements LayeredDraw.Layer {
    public static final SparkHudOverlay INSTANCE = new SparkHudOverlay();

    private SparkHudOverlay() {}

    @Override
    public void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        if (!SparkClientHandler.isOverlayActive()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui) {
            return;
        }

        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        float intensity = SparkClientHandler.overlayIntensity();
        boolean redAlert = SparkClientHandler.isRedAlert();
        long time = System.currentTimeMillis();

        // Subtle top/bottom vignette border
        int alpha = (int) (Math.min(0.45F, 0.15F + intensity * 0.30F) * 255.0F);
        int tintColor = redAlert ? ((alpha << 24) | 0x990011) : ((alpha << 24) | 0x005566);
        int edge = 18;
        graphics.fill(0, 0, width, edge, tintColor);
        graphics.fill(0, height - edge, width, height, tintColor);

        // Intermittent horizontal scanline glitch bars
        int barSeed = (int) ((time / 70L) % 97L);
        int barAlpha = (int) (intensity * 110.0F);
        int barColor = redAlert ? ((barAlpha << 24) | 0xFF2244) : ((barAlpha << 24) | 0x22FFEE);
        for (int i = 0; i < 4; i++) {
            int y = Math.abs((barSeed * 37 + i * 113) % Math.max(1, height));
            graphics.fill(0, y, width, y + 2, barColor);
        }

        // Warning banner with slight jitter
        Component text = SparkClientHandler.bannerText();
        if (!text.getString().isEmpty()) {
            Font font = mc.font;
            int textWidth = font.width(text);
            int jitterX = ((time / 55L) % 3L == 0) ? (int) ((time % 5L) - 2) : 0;
            int x = (width - textWidth) / 2 + jitterX;
            int y = 26;
            int bgColor = redAlert ? 0xAA3B0008 : 0xAA00262E;
            int fgColor = redAlert ? 0xFFFF4455 : 0xFF44FFEE;
            graphics.fill(x - 6, y - 3, x + textWidth + 6, y + font.lineHeight + 3, bgColor);
            graphics.drawString(font, text, x, y, fgColor, true);
        }
    }
}
