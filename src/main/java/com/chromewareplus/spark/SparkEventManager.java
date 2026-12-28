package com.chromewareplus.spark;

import com.chromeware.cyberware.ArmControls;
import com.chromeware.cyberware.SandevistanImplant;
import com.chromeware.humanity.Humanity;
import com.chromeware.humanity.HumanityRules;
import com.chromeware.humanity.HumanitySounds;
import com.chromeware.sandevistan.Sandevistan;
import com.chromewareplus.compat.GunCompatBridge;
import com.chromewareplus.config.ChromewarePlusConfig;
import com.chromewareplus.madness.MadnessManager;
import com.chromewareplus.profile.CapacityTier;
import com.chromewareplus.profile.HiddenSanityManager;
import com.chromewareplus.profile.HiddenTraumaData;
import com.chromewareplus.profile.NeuralProfileAdvancements;
import com.chromewareplus.profile.NeuralProfileAttachments;
import com.chromewareplus.profile.NeuralProfileData;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-side context scanner, Hidden Sanity ↔ Hallucination shaping engine, and
 * social/external-symptom manager for Create: Chromeware Plus.
 *
 * <p>Drives 13 native, zero-cliché psychological, perceptual, optical, and chrome-reflex events:
 * <ul>
 *   <li>Completely suppressed during active independent Madness ("Delilik").</li>
 *   <li>Shaped dynamically by {@link HiddenTraumaData} (violence, isolation/darkness, chrome overuse):
 *       how your hidden sanity breaks determines what kind of hallucinations haunt you.</li>
 *   <li>Dynamic tension-wave pacing tightens as Hidden Sanity fractures, eases under Immunosuppressants,
 *       grants genuine shielding to high-psyche profiles, and applies the ANOMALY high-tier crash risk.</li>
 * </ul>
 */
public final class SparkEventManager {
    private static final int CHECK_INTERVAL_TICKS = 60;
    private static final int EXTERNAL_SYMPTOM_INTERVAL = 35;
    private static final int ANTI_REPEAT_HISTORY = 3;
    private static final long STILL_HUMAN_WINDOW_TICKS = 20L * 60L; // 60s window after severe spark

    private static final Map<UUID, Long> LAST_SPARK_TICK = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_SEVERE_SPARK_TICK = new ConcurrentHashMap<>();
    private static final Map<UUID, Deque<SparkEventType>> RECENT_SPARK_TYPES = new ConcurrentHashMap<>();
    private static final Map<UUID, ActiveBetrayal> ACTIVE_BETRAYALS = new ConcurrentHashMap<>();

    private record ActiveBetrayal(int subjectEntityId, int petEntityId, long expiresAtTick) {}

    private SparkEventManager() {}

    public static boolean hadRecentSevereEpisode(ServerPlayer player) {
        Long last = LAST_SEVERE_SPARK_TICK.get(player.getUUID());
        if (last == null) {
            return false;
        }
        return (player.level().getGameTime() - last) <= STILL_HUMAN_WINDOW_TICKS;
    }

    /**
     * Called when independent Madness ("Delilik") activates — cancels any pending Betrayal
     * tracking so Madness cleanly overrides hallucinations without stale state.
     */
    public static void onMadnessStarted(ServerPlayer player) {
        if (player != null) {
            ACTIVE_BETRAYALS.remove(player.getUUID());
        }
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        long now = player.level().getGameTime();
        boolean inMadness = MadnessManager.isActive(player);

        // 1. Check active Betrayal Spark expiration -> award Trigger Discipline ONLY if player & innocent subject survived!
        ActiveBetrayal active = ACTIVE_BETRAYALS.get(player.getUUID());
        if (active != null && (inMadness || now >= active.expiresAtTick())) {
            ACTIVE_BETRAYALS.remove(player.getUUID());
            if (!inMadness && player.isAlive() && !player.isCreative() && !player.isSpectator()) {
                Entity sub = active.subjectEntityId() >= 0 ? player.level().getEntity(active.subjectEntityId()) : null;
                Entity pet = active.petEntityId() >= 0 ? player.level().getEntity(active.petEntityId()) : null;
                boolean innocentStillAlive = (sub != null && sub.isAlive()) || (pet != null && pet.isAlive());
                if (innocentStillAlive) {
                    NeuralProfileAdvancements.grantTriggerDiscipline(player);
                    NeuralProfileData profile = player.getData(NeuralProfileAttachments.NEURAL_PROFILE);
                    if (profile.initialized()) {
                        player.setData(NeuralProfileAttachments.NEURAL_PROFILE, profile.withHiddenPsycheDelta(2.0F));
                    }
                }
            }
        }

        // 2. External cyberpsychosis symptoms visible to OTHER players around you (Madness renders its own symptoms)
        if (!inMadness && ((player.tickCount + player.getId() * 3) % EXTERNAL_SYMPTOM_INTERVAL) == 0) {
            tickExternalSymptoms(player);
        }

        // 3. Staggered contextual Spark check
        if (((player.tickCount + (player.getId() * 7)) % CHECK_INTERVAL_TICKS) != 0) {
            return;
        }

        double currentHumanity = HumanityRules.humanity(Humanity.state(player).loss());
        NeuralProfileData profile = player.getData(NeuralProfileAttachments.NEURAL_PROFILE);
        double hiddenRatio = profile.initialized() ? profile.hiddenPsycheRatio() : 1.0D;
        HiddenTraumaData trauma = player.getData(NeuralProfileAttachments.HIDDEN_TRAUMA);

        if (currentHumanity < 20.0D && !player.isCreative() && !player.isSpectator()
                && HiddenSanityManager.countInstalledChrome(player) > 0) {
            double useLoss = player.hasData(Humanity.USE_LOSS) ? player.getData(Humanity.USE_LOSS) : 0.0D;
            if (useLoss > 0.0D || HiddenSanityManager.isPlayerCyberpsycho(player)) {
                NeuralProfileAdvancements.grantOverTheEdge(player);
            }
        }

        // ZERO hallucinations during independent Madness ("Delilik")!
        if (inMadness || player.isCreative() || player.isSpectator() || !player.isAlive()) {
            return;
        }

        double frequency = ChromewarePlusConfig.sparkFrequency();
        if (frequency <= 0.0D) {
            return;
        }

        // Hidden Sanity can trigger eerie early cracks even when visible Humanity still looks comfortable (< 86%)!
        boolean humanityEligible = currentHumanity < 72.0D;
        boolean hiddenCrackEligible = hiddenRatio < 0.62D && currentHumanity < 86.0D;
        boolean collapseEligible = trauma.medicationDependent();
        if (!humanityEligible && !hiddenCrackEligible && !collapseEligible) {
            return;
        }

        boolean medicated = Humanity.state(player).doseTicks() > 0;
        long minCooldown = Math.round(computeMinCooldownTicks(currentHumanity, hiddenRatio, trauma, medicated) / frequency);
        long last = LAST_SPARK_TICK.getOrDefault(player.getUUID(), -minCooldown);
        if (now - last < minCooldown) {
            return;
        }

        double chance = computeSparkChance(currentHumanity, hiddenRatio, profile, trauma, medicated) * frequency;
        RandomSource rng = player.getRandom();
        if (rng.nextDouble() < chance) {
            SparkEventType chosen = chooseContextualEvent(player, currentHumanity, hiddenRatio, trauma, medicated, rng);
            if (chosen != null) {
                trigger(player, chosen, false);
                LAST_SPARK_TICK.put(player.getUUID(), now);
            }
        }
    }

    private static long computeMinCooldownTicks(
            double humanity,
            double hiddenRatio,
            HiddenTraumaData trauma,
            boolean medicated
    ) {
        if (medicated) {
            // Immunosuppressants noticeably steady the mind and stretch wave spacing
            return 20L * 48L;
        }
        double minSec;
        if (trauma.medicationDependent() || hiddenRatio <= 0.15D) {
            minSec = 20.0D;
        } else if (hiddenRatio < 0.42D) {
            double t = (hiddenRatio - 0.15D) / 0.27D;
            minSec = Mth.lerp(t, 26.0D, 36.0D);
        } else if (hiddenRatio < 0.72D) {
            double t = (hiddenRatio - 0.42D) / 0.30D;
            minSec = Mth.lerp(t, 36.0D, 48.0D);
        } else {
            minSec = 52.0D;
        }
        // Very low visible Humanity compresses waves slightly too
        if (humanity < 25.0D) {
            minSec = Math.max(18.0D, minSec - 6.0D);
        }
        return Math.round(minSec * 20.0D);
    }

    private static double computeSparkChance(
            double currentHumanity,
            double hiddenRatio,
            NeuralProfileData profile,
            HiddenTraumaData trauma,
            boolean medicated
    ) {
        double humanityRisk = Math.max(0.0D, (72.0D - currentHumanity) / 72.0D);
        double hiddenRisk = Math.max(0.0D, (0.68D - hiddenRatio) / 0.68D);

        double chance = 0.022D + (humanityRisk * 0.13D) + (hiddenRisk * 0.125D);
        if (trauma.medicationDependent()) {
            chance += 0.055D;
        }

        // High Hidden Psyche (e.g. VOID_ANCHOR / healthy steady mind) grants genuine mental shielding!
        if (hiddenRatio >= 0.85D) {
            chance *= 0.65D;
        }

        // ANOMALY capacity high-tier risk ("Ne kadar yükseğe çıkarsan, düşüş o kadar sert olur")
        if (profile.initialized() && profile.capacityTier() == CapacityTier.ANOMALY && currentHumanity < 25.0D) {
            chance *= 1.25D;
        }

        // Active Chromeware Immunosuppressant significantly calms hallucination frequency
        if (medicated) {
            chance *= 0.32D;
        }

        return Mth.clamp(chance, 0.005D, 0.48D);
    }

    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer attacker)) {
            return;
        }
        ActiveBetrayal active = ACTIVE_BETRAYALS.get(attacker.getUUID());
        if (active == null) {
            return;
        }
        LivingEntity victim = event.getEntity();
        int vid = victim.getId();
        boolean hitTrackedInnocent = (active.subjectEntityId() >= 0 && vid == active.subjectEntityId())
                || (active.petEntityId() >= 0 && vid == active.petEntityId())
                || isInnocentAlly(victim, attacker);
        if (hitTrackedInnocent) {
            ACTIVE_BETRAYALS.remove(attacker.getUUID());
            NeuralProfileAdvancements.grantFriendlyFire(attacker);
            NeuralProfileData profile = attacker.getData(NeuralProfileAttachments.NEURAL_PROFILE);
            if (profile.initialized()) {
                playerErodeHiddenPsyche(attacker, profile, 8.0D);
            }
            HiddenTraumaData trauma = attacker.getData(NeuralProfileAttachments.HIDDEN_TRAUMA);
            attacker.setData(
                    NeuralProfileAttachments.HIDDEN_TRAUMA,
                    trauma.addTrauma(6.0D, HiddenTraumaData.TraumaSource.VIOLENCE, attacker.level().getGameTime())
            );
        }
    }

    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        LAST_SPARK_TICK.remove(id);
        LAST_SEVERE_SPARK_TICK.remove(id);
        RECENT_SPARK_TYPES.remove(id);
        ACTIVE_BETRAYALS.remove(id);
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        LAST_SPARK_TICK.clear();
        LAST_SEVERE_SPARK_TICK.clear();
        RECENT_SPARK_TYPES.clear();
        ACTIVE_BETRAYALS.clear();
    }

    private static void tickExternalSymptoms(ServerPlayer player) {
        if (!ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                || !ChromewarePlusConfig.SERVER.enableExternalSymptoms.get()) {
            return;
        }
        if (player.isSpectator() || player.isInvisible()) {
            return;
        }
        double humanity = HumanityRules.humanity(Humanity.state(player).loss());
        NeuralProfileData profile = player.getData(NeuralProfileAttachments.NEURAL_PROFILE);
        double hiddenRatio = profile.initialized() ? profile.hiddenPsycheRatio() : 1.0D;

        if (humanity >= 32.0D && hiddenRatio >= 0.35D) {
            return;
        }
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        RandomSource rng = player.getRandom();
        boolean deepCrisis = humanity < 15.0D || hiddenRatio < 0.20D;
        if (rng.nextFloat() > (deepCrisis ? 0.65F : 0.35F)) {
            return;
        }

        double x = player.getX() + (rng.nextDouble() - 0.5D) * 0.55D;
        double y = player.getY() + 1.15D + (rng.nextDouble() - 0.3D) * 0.55D;
        double z = player.getZ() + (rng.nextDouble() - 0.5D) * 0.55D;
        for (ServerPlayer observer : level.players()) {
            if (observer == player || observer.distanceToSqr(player) > 22.0D * 22.0D) {
                continue;
            }
            level.sendParticles(observer, ParticleTypes.ELECTRIC_SPARK, false, x, y, z, 2, 0.12D, 0.15D, 0.12D, 0.04D);
            if ((humanity < 18.0D || hiddenRatio < 0.22D) && rng.nextFloat() < 0.35F) {
                level.sendParticles(observer, ParticleTypes.SMOKE, false, x, player.getEyeY(), z, 1, 0.08D, 0.06D, 0.08D, 0.01D);
            }
        }
        if ((humanity < 20.0D || hiddenRatio < 0.20D) && rng.nextFloat() < 0.24F) {
            // Native Create: Chromeware glitch audio (never vanilla dispenser clicks!)
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    HumanitySounds.GLITCH, SoundSource.PLAYERS, 0.18F, 1.35F + rng.nextFloat() * 0.25F);
        }
    }

    private static SparkEventType chooseContextualEvent(
            ServerPlayer player,
            double humanity,
            double hiddenRatio,
            HiddenTraumaData trauma,
            boolean medicated,
            RandomSource rng
    ) {
        boolean hasNearbySubject = findBetrayalGunman(player) != null;
        boolean hasPeacefulNearby = hasPeacefulMobNearby(player, 24.0D);
        boolean hasAnyLivingInRange = findNearestLiving(player, 58.0D) != null;
        boolean hasCloseLiving = findNearestLiving(player, 24.0D) != null;
        int weaponSlot = GunCompatBridge.findWeaponSlotInHotbar(player);
        boolean hasChromeReflex = ArmControls.deployable(player)
                || SandevistanImplant.active(player)
                || weaponSlot >= 0;

        double violence = trauma.violenceAffinity();
        double isolation = trauma.isolationAffinity();
        double chrome = trauma.chromeAffinity();

        boolean severeTier = humanity < 34.0D || hiddenRatio < 0.34D || trauma.medicationDependent();
        boolean midTier = severeTier || humanity < 54.0D || hiddenRatio < 0.54D;

        Map<SparkEventType, Double> weights = new EnumMap<>(SparkEventType.class);

        // 1. Always-eligible atmospheric/perceptual baseline
        addWeight(weights, SparkEventType.PHANTOM_ECHO, 1.2D + isolation * 2.2D);
        addWeight(weights, SparkEventType.DECEPTIVE_HUD, 1.1D + chrome * 2.0D);
        addWeight(weights, SparkEventType.BLIND_SPOT_BREACH, 1.0D + isolation * 1.8D);
        addWeight(weights, SparkEventType.PHANTOM_HOLOCALL, 1.2D + isolation * 1.4D + chrome * 1.2D);
        if (hasAnyLivingInRange) {
            addWeight(weights, SparkEventType.UNCANNY_STARE, (severeTier ? 2.0D : 1.1D) + isolation * 2.4D);
        }

        // 2. Mid & Severe psychological / paranoid / hardware events
        if (midTier) {
            addWeight(weights, SparkEventType.PERIPHERAL_SHADOW, (severeTier ? 2.1D : 1.2D) + isolation * 2.4D);
            addWeight(weights, SparkEventType.PHANTOM_WOUND, (severeTier ? 1.5D : 1.0D) + violence * 1.8D);
            if (hasPeacefulNearby) {
                addWeight(weights, SparkEventType.OPTIC_FALSE_HOSTILES, (severeTier ? 1.6D : 1.0D) + violence * 2.2D);
            }
            if (hasChromeReflex) {
                addWeight(weights, SparkEventType.CHROME_REFLEX,
                        (severeTier ? 1.6D : 1.0D) + chrome * 2.1D + violence * 1.2D);
            }
            // Harsh motor/betrayal events are damped while Immunosuppressant is active
            double medDamp = medicated ? 0.18D : 1.0D;
            if (hasNearbySubject) {
                addWeight(weights, SparkEventType.BETRAYAL_SPARK,
                        ((severeTier ? 2.2D : 1.1D) + violence * 2.8D) * medDamp);
            }
            if (hasCloseLiving) {
                addWeight(weights, SparkEventType.MOTOR_TREMOR_LOCK,
                        ((severeTier ? 2.0D : 1.0D) + chrome * 2.6D) * medDamp);
            }
            if (weaponSlot >= 0) {
                addWeight(weights, SparkEventType.HOTBAR_HIJACK,
                        ((severeTier ? 1.5D : 0.9D) + violence * 1.7D + chrome * 1.1D) * medDamp);
            }
        }

        if (severeTier) {
            double medDamp = medicated ? 0.15D : 1.0D;
            addWeight(weights, SparkEventType.MICRO_BLACKOUT,
                    (1.4D + chrome * 2.0D + violence * 0.9D) * medDamp);
        }

        // 3. Anti-repeat damping over last 3 Spark events per player (prevents A-B-A-B loops)
        Deque<SparkEventType> recent = RECENT_SPARK_TYPES.get(player.getUUID());
        if (recent != null && !recent.isEmpty()) {
            SparkEventType mostRecent = recent.peekLast();
            for (SparkEventType past : recent) {
                Double cur = weights.get(past);
                if (cur != null) {
                    double factor = (past == mostRecent) ? 0.05D : 0.18D;
                    weights.put(past, cur * factor);
                }
            }
        }

        double total = 0.0D;
        for (double w : weights.values()) {
            if (w > 0.0D) {
                total += w;
            }
        }
        if (total <= 0.0D) {
            return null; // every eligible event is switched off in the config
        }
        double roll = rng.nextDouble() * total;
        double acc = 0.0D;
        for (Map.Entry<SparkEventType, Double> entry : weights.entrySet()) {
            double w = entry.getValue();
            if (w <= 0.0D) {
                continue;
            }
            acc += w;
            if (roll <= acc) {
                return entry.getKey();
            }
        }
        return null;
    }

    private static void addWeight(Map<SparkEventType, Double> map, SparkEventType type, double weight) {
        if (weight > 0.0D && ChromewarePlusConfig.sparkEventEnabled(type)) {
            map.put(type, map.getOrDefault(type, 0.0D) + weight);
        }
    }

    public static void trigger(ServerPlayer player, SparkEventType type) {
        trigger(player, type, true);
    }

    public static void trigger(ServerPlayer player, SparkEventType type, boolean force) {
        if (!force && MadnessManager.isActive(player)) {
            return;
        }
        int duration = 80;
        int auxSlot = -1;
        int subjectId = -1;
        int aimTargetId = player.getId();
        RandomSource rng = player.getRandom();
        long now = player.level().getGameTime();

        // Subtle duration escalation when Hidden Sanity is fractured (or ANOMALY below 25% Humanity)
        NeuralProfileData profile = player.getData(NeuralProfileAttachments.NEURAL_PROFILE);
        double hiddenRatio = profile.initialized() ? profile.hiddenPsycheRatio() : 1.0D;
        double humanity = HumanityRules.humanity(Humanity.state(player).loss());
        double intensityScale = 1.0D;
        if (hiddenRatio < 0.45D) {
            intensityScale += ((0.45D - hiddenRatio) / 0.45D) * 0.22D;
        }
        if (profile.initialized() && profile.capacityTier() == CapacityTier.ANOMALY && humanity < 25.0D) {
            intensityScale += 0.12D;
        }

        switch (type) {
            case BETRAYAL_SPARK -> {
                duration = scaleTicks(80 + rng.nextInt(25), intensityScale, 130);
                LivingEntity subject = findBetrayalGunman(player);
                if (subject == null) {
                    subject = findBetrayalSubject(player); // admin trigger with no player or villager around
                }
                TamableAnimal pet = findNearbyPlayerPet(player);
                if (subject == null) {
                    subject = pet;
                }
                if (subject != null) {
                    subjectId = subject.getId();
                }
                int petId = -1;
                if (pet != null) {
                    petId = pet.getId();
                    if (subject == null || pet.getId() != subject.getId()) {
                        aimTargetId = pet.getId();
                    }
                }
                if (SandevistanImplant.active(player) && !Sandevistan.isActive(player)) {
                    Sandevistan.toggle(player);
                }
                if (subjectId >= 0 || petId >= 0) {
                    ACTIVE_BETRAYALS.put(player.getUUID(), new ActiveBetrayal(
                            subjectId, petId, now + duration
                    ));
                }
                NeuralProfileAdvancements.grantPhantomMind(player);
            }
            case CHROME_REFLEX -> {
                duration = scaleTicks(65, intensityScale, 90);
                LivingEntity innocent = findBetrayalSubject(player);
                if (innocent != null) {
                    subjectId = innocent.getId();
                }
                boolean didChrome = false;
                if (ArmControls.deployable(player) && !ArmControls.anyDeployed(player) && rng.nextDouble() < 0.60D) {
                    ArmControls.toggle(player);
                    didChrome = ArmControls.anyDeployed(player);
                }
                if (!didChrome && SandevistanImplant.active(player) && !Sandevistan.isActive(player)) {
                    Sandevistan.toggle(player);
                    didChrome = Sandevistan.isActive(player);
                }
                if (!didChrome) {
                    auxSlot = GunCompatBridge.findWeaponSlotInHotbar(player);
                }
                if (didChrome || auxSlot >= 0) {
                    NeuralProfileAdvancements.grantWhosDriving(player);
                }
            }
            case DECEPTIVE_HUD -> {
                duration = scaleTicks(75 + rng.nextInt(40), intensityScale, 150);
                auxSlot = 3 + rng.nextInt(3);
                NeuralProfileAdvancements.grantPhantomMind(player);
            }
            case MICRO_BLACKOUT -> {
                duration = scaleTicks(28, intensityScale, 34);
                LivingEntity nearest = findNearestLiving(player, 16.0D);
                if (nearest != null) {
                    subjectId = nearest.getId();
                }
                boolean deployedOnWake = false;
                if (ArmControls.deployable(player) && !ArmControls.anyDeployed(player)) {
                    ArmControls.toggle(player);
                    deployedOnWake = ArmControls.anyDeployed(player);
                } else {
                    auxSlot = GunCompatBridge.findWeaponSlotInHotbar(player);
                }
                if (deployedOnWake || auxSlot >= 0 || ArmControls.anyDeployed(player)) {
                    NeuralProfileAdvancements.grantWhosDriving(player);
                }
            }
            case PHANTOM_ECHO -> {
                duration = scaleTicks(140 + rng.nextInt(40), intensityScale, 220);
                NeuralProfileAdvancements.grantPhantomMind(player);
            }
            case UNCANNY_STARE -> {
                // Stays locked across 64 blocks until the player actually notices a staring creature (60s safety cap)
                duration = 1200;
                NeuralProfileAdvancements.grantPhantomMind(player);
            }
            case PERIPHERAL_SHADOW -> {
                // Native Create: Chromeware Hallucinations.illusion 3D player doppelganger with glitching PsychoEyes!
                duration = scaleTicks(120, intensityScale, 160);
                LivingEntity other = findBetrayalSubject(player);
                if (other instanceof ServerPlayer otherSp) {
                    subjectId = otherSp.getId();
                }
                NeuralProfileAdvancements.grantPhantomMind(player);
            }
            case OPTIC_FALSE_HOSTILES -> {
                duration = scaleTicks(80 + rng.nextInt(35), intensityScale, 150);
                NeuralProfileAdvancements.grantPhantomMind(player);
            }
            case MOTOR_TREMOR_LOCK -> {
                duration = scaleTicks(92 + rng.nextInt(24), intensityScale, 145);
                LivingEntity nearest = findNearestLiving(player, 20.0D);
                if (nearest != null) {
                    subjectId = nearest.getId();
                }
                NeuralProfileAdvancements.grantWhosDriving(player);
            }
            case PHANTOM_WOUND -> {
                duration = 34;
                NeuralProfileAdvancements.grantPhantomMind(player);
            }
            case HOTBAR_HIJACK -> {
                duration = scaleTicks(90, intensityScale, 125);
                auxSlot = GunCompatBridge.findWeaponSlotInHotbar(player);
                if (auxSlot >= 0) {
                    NeuralProfileAdvancements.grantWhosDriving(player);
                }
            }
            case BLIND_SPOT_BREACH -> {
                duration = 35;
                NeuralProfileAdvancements.grantPhantomMind(player);
            }
            case PHANTOM_HOLOCALL -> {
                // Extended Cyberpunk Holocall: rings persistently (~5.5s), auto-answers itself with static/corrupt signal, then cuts off!
                duration = 160 + rng.nextInt(30);
                LivingEntity caller = findBetrayalSubject(player);
                if (caller instanceof ServerPlayer otherSp) {
                    subjectId = otherSp.getId();
                }
                NeuralProfileAdvancements.grantPhantomMind(player);
            }
        }

        Deque<SparkEventType> history = RECENT_SPARK_TYPES.computeIfAbsent(player.getUUID(), k -> new ArrayDeque<>());
        history.addLast(type);
        while (history.size() > ANTI_REPEAT_HISTORY) {
            history.pollFirst();
        }
        if (type.isSevere()) {
            LAST_SEVERE_SPARK_TICK.put(player.getUUID(), now);
        }
        PacketDistributor.sendToPlayer(player, new SparkEventPayload(type.id(), duration, auxSlot, subjectId, aimTargetId));
    }

    private static int scaleTicks(int baseTicks, double scale, int capTicks) {
        return Math.min(capTicks, Math.max(10, (int) Math.round(baseTicks * scale)));
    }

    private static void playerErodeHiddenPsyche(ServerPlayer player, NeuralProfileData profile, double loss) {
        double scaled = loss * profile.hiddenPsycheDrainMultiplier();
        player.setData(NeuralProfileAttachments.NEURAL_PROFILE, profile.withHiddenPsycheDelta(-scaled));
    }

    private static boolean hasPeacefulMobNearby(ServerPlayer player, double radius) {
        AABB box = player.getBoundingBox().inflate(radius);
        List<LivingEntity> list = player.level().getEntitiesOfClass(
                LivingEntity.class, box,
                e -> e != player && e.isAlive() && (e instanceof AbstractVillager || e instanceof Animal || e instanceof IronGolem)
        );
        return !list.isEmpty();
    }

    private static boolean isInnocentAlly(LivingEntity entity, ServerPlayer self) {
        if (entity == null || entity == self || !entity.isAlive() || entity.isSpectator()) {
            return false;
        }
        if (entity instanceof ServerPlayer || entity instanceof AbstractVillager || entity instanceof IronGolem) {
            return true;
        }
        return entity instanceof TamableAnimal pet && pet.isTame();
    }

    /** Someone who can visibly aim a weapon: another player, otherwise a villager. Golems and pets have no way to hold one. */
    private static LivingEntity findBetrayalGunman(ServerPlayer player) {
        List<LivingEntity> gunmen = player.level().getEntitiesOfClass(
                LivingEntity.class, player.getBoundingBox().inflate(18.0D),
                e -> e != player && e.isAlive() && !e.isSpectator() && !e.isBaby()
                        && (e instanceof ServerPlayer || e instanceof AbstractVillager)
        );
        List<LivingEntity> players = gunmen.stream().filter(ServerPlayer.class::isInstance).toList();
        List<LivingEntity> pool = players.isEmpty() ? gunmen : players;
        return pool.isEmpty() ? null : pool.get(player.getRandom().nextInt(pool.size()));
    }

    private static LivingEntity findBetrayalSubject(ServerPlayer player) {
        AABB box = player.getBoundingBox().inflate(18.0D);
        List<ServerPlayer> otherPlayers = player.level().getEntitiesOfClass(
                ServerPlayer.class, box, p -> p != player && p.isAlive() && !p.isSpectator()
        );
        if (!otherPlayers.isEmpty()) {
            return otherPlayers.get(player.getRandom().nextInt(otherPlayers.size()));
        }
        List<LivingEntity> allies = player.level().getEntitiesOfClass(
                LivingEntity.class, box,
                e -> e != player && e.isAlive() && (e instanceof AbstractVillager || e instanceof IronGolem)
        );
        if (!allies.isEmpty()) {
            return allies.get(player.getRandom().nextInt(allies.size()));
        }
        // Only genuine tamed pets as final fallback — NEVER wild cows, slimes, or hostile mobs!
        return findNearbyPlayerPet(player);
    }

    private static TamableAnimal findNearbyPlayerPet(ServerPlayer player) {
        AABB box = player.getBoundingBox().inflate(18.0D);
        List<TamableAnimal> pets = player.level().getEntitiesOfClass(
                TamableAnimal.class, box,
                pet -> pet.isAlive() && pet.isTame() && player.getUUID().equals(pet.getOwnerUUID())
        );
        return pets.isEmpty() ? null : pets.get(player.getRandom().nextInt(pets.size()));
    }

    private static LivingEntity findNearestLiving(ServerPlayer player, double radius) {
        AABB box = player.getBoundingBox().inflate(radius);
        List<LivingEntity> list = player.level().getEntitiesOfClass(
                LivingEntity.class, box,
                e -> e != player && e.isAlive() && !e.isSpectator()
        );
        LivingEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (LivingEntity e : list) {
            double d = e.distanceToSqr(player);
            if (d < bestDist) {
                bestDist = d;
                best = e;
            }
        }
        return best;
    }
}
