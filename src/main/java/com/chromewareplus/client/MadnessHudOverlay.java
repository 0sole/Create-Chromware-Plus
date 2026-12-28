package com.chromewareplus.client;

import com.chromewareplus.config.ChromewarePlusConfig;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.util.Mth;

/**
 * Cyberpunk Edgerunner Fury screen atmosphere for the independent "Delilik" (Madness) state.
 * Renders ABOVE {@code CAMERA_OVERLAYS} (below hotbar, hearts, and crosshair) using pure
 * {@link GuiGraphics} feathered gradients so it stays 100% compatible with Sodium, Iris, and shaders:
 * <ul>
 *   <li>Subtle warm amber-gold screen wash keeping center combat visibility crystal-clear.</li>
 *   <li>Breathing peripheral golden vignette that pulses brighter on each kill (+4s extension)
 *       and flickers subtly in the final 2 seconds before expiration.</li>
 *   <li>Brief dark-amber comedown exhale veil when Madness ends ("Yüksekten Uçan Sert Düşer").</li>
 * </ul>
 */
public final class MadnessHudOverlay implements LayeredDraw.Layer {
    public static final MadnessHudOverlay INSTANCE = new MadnessHudOverlay();

    private MadnessHudOverlay() {}

    @Override
    public void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        float fade = MadnessClientHandler.fadeAlpha();
        float crash = MadnessClientHandler.crashFadeAlpha();
        float tintScale = ChromewarePlusConfig.madnessTintIntensity();
        if (tintScale <= 0.005F || (fade <= 0.005F && crash <= 0.005F)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }

        int w = graphics.guiWidth();
        int h = graphics.guiHeight();
        float partial = deltaTracker.getGameTimeDeltaPartialTick(true);
        float time = (MadnessClientHandler.ageTicks() + partial) * 0.05F;
        boolean reduceFlashes = ChromewarePlusConfig.reduceFlashes();

        if (fade > 0.005F) {
            float rawFlash = MadnessClientHandler.killFlashAlpha();
            float flash = (reduceFlashes ? rawFlash * 0.30F : rawFlash) * tintScale;
            float pulse = reduceFlashes ? 0.5F : (0.5F + 0.5F * Mth.sin(time * 5.4F));

            // Subtle warning shimmer in the final 2 seconds (disabled in photosensitivity safe mode)
            int rem = MadnessClientHandler.remainingTicks();
            float endingShimmer = (!reduceFlashes && MadnessClientHandler.isLocalActive() && rem > 0 && rem <= 40)
                    ? (0.78F + 0.22F * Mth.sin(time * 24.0F))
                    : 1.0F;

            float intensity = Mth.clamp(fade * endingShimmer * tintScale, 0.0F, 1.0F);

            // 1. Soft translucent warm golden-amber screen wash (center stays super readable)
            float washAlpha = intensity * (0.072F + 0.018F * pulse) + flash * 0.065F;
            int washA = toAlpha(washAlpha, 48);
            if (washA > 0) {
                graphics.fill(0, 0, w, h, (washA << 24) | 0xE6B422);
            }

            // 2. Feathered top & bottom golden-amber peripheral vignette (Edgerunner Fury glow)
            int edgeH = Math.max(24, (int) (h * 0.24F));
            int outerA = toAlpha(intensity * (0.26F + 0.06F * pulse) + flash * 0.14F, 118);
            int topColor = (outerA << 24) | 0xD9960B;
            int clearGold = 0x00D9960B;
            if (outerA > 0) {
                graphics.fillGradient(0, 0, w, edgeH, topColor, clearGold);
                graphics.fillGradient(0, h - edgeH, w, h, clearGold, topColor);
            }

            // 3. Smooth multi-step horizontal left/right edge vignette (GuiGraphics.fillGradient is vertical-only)
            int sideWidth = Math.max(22, (int) (w * 0.14F));
            int bands = 8;
            int bandW = Math.max(1, sideWidth / bands);
            for (int i = 0; i < bands; i++) {
                float t = 1.0F - ((float) i / (float) bands);
                float falloff = t * t;
                int a = toAlpha(falloff * (intensity * (0.20F + 0.05F * pulse) + flash * 0.10F), 92);
                if (a <= 0) {
                    continue;
                }
                int col = (a << 24) | 0xCC8A08;
                int xL = i * bandW;
                int xR = w - (i + 1) * bandW;
                graphics.fill(xL, 0, xL + bandW, h, col);
                graphics.fill(xR, 0, xR + bandW, h, col);
            }

            // 4. Thin crisp outer-rim amber flare on kill extension (+4s feedback)
            if (flash > 0.04F) {
                int rimA = toAlpha(flash * 0.34F, 110);
                int rimCol = (rimA << 24) | 0xFFD24A;
                int rimH = Math.max(8, (int) (h * 0.07F));
                graphics.fillGradient(0, 0, w, rimH, rimCol, 0x00FFD24A);
                graphics.fillGradient(0, h - rimH, w, h, 0x00FFD24A, rimCol);
            }
        }

        // 5. Brief dark-amber comedown veil when Madness ends ("Sert Düşüş")
        if (crash > 0.005F) {
            int ca = toAlpha(crash * 0.52F * tintScale * (reduceFlashes ? 0.55F : 1.0F), 120);
            if (ca > 0) {
                graphics.fill(0, 0, w, h, (ca << 24) | 0x161108);
            }
        }
    }

    private static int toAlpha(float frac, int maxByte) {
        return Mth.clamp((int) (frac * 255.0F), 0, maxByte);
    }
}
