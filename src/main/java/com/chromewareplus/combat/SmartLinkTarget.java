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
 * they never disagree. Normally that is the locked target. At low Humanity it slips to bystanders for a moment now and
 * then, the lower the more often; in Madness it keeps hopping to them and back.
 */
public final class SmartLinkTarget {
    /** How often {@link #update} runs. */
    static final int UPDATE_TICKS = 2;
    private static final int MIN_HOP_TICKS = 6;
    private static final int MAX_HOP_TICKS = 14;
    private static final double DRIFT_RADIUS = 12.0D;
    private static final int GLITCH_PAUSE_TICKS = 20;
    /** Pauses and slips are this much shorter or longer at random. */
    private static final double PAUSE_SPREAD = 0.25D;
    private static final double SLIP_SPREAD = 0.2D;
    /** A slip that is due but finds no bystander waits this long before it looks again. */
    private static final int RETRY_TICKS = 20;

    private static final Map<UUID, SmartLinkTarget> TARGETS = new ConcurrentHashMap<>();

    private LivingEntity locked;
    private LivingEntity target;
    private int ticksToHop;
    private int glitchPause;
    /** Pause since the last slip, as a fraction of a full one. Only grows while something is locked. */
    private double waited;
    private double pauseLength;
    private int slipTicks;

    private SmartLinkTarget(RandomSource random) {
        pauseLength = spread(random, PAUSE_SPREAD);
    }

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
            state = new SmartLinkTarget(player.getRandom());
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
    }

    private void advance(ServerPlayer player, LivingEntity nowLocked) {
        glitchPause -= UPDATE_TICKS;
        if (nowLocked != locked) {
            locked = nowLocked;
            target = nowLocked;
        }
        if (locked == null) {
            return;
        }
        double threshold = driftBelowHumanity();
        double chance = wrongHopChance();
        HumanityState.View view = Humanity.view(player);
        if (threshold <= 0.0D || chance <= 0.0D || view.doseTicks() > 0) {
            steady();
            return;
        }
        RandomSource random = player.getRandom();
        if (MadnessManager.isActive(player)) {
            hop(player, random, chance);
            return;
        }
        double humanity = HiddenSanityManager.isPlayerCyberpsycho(player) ? 0.0D : view.humanity();
        if (humanity >= threshold) {
            steady();
            return;
        }
        if (slipTicks > 0) {
            slipTicks -= UPDATE_TICKS;
            if (slipTicks > 0) {
                hop(player, random, chance);
            } else {
                steady();
            }
            return;
        }
        target = locked;
        double pause = pauseTicks(humanity, threshold, longestPauseTicks(), shortestPauseTicks());
        waited += UPDATE_TICKS / pause;
        if (waited < pauseLength) {
            return;
        }
        LivingEntity wrong = wrongTarget(player, locked, target);
        if (wrong == locked) {
            waited = pauseLength - RETRY_TICKS / pause;
            return;
        }
        waited = 0.0D;
        pauseLength = spread(random, PAUSE_SPREAD);
        slipTicks = (int) Math.round(slipLengthTicks() * spread(random, SLIP_SPREAD));
        ticksToHop = random.nextIntBetweenInclusive(MIN_HOP_TICKS, MAX_HOP_TICKS);
        target = wrong;
    }

    private void steady() {
        slipTicks = 0;
        target = locked;
    }

    /** Every few ticks on to a bystander or back to the locked target. */
    private void hop(ServerPlayer player, RandomSource random, double wrongChance) {
        ticksToHop -= UPDATE_TICKS;
        if (target != locked && !canDriftTo(player, locked, target)) {
            target = locked;
        }
        if (ticksToHop <= 0) {
            ticksToHop = random.nextIntBetweenInclusive(MIN_HOP_TICKS, MAX_HOP_TICKS);
            target = random.nextDouble() < wrongChance ? wrongTarget(player, locked, target) : locked;
        }
    }

    private static double spread(RandomSource random, double amount) {
        return 1.0D + (random.nextDouble() * 2.0D - 1.0D) * amount;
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

    /** Average pause between two slips: the longest one right below the threshold, the shortest at 0 Humanity. */
    public static double pauseTicks(double humanity, double threshold, double longest, double shortest) {
        return shortest + (longest - shortest) * Math.clamp(humanity / threshold, 0.0D, 1.0D);
    }

    private static double driftBelowHumanity() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded() ? ChromewarePlusConfig.SERVER.smartLinkDriftBelowHumanity.get() : 60.0D;
    }

    private static double wrongHopChance() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded() ? ChromewarePlusConfig.SERVER.smartLinkDriftMaxChance.get() : 0.5D;
    }

    private static double longestPauseTicks() {
        return 20.0D * (ChromewarePlusConfig.SERVER_SPEC.isLoaded() ? ChromewarePlusConfig.SERVER.smartLinkDriftLongestPause.get() : 90.0D);
    }

    private static double shortestPauseTicks() {
        return 20.0D * (ChromewarePlusConfig.SERVER_SPEC.isLoaded() ? ChromewarePlusConfig.SERVER.smartLinkDriftShortestPause.get() : 20.0D);
    }

    private static double slipLengthTicks() {
        return 20.0D * (ChromewarePlusConfig.SERVER_SPEC.isLoaded() ? ChromewarePlusConfig.SERVER.smartLinkDriftSeconds.get() : 2.5D);
    }

    static void forget(UUID player) {
        TARGETS.remove(player);
    }

    static void clear() {
        TARGETS.clear();
    }
}
