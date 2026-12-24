package com.chromewareplus.client;

import com.chromewareplus.spark.SparkEventPayload;
import com.chromewareplus.spark.SparkEventType;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/**
 * Client-side perception stager for Spark events.
 * Runs purely on the affected player's client with zero server entity overhead.
 */
public final class SparkClientHandler {
    private static int glitchTicksRemaining = 0;
    private static int glitchMaxTicks = 1;
    private static Component bannerText = Component.empty();
    private static boolean redAlertMode = false;

    private SparkClientHandler() {}

    public static void handle(SparkEventPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }

        SparkEventType type = SparkEventType.byId(payload.eventId());
        switch (type) {
            case BETRAYAL_SPARK -> {
                triggerOverlay(payload.durationTicks(),
                        Component.translatable("spark.chromeware_plus.betrayal_banner", payload.subjectName()),
                        true);
                player.playSound(SoundEvents.WARDEN_HEARTBEAT, 0.9F, 1.35F);
                player.playSound(SoundEvents.CROSSBOW_LOADING_END.value(), 0.8F, 0.7F);
                player.displayClientMessage(
                        Component.translatable("spark.chromeware_plus.betrayal_chat", payload.subjectName())
                                .withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                        false
                );
            }
            case PHANTOM_CREEPER -> {
                triggerOverlay(payload.durationTicks(),
                        Component.translatable("spark.chromeware_plus.audio_desync"),
                        false);
                // Play a phantom creeper hiss behind the player's back (client-only)
                Vec3 back = player.position().subtract(player.getLookAngle().scale(2.2D));
                if (mc.level != null) {
                    mc.level.playLocalSound(back.x, back.y + 1.0D, back.z,
                            SoundEvents.CREEPER_PRIMED, player.getSoundSource(), 1.0F, 0.95F, false);
                }
            }
            case HUD_GLITCH -> {
                triggerOverlay(payload.durationTicks(),
                        Component.translatable("spark.chromeware_plus.hud_glitch_banner"),
                        false);
                player.playSound(SoundEvents.AMETHYST_CLUSTER_BREAK, 0.45F, 0.5F);
            }
            case INVOLUNTARY_DRAW -> {
                triggerOverlay(payload.durationTicks(),
                        Component.translatable("spark.chromeware_plus.motor_override"),
                        true);
                if (payload.auxSlot() >= 0 && payload.auxSlot() < 9) {
                    player.getInventory().selected = payload.auxSlot();
                }
                // Subtle involuntary aim twitch (never locks control)
                float yawDelta = (player.getRandom().nextFloat() - 0.5F) * 18.0F;
                float pitchDelta = (player.getRandom().nextFloat() - 0.5F) * 8.0F;
                player.setYRot(player.getYRot() + yawDelta);
                player.setXRot(Math.max(-90.0F, Math.min(90.0F, player.getXRot() + pitchDelta)));
                player.playSound(SoundEvents.PISTON_CONTRACT, 0.45F, 1.7F);
            }
            case PHANTOM_WHISPER -> {
                int variant = 1 + player.getRandom().nextInt(3);
                player.displayClientMessage(
                        Component.translatable("spark.chromeware_plus.whisper." + variant)
                                .withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC),
                        false
                );
                player.playSound(SoundEvents.AMBIENT_CAVE.value(), 0.5F, 1.3F);
            }
        }
    }

    private static void triggerOverlay(int ticks, Component text, boolean redAlert) {
        glitchTicksRemaining = Math.max(glitchTicksRemaining, ticks);
        glitchMaxTicks = Math.max(1, ticks);
        bannerText = text;
        redAlertMode = redAlert;
    }

    public static void clientTick() {
        if (glitchTicksRemaining > 0) {
            glitchTicksRemaining--;
        }
    }

    public static boolean isOverlayActive() {
        return glitchTicksRemaining > 0;
    }

    public static float overlayIntensity() {
        if (glitchTicksRemaining <= 0) {
            return 0.0F;
        }
        return Math.min(1.0F, (float) glitchTicksRemaining / (float) glitchMaxTicks);
    }

    public static Component bannerText() {
        return bannerText;
    }

    public static boolean isRedAlert() {
        return redAlertMode;
    }
}
