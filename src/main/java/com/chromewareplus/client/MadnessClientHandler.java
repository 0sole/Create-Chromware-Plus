package com.chromewareplus.client;

import com.chromewareplus.config.ChromewarePlusConfig;
import com.chromewareplus.madness.MadnessEventPayload;
import com.chromewareplus.madness.MadnessState;
import com.chromewareplus.profile.NeuralProfileAttachments;
import com.chromewareplus.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

/**
 * Client-side controller for the independent "Delilik" (Madness / Edgerunner Fury) state:
 * <ul>
 *   <li>Drives smooth golden-amber tint fade-in, kill-extension flash pulse, and comedown fade-out.</li>
 *   <li>Schedules atmospheric, distant echoing manic background laughter cues while active.</li>
 *   <li>Clears active Spark hallucinations immediately on activation and exposes {@link #isLocalActive()}
 *       for native Create: Chromeware psychosis/hallucination/control-loss suppression mixins.</li>
 * </ul>
 */
public final class MadnessClientHandler {
    private static boolean active = false;
    private static int remainingTicks = 0;
    private static int maxTicks = 160;
    private static int kills = 0;
    private static int ageTicks = 0;

    private static float fadeAlpha = 0.0F;
    private static float killFlashAlpha = 0.0F;
    private static float crashFadeAlpha = 0.0F;
    private static int nextLaughInTicks = 0;

    private MadnessClientHandler() {}

    public static boolean isLocalActive() {
        if (active) {
            return true;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        return player != null
                && player.hasData(NeuralProfileAttachments.MADNESS_STATE)
                && player.getData(NeuralProfileAttachments.MADNESS_STATE).active();
    }

    public static float fadeAlpha() {
        return fadeAlpha;
    }

    public static float killFlashAlpha() {
        return killFlashAlpha;
    }

    public static float crashFadeAlpha() {
        return crashFadeAlpha;
    }

    public static int remainingTicks() {
        return remainingTicks;
    }

    public static int ageTicks() {
        return ageTicks;
    }

    public static int kills() {
        return kills;
    }

    public static void handle(MadnessEventPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;

        switch (payload.kind()) {
            case MadnessEventPayload.KIND_START -> {
                active = true;
                remainingTicks = Math.max(1, payload.remainingTicks());
                maxTicks = Math.max(remainingTicks, payload.maxTicks());
                kills = payload.kills();
                ageTicks = 0;
                killFlashAlpha = 0.85F;
                crashFadeAlpha = 0.0F;
                nextLaughInTicks = 28; // First distant laugh wave ~1.4s after onset surge

                // Immediately dispel any active Chromeware Plus Spark hallucinations/tremors!
                SparkClientHandler.clear();

                float volScale = ChromewarePlusConfig.madnessLaughVolume();
                if (player != null && mc.level != null && volScale > 0.01F) {
                    mc.level.playLocalSound(
                            player.getX(), player.getY(), player.getZ(),
                            ModSounds.MADNESS_START.get(), SoundSource.PLAYERS,
                            0.68F * volScale, 0.96F + player.getRandom().nextFloat() * 0.08F, false
                    );
                }
            }
            case MadnessEventPayload.KIND_EXTEND -> {
                active = true;
                remainingTicks = Math.max(1, payload.remainingTicks());
                maxTicks = Math.max(maxTicks, payload.maxTicks());
                kills = payload.kills();
                killFlashAlpha = 1.0F;
                // Slightly tighten laugh cadence during a kill spree without overlapping
                nextLaughInTicks = Math.min(nextLaughInTicks, 42);

                float volScale = ChromewarePlusConfig.madnessLaughVolume();
                if (player != null && mc.level != null && volScale > 0.01F) {
                    float pitch = Mth.clamp(0.94F + Math.min(6, kills) * 0.025F
                            + (player.getRandom().nextFloat() - 0.5F) * 0.10F, 0.85F, 1.24F);
                    mc.level.playLocalSound(
                            player.getX(), player.getY(), player.getZ(),
                            ModSounds.MADNESS_EXTEND.get(), SoundSource.PLAYERS,
                            0.46F * volScale, pitch, false
                    );
                }
            }
            case MadnessEventPayload.KIND_END_SURVIVED -> {
                active = false;
                remainingTicks = 0;
                kills = payload.kills();
                killFlashAlpha = 0.0F;
                crashFadeAlpha = 0.44F;
                nextLaughInTicks = 0;

                float volScale = ChromewarePlusConfig.madnessLaughVolume();
                if (player != null && mc.level != null && volScale > 0.01F) {
                    mc.level.playLocalSound(
                            player.getX(), player.getY(), player.getZ(),
                            ModSounds.MADNESS_END.get(), SoundSource.PLAYERS,
                            0.62F * volScale, 0.96F, false
                    );
                }
            }
            case MadnessEventPayload.KIND_END_ABORTED -> {
                active = false;
                remainingTicks = 0;
                kills = 0;
                killFlashAlpha = 0.0F;
                crashFadeAlpha = 0.0F;
                nextLaughInTicks = 0;
            }
            default -> {}
        }
    }

    public static void clientTick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            clear();
            return;
        }
        if (mc.isPaused()) {
            return;
        }

        // Reconcile with synced attachment (covers dimension change / missed heartbeat cleanly)
        if (player.hasData(NeuralProfileAttachments.MADNESS_STATE)) {
            MadnessState synced = player.getData(NeuralProfileAttachments.MADNESS_STATE);
            if (!synced.active() && active && remainingTicks <= 0) {
                active = false;
            } else if (synced.active()) {
                if (!active) {
                    active = true;
                    nextLaughInTicks = 24;
                    SparkClientHandler.clear();
                }
                if (Math.abs(synced.remainingTicks() - remainingTicks) > 25) {
                    remainingTicks = synced.remainingTicks();
                }
                maxTicks = Math.max(maxTicks, synced.maxTicks());
                kills = synced.kills();
            }
        }

        if (active) {
            ageTicks++;
            if (remainingTicks > 0) {
                remainingTicks--;
            }

            // Smooth 0.45s fade-in, gentle early taper during final 0.8s
            float targetFade = remainingTicks <= 16
                    ? Mth.clamp(remainingTicks / 16.0F, 0.15F, 1.0F)
                    : 1.0F;
            fadeAlpha = Mth.lerp(0.18F, fadeAlpha, targetFade);

            // Schedule distant, subtle background manic laughter waves
            nextLaughInTicks--;
            if (nextLaughInTicks <= 0 && remainingTicks > 18) {
                playBackgroundLaugh(mc, player);
                // Space laughs organically every 2.8s - 4.8s so it haunts the background without becoming noisy
                int baseGap = Math.max(46, 78 - Math.min(24, kills * 3));
                nextLaughInTicks = baseGap + player.getRandom().nextInt(34);
            }
        } else {
            // Smooth fade-out after Madness ends
            fadeAlpha = Math.max(0.0F, fadeAlpha - 0.055F);
        }

        if (killFlashAlpha > 0.0F) {
            killFlashAlpha = Math.max(0.0F, killFlashAlpha - 0.085F);
        }
        if (crashFadeAlpha > 0.0F) {
            crashFadeAlpha = Math.max(0.0F, crashFadeAlpha - 0.022F);
        }
    }

    private static void playBackgroundLaugh(Minecraft mc, LocalPlayer player) {
        float volScale = ChromewarePlusConfig.madnessLaughVolume();
        if (mc.level == null || volScale <= 0.01F) {
            return;
        }
        // Offset slightly off to the left/right behind the player's ears for eerie stereo depth!
        double angle = Math.toRadians(player.getYRot()) + (player.getRandom().nextBoolean() ? 1.85D : -1.85D);
        double dist = 2.6D + player.getRandom().nextDouble() * 1.8D;
        double sx = player.getX() - Math.sin(angle) * dist;
        double sy = player.getEyeY() + (player.getRandom().nextDouble() - 0.5D) * 0.6D;
        double sz = player.getZ() + Math.cos(angle) * dist;

        float vol = (0.34F + Math.min(0.14F, kills * 0.02F) + player.getRandom().nextFloat() * 0.08F) * volScale;
        float pitch = 0.88F + player.getRandom().nextFloat() * 0.24F;
        mc.level.playLocalSound(sx, sy, sz, ModSounds.MADNESS_LAUGH.get(), SoundSource.PLAYERS, vol, pitch, false);
    }

    public static void clear() {
        active = false;
        remainingTicks = 0;
        maxTicks = 160;
        kills = 0;
        ageTicks = 0;
        fadeAlpha = 0.0F;
        killFlashAlpha = 0.0F;
        crashFadeAlpha = 0.0F;
        nextLaughInTicks = 0;
    }
}
