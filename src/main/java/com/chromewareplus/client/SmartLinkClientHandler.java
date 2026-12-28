package com.chromewareplus.client;

import com.chromeware.client.cyberware.KiroshiHighlights;
import com.chromeware.cyberware.KiroshiOptics;
import com.chromewareplus.combat.CombatEvents;
import com.chromewareplus.combat.ScannerSight;
import com.chromewareplus.config.ChromewarePlusConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Client-side Smart Link visual lock indicator:
 * while Smart Link is installed and the player holds a bow, crossbow, trident, or gun,
 * highlights the exact target being looked at using Create: Chromeware's native {@link KiroshiHighlights}.
 */
public final class SmartLinkClientHandler {
    /** Outlives the two ticks between refreshes, so the outline is steady and goes out soon after looking away. */
    private static final int HIGHLIGHT_TICKS = 5;

    private SmartLinkClientHandler() {}

    public static void clientTick() {
        if (!ChromewarePlusConfig.showSmartLinkLockHighlight()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.isPaused()) {
            return;
        }
        if ((player.tickCount & 1) != 0) {
            return;
        }
        if (!player.isAlive() || player.isSpectator()) {
            return;
        }
        if (!CombatEvents.hasSmartLink(player) || !CombatEvents.isHoldingRangedOrGun(player)) {
            return;
        }
        ScannerSight.update(player);
        // Without optics the base mod wipes its highlights every tick, which would make this one flicker
        if (KiroshiOptics.installed(player) == null) {
            return;
        }
        LivingEntity locked = CombatEvents.findLookedAtTarget(mc.level, player, CombatEvents.lockRange());
        if (locked != null) {
            KiroshiHighlights.highlight(locked, mc.level.getGameTime() + HIGHLIGHT_TICKS);
        }
    }
}
