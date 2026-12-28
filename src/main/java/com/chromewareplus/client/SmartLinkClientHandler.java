package com.chromewareplus.client;

import com.chromeware.client.cyberware.KiroshiHighlights;
import com.chromeware.cyberware.KiroshiOptics;
import com.chromewareplus.config.ChromewarePlusConfig;
import com.chromewareplus.network.SmartLinkTargetPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.LivingEntity;

/**
 * Keeps the target the server chose for the next Smart Link shot. {@link SmartLinkMarker} frames it, and Create:
 * Chromeware's native {@link KiroshiHighlights} outlines it.
 */
public final class SmartLinkClientHandler {
    /** Just enough to bridge a tick, so the old outline goes out as soon as the target changes. */
    private static final int HIGHLIGHT_TICKS = 2;

    private static ClientLevel level;
    private static int targetId = SmartLinkTargetPayload.NO_TARGET;
    private static boolean drifted;

    private SmartLinkClientHandler() {}

    public static void handle(SmartLinkTargetPayload payload) {
        level = Minecraft.getInstance().level;
        targetId = payload.entityId();
        drifted = payload.drifted();
    }

    /** Null if nothing is locked or the target is not loaded here. Entity ids mean nothing in another level. */
    static LivingEntity target() {
        ClientLevel now = Minecraft.getInstance().level;
        return targetId != SmartLinkTargetPayload.NO_TARGET && now != null && now == level
                && now.getEntity(targetId) instanceof LivingEntity living ? living : null;
    }

    static boolean drifted() {
        return drifted;
    }

    public static void clear() {
        level = null;
        targetId = SmartLinkTargetPayload.NO_TARGET;
        drifted = false;
    }

    public static void clientTick() {
        Minecraft mc = Minecraft.getInstance();
        LivingEntity target = target();
        if (target == null || mc.player == null || mc.isPaused() || !ChromewarePlusConfig.showSmartLinkLockHighlight()) {
            return;
        }
        // Without optics the base mod wipes its highlights every tick, which would make this one flicker
        if (KiroshiOptics.installed(mc.player) != null) {
            KiroshiHighlights.highlight(target, target.level().getGameTime() + HIGHLIGHT_TICKS);
        }
    }
}
