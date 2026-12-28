package com.chromewareplus.combat;

import com.chromeware.humanity.Humanity;
import com.chromeware.humanity.HumanitySounds;
import com.chromeware.humanity.HumanityState;
import com.chromewareplus.config.ChromewarePlusConfig;
import com.chromewareplus.madness.MadnessManager;
import com.chromewareplus.network.SmartLinkTargetPayload;
import com.chromewareplus.profile.HiddenSanityManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The one entity a Smart Link shot fired right now would go to. The marker on the client and the shots both use it, so
 * they never disagree. Normally that is the locked target; at low Humanity it keeps hopping to bystanders and back.
 */
public final class SmartLinkTarget {
    /** How often {@link #update} runs. */
    static final int UPDATE_TICKS = 2;
    private static final int MIN_HOP_TICKS = 6;
    private static final int MAX_HOP_TICKS = 14;
    private static final double DRIFT_RADIUS = 12.0D;
    private static final int GLITCH_PAUSE_TICKS = 20;

    private static final Map<UUID, SmartLinkTarget> TARGETS = new ConcurrentHashMap<>();

    private LivingEntity locked;
    private LivingEntity target;
    private int ticksToHop;
    private int glitchPause;

    private SmartLinkTarget() {}

    /** Null if nothing is locked. */
    public static LivingEntity current(Player player) {
        SmartLinkTarget state = TARGETS.get(player.getUUID());
        return state != null && state.target != null && state.target.level() == player.level()
                && CombatEvents.isValidSmartTarget(state.target, player) ? state.target : null;
    }

    public static boolean isDrifted(Player player) {
        SmartLinkTarget state = TARGETS.get(player.getUUID());
        return state != null && state.target != state.locked;
    }

    /** Takes over the lock of this moment, or null if there is none. */
    static void update(ServerPlayer player, LivingEntity locked) {
        SmartLinkTarget state = TARGETS.get(player.getUUID());
        if (state == null) {
            if (locked == null) {
                return;
            }
            state = new SmartLinkTarget();
            TARGETS.put(player.getUUID(), state);
        }
        LivingEntity before = state.target;
        boolean driftedBefore = state.target != state.locked;
        state.advance(player, locked);
        boolean drifted = state.target != state.locked;
        if (state.target != before || drifted != driftedBefore) {
            PacketDistributor.sendToPlayer(player, new SmartLinkTargetPayload(
                    state.target != null ? state.target.getId() : SmartLinkTargetPayload.NO_TARGET, drifted));
            if (drifted && state.glitchPause <= 0) {
                state.glitchPause = GLITCH_PAUSE_TICKS;
                player.playNotifySound(HumanitySounds.GLITCH, SoundSource.PLAYERS, 0.35F, 1.30F);
            }
        }
        if (locked == null) {
            TARGETS.remove(player.getUUID());
        }
    }

    private void advance(ServerPlayer player, LivingEntity nowLocked) {
        glitchPause -= UPDATE_TICKS;
        ticksToHop -= UPDATE_TICKS;
        if (nowLocked != locked) {
            locked = nowLocked;
            target = nowLocked;
        }
        double chance = locked != null ? driftChance(player) : 0.0D;
        if (chance <= 0.0D) {
            target = locked;
            return;
        }
        if (target != locked && !canDriftTo(player, locked, target)) {
            target = locked;
        }
        if (ticksToHop <= 0) {
            RandomSource random = player.getRandom();
            ticksToHop = random.nextIntBetweenInclusive(MIN_HOP_TICKS, MAX_HOP_TICKS);
            target = random.nextDouble() < chance ? wrongTarget(player, locked, target) : locked;
        }
    }

    /** A random bystander, a new one if possible. The locked target itself if there is none. */
    private static LivingEntity wrongTarget(ServerPlayer player, LivingEntity locked, LivingEntity previous) {
        List<LivingEntity> bystanders = driftCandidates(player, locked);
        if (bystanders.size() > 1) {
            bystanders.remove(previous);
        }
        return bystanders.isEmpty() ? locked : bystanders.get(player.getRandom().nextInt(bystanders.size()));
    }

    public static List<LivingEntity> driftCandidates(ServerPlayer player, LivingEntity locked) {
        return player.level().getEntitiesOfClass(LivingEntity.class, locked.getBoundingBox().inflate(DRIFT_RADIUS),
                entity -> canDriftTo(player, locked, entity));
    }

    /** Anyone in plain sight near the locked target, except players and animals that belong to somebody. */
    private static boolean canDriftTo(ServerPlayer player, LivingEntity locked, LivingEntity entity) {
        return entity != locked && !(entity instanceof Player) && !entity.isInvulnerable()
                && !(entity instanceof OwnableEntity pet && pet.getOwnerUUID() != null)
                && !(entity instanceof AbstractHorse horse && horse.isTamed())
                && !player.isAlliedTo(entity)
                && entity.level() == player.level()
                && entity.distanceToSqr(locked) <= DRIFT_RADIUS * DRIFT_RADIUS
                && CombatEvents.isValidSmartTarget(entity, player)
                && TargetSight.inPlainSight(player, entity);
    }

    private static double driftChance(ServerPlayer player) {
        HumanityState.View view = Humanity.view(player);
        if (view.doseTicks() > 0) {
            return 0.0D;
        }
        boolean outOfControl = MadnessManager.isActive(player) || HiddenSanityManager.isPlayerCyberpsycho(player);
        boolean loaded = ChromewarePlusConfig.SERVER_SPEC.isLoaded();
        return driftChance(
                outOfControl ? 0.0D : view.humanity(),
                loaded ? ChromewarePlusConfig.SERVER.smartLinkDriftThreshold.get() : 20.0D,
                loaded ? ChromewarePlusConfig.SERVER.smartLinkDriftMaxChance.get() : 0.5D
        );
    }

    /** Grows evenly from 0 at the threshold to {@code maxChance} at 0 Humanity. */
    public static double driftChance(double humanity, double threshold, double maxChance) {
        if (humanity >= threshold) {
            return 0.0D;
        }
        return maxChance * (1.0D - Math.max(0.0D, humanity) / threshold);
    }

    static void forget(UUID player) {
        TARGETS.remove(player);
    }

    static void clear() {
        TARGETS.clear();
    }
}
