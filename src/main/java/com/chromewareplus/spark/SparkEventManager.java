package com.chromewareplus.spark;

import com.chromeware.cyberware.ArmControls;
import com.chromeware.cyberware.SandevistanImplant;
import com.chromeware.humanity.Humanity;
import com.chromeware.humanity.HumanityRules;
import com.chromeware.humanity.HumanitySounds;
import com.chromeware.sandevistan.Sandevistan;
import com.chromewareplus.compat.GunCompatBridge;
import com.chromewareplus.config.ChromewarePlusConfig;
import com.chromewareplus.profile.HiddenSanityManager;
import com.chromewareplus.profile.NeuralProfileAdvancements;
import com.chromewareplus.profile.NeuralProfileAttachments;
import com.chromewareplus.profile.NeuralProfileData;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-side context scanner & social/external-symptom manager for Create: Chromeware Plus.
 * Drives 16 native, zero-cliché psychological, perceptual, optical, and chrome-reflex events
 * and tracks player restraint vs panic.
 */
public final class SparkEventManager {
    private static final int CHECK_INTERVAL_TICKS = 60;
    private static final int EXTERNAL_SYMPTOM_INTERVAL = 35;
    private static final long MIN_COOLDOWN_TICKS = 20L * 42L; // 42s minimum tension wave gap
    private static final long STILL_HUMAN_WINDOW_TICKS = 20L * 60L; // 60s window after severe spark

    private static final Map<UUID, Long> LAST_SPARK_TICK = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_SEVERE_SPARK_TICK = new ConcurrentHashMap<>();
    private static final Map<UUID, SparkEventType> LAST_SPARK_TYPE = new ConcurrentHashMap<>();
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

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        long now = player.level().getGameTime();

        // 1. Check active Betrayal Spark expiration -> award Trigger Discipline ONLY if player & innocent subject survived!
        ActiveBetrayal active = ACTIVE_BETRAYALS.get(player.getUUID());
        if (active != null && now >= active.expiresAtTick()) {
            ACTIVE_BETRAYALS.remove(player.getUUID());
            if (player.isAlive() && !player.isCreative() && !player.isSpectator()) {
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

        // 2. External cyberpsychosis symptoms visible to OTHER players around you
        if (((player.tickCount + player.getId() * 3) % EXTERNAL_SYMPTOM_INTERVAL) == 0) {
            tickExternalSymptoms(player);
        }

        // 3. Staggered contextual Spark check
        if (((player.tickCount + (player.getId() * 7)) % CHECK_INTERVAL_TICKS) != 0) {
            return;
        }

        double currentHumanity = HumanityRules.humanity(Humanity.state(player).loss());
        NeuralProfileData profile = player.getData(NeuralProfileAttachments.NEURAL_PROFILE);
        double hiddenRatio = profile.initialized() ? profile.hiddenPsycheRatio() : 1.0D;

        if (currentHumanity < 20.0D && !player.isCreative() && !player.isSpectator()
                && HiddenSanityManager.countInstalledChrome(player) > 0) {
            double useLoss = player.hasData(Humanity.USE_LOSS) ? player.getData(Humanity.USE_LOSS) : 0.0D;
            if (useLoss > 0.0D || HiddenSanityManager.isPlayerCyberpsycho(player)) {
                NeuralProfileAdvancements.grantOverTheEdge(player);
            }
        }

        if (currentHumanity >= 72.0D && hiddenRatio >= 0.65D) {
            return;
        }
        if (player.isCreative() || player.isSpectator()) {
            return;
        }

        long last = LAST_SPARK_TICK.getOrDefault(player.getUUID(), -MIN_COOLDOWN_TICKS);
        if (now - last < MIN_COOLDOWN_TICKS) {
            return;
        }

        double humanityRisk = Math.max(0.0D, (72.0D - currentHumanity) / 72.0D);
        double hiddenRisk = Math.max(0.0D, (0.65D - hiddenRatio) / 0.65D);
        double chance = 0.025D + (humanityRisk * 0.14D) + (hiddenRisk * 0.095D);

        RandomSource rng = player.getRandom();
        if (rng.nextDouble() < chance) {
            SparkEventType chosen = chooseContextualEvent(player, currentHumanity, hiddenRatio, rng);
            if (chosen != null) {
                trigger(player, chosen);
                LAST_SPARK_TICK.put(player.getUUID(), now);
            }
        }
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
        }
    }

    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        LAST_SPARK_TICK.remove(id);
        LAST_SEVERE_SPARK_TICK.remove(id);
        LAST_SPARK_TYPE.remove(id);
        ACTIVE_BETRAYALS.remove(id);
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        LAST_SPARK_TICK.clear();
        LAST_SEVERE_SPARK_TICK.clear();
        LAST_SPARK_TYPE.clear();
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
        if (rng.nextFloat() > (humanity < 15.0D ? 0.65F : 0.35F)) {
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
            if (humanity < 18.0D && rng.nextFloat() < 0.35F) {
                level.sendParticles(observer, ParticleTypes.SMOKE, false, x, player.getEyeY(), z, 1, 0.08D, 0.06D, 0.08D, 0.01D);
            }
        }
        if (humanity < 20.0D && rng.nextFloat() < 0.24F) {
            // Native Create: Chromeware glitch audio (never vanilla dispenser clicks!)
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    HumanitySounds.GLITCH, SoundSource.PLAYERS, 0.18F, 1.35F + rng.nextFloat() * 0.25F);
        }
    }

    private static SparkEventType chooseContextualEvent(ServerPlayer player, double humanity, double hiddenRatio, RandomSource rng) {
        SparkEventType previous = LAST_SPARK_TYPE.get(player.getUUID());
        boolean hasNearbySubject = findBetrayalSubject(player) != null;
        boolean hasPeacefulNearby = hasPeacefulMobNearby(player, 24.0D);
        boolean hasAnyLivingInRange = findNearestLiving(player, 58.0D) != null;
        boolean hasCloseLiving = findNearestLiving(player, 24.0D) != null;
        int weaponSlot = GunCompatBridge.findWeaponSlotInHotbar(player);
        boolean hasChromeReflex = ArmControls.deployable(player)
                || SandevistanImplant.active(player)
                || weaponSlot >= 0;

        List<SparkEventType> pool = new ArrayList<>();

        if (humanity < 34.0D || hiddenRatio < 0.32D) {
            if (hasNearbySubject) {
                pool.add(SparkEventType.BETRAYAL_SPARK);
                pool.add(SparkEventType.BETRAYAL_SPARK);
            }
            if (hasAnyLivingInRange) {
                pool.add(SparkEventType.UNCANNY_STARE);
                pool.add(SparkEventType.UNCANNY_STARE);
            }
            if (hasCloseLiving) {
                pool.add(SparkEventType.MOTOR_TREMOR_LOCK);
                pool.add(SparkEventType.MOTOR_TREMOR_LOCK);
            }
            if (hasPeacefulNearby) {
                pool.add(SparkEventType.OPTIC_FALSE_HOSTILES);
            }
            if (hasChromeReflex) {
                pool.add(SparkEventType.CHROME_REFLEX);
            }
            if (weaponSlot >= 0) {
                pool.add(SparkEventType.HOTBAR_HIJACK);
            }
            pool.add(SparkEventType.PERIPHERAL_SHADOW);
            pool.add(SparkEventType.PERIPHERAL_SHADOW);
            pool.add(SparkEventType.PHANTOM_HOLOCALL);
            pool.add(SparkEventType.PHANTOM_HOLOCALL);
            pool.add(SparkEventType.MICRO_BLACKOUT);
            pool.add(SparkEventType.PHANTOM_WOUND);
            pool.add(SparkEventType.BLIND_SPOT_BREACH);
            pool.add(SparkEventType.DECEPTIVE_HUD);
            pool.add(SparkEventType.PHANTOM_ECHO);
        } else if (humanity < 52.0D || hiddenRatio < 0.48D) {
            if (hasNearbySubject) {
                pool.add(SparkEventType.BETRAYAL_SPARK);
            }
            if (hasAnyLivingInRange) {
                pool.add(SparkEventType.UNCANNY_STARE);
            }
            if (hasCloseLiving) {
                pool.add(SparkEventType.MOTOR_TREMOR_LOCK);
            }
            if (hasPeacefulNearby) {
                pool.add(SparkEventType.OPTIC_FALSE_HOSTILES);
            }
            if (hasChromeReflex) {
                pool.add(SparkEventType.CHROME_REFLEX);
            }
            if (weaponSlot >= 0) {
                pool.add(SparkEventType.HOTBAR_HIJACK);
            }
            pool.add(SparkEventType.PERIPHERAL_SHADOW);
            pool.add(SparkEventType.PHANTOM_HOLOCALL);
            pool.add(SparkEventType.PHANTOM_WOUND);
            pool.add(SparkEventType.BLIND_SPOT_BREACH);
            pool.add(SparkEventType.DECEPTIVE_HUD);
            pool.add(SparkEventType.PHANTOM_ECHO);
        } else {
            pool.add(SparkEventType.PHANTOM_ECHO);
            pool.add(SparkEventType.DECEPTIVE_HUD);
            pool.add(SparkEventType.BLIND_SPOT_BREACH);
            pool.add(SparkEventType.PHANTOM_HOLOCALL);
            if (hasAnyLivingInRange) {
                pool.add(SparkEventType.UNCANNY_STARE);
            }
        }

        if (pool.isEmpty()) {
            return SparkEventType.PHANTOM_ECHO;
        }
        for (int attempt = 0; attempt < 6; attempt++) {
            SparkEventType candidate = pool.get(rng.nextInt(pool.size()));
            if (candidate != previous || attempt == 5) {
                return candidate;
            }
        }
        return pool.get(0);
    }

    public static void trigger(ServerPlayer player, SparkEventType type) {
        int duration = 80;
        int auxSlot = -1;
        int subjectId = -1;
        int aimTargetId = player.getId();
        RandomSource rng = player.getRandom();
        long now = player.level().getGameTime();

        switch (type) {
            case BETRAYAL_SPARK -> {
                duration = 80 + rng.nextInt(25);
                LivingEntity subject = findBetrayalSubject(player);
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
                duration = 65;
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
                duration = 75 + rng.nextInt(40);
                auxSlot = 3 + rng.nextInt(3);
                NeuralProfileAdvancements.grantPhantomMind(player);
            }
            case MICRO_BLACKOUT -> {
                duration = 28;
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
                duration = 140 + rng.nextInt(40);
                NeuralProfileAdvancements.grantPhantomMind(player);
            }
            case UNCANNY_STARE -> {
                // Stays locked across 64 blocks until the player actually notices a staring creature (60s safety cap)
                duration = 1200;
                NeuralProfileAdvancements.grantPhantomMind(player);
            }
            case PERIPHERAL_SHADOW -> {
                // Native Create: Chromeware Hallucinations.illusion 3D player doppelganger with glitching PsychoEyes!
                duration = 120;
                LivingEntity other = findBetrayalSubject(player);
                if (other instanceof ServerPlayer otherSp) {
                    subjectId = otherSp.getId();
                }
                NeuralProfileAdvancements.grantPhantomMind(player);
            }
            case OPTIC_FALSE_HOSTILES -> {
                duration = 80 + rng.nextInt(35);
                NeuralProfileAdvancements.grantPhantomMind(player);
            }
            case MOTOR_TREMOR_LOCK -> {
                duration = 92 + rng.nextInt(24);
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
                duration = 90;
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

        LAST_SPARK_TYPE.put(player.getUUID(), type);
        if (type.isSevere()) {
            LAST_SEVERE_SPARK_TICK.put(player.getUUID(), now);
        }
        PacketDistributor.sendToPlayer(player, new SparkEventPayload(type.id(), duration, auxSlot, subjectId, aimTargetId));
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
