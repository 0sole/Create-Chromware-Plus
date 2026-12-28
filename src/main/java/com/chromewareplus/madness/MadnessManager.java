package com.chromewareplus.madness;

import com.chromeware.cyberware.ImplantCooldowns;
import com.chromeware.humanity.Humanity;
import com.chromeware.humanity.HumanityPackets;
import com.chromeware.humanity.HumanityRules;
import com.chromewareplus.ChromewarePlus;
import com.chromewareplus.config.ChromewarePlusConfig;
import com.chromewareplus.profile.CyberpunkAdvancementEvents;
import com.chromewareplus.profile.HiddenTraumaData;
import com.chromewareplus.profile.NeuralProfileAdvancements;
import com.chromewareplus.profile.NeuralProfileAttachments;
import com.chromewareplus.profile.NeuralProfileData;
import com.chromewareplus.spark.SparkEventManager;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Independent "Delilik" (Madness / Edgerunner Fury) engine — completely separate from
 * Create: Chromeware's 0%-Humanity Cyberpsychosis.
 *
 * <p>Core loop:
 * <ul>
 *   <li>Eligible once Humanity drops below the threshold (default {@code < 60%}).</li>
 *   <li>Every living kill rolls a low probability starting at {@code 0.5%} (default) and scaling smoothly
 *       higher as Humanity drops (with subtle extra pressure from fractured Hidden Sanity and rapid kill streaks).</li>
 *   <li>Runs for {@code 8s} base duration; each kill during Madness extends remaining time by {@code +4s}
 *       (up to a configurable cap).</li>
 *   <li>While active: ZERO hallucinations (both Spark &amp; native Chromeware), ZERO loss of control,
 *       +speed, +attack speed, +damage, reduced implant Humanity burn, and reduced implant cooldowns.</li>
 *   <li>When Madness expires while alive ("Fly High, Fall Hard"): grants {@code fly_high_fall_hard}
 *       and triggers a brief neurological crash + delayed hidden trauma rebound.</li>
 * </ul>
 */
public final class MadnessManager {
    private static final ResourceLocation MOD_SPEED =
            ResourceLocation.fromNamespaceAndPath(ChromewarePlus.MOD_ID, "madness_speed");
    private static final ResourceLocation MOD_ATTACK_SPEED =
            ResourceLocation.fromNamespaceAndPath(ChromewarePlus.MOD_ID, "madness_attack_speed");
    private static final ResourceLocation MOD_DAMAGE =
            ResourceLocation.fromNamespaceAndPath(ChromewarePlus.MOD_ID, "madness_damage");

    private static final DustParticleOptions GOLDEN_SPARK =
            new DustParticleOptions(new Vector3f(0.96F, 0.76F, 0.16F), 0.72F);

    /** Game time until which Madness cannot re-trigger; saved on the player so relogging does not clear it. */
    private static final String TAG_COOLDOWN_UNTIL = "chromeware_plus_madness_cooldown_until";

    private static final Map<UUID, ActiveRun> ACTIVE_RUNS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> COOLDOWN_UNTIL = new ConcurrentHashMap<>();

    private static final class ActiveRun {
        int remainingTicks;
        int maxTicks;
        int totalElapsedTicks;
        int kills;
        int syncCountdown;

        ActiveRun(int durationTicks) {
            this.remainingTicks = durationTicks;
            this.maxTicks = durationTicks;
            this.totalElapsedTicks = 0;
            this.kills = 0;
            this.syncCountdown = 20;
        }
    }

    private MadnessManager() {}

    // --- Fast state queries (safe on both logical server & client, zero NBT pollution on mobs) ---

    public static boolean isActive(LivingEntity entity) {
        if (entity == null) {
            return false;
        }
        if (!entity.level().isClientSide()) {
            ActiveRun run = ACTIVE_RUNS.get(entity.getUUID());
            if (run != null && run.remainingTicks > 0) {
                return true;
            }
        }
        return entity.hasData(NeuralProfileAttachments.MADNESS_STATE)
                && entity.getData(NeuralProfileAttachments.MADNESS_STATE).active();
    }

    public static int remainingTicks(ServerPlayer player) {
        ActiveRun run = ACTIVE_RUNS.get(player.getUUID());
        return run != null ? Math.max(0, run.remainingTicks) : 0;
    }

    public static int killsInCurrentRun(ServerPlayer player) {
        ActiveRun run = ACTIVE_RUNS.get(player.getUUID());
        return run != null ? run.kills : 0;
    }

    public static long cooldownRemainingTicks(ServerPlayer player) {
        Long until = COOLDOWN_UNTIL.get(player.getUUID());
        if (until == null) {
            return 0L;
        }
        return Math.max(0L, until - player.level().getGameTime());
    }

    // --- Safe config getters ---

    public static boolean isEnabled() {
        return !ChromewarePlusConfig.SERVER_SPEC.isLoaded() || ChromewarePlusConfig.SERVER.enableMadness.get();
    }

    public static double humanityThreshold() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.madnessHumanityThreshold.get() : 60.0D;
    }

    public static double baseChance() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.madnessBaseChance.get() : 0.005D;
    }

    public static double maxChance() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.madnessMaxChance.get() : 0.08D;
    }

    public static int baseDurationTicks() {
        int sec = ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.madnessBaseDurationSeconds.get() : 8;
        return Math.max(20, sec * 20);
    }

    public static int killExtensionTicks() {
        int sec = ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.madnessKillExtensionSeconds.get() : 4;
        return Math.max(0, sec * 20);
    }

    public static int maxDurationTicks() {
        int sec = ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.madnessMaxDurationSeconds.get() : 45;
        return sec <= 0 ? Integer.MAX_VALUE : Math.max(baseDurationTicks(), sec * 20);
    }

    public static int refractoryCooldownTicks() {
        int sec = ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.madnessRefractoryCooldownSeconds.get() : 30;
        return Math.max(0, sec * 20);
    }

    public static double speedBonus() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.madnessSpeedBonus.get() : 0.20D;
    }

    public static double attackSpeedBonus() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.madnessAttackSpeedBonus.get() : 0.25D;
    }

    public static double damageBonus() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.madnessDamageBonus.get() : 0.25D;
    }

    public static double humanityDrainMultiplier() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.madnessHumanityDrainMultiplier.get() : 0.45D;
    }

    public static double cooldownReduction() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.madnessCooldownReduction.get() : 0.35D;
    }

    public static boolean crashEnabled() {
        return !ChromewarePlusConfig.SERVER_SPEC.isLoaded() || ChromewarePlusConfig.SERVER.madnessCrashEnabled.get();
    }

    // --- Probability curve ---

    /**
     * Computes live trigger probability on killing a living entity.
     * Starts at {@code 0.5%} (default) just under {@code 60%} Humanity and climbs smoothly
     * as Humanity drops, with organic extra pressure from fractured Hidden Sanity and rapid kills.
     */
    public static double computeTriggerChance(ServerPlayer player, int rapidChainSize) {
        if (player == null || !isEnabled() || !player.isAlive() || player.isCreative() || player.isSpectator()) {
            return 0.0D;
        }
        if (isActive(player) || cooldownRemainingTicks(player) > 0L) {
            return 0.0D;
        }
        double threshold = humanityThreshold();
        double humanity = HumanityRules.humanity(Humanity.state(player).loss());
        if (humanity >= threshold) {
            return 0.0D;
        }

        double deficit = Mth.clamp((threshold - humanity) / Math.max(1.0D, threshold), 0.0D, 1.0D);
        double base = baseChance();
        double max = Math.max(base, maxChance());
        double chance = base + (max - base) * Math.pow(deficit, 1.35D);

        // Organic Hidden Sanity tie-in: fractured mind slips into Madness slightly more easily (+0%..+3%)
        NeuralProfileData profile = player.getData(NeuralProfileAttachments.NEURAL_PROFILE);
        if (profile.initialized()) {
            double hiddenRatio = profile.hiddenPsycheRatio();
            if (hiddenRatio < 0.60D) {
                chance += ((0.60D - hiddenRatio) / 0.60D) * 0.03D;
            }
        }

        // Rapid combat spree momentum (+0.4% per consecutive kill in 8s, capped at +2%)
        if (rapidChainSize >= 2) {
            chance += Math.min(5, rapidChainSize - 1) * 0.004D;
        }

        return Mth.clamp(chance, 0.0D, 0.35D);
    }

    // --- Core lifecycle ---

    /**
     * Called from {@link com.chromewareplus.profile.HiddenSanityManager#onLivingDeath} on any living kill.
     */
    public static void onLivingKill(ServerPlayer killer, LivingEntity victim, int rapidChainSize) {
        if (killer == null || victim == null || killer.level().isClientSide()
                || !killer.isAlive() || killer.isCreative() || killer.isSpectator()) {
            return;
        }
        if (!isEnabled()) {
            return;
        }

        ActiveRun existing = ACTIVE_RUNS.get(killer.getUUID());
        if (existing != null && existing.remainingTicks > 0) {
            extend(killer, existing);
            return;
        }

        double chance = computeTriggerChance(killer, rapidChainSize);
        if (chance > 0.0D && killer.getRandom().nextDouble() < chance) {
            start(killer, baseDurationTicks());
        }
    }

    public static void start(ServerPlayer player, int durationTicks) {
        if (player == null || player.level().isClientSide() || !player.isAlive()) {
            return;
        }
        int clamped = Math.max(20, durationTicks);
        ActiveRun run = new ActiveRun(clamped);
        ACTIVE_RUNS.put(player.getUUID(), run);
        COOLDOWN_UNTIL.remove(player.getUUID());
        player.getPersistentData().remove(TAG_COOLDOWN_UNTIL);

        applyModifiers(player);
        // Immediate 15% cooldown shave on currently ticking Chromeware implants so the surge feels instant
        ImplantCooldowns.reduce(player, 0.15D);

        // Cleanly dispel any active Spark or native Create: Chromeware psychosis/hallucinations on frame 0
        SparkEventManager.onMadnessStarted(player);
        PacketDistributor.sendToPlayer(player, new HumanityPackets.Episode(1, 0.0F, 0, false, new CompoundTag()));

        syncAttachment(player, new MadnessState(true, run.remainingTicks, run.maxTicks, 0));
        PacketDistributor.sendToPlayer(player, new MadnessEventPayload(
                MadnessEventPayload.KIND_START, run.remainingTicks, run.maxTicks, 0
        ));
    }

    private static void extend(ServerPlayer player, ActiveRun run) {
        int add = killExtensionTicks();
        int cap = maxDurationTicks();
        run.remainingTicks = (int) Math.min((long) cap, (long) run.remainingTicks + add);
        run.maxTicks = Math.max(run.maxTicks, run.remainingTicks);
        run.kills++;
        run.syncCountdown = 20;

        // Small per-kill cooldown shave (5%) to reward relentless momentum
        ImplantCooldowns.reduce(player, 0.05D);

        syncAttachment(player, new MadnessState(true, run.remainingTicks, run.maxTicks, run.kills));
        PacketDistributor.sendToPlayer(player, new MadnessEventPayload(
                MadnessEventPayload.KIND_EXTEND, run.remainingTicks, run.maxTicks, run.kills
        ));
    }

    private static void endSurvived(ServerPlayer player, ActiveRun run) {
        ACTIVE_RUNS.remove(player.getUUID());
        removeModifiers(player);
        syncAttachment(player, MadnessState.INACTIVE);

        int cd = refractoryCooldownTicks();
        if (cd > 0) {
            long until = player.level().getGameTime() + cd;
            COOLDOWN_UNTIL.put(player.getUUID(), until);
            player.getPersistentData().putLong(TAG_COOLDOWN_UNTIL, until);
        }

        PacketDistributor.sendToPlayer(player, new MadnessEventPayload(
                MadnessEventPayload.KIND_END_SURVIVED, 0, 0, run.kills
        ));

        // Grant "Fly High, Fall Hard" ("Yüksekten Uçan Sert Düşer") upon surviving a Madness storm!
        if (!player.isCreative() && !player.isSpectator() && player.isAlive()) {
            NeuralProfileAdvancements.grantFlyHighFallHard(player);
            CyberpunkAdvancementEvents.markCrisisExperienced(player);

            // Comedown ("Sert Düşüş") — brief neurological crash + delayed hidden trauma bill
            if (crashEnabled()) {
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 70, 0, true, false, true));
                player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, 0, true, false, true));

                double strainRebound = 3.0D + Math.min(6.0D, run.kills * 0.6D);
                Humanity.strain(player, strainRebound);

                if (ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                        && ChromewarePlusConfig.SERVER.enableHiddenSanityEngine.get()) {
                    double rate = ChromewarePlusConfig.SERVER.hiddenTraumaRateMultiplier.get();
                    double traumaBill = (3.5D + Math.min(12.0D, run.kills * 0.9D)) * rate;
                    HiddenTraumaData trauma = player.getData(NeuralProfileAttachments.HIDDEN_TRAUMA);
                    player.setData(
                            NeuralProfileAttachments.HIDDEN_TRAUMA,
                            trauma.addTrauma(traumaBill, HiddenTraumaData.TraumaSource.VIOLENCE, player.level().getGameTime())
                    );
                }

                // Subtle crash sparks visible to bystanders
                if (player.level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                            player.getX(), player.getY() + 1.15D, player.getZ(),
                            10, 0.35D, 0.40D, 0.35D, 0.06D);
                }
            }
        }
    }

    /** Continues a run that was interrupted by a logout, crash or world close. */
    private static void resumeSavedRun(ServerPlayer player) {
        MadnessState saved = player.hasData(NeuralProfileAttachments.MADNESS_STATE)
                ? player.getData(NeuralProfileAttachments.MADNESS_STATE) : MadnessState.INACTIVE;
        if (!saved.active() || saved.remainingTicks() <= 0 || !player.isAlive() || !isEnabled()) {
            stop(player, false);
            return;
        }
        ActiveRun run = new ActiveRun(saved.remainingTicks());
        run.maxTicks = Math.max(saved.maxTicks(), saved.remainingTicks());
        run.kills = saved.kills();
        ACTIVE_RUNS.put(player.getUUID(), run);
        applyModifiers(player);
        syncAttachment(player, new MadnessState(true, run.remainingTicks, run.maxTicks, run.kills));
        PacketDistributor.sendToPlayer(player, new MadnessEventPayload(
                MadnessEventPayload.KIND_START, run.remainingTicks, run.maxTicks, run.kills
        ));
    }

    public static void stop(ServerPlayer player, boolean sendPacket) {
        if (player == null) {
            return;
        }
        boolean hadRun = ACTIVE_RUNS.remove(player.getUUID()) != null;
        boolean hadAttachment = player.hasData(NeuralProfileAttachments.MADNESS_STATE)
                && player.getData(NeuralProfileAttachments.MADNESS_STATE).active();
        removeModifiers(player);
        if (hadAttachment || hadRun) {
            syncAttachment(player, MadnessState.INACTIVE);
            if (sendPacket) {
                PacketDistributor.sendToPlayer(player, new MadnessEventPayload(
                        MadnessEventPayload.KIND_END_ABORTED, 0, 0, 0
                ));
            }
        }
    }

    // --- Event hooks ---

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ActiveRun run = ACTIVE_RUNS.get(player.getUUID());
        if (run == null) {
            return;
        }
        if (!player.isAlive() || player.isSpectator() || !isEnabled()) {
            stop(player, true);
            return;
        }

        run.remainingTicks--;
        run.totalElapsedTicks++;
        if (run.remainingTicks <= 0) {
            endSurvived(player, run);
            return;
        }

        // Periodic modifier guard & lightweight attachment heartbeat (1Hz)
        run.syncCountdown--;
        if (run.syncCountdown <= 0) {
            run.syncCountdown = 20;
            applyModifiers(player);
            syncAttachment(player, new MadnessState(true, run.remainingTicks, run.maxTicks, run.kills));
        }

        // External golden adrenaline sparks visible to OTHER players in MP
        if ((run.totalElapsedTicks % 16) == 0 && !player.isInvisible()
                && player.level() instanceof ServerLevel level) {
            RandomSource rng = player.getRandom();
            double x = player.getX() + (rng.nextDouble() - 0.5D) * 0.60D;
            double y = player.getY() + 1.05D + (rng.nextDouble() - 0.25D) * 0.65D;
            double z = player.getZ() + (rng.nextDouble() - 0.5D) * 0.60D;
            for (ServerPlayer observer : level.players()) {
                if (observer == player || observer.distanceToSqr(player) > 26.0D * 26.0D) {
                    continue;
                }
                level.sendParticles(observer, GOLDEN_SPARK, false, x, y, z, 2, 0.14D, 0.18D, 0.14D, 0.02D);
                if (rng.nextFloat() < 0.35F) {
                    level.sendParticles(observer, ParticleTypes.ELECTRIC_SPARK, false, x, y, z, 1, 0.10D, 0.12D, 0.10D, 0.04D);
                }
            }
        }
    }

    public static void onPlayerDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !player.level().isClientSide()) {
            stop(player, true);
        }
    }

    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            long until = player.getPersistentData().getLong(TAG_COOLDOWN_UNTIL);
            if (until > player.level().getGameTime()) {
                COOLDOWN_UNTIL.put(player.getUUID(), until);
            } else {
                player.getPersistentData().remove(TAG_COOLDOWN_UNTIL);
            }
            resumeSavedRun(player);
        }
    }

    public static void onPlayerClone(PlayerEvent.Clone event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Long until = COOLDOWN_UNTIL.get(player.getUUID());
            if (until != null) {
                player.getPersistentData().putLong(TAG_COOLDOWN_UNTIL, until);
            }
            ActiveRun run = ACTIVE_RUNS.get(player.getUUID());
            if (!event.isWasDeath() && run != null) {
                // Returning from the End also clones the player; the run must survive that
                applyModifiers(player);
                syncAttachment(player, new MadnessState(true, run.remainingTicks, run.maxTicks, run.kills));
                return;
            }
            stop(player, false);
        }
    }

    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            // Keep the exact remaining run on the player so logging out cannot dodge the comedown
            ActiveRun run = ACTIVE_RUNS.remove(player.getUUID());
            if (run != null && run.remainingTicks > 0) {
                syncAttachment(player, new MadnessState(true, run.remainingTicks, run.maxTicks, run.kills));
            }
            removeModifiers(player);
            COOLDOWN_UNTIL.remove(player.getUUID());
        }
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        ACTIVE_RUNS.clear();
        COOLDOWN_UNTIL.clear();
    }

    // --- Helpers ---

    private static void applyModifiers(ServerPlayer player) {
        setModifier(player, Attributes.MOVEMENT_SPEED, MOD_SPEED, speedBonus());
        setModifier(player, Attributes.ATTACK_SPEED, MOD_ATTACK_SPEED, attackSpeedBonus());
        setModifier(player, Attributes.ATTACK_DAMAGE, MOD_DAMAGE, damageBonus());
    }

    private static void removeModifiers(ServerPlayer player) {
        clearModifier(player, Attributes.MOVEMENT_SPEED, MOD_SPEED);
        clearModifier(player, Attributes.ATTACK_SPEED, MOD_ATTACK_SPEED);
        clearModifier(player, Attributes.ATTACK_DAMAGE, MOD_DAMAGE);
    }

    private static void setModifier(
            ServerPlayer player,
            net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr,
            ResourceLocation id,
            double amount
    ) {
        AttributeInstance inst = player.getAttribute(attr);
        if (inst == null) {
            return;
        }
        if (amount <= 0.0D) {
            inst.removeModifier(id);
            return;
        }
        AttributeModifier existing = inst.getModifier(id);
        if (existing == null || Math.abs(existing.amount() - amount) > 1.0E-4D) {
            inst.removeModifier(id);
            inst.addTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    private static void clearModifier(
            ServerPlayer player,
            net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr,
            ResourceLocation id
    ) {
        AttributeInstance inst = player.getAttribute(attr);
        if (inst != null) {
            inst.removeModifier(id);
        }
    }

    private static void syncAttachment(ServerPlayer player, MadnessState state) {
        player.setData(NeuralProfileAttachments.MADNESS_STATE, state);
    }
}
