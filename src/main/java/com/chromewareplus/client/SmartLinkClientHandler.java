package com.chromewareplus.client;

import com.chromeware.client.cyberware.KiroshiHighlights;
import com.chromewareplus.combat.CombatEvents;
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
        LivingEntity locked = CombatEvents.findLookedAtTarget(mc.level, player, CombatEvents.lockRange());
        if (locked != null) {
            KiroshiHighlights.highlight(locked, 300L);
        }
    }
}
