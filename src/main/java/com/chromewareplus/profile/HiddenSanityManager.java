package com.chromewareplus.profile;

import com.chromeware.body.BodyPart;
import com.chromeware.body.CyberLimbs;
import com.chromeware.cyberware.CyberwareCapacity;
import com.chromeware.cyberware.CyberwareSlots;
import com.chromeware.cyberware.InstalledImplant;
import com.chromeware.cyberware.PlayerData;
import com.chromeware.engram.Engram;
import com.chromeware.humanity.Humanity;
import com.chromeware.humanity.HumanityRules;
import com.chromeware.mantis.MantisImplant;
import com.chromeware.mob.ChromedMobs;
import com.chromeware.mob.Cyberpsychos;
import com.chromeware.sandevistan.Sandevistan;
import com.chromeware.surgery.Surgery;
import com.chromewareplus.compat.GunCompatBridge;
import com.chromewareplus.config.ChromewarePlusConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.EyeOfEnder;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.entity.projectile.ThrownEgg;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.minecraft.world.entity.projectile.ThrownExperienceBottle;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.function.Supplier;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Delayed-accumulation Hidden Sanity / Mental Trauma engine & Cyberpunk gameplay advancement tracker.
 *
 * <p>Core design:
 * <ul>
 *   <li>Darkness, hostile crowds, unprovoked slaughter sprees, and chrome usage silently build a
 *       {@code latentTrauma} pool rather than punishing immediately ("nothing seems to happen...").</li>
 *   <li>Over time, accumulated trauma settles in waves into {@code hiddenPsycheCurrent}.</li>
 *   <li>At the collapse threshold ({@code <= 15%}), the player becomes medication-dependent
 *       (needs Chromeware Immunosuppressants to stay stable) and unlocks hidden advancement "Is There Still Hope?".</li>
 *   <li>Recovery IS possible: stripping chrome and spending sustained calm time in well-lit, safe spaces
 *       heals Hidden Psyche and clears dependency.</li>
 * </ul>
 */
public final class HiddenSanityManager {
    private static final int ENV_CHECK_INTERVAL = 40;        // 2s
    private static final int SETTLE_CHECK_INTERVAL = 200;    // 10s slow settlement wave
    private static final int DEPENDENCY_INTERVAL = 120;      // 6s
    private static final int PSYCHOSIS_CHECK_INTERVAL = 20;  // 1s

    private static final long SLAUGHTER_WINDOW_TICKS = 160L; // 8s chain window
    private static final long MANTIS_REAPER_WINDOW = 100L;   // 5s window for 10 kills
    private static final long MAJOR_LEAGUES_WINDOW = 600L;   // 30s co-op install window
    private static final double MAJOR_LEAGUES_RANGE_SQ = 14.0D * 14.0D;
    private static final long AGGRESSOR_TTL_TICKS = 20L * 45L;

    // Aggressor memory: tracks who struck FIRST (playerId -> (entityId -> tick))
    private static final Map<UUID, Map<Integer, Long>> MOB_STRUCK_PLAYER_FIRST = new ConcurrentHashMap<>();
    private static final Map<UUID, Map<Integer, Long>> PLAYER_STRUCK_MOB_FIRST = new ConcurrentHashMap<>();

    // Rapid kill tracking
    private static final Map<UUID, Deque<Long>> SLAUGHTER_CHAIN = new ConcurrentHashMap<>();
    private static final Map<UUID, Deque<Long>> MANTIS_SANDY_KILLS = new ConcurrentHashMap<>();

    // Sandevistan projectile dodge tracking: playerUUID -> (projectileId -> CloseCall)
    private static final Map<UUID, Map<Integer, CloseCall>> SANDY_CLOSE_CALLS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_PROJECTILE_HIT_TICK = new ConcurrentHashMap<>();

    // Co-op "Major Leagues" chrome installation log
    private record InstallStamp(ResourceKey<Level> dimension, Vec3 pos, long tick) {}
    private static final Map<UUID, InstallStamp> RECENT_INSTALLS = new ConcurrentHashMap<>();

    // Full cyberpsychosis survival state ("Fly High, Fall Hard")
    private static final Map<UUID, Boolean> WAS_PSYCHOTIC = new ConcurrentHashMap<>();

    private record CloseCall(long firstSeenTick, double closestDistSq, Vec3 playerStartPos) {}

    private HiddenSanityManager() {}

    /**
     * Called from HumanityDrainMixin whenever a player actively uses chrome.
     * Silently adds a small sliver to latent trauma ("nothing seems to happen... at first").
     */
    public static void onChromeUsed(ServerPlayer player, double amount) {
        if (player.isCreative() || player.isSpectator() || amount <= 0.0D) {
            return;
        }
        if (!ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                || !ChromewarePlusConfig.SERVER.enableHiddenSanityEngine.get()) {
            return;
        }
        double rate = ChromewarePlusConfig.SERVER.hiddenTraumaRateMultiplier.get();
        double added = Math.min(0.35D, 0.05D + amount * 0.03D) * rate;
        HiddenTraumaData data = player.getData(NeuralProfileAttachments.HIDDEN_TRAUMA);
        player.setData(NeuralProfileAttachments.HIDDEN_TRAUMA, data.addTrauma(added, player.level().getGameTime()));
    }

    /**
     * Called from HumanityDrainMixin whenever a player installs a new piece of cyberware.
     * Checks for the hidden co-op "Major Leagues" advancement when a friend chromes up nearby.
     */
    public static void onChromeInstalled(ServerPlayer player) {
        if (player.level().isClientSide() || player.isSpectator()) {
            return;
        }
        long now = player.level().getGameTime();
        ResourceKey<Level> dim = player.level().dimension();
        Vec3 pos = player.position();

        // Prune expired entries so stale timestamps never linger
        RECENT_INSTALLS.entrySet().removeIf(e -> (now - e.getValue().tick()) > MAJOR_LEAGUES_WINDOW);

        // Check if another player installed chrome nearby within 30 seconds
        for (Map.Entry<UUID, InstallStamp> entry : RECENT_INSTALLS.entrySet()) {
            if (entry.getKey().equals(player.getUUID())) {
                continue;
            }
            InstallStamp other = entry.getValue();
            if (!other.dimension().equals(dim)) {
                continue;
            }
            if (other.pos().distanceToSqr(pos) <= MAJOR_LEAGUES_RANGE_SQ && player.getServer() != null) {
                ServerPlayer friend = player.getServer().getPlayerList().getPlayer(entry.getKey());
                if (friend != null && friend.isAlive() && !friend.isSpectator()) {
                    NeuralProfileAdvancements.grantMajorLeagues(player);
                    NeuralProfileAdvancements.grantMajorLeagues(friend);
                    break;
                }
            }
        }

        RECENT_INSTALLS.put(player.getUUID(), new InstallStamp(dim, pos, now));
    }

    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity().level().isClientSide()) {
            return;
        }
        long now = event.getEntity().level().getGameTime();
        Entity direct = event.getSource().getDirectEntity();
        Entity attacker = event.getSource().getEntity();

        // Track if a player got hit by a projectile (invalidates Sandevistan dodge credit for that moment)
        if (event.getEntity() instanceof ServerPlayer victimPlayer) {
            if (direct != null && isDodgeableProjectile(direct)) {
                LAST_PROJECTILE_HIT_TICK.put(victimPlayer.getUUID(), now);
            }
            // Record mob striking player FIRST (self-defense memory!)
            if (attacker instanceof LivingEntity mobAttacker && mobAttacker != victimPlayer) {
                Map<Integer, Long> playerFirst = PLAYER_STRUCK_MOB_FIRST.get(victimPlayer.getUUID());
                boolean playerAlreadyInitiated = playerFirst != null && playerFirst.containsKey(mobAttacker.getId());
                if (!playerAlreadyInitiated) {
                    MOB_STRUCK_PLAYER_FIRST
                            .computeIfAbsent(victimPlayer.getUUID(), k -> new ConcurrentHashMap<>())
                            .put(mobAttacker.getId(), now);
                }
            }
        }

        // Record player striking mob FIRST (unprovoked aggression memory!)
        if (attacker instanceof ServerPlayer attackerPlayer && event.getEntity() != attackerPlayer) {
            Map<Integer, Long> mobFirst = MOB_STRUCK_PLAYER_FIRST.get(attackerPlayer.getUUID());
            boolean mobAlreadyAttacked = mobFirst != null && mobFirst.containsKey(event.getEntity().getId());
            if (!mobAlreadyAttacked) {
                PLAYER_STRUCK_MOB_FIRST
                        .computeIfAbsent(attackerPlayer.getUUID(), k -> new ConcurrentHashMap<>())
                        .put(event.getEntity().getId(), now);
            }
        }
    }

    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide()) {
            return;
        }
        LivingEntity victim = event.getEntity();

        // Dying during Cyberpsychosis does NOT count as surviving the storm!
        if (victim instanceof ServerPlayer deadPlayer) {
            WAS_PSYCHOTIC.remove(deadPlayer.getUUID());
            SANDY_CLOSE_CALLS.remove(deadPlayer.getUUID());
            MANTIS_SANDY_KILLS.remove(deadPlayer.getUUID());
        }

        if (victim instanceof ArmorStand) {
            return;
        }

        ServerPlayer killer = resolveDirectOrRecentKiller(event);
        if (killer == null || victim == killer) {
            return;
        }
        long now = killer.level().getGameTime();

        // 1. Advancement: "Chrome Beats Chrome!" — kill a genuinely chromed mob or chromed player while running chrome
        if (countInstalledChrome(killer) > 0 && isVictimActuallyChromed(victim)) {
            NeuralProfileAdvancements.grantChromeBeatsChrome(killer);
        }

        // 2. Advancement: "This Kid's a Reaper" — kill 10 living creatures in 5s with Mantis Blades during Sandevistan
        if (Sandevistan.isActive(killer) && MantisImplant.deployed(killer)
                && isDirectMantisBladeKill(killer, event.getSource())) {
            Deque<Long> kills = MANTIS_SANDY_KILLS.computeIfAbsent(killer.getUUID(), k -> new ArrayDeque<>());
            kills.addLast(now);
            while (!kills.isEmpty() && (now - kills.peekFirst()) > MANTIS_REAPER_WINDOW) {
                kills.pollFirst();
            }
            if (kills.size() >= 10) {
                NeuralProfileAdvancements.grantThisKidIsAReaper(killer);
                kills.clear();
            }
        }

        // 3. Delayed Hidden Sanity trauma from kills (aggressor-aware + undead-aware + slaughter chain!)
        if (!killer.isCreative() && !killer.isSpectator()
                && ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                && ChromewarePlusConfig.SERVER.enableHiddenSanityEngine.get()) {
            accumulateKillTrauma(killer, victim, now);
        }
    }

    private static void accumulateKillTrauma(ServerPlayer killer, LivingEntity victim, long now) {
        UUID killerId = killer.getUUID();
        int victimId = victim.getId();

        Map<Integer, Long> mobFirst = MOB_STRUCK_PLAYER_FIRST.get(killerId);
        Map<Integer, Long> playerFirst = PLAYER_STRUCK_MOB_FIRST.get(killerId);
        boolean selfDefense = mobFirst != null && mobFirst.remove(victimId) != null;
        boolean unprovoked = !selfDefense && playerFirst != null && playerFirst.remove(victimId) != null;

        // Base moral/mental trauma by target category (calibrated for slow long-term creep!)
        double base;
        boolean undead = victim.getType().is(EntityTypeTags.UNDEAD);
        if (undead) {
            base = 0.22D; // Zombies / skeletons carry minimal psychological weight
        } else if (victim instanceof Player || victim instanceof AbstractVillager) {
            base = 2.40D; // Killing humans / villagers weighs heavily
        } else if (victim instanceof Animal) {
            base = 0.85D; // Innocent animals
        } else if (victim instanceof Enemy) {
            base = 0.55D; // Living hostile creatures (pillagers, piglins, creepers, etc.)
        } else {
            base = 0.70D;
        }

        // Aggressor multiplier: self-defense hurts very little; striking first hurts much more!
        double aggressorMult;
        if (selfDefense) {
            aggressorMult = 0.35D;
        } else if (unprovoked) {
            aggressorMult = (victim instanceof Player || victim instanceof AbstractVillager) ? 2.20D : 1.85D;
        } else {
            aggressorMult = 1.0D;
        }

        // Rapid consecutive slaughter spree multiplier (8s window)
        Deque<Long> chain = SLAUGHTER_CHAIN.computeIfAbsent(killerId, k -> new ArrayDeque<>());
        chain.addLast(now);
        while (!chain.isEmpty() && (now - chain.peekFirst()) > SLAUGHTER_WINDOW_TICKS) {
            chain.pollFirst();
        }
        double chainMult = 1.0D + 0.22D * Math.min(6, Math.max(0, chain.size() - 1));

        double rate = ChromewarePlusConfig.SERVER.hiddenTraumaRateMultiplier.get();
        double added = base * aggressorMult * chainMult * rate;

        HiddenTraumaData data = killer.getData(NeuralProfileAttachments.HIDDEN_TRAUMA);
        killer.setData(NeuralProfileAttachments.HIDDEN_TRAUMA, data.addTrauma(added, now));
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        long now = player.level().getGameTime();

        // 1. Sandevistan bullet/arrow dodge tracker (runs every 2 ticks ONLY when Sandevistan is active in survival)
        if (!player.isCreative() && !player.isSpectator()
                && Sandevistan.isActive(player) && (player.tickCount & 1) == 0) {
            tickSandevistanDodge(player, now);
        } else if ((player.tickCount & 15) == 0) {
            SANDY_CLOSE_CALLS.remove(player.getUUID());
        }

        // 2. Full Cyberpsychosis trigger -> end survival advancement ("Fly High, Fall Hard")
        if ((player.tickCount % PSYCHOSIS_CHECK_INTERVAL) == 0) {
            tickPsychosisTracker(player);
        }

        if (player.isCreative() || player.isSpectator()
                || !ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                || !ChromewarePlusConfig.SERVER.enableHiddenSanityEngine.get()) {
            return;
        }

        // 3. Darkness, hostile crowd stress, & calm/de-chrome recovery (every 2 seconds)
        if (((player.tickCount + player.getId() * 5) % ENV_CHECK_INTERVAL) == 0) {
            tickEnvironmentAndRecovery(player, now);
        }

        // 4. Delayed trauma settlement wave into HiddenPsyche (every 10 seconds)
        if (((player.tickCount + player.getId() * 11) % SETTLE_CHECK_INTERVAL) == 0) {
            tickDelayedSettlement(player, now);
        }

        // 5. Final-stage medication dependency (every 6 seconds)
        if (((player.tickCount + player.getId() * 13) % DEPENDENCY_INTERVAL) == 0) {
            tickMedicationDependency(player);
        }
    }

    private static void tickSandevistanDodge(ServerPlayer player, long now) {
        if (player.isBlocking()) {
            return;
        }
        ServerLevel level = player.serverLevel();
        AABB scan = player.getBoundingBox().inflate(5.0D);
        List<Entity> nearby = level.getEntities(player, scan, HiddenSanityManager::isDodgeableProjectile);
        Map<Integer, CloseCall> calls = SANDY_CLOSE_CALLS.computeIfAbsent(player.getUUID(), k -> new ConcurrentHashMap<>());
        Vec3 playerCenter = player.getBoundingBox().getCenter();
        Vec3 playerPos = player.position();

        for (Entity proj : nearby) {
            if (proj.onGround()) {
                continue;
            }
            if (proj instanceof Projectile p && p.getOwner() == player) {
                continue;
            }
            Vec3 vel = proj.getDeltaMovement();
            if (vel.lengthSqr() < 0.04D) {
                continue;
            }
            Vec3 toPlayer = playerCenter.subtract(proj.position());
            double distSq = toPlayer.lengthSqr();
            if (distSq > 0.01D && distSq <= 3.2D * 3.2D
                    && toPlayer.normalize().dot(vel.normalize()) > 0.65D) {
                calls.compute(proj.getId(), (id, prev) -> {
                    if (prev == null) {
                        return new CloseCall(now, distSq, playerPos);
                    }
                    return new CloseCall(prev.firstSeenTick(), Math.min(prev.closestDistSq(), distSq), prev.playerStartPos());
                });
            }
        }

        // Confirm dodges once the lethal projectile passes safely without hitting or being blocked,
        // and verify the player actually moved out of the way!
        long lastProjHit = LAST_PROJECTILE_HIT_TICK.getOrDefault(player.getUUID(), -1000L);
        Iterator<Map.Entry<Integer, CloseCall>> it = calls.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, CloseCall> entry = it.next();
            CloseCall cc = entry.getValue();
            if (now - cc.firstSeenTick() < 4L) {
                continue;
            }
            Entity proj = level.getEntity(entry.getKey());
            boolean passedOrStopped = proj == null || !proj.isAlive() || proj.onGround()
                    || proj.position().distanceToSqr(playerCenter) > cc.closestDistSq() + 1.4D;
            if (passedOrStopped) {
                it.remove();
                boolean hitRecently = (now - lastProjHit) <= 12L || player.hurtTime > 0 || player.isBlocking();
                boolean moved = playerPos.distanceToSqr(cc.playerStartPos()) >= 0.35D * 0.35D;
                if (!hitRecently && moved && cc.closestDistSq() <= 2.6D * 2.6D) {
                    NeuralProfileAdvancements.grantIAmSpeed(player);
                    calls.clear();
                    return;
                }
            } else if (now - cc.firstSeenTick() > 160L) {
                it.remove();
            }
        }
    }

    private static void tickPsychosisTracker(ServerPlayer player) {
        if (player.isCreative() || player.isSpectator() || !player.isAlive()) {
            return;
        }
        double humanity = HumanityRules.humanity(Humanity.state(player).loss());
        boolean inMadness = isPlayerCyberpsycho(player) || humanity <= 1.0D;
        boolean was = WAS_PSYCHOTIC.getOrDefault(player.getUUID(), false);
        if (inMadness) {
            WAS_PSYCHOTIC.put(player.getUUID(), true);
        } else if (was) {
            WAS_PSYCHOTIC.put(player.getUUID(), false);
            NeuralProfileAdvancements.grantFlyHighFallHard(player);
        }
    }

    private static void tickEnvironmentAndRecovery(ServerPlayer player, long now) {
        Level level = player.level();
        BlockPos pos = player.blockPosition();
        int blockLight = level.getBrightness(LightLayer.BLOCK, pos);
        int skyLight = Math.max(0, level.getBrightness(LightLayer.SKY, pos) - level.getSkyDarken());
        int effectiveLight = Math.max(blockLight, skyLight);

        AABB crowdBox = player.getBoundingBox().inflate(10.0D);
        int hostiles = level.getEntitiesOfClass(
                Monster.class, crowdBox, m -> m.isAlive() && !m.isNoAi()
        ).size();

        int usedCap = CyberwareCapacity.used(player);
        int capLimit = Math.max(1, CyberwareCapacity.limit(player));
        double chromeRatio = Math.min(2.0D, (double) usedCap / (double) capLimit);

        double traumaRate = ChromewarePlusConfig.SERVER.hiddenTraumaRateMultiplier.get();
        double recoveryRate = ChromewarePlusConfig.SERVER.hiddenRecoveryRateMultiplier.get();

        HiddenTraumaData data = player.getData(NeuralProfileAttachments.HIDDEN_TRAUMA);
        double stressAdded = 0.0D;

        // 1. Darkness stress (slow creeping buildup, heavier if carrying lots of chrome)
        if (effectiveLight <= 3 && !player.hasEffect(MobEffects.NIGHT_VISION)) {
            double chromeFactor = 0.55D + 0.65D * chromeRatio;
            stressAdded += 0.06D * chromeFactor * traumaRate;
        }

        // 2. Surrounded by hostile crowd stress (4+ hostiles within 10 blocks)
        if (hostiles >= 4) {
            stressAdded += (0.10D + (hostiles - 4) * 0.04D) * traumaRate;
        }

        if (stressAdded > 0.0D) {
            player.setData(NeuralProfileAttachments.HIDDEN_TRAUMA, data.addTrauma(stressAdded, now));
        } else if (effectiveLight >= 9 && hostiles == 0 && (now - data.lastStressTick()) >= 20L * 45L) {
            // 3. Recovery / Hope Path: well-lit, safe, out of violence -> stripping chrome accelerates healing!
            double psycheHeal;
            double latentBleed;
            if (usedCap <= 6) {
                // Chrome stripped: genuine recovery!
                psycheHeal = 0.85D * recoveryRate;
                latentBleed = 0.90D * recoveryRate;
            } else if (usedCap <= 20 || chromeRatio <= 0.35D) {
                // Light chrome: steady calm recovery
                psycheHeal = 0.36D * recoveryRate;
                latentBleed = 0.42D * recoveryRate;
            } else if (chromeRatio <= 0.65D) {
                // Moderate chrome: slow recovery
                psycheHeal = 0.14D * recoveryRate;
                latentBleed = 0.18D * recoveryRate;
            } else {
                // Fully chromed up: barely heals until you strip chrome
                psycheHeal = 0.025D * recoveryRate;
                latentBleed = 0.05D * recoveryRate;
            }

            HiddenTraumaData updatedTrauma = data.withCalmProgress(data.latentTrauma() - latentBleed, ENV_CHECK_INTERVAL);
            NeuralProfileData profile = player.getData(NeuralProfileAttachments.NEURAL_PROFILE);
            if (profile.initialized() && profile.hiddenPsycheCurrent() < profile.hiddenPsycheMax()) {
                NeuralProfileData healed = profile.withHiddenPsycheDelta(psycheHeal);
                player.setData(NeuralProfileAttachments.NEURAL_PROFILE, healed);
                if (updatedTrauma.medicationDependent() && healed.hiddenPsycheRatio() >= 0.38D) {
                    updatedTrauma = updatedTrauma.withMedicationDependent(false);
                }
            }
            player.setData(NeuralProfileAttachments.HIDDEN_TRAUMA, updatedTrauma);
        }

        // Periodically prune stale aggressor entries
        pruneAggressorMap(MOB_STRUCK_PLAYER_FIRST.get(player.getUUID()), now);
        pruneAggressorMap(PLAYER_STRUCK_MOB_FIRST.get(player.getUUID()), now);
    }

    private static void tickDelayedSettlement(ServerPlayer player, long now) {
        HiddenTraumaData data = player.getData(NeuralProfileAttachments.HIDDEN_TRAUMA);
        double latent = data.latentTrauma();
        if (latent <= 0.05D) {
            return;
        }
        // Delayed wave: does NOTHING until enough trauma piles up (>= 18.0),
        // OR catches up quietly 35s after a violent burst (>= 8.0)!
        boolean heavyBacklog = latent >= 18.0D;
        boolean postCombatLull = latent >= 8.0D && (now - data.lastStressTick()) >= 20L * 35L;
        if (!heavyBacklog && !postCombatLull) {
            return;
        }

        NeuralProfileData profile = player.getData(NeuralProfileAttachments.NEURAL_PROFILE);
        if (!profile.initialized()) {
            return;
        }

        double settle = Math.min(latent, 2.2D + latent * 0.10D);
        double effectiveLoss = settle * profile.hiddenPsycheDrainMultiplier();
        NeuralProfileData nextProfile = profile.withHiddenPsycheDelta(-effectiveLoss);
        HiddenTraumaData nextTrauma = data.withLatentTrauma(latent - settle);

        // Final Collapse Threshold (<= 15%): enter Medication Dependency + grant hidden "Is There Still Hope?"
        if (nextProfile.hiddenPsycheRatio() <= 0.15D && !nextTrauma.medicationDependent()) {
            nextTrauma = nextTrauma.withMedicationDependent(true);
            NeuralProfileAdvancements.grantStillHope(player);
        }

        player.setData(NeuralProfileAttachments.NEURAL_PROFILE, nextProfile);
        player.setData(NeuralProfileAttachments.HIDDEN_TRAUMA, nextTrauma);
    }

    private static void tickMedicationDependency(ServerPlayer player) {
        HiddenTraumaData data = player.getData(NeuralProfileAttachments.HIDDEN_TRAUMA);
        if (!data.medicationDependent()) {
            return;
        }

        // Check Create: Chromeware's authentic Immunosuppressant active window
        boolean medicated = Humanity.state(player).doseTicks() > 0;
        if (medicated) {
            return;
        }

        // Unmedicated final-stage spiral: steady inescapable Humanity strain + withdrawal tremors!
        Humanity.strain(player, 0.55D);
        player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 140, 0, true, false, false));
        double humanity = HumanityRules.humanity(Humanity.state(player).loss());
        if (humanity < 35.0D && player.getRandom().nextFloat() < 0.25F) {
            player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 60, 0, true, false, false));
        }
    }

    /**
     * Checks whether a player is currently in ANY form of Create: Chromeware Cyberpsychosis —
     * either full 0%-Humanity locked Cyberpsychosis ({@link Humanity#LOCKED} / {@link Humanity#view})
     * or temporary quickhack-induced psychosis ({@link Humanity#psychotic}).
     */
    public static boolean isPlayerCyberpsycho(Player player) {
        if (player == null) {
            return false;
        }
        return Humanity.psychotic(player)
                || Humanity.view(player).cyberpsycho()
                || (player.hasData(Humanity.LOCKED) && Boolean.TRUE.equals(player.getData(Humanity.LOCKED)));
    }

    /**
     * Counts all genuine, non-empty installed implants, arm hardware, operating systems, cyber limbs,
     * and relics on an entity WITHOUT calling {@code getData()} on absent attachments (zero NBT pollution).
     * Avoids the {@code !CyberwareCapacity.installed(e).isEmpty()} trap where {@code Loadout.stacks()}
     * always includes two {@code ItemStack.EMPTY} placeholders for left/right arms.
     */
    public static int countInstalledChrome(LivingEntity entity) {
        if (entity == null || entity instanceof ArmorStand) {
            return 0;
        }
        int count = 0;
        if (entity.hasData(PlayerData.ARM_IMPLANT) && entity.getData(PlayerData.ARM_IMPLANT).installed()) {
            count++;
        }
        if (entity.hasData(PlayerData.ARM_IMPLANT_LEFT) && entity.getData(PlayerData.ARM_IMPLANT_LEFT).installed()) {
            count++;
        }
        count += countSlotAttachment(entity, PlayerData.OPERATING_SYSTEM);
        count += countSlotAttachment(entity, PlayerData.CIRCULATORY);
        count += countSlotAttachment(entity, PlayerData.FRONTAL_CORTEX);
        count += countSlotAttachment(entity, PlayerData.SKELETON);
        count += countSlotAttachment(entity, PlayerData.NERVOUS_SYSTEM);
        count += countSlotAttachment(entity, PlayerData.INTEGUMENTARY_SYSTEM);
        count += countSlotAttachment(entity, PlayerData.LEGS);
        count += countSlotAttachment(entity, PlayerData.HANDS);
        count += countSlotAttachment(entity, PlayerData.FACE);
        if (entity.hasData(CyberLimbs.FRAMES)) {
            CyberLimbs limbs = entity.getData(CyberLimbs.FRAMES);
            for (BodyPart part : CyberLimbs.PARTS) {
                if (limbs.has(part)) {
                    count++;
                }
            }
        }
        if (entity instanceof Player player && !Engram.relic(player).isEmpty()) {
            count++;
        }
        return count;
    }

    /**
     * Returns true if the entity has at least one genuine combat hardware or operating system implant
     * installed (arm hardware, Sandevistan, Cyberdeck, Berserk, etc.), checked without NBT pollution.
     */
    public static boolean hasCombatChrome(LivingEntity entity) {
        if (entity == null || entity instanceof ArmorStand) {
            return false;
        }
        if (entity.hasData(PlayerData.ARM_IMPLANT)) {
            ItemStack item = entity.getData(PlayerData.ARM_IMPLANT).item();
            if (!item.isEmpty() && Surgery.armHardware(item)) {
                return true;
            }
        }
        if (entity.hasData(PlayerData.ARM_IMPLANT_LEFT)) {
            ItemStack item = entity.getData(PlayerData.ARM_IMPLANT_LEFT).item();
            if (!item.isEmpty() && Surgery.armHardware(item)) {
                return true;
            }
        }
        if (entity.hasData(PlayerData.OPERATING_SYSTEM)) {
            for (InstalledImplant imp : entity.getData(PlayerData.OPERATING_SYSTEM).sockets().values()) {
                ItemStack item = imp.item();
                if (!item.isEmpty() && Surgery.operatingSystem(item)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Strictly verifies that the slain target actually carried real installed cyberware —
     * never trusts stale flags on empty mobs, never pollutes vanilla mob NBT, and rejects
     * plain vanilla passive animals (cows, pigs, sheep, etc.) and vanilla iron golems.
     */
    public static boolean isVictimActuallyChromed(LivingEntity victim) {
        if (victim == null || victim instanceof ArmorStand) {
            return false;
        }
        if (victim instanceof Player victimPlayer) {
            return countInstalledChrome(victimPlayer) > 0;
        }
        if (!(victim instanceof Mob mob)) {
            return false;
        }
        int chromeCount = countInstalledChrome(mob);
        if (chromeCount <= 0) {
            return false;
        }
        boolean hasCombat = hasCombatChrome(mob);
        if (mob instanceof IronGolem) {
            // Plain vanilla iron golems must NOT false-trigger without real Chromeware build + chrome
            return mob.hasData(ChromedMobs.ARCHETYPE) && (hasCombat || chromeCount >= 2);
        }
        if (mob instanceof Animal) {
            // Passive animals (cows, pigs, sheep, etc.) NEVER count unless explicitly outfitted with combat chrome
            return mob.hasData(ChromedMobs.ARCHETYPE) && (hasCombat || Cyberpsychos.permanent(mob));
        }
        return mob.hasData(ChromedMobs.ARCHETYPE) || hasCombat || Cyberpsychos.permanent(mob);
    }

    /**
     * Resolves the player responsible for a death while rejecting stale kill credit from distant
     * environmental deaths (e.g. a zombie you grazed minutes ago burning in daylight while you're
     * fighting an unrelated cow).
     */
    public static ServerPlayer resolveDirectOrRecentKiller(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (event.getSource().getEntity() instanceof ServerPlayer sp) {
            return sp;
        }
        if (victim.getKillCredit() instanceof ServerPlayer sp) {
            boolean recentDirectHit = victim.getLastHurtByMob() == sp
                    && (victim.tickCount - victim.getLastHurtByMobTimestamp()) <= 100;
            if (recentDirectHit && victim.distanceToSqr(sp) <= 32.0D * 32.0D) {
                return sp;
            }
        }
        return null;
    }

    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        MOB_STRUCK_PLAYER_FIRST.remove(id);
        PLAYER_STRUCK_MOB_FIRST.remove(id);
        SLAUGHTER_CHAIN.remove(id);
        MANTIS_SANDY_KILLS.remove(id);
        SANDY_CLOSE_CALLS.remove(id);
        LAST_PROJECTILE_HIT_TICK.remove(id);
        RECENT_INSTALLS.remove(id);
        WAS_PSYCHOTIC.remove(id);
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        MOB_STRUCK_PLAYER_FIRST.clear();
        PLAYER_STRUCK_MOB_FIRST.clear();
        SLAUGHTER_CHAIN.clear();
        MANTIS_SANDY_KILLS.clear();
        SANDY_CLOSE_CALLS.clear();
        LAST_PROJECTILE_HIT_TICK.clear();
        RECENT_INSTALLS.clear();
        WAS_PSYCHOTIC.clear();
    }

    private static int countSlotAttachment(LivingEntity entity, Supplier<AttachmentType<CyberwareSlots>> attachment) {
        if (!entity.hasData(attachment)) {
            return 0;
        }
        int count = 0;
        for (InstalledImplant imp : entity.getData(attachment).sockets().values()) {
            if (imp != null && imp.installed()) {
                count++;
            }
        }
        return count;
    }

    private static boolean isDirectMantisBladeKill(ServerPlayer killer, DamageSource source) {
        if (source == null || source.getDirectEntity() != killer) {
            return false;
        }
        if (source.is(DamageTypeTags.IS_PROJECTILE) || source.is(DamageTypeTags.IS_EXPLOSION)
                || source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_FALL)
                || source.is(DamageTypeTags.WITCH_RESISTANT_TO)) {
            return false;
        }
        if (GunCompatBridge.isGunStack(killer.getMainHandItem())) {
            return false;
        }
        // Only count direct player-attack melee hits (Mantis Blades strike via ArmHardware.attack -> playerAttack)
        String msg = source.getMsgId();
        return "player".equals(msg);
    }

    private static void pruneAggressorMap(Map<Integer, Long> map, long now) {
        if (map == null || map.isEmpty()) {
            return;
        }
        map.entrySet().removeIf(e -> (now - e.getValue()) > AGGRESSOR_TTL_TICKS);
    }

    private static boolean isDodgeableProjectile(Entity entity) {
        if (entity instanceof Snowball
                || entity instanceof ThrownEgg
                || entity instanceof FishingHook
                || entity instanceof ThrownEnderpearl
                || entity instanceof ThrownExperienceBottle
                || entity instanceof ThrownPotion
                || entity instanceof EyeOfEnder
                || entity instanceof FireworkRocketEntity) {
            return false;
        }
        if (entity instanceof AbstractArrow
                || entity instanceof AbstractHurtingProjectile
                || entity instanceof ShulkerBullet) {
            return true;
        }
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        String path = id.getPath();
        return path.contains("bullet") || path.contains("projectile")
                || path.contains("rocket") || path.contains("shell") || path.contains("slug");
    }
}
