package com.chromewareplus.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.network.chat.Component;

/**
 * Lightweight Kiroshi optical glitch & alert overlay matching Create: Chromeware's
 * crimson (#B14261 / #E03A52) and brass-amber (#F1DB79) industrial aesthetic.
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

        int alpha = (int) (Math.min(0.42F, 0.14F + intensity * 0.28F) * 255.0F);
        int tintColor = redAlert ? ((alpha << 24) | 0x8F2E4B) : ((alpha << 24) | 0x3E4942);
        int edge = 16;
        graphics.fill(0, 0, width, edge, tintColor);
        graphics.fill(0, height - edge, width, height, tintColor);

        int barSeed = (int) ((time / 70L) % 97L);
        int barAlpha = (int) (intensity * 95.0F);
        int barColor = redAlert ? ((barAlpha << 24) | 0xE03A52) : ((barAlpha << 24) | 0xF1DB79);
        for (int i = 0; i < 3; i++) {
            int y = Math.abs((barSeed * 37 + i * 113) % Math.max(1, height));
            graphics.fill(0, y, width, y + 2, barColor);
        }

        Component text = SparkClientHandler.bannerText();
        if (!text.getString().isEmpty()) {
            Font font = mc.font;
            int textWidth = font.width(text);
            int jitterX = ((time / 55L) % 3L == 0) ? (int) ((time % 5L) - 2) : 0;
            int x = (width - textWidth) / 2 + jitterX;
            int y = 26;
            int bgColor = redAlert ? 0xBB291219 : 0xBB202621;
            int fgColor = redAlert ? 0xFFF77E9E : 0xFFF1DB79;
            graphics.fill(x - 6, y - 3, x + textWidth + 6, y + font.lineHeight + 3, bgColor);
            graphics.drawString(font, text, x, y, fgColor, true);
        }
    }
}
