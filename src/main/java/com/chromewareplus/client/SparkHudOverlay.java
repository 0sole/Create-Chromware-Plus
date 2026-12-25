package com.chromewareplus.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;

/**
 * Pure, minimal blackout fade layer for Micro-Blackout dissociation ONLY.
 * ZERO fake 2D boxes, ZERO drawn scanlines, ZERO warning banners — all optical effects,
 * holocalls, silhouettes, and shaders delegate directly to Create: Chromeware's native systems.
 */
public final class SparkHudOverlay implements LayeredDraw.Layer {
    public static final SparkHudOverlay INSTANCE = new SparkHudOverlay();

    private SparkHudOverlay() {}

    @Override
    public void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        float blackout = SparkClientHandler.blackoutAlpha();
        if (blackout <= 0.01F) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui) {
            return;
        }

        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        int a = Math.min(242, Math.max(0, (int) (blackout * 255.0F)));
        graphics.fill(0, 0, width, height, (a << 24) | 0x050507);
    }
}
