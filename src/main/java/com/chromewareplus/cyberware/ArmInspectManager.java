package com.chromewareplus.cyberware;

import com.chromeware.cyberware.GorillaCombat;
import com.chromeware.cyberware.GorillaState;
import com.chromeware.mantis.MantisImplant;
import com.chromewareplus.network.ArmInspectBroadcastPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-side coordinator for deployed arm implant inspect animations (J key by default).
 * Validates state and cooldown, then broadcasts to tracking players &amp; self so both
 * 1st-person and 3rd-person multiplayer observers see and hear the inspect animation.
 */
public final class ArmInspectManager {
    private static final long GORILLA_COOLDOWN_TICKS = 36L; // matches 1.73s gorilla_inspect clip
    private static final long MANTIS_COOLDOWN_TICKS = 106L; // matches 5.32s mantis_inspect clip
    private static final long CLAWS_COOLDOWN_TICKS = 58L; // matches 2.80s claws_inspect clip
    private static final Map<UUID, Long> NEXT_ALLOWED_TICK = new ConcurrentHashMap<>();

    private ArmInspectManager() {}

    public static void handleRequest(ServerPlayer player) {
        if (player == null || !player.isAlive() || player.isSpectator()) {
            return;
        }
        long now = player.level().getGameTime();
        Long nextAllowed = NEXT_ALLOWED_TICK.get(player.getUUID());
        if (nextAllowed != null && now < nextAllowed) {
            return;
        }

        byte kind = detectInspectableKind(player);
        if (kind == 0) {
            return;
        }

        long cooldown = switch (kind) {
            case ArmInspectBroadcastPayload.KIND_MANTIS -> MANTIS_COOLDOWN_TICKS;
            case ArmInspectBroadcastPayload.KIND_CLAWS -> CLAWS_COOLDOWN_TICKS;
            default -> GORILLA_COOLDOWN_TICKS;
        };
        NEXT_ALLOWED_TICK.put(player.getUUID(), now + cooldown);
        if (NEXT_ALLOWED_TICK.size() > 256) {
            NEXT_ALLOWED_TICK.entrySet().removeIf(e -> now > e.getValue() + 1200L);
        }

        PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                player,
                new ArmInspectBroadcastPayload(player.getId(), kind)
        );
    }

    private static byte detectInspectableKind(ServerPlayer player) {
        // 1. Gorilla Arms (deployed & not charging/barraging)
        if (GorillaCombat.deployed(player)) {
            GorillaState gs = GorillaCombat.state(player);
            if (!gs.charging(HumanoidArm.LEFT)
                    && !gs.charging(HumanoidArm.RIGHT)
                    && !GorillaCombat.barraging(player)) {
                return ArmInspectBroadcastPayload.KIND_GORILLA;
            }
        }
        // 2. Mantis Blades (deployed & resting on deployed arm(s))
        if (MantisImplant.deployed(player)) {
            boolean anyResting = false;
            boolean anyBusy = false;
            for (HumanoidArm arm : HumanoidArm.values()) {
                if (MantisImplant.deployed(player, arm)) {
                    if (MantisImplant.state(player, arm).resting()) {
                        anyResting = true;
                    } else {
                        anyBusy = true;
                    }
                }
            }
            if (anyResting && !anyBusy) {
                return ArmInspectBroadcastPayload.KIND_MANTIS;
            }
        }
        // 3. Cyber Claws (deployed & not charging — client plays only if a "claws_inspect" clip is loaded!)
        if (CyberClawsImplant.deployed(player)) {
            if (!CyberClawsImplant.charging(player, HumanoidArm.LEFT)
                    && !CyberClawsImplant.charging(player, HumanoidArm.RIGHT)) {
                return ArmInspectBroadcastPayload.KIND_CLAWS;
            }
        }
        return 0;
    }

    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        NEXT_ALLOWED_TICK.remove(event.getEntity().getUUID());
    }

    /** Cooldowns are stored in world game time, so they must never leak into the next world. */
    public static void onServerStopped(ServerStoppedEvent event) {
        NEXT_ALLOWED_TICK.clear();
    }
}
