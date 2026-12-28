package com.chromewareplus.combat;

import com.chromewareplus.network.SlowedShotPathPayload;
import com.chromewareplus.network.SlowedShotPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Gun bullets live for a fixed number of ticks that is tuned to their full speed. A bullet Smart Link slowed down
 * therefore ages by the distance it covers instead of by time, and points along its real path, because bullets only
 * turn a fraction of the way each tick on their own.
 * <p>
 * Clients do not simulate these shots: a bullet's own gravity would drag it off the guided path between two updates.
 * They replay the server's path instead ({@link ShotPlayback}).
 */
public final class SlowedShot {
    /** The integrated server shares the JVM with the client, so each side keeps its own shots. */
    private static final Map<Integer, SlowedShot> SERVER = new HashMap<>();
    private static final Map<Integer, SlowedShot> CLIENT = new HashMap<>();
    /** How long the client waits for the entity of a shot it was told about. */
    private static final int MAX_MISSING_TICKS = 40;
    /** Without any path from the server by then, the client lets the shot fly on its own. */
    private static final int MAX_SILENT_TICKS = 10;

    private final double originalSpeed;
    private double age = -1.0D;
    private int elapsed;

    /** Server side: who sees the shot. */
    private final Set<ServerPlayer> watchers = new HashSet<>();

    /** Client side: the path to replay, or null until the entity is there. */
    private ShotPlayback playback;
    private final List<Vec3> early = new ArrayList<>();
    private boolean heard;
    private int silent;
    private int missing;
    private float yaw;
    private float pitch;
    private float yawBefore;
    private float pitchBefore;

    private SlowedShot(double originalSpeed) {
        this.originalSpeed = originalSpeed;
    }

    private static Map<Integer, SlowedShot> shots(Level level) {
        return level.isClientSide() ? CLIENT : SERVER;
    }

    /** Called before anyone sees the shot; {@link #onStartTracking} tells the clients. */
    static void track(Entity shot, double originalSpeed) {
        SERVER.put(shot.getId(), new SlowedShot(originalSpeed));
    }

    static boolean isTracked(Entity shot) {
        return shots(shot.level()).containsKey(shot.getId());
    }

    static void clearServer() {
        SERVER.clear();
    }

    /** Fires right after the spawn packet, so the client already knows the entity. */
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        SlowedShot shot = SERVER.get(event.getTarget().getId());
        if (shot != null && event.getEntity() instanceof ServerPlayer player) {
            shot.watchers.add(player);
            PacketDistributor.sendToPlayer(player, new SlowedShotPayload(event.getTarget().getId(), shot.originalSpeed));
        }
    }

    public static void onStopTracking(PlayerEvent.StopTracking event) {
        SlowedShot shot = SERVER.get(event.getTarget().getId());
        if (shot != null && event.getEntity() instanceof ServerPlayer player) {
            shot.watchers.remove(player);
        }
    }

    public static void onLeaveLevel(EntityLeaveLevelEvent event) {
        shots(event.getLevel()).remove(event.getEntity().getId());
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        if (SERVER.isEmpty()) {
            return;
        }
        Map<ServerPlayer, List<SlowedShotPathPayload.Point>> seen = new HashMap<>();
        SERVER.forEach((id, shot) -> {
            for (ServerPlayer player : shot.watchers) {
                Entity entity = player.level().getEntity(id);
                if (entity != null) {
                    seen.computeIfAbsent(player, p -> new ArrayList<>())
                            .add(new SlowedShotPathPayload.Point(id, entity.getX(), entity.getY(), entity.getZ()));
                }
            }
        });
        seen.forEach((player, points) -> PacketDistributor.sendToPlayer(player, new SlowedShotPathPayload(points)));
    }

    /** Runs after the entity's tickCount went up and before it ticks. */
    public static void onEntityTickPre(EntityTickEvent.Pre event) {
        Entity entity = event.getEntity();
        SlowedShot shot = shots(entity.level()).get(entity.getId());
        if (shot == null) {
            return;
        }
        if (entity.level().isClientSide() && shot.replay(entity)) {
            event.setCanceled(true);
            return;
        }
        if (shot.elapsed >= CombatEvents.MAX_FLIGHT_TICKS) {
            return;
        }
        shot.elapsed++;
        if (shot.age < 0.0D) {
            shot.age = entity.tickCount - 1;
        }
        shot.age += Math.min(1.0D, entity.getDeltaMovement().length() / shot.originalSpeed);
        entity.tickCount = Mth.floor(shot.age);
    }

    public static void onEntityTickPost(EntityTickEvent.Post event) {
        Entity entity = event.getEntity();
        if (!isTracked(entity)) {
            return;
        }
        Vec3 moved = entity.position().subtract(entity.xo, entity.yo, entity.zo);
        if (moved.lengthSqr() > 1.0E-6D) {
            CombatEvents.updateProjectileRotation(entity, moved);
        }
    }

    // --- Client side ---

    public static void handle(SlowedShotPayload payload) {
        CLIENT.put(payload.entityId(), new SlowedShot(payload.originalSpeed()));
    }

    public static void handle(SlowedShotPathPayload payload) {
        for (SlowedShotPathPayload.Point point : payload.points()) {
            SlowedShot shot = CLIENT.get(point.entityId());
            if (shot != null) {
                shot.heard = true;
                Vec3 pos = new Vec3(point.x(), point.y(), point.z());
                if (shot.playback != null) {
                    shot.playback.add(pos);
                } else {
                    shot.early.add(pos);
                }
            }
        }
    }

    /** Moves the shot along the server's path. False if the server never sent one. */
    private boolean replay(Entity entity) {
        if (!heard && ++silent > MAX_SILENT_TICKS) {
            return false;
        }
        if (playback == null) {
            playback = new ShotPlayback(entity.position());
            early.forEach(playback::add);
            early.clear();
            yaw = yawBefore = entity.getYRot();
            pitch = pitchBefore = entity.getXRot();
        }
        playback.step();
        yawBefore = yaw;
        pitchBefore = pitch;
        Vec3 moved = playback.to().subtract(playback.from());
        if (moved.lengthSqr() > 1.0E-6D) {
            CombatEvents.updateProjectileRotation(entity, moved);
            // Tracers blend their angles without wrapping, so crossing +-180 degrees would swing them through a full turn
            yaw = yawBefore + Mth.wrapDegrees(entity.getYRot() - yawBefore);
            pitch = entity.getXRot();
        }
        show(entity);
        return true;
    }

    private void show(Entity entity) {
        Vec3 from = playback.from();
        entity.setPos(playback.to());
        entity.xo = entity.xOld = from.x;
        entity.yo = entity.yOld = from.y;
        entity.zo = entity.zOld = from.z;
        entity.setYRot(yaw);
        entity.setXRot(pitch);
        entity.yRotO = yawBefore;
        entity.xRotO = pitchBefore;
    }

    public static void clientTick(Level level) {
        CLIENT.entrySet().removeIf(entry -> {
            SlowedShot shot = entry.getValue();
            shot.missing = level != null && level.getEntity(entry.getKey()) != null ? 0 : shot.missing + 1;
            return shot.missing > MAX_MISSING_TICKS;
        });
    }

    /** Vanilla movement packets still arrive between frames and would pull the shot off the replayed path. */
    public static void clientFrame(Level level) {
        if (level == null) {
            return;
        }
        CLIENT.forEach((id, shot) -> {
            Entity entity = shot.heard && shot.playback != null ? level.getEntity(id) : null;
            if (entity != null) {
                shot.show(entity);
            }
        });
    }

    public static void clearClient() {
        CLIENT.clear();
    }
}
