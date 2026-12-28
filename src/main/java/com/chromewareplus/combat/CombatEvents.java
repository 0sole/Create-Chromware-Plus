package com.chromewareplus.combat;

import com.chromeware.compat.guns.GunCyberware;
import com.chromeware.cyberware.ImplantCategory;
import com.chromeware.cyberware.InventoryImplants;
import com.chromewareplus.compat.GunCompatBridge;
import com.chromewareplus.config.ChromewarePlusConfig;
import com.chromewareplus.item.ModItems;
import com.chromewareplus.madness.MadnessManager;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.EyeOfEnder;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.minecraft.world.entity.projectile.ThrownExperienceBottle;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3f;

import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Smart Link Hand Implant combat engine (v3):
 * <ul>
 *   <li><b>Pure Gaze-Based Target Lock:</b> Locks strictly onto the entity the player is actually
 *       looking at (exact eye-ray hit with brief lock memory so you can look at a target, then
 *       flick sideways/upward to curve a shot around cover).</li>
 *   <li><b>Visible Slow-Motion Curving ("Falsolu") Flight:</b> Slows arrows, bolts, tridents, and
 *       high-speed gun bullets (TaCZ, Point Blank, Scorched, Superb) into a clearly visible cruising
 *       arc with a continuous glowing trajectory ribbon, while preserving full vanilla arrow base damage.</li>
 *   <li><b>Tactical Trade-Off:</b> Reduces ranged &amp; firearm damage (default -20%) while Smart Link is active.</li>
 * </ul>
 */
public final class CombatEvents {
    private static final String TAG_SMART_SHOT = "chromeware_plus_smart_shot";
    private static final int MAX_TRACKED_SHOTS = 512;
    private static final int MAX_FLIGHT_TICKS = 140; // 7s to support slowed long-range curved arcs

    private static final DustParticleOptions SMART_TRACER_CYAN =
            new DustParticleOptions(new Vector3f(0.24F, 0.92F, 0.92F), 0.58F);
    private static final DustParticleOptions SMART_TRACER_GOLD =
            new DustParticleOptions(new Vector3f(0.96F, 0.80F, 0.34F), 0.42F);

    private static final Map<UUID, TrackedSmartShot> TRACKED_SHOTS = new ConcurrentHashMap<>();
    private static final Map<UUID, GazeLock> GAZE_LOCKS = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> SHOT_CURVE_SIGN = new ConcurrentHashMap<>();

    private record GazeLock(ResourceKey<Level> dimension, int entityId, long lockedAtTick) {}

    private static final class TrackedSmartShot {
        final ResourceKey<Level> dimension;
        final UUID shooterId;
        int targetEntityId;
        final double cruiseSpeed;
        final boolean wasNoGravity;
        Vec3 lastPos;
        int ticksAlive;

        TrackedSmartShot(
                ResourceKey<Level> dimension,
                UUID shooterId,
                int targetEntityId,
                double cruiseSpeed,
                boolean wasNoGravity,
                Vec3 startPos
        ) {
            this.dimension = dimension;
            this.shooterId = shooterId;
            this.targetEntityId = targetEntityId;
            this.cruiseSpeed = cruiseSpeed;
            this.wasNoGravity = wasNoGravity;
            this.lastPos = startPos;
            this.ticksAlive = 0;
        }
    }

    private CombatEvents() {}

    public static boolean hasSmartLink(Player player) {
        return player != null
                && InventoryImplants.get(player, ImplantCategory.HANDS.index).find(ModItems.SMART_LINK.get()).installed();
    }

    public static boolean isHoldingRangedOrGun(Player player) {
        if (player == null) {
            return false;
        }
        return isRangedOrGunStack(player.getMainHandItem()) || isRangedOrGunStack(player.getOffhandItem());
    }

    private static boolean isRangedOrGunStack(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (stack.getItem() instanceof BowItem
                || stack.getItem() instanceof CrossbowItem
                || stack.getItem() instanceof TridentItem) {
            return true;
        }
        return GunCompatBridge.isGunStack(stack);
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.level().isClientSide()) {
            return;
        }
        // Refresh gaze lock every 2 ticks while Smart Link is installed and holding a ranged/gun weapon
        if ((player.tickCount & 1) != 0) {
            return;
        }
        if (ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                && !ChromewarePlusConfig.SERVER.enableSmartLinkHoming.get()) {
            GAZE_LOCKS.remove(player.getUUID());
            return;
        }
        if (!player.isAlive() || player.isSpectator() || !hasSmartLink(player) || !isHoldingRangedOrGun(player)) {
            return;
        }
        double range = lockRange();
        LivingEntity looked = findLookedAtTarget(player.level(), player, range);
        if (looked != null) {
            GAZE_LOCKS.put(player.getUUID(), new GazeLock(player.level().dimension(), looked.getId(), player.level().getGameTime()));
        }
    }

    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        GAZE_LOCKS.remove(id);
        SHOT_CURVE_SIGN.remove(id);
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        TRACKED_SHOTS.clear();
        GAZE_LOCKS.clear();
        SHOT_CURVE_SIGN.clear();
    }

    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                && !ChromewarePlusConfig.SERVER.enableSmartLinkHoming.get()) {
            return;
        }

        Entity entity = event.getEntity();
        if (!isSmartGuidanceEligible(entity)) {
            return;
        }

        Player shooter = resolveShooter(entity);
        if (shooter == null || !hasSmartLink(shooter)) {
            return;
        }

        entity.getPersistentData().putBoolean(TAG_SMART_SHOT, true);

        if (TRACKED_SHOTS.size() >= MAX_TRACKED_SHOTS) {
            return;
        }

        // Pure Look-Based Target Resolution:
        // 1) Exact entity the player is currently looking at
        // 2) Brief gaze memory (1.2s) if the player looked at a target then flicked sideways/upward to curve around cover!
        double range = lockRange();
        LivingEntity locked = findLookedAtTarget(level, shooter, range);
        if (locked == null) {
            locked = resolveRememberedGazeTarget(level, shooter, range);
        }
        if (locked == null) {
            // Did not look at any valid target -> do NOT randomly hijack onto unrelated mobs!
            return;
        }

        // Slow projectile to a sleek, clearly visible cruising velocity so the player sees it curve mid-air!
        Vec3 origVel = entity.getDeltaMovement();
        double origSpeed = origVel.length();
        Vec3 baseDir = origSpeed > 0.05D ? origVel.scale(1.0D / origSpeed) : shooter.getLookAngle().normalize();

        double speedMult = speedMultiplier();
        double minCruise = minCruiseSpeed();
        double maxCruise = maxCruiseSpeed();
        double effectiveOrig = origSpeed > 0.15D ? origSpeed : 1.5D;
        double cruiseSpeed = Mth.clamp(effectiveOrig * speedMult, minCruise, maxCruise);

        // Preserve vanilla AbstractArrow damage when slowing down (vanilla arrow damage scales linearly with speed!)
        if (entity instanceof AbstractArrow arrow && origSpeed > 0.15D && cruiseSpeed < origSpeed) {
            double compensate = Mth.clamp(origSpeed / cruiseSpeed, 1.0D, 6.0D);
            arrow.setBaseDamage(arrow.getBaseDamage() * compensate);
        }

        // Apply dramatic, visible "falso" (curved arc) launch deflection if fired straight at the target!
        Vec3 targetCenter = locked.getBoundingBox().getCenter().add(0.0D, locked.getBbHeight() * 0.12D, 0.0D);
        Vec3 toTarget = targetCenter.subtract(entity.position());
        double dist = toTarget.length();
        Vec3 launchDir = baseDir;
        if (dist > 3.0D) {
            Vec3 targetDir = toTarget.scale(1.0D / dist);
            if (baseDir.dot(targetDir) > 0.93D) {
                launchDir = applyFalsoLaunchKick(shooter, targetDir, dist);
            }
        }

        boolean wasNoGravity = entity.isNoGravity();
        entity.setNoGravity(true);

        Vec3 launchVel = launchDir.scale(cruiseSpeed);
        entity.setDeltaMovement(launchVel);
        entity.hasImpulse = true;
        updateProjectileRotation(entity, launchVel);

        TRACKED_SHOTS.put(
                entity.getUUID(),
                new TrackedSmartShot(level.dimension(), shooter.getUUID(), locked.getId(), cruiseSpeed, wasNoGravity, entity.position())
        );

        // Immediate spawn flash along the curved departure vector
        level.sendParticles(SMART_TRACER_GOLD, entity.getX(), entity.getY(), entity.getZ(), 2, 0.04, 0.04, 0.04, 0.0);
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        if (TRACKED_SHOTS.isEmpty()) {
            return;
        }
        if (ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                && !ChromewarePlusConfig.SERVER.enableSmartLinkHoming.get()) {
            TRACKED_SHOTS.clear();
            return;
        }

        MinecraftServer server = event.getServer();
        double range = lockRange();
        double baseTurnDeg = maxTurnDegrees();
        double maxRangeSq = (range + 18.0D) * (range + 18.0D);

        Iterator<Map.Entry<UUID, TrackedSmartShot>> it = TRACKED_SHOTS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, TrackedSmartShot> entry = it.next();
            TrackedSmartShot shot = entry.getValue();
            shot.ticksAlive++;

            ServerLevel level = server.getLevel(shot.dimension);
            if (level == null) {
                it.remove();
                continue;
            }
            Entity proj = level.getEntity(entry.getKey());
            if (proj == null || !proj.isAlive() || proj.onGround()) {
                it.remove();
                continue;
            }

            if (shot.ticksAlive > MAX_FLIGHT_TICKS) {
                restoreGravity(proj, shot);
                it.remove();
                continue;
            }

            Vec3 vel = proj.getDeltaMovement();
            double speedSq = vel.lengthSqr();
            if (speedSq < 0.004D) {
                if (shot.ticksAlive > 3) {
                    restoreGravity(proj, shot);
                    it.remove();
                }
                continue;
            }

            // Emit continuous visible glowing curved ribbon along [lastPos -> curPos]
            Vec3 curPos = proj.position();
            spawnCurvedRibbon(level, shot.lastPos, curPos, shot.ticksAlive);
            shot.lastPos = curPos;

            Player shooter = server.getPlayerList().getPlayer(shot.shooterId);
            LivingEntity target = null;
            if (shot.targetEntityId >= 0) {
                Entity found = level.getEntity(shot.targetEntityId);
                if (found instanceof LivingEntity living && isValidSmartTarget(living, shooter)) {
                    target = living;
                }
            }
            if (target == null) {
                restoreGravity(proj, shot);
                it.remove();
                continue;
            }

            double distSq = curPos.distanceToSqr(target.position());
            if (distSq > maxRangeSq) {
                restoreGravity(proj, shot);
                it.remove();
                continue;
            }

            if (!steerCurvedProjectile(proj, target, shot, baseTurnDeg)) {
                restoreGravity(proj, shot);
                it.remove();
            }
        }
    }

    private static void restoreGravity(Entity proj, TrackedSmartShot shot) {
        if (!shot.wasNoGravity) {
            proj.setNoGravity(false);
        }
    }

    private static void spawnCurvedRibbon(ServerLevel level, Vec3 from, Vec3 to, int ticksAlive) {
        int steps = 3;
        for (int s = 1; s <= steps; s++) {
            double t = (double) s / (double) steps;
            double px = Mth.lerp(t, from.x, to.x);
            double py = Mth.lerp(t, from.y, to.y);
            double pz = Mth.lerp(t, from.z, to.z);
            level.sendParticles(SMART_TRACER_CYAN, px, py, pz, 1, 0.0, 0.0, 0.0, 0.0);
        }
        if ((ticksAlive & 1) == 0) {
            level.sendParticles(SMART_TRACER_GOLD, to.x, to.y, to.z, 1, 0.01, 0.01, 0.01, 0.0);
        }
    }

    /**
     * Adds an alternating sideways + slight upward curved arc kick ("falso") so even straight-aimed
     * shots visibly bow outward and sweep dramatically into the locked target.
     */
    private static Vec3 applyFalsoLaunchKick(Player shooter, Vec3 targetDir, double dist) {
        double kickDeg = curveKickDegrees();
        if (kickDeg <= 0.5D) {
            return targetDir;
        }
        // Scale down gently at very close range so shots never miss point-blank enemies
        double distFactor = Mth.clamp((dist - 2.5D) / 7.5D, 0.35D, 1.0D);
        double sideRad = Math.toRadians(kickDeg * distFactor);
        double liftRad = Math.toRadians(kickDeg * 0.42D * distFactor);

        int sign = SHOT_CURVE_SIGN.compute(shooter.getUUID(), (k, prev) -> (prev == null || prev < 0) ? 1 : -1);

        Vec3 worldUp = new Vec3(0.0D, 1.0D, 0.0D);
        Vec3 right = targetDir.cross(worldUp);
        if (right.lengthSqr() < 1.0E-4D) {
            right = new Vec3(1.0D, 0.0D, 0.0D);
        } else {
            right = right.normalize();
        }
        Vec3 up = right.cross(targetDir).normalize();

        Vec3 deflected = targetDir
                .add(right.scale(Math.tan(sideRad) * sign))
                .add(up.scale(Math.tan(liftRad)));
        return deflected.normalize();
    }

    private static boolean steerCurvedProjectile(
            Entity proj,
            LivingEntity target,
            TrackedSmartShot shot,
            double baseTurnDeg
    ) {
        Vec3 vel = proj.getDeltaMovement();
        double speedSq = vel.lengthSqr();
        if (speedSq < 0.004D) {
            return false;
        }
        Vec3 velDir = vel.scale(1.0D / Math.sqrt(speedSq));

        double cruise = shot.cruiseSpeed;
        double dist = proj.position().distanceTo(target.position());
        double leadTicks = Math.min(4.0D, dist / Math.max(0.45D, cruise));
        Vec3 aimPoint = target.getBoundingBox().getCenter()
                .add(0.0D, target.getBbHeight() * 0.10D, 0.0D)
                .add(target.getDeltaMovement().scale(leadTicks));
        Vec3 toTarget = aimPoint.subtract(proj.position());
        if (toTarget.lengthSqr() < 0.04D) {
            return true;
        }
        Vec3 desiredDir = toTarget.normalize();
        double alignment = velDir.dot(desiredDir);

        // Allow wide curved trick-shots during early/mid arc, only drop if it genuinely flew way past late in flight
        if (shot.ticksAlive > 30 && alignment < -0.20D) {
            return false;
        }

        // Progressive "falso" turn profile:
        // - Early ticks (1..5 at range > 4.5): gentler turn (0.52x) so the shot visibly bows out into a wide curve!
        // - Mid flight: smooth strong hook (1.05x)
        // - Terminal approach (< 7 blocks): tight lock-in (up to 2.5x) so it connects cleanly without orbiting!
        double turnFactor;
        if (shot.ticksAlive <= 5 && dist > 4.5D) {
            turnFactor = 0.52D;
        } else if (dist < 7.0D) {
            double closeT = Mth.clamp((7.0D - dist) / 5.5D, 0.0D, 1.0D);
            turnFactor = Mth.lerp(closeT, 1.10D, 2.55D);
        } else {
            turnFactor = 1.08D;
        }

        double maxTurnRad = Math.toRadians(baseTurnDeg * turnFactor);
        Vec3 steeredDir = steerDirection(velDir, desiredDir, maxTurnRad);

        // Maintain consistent slowed cruise speed (subtle +10% acceleration in final terminal snap)
        double targetSpeed = dist < 4.0D ? cruise * 1.12D : cruise;
        Vec3 newVel = steeredDir.scale(targetSpeed);

        proj.setDeltaMovement(newVel);
        proj.hasImpulse = true;
        updateProjectileRotation(proj, newVel);
        return true;
    }

    private static void updateProjectileRotation(Entity proj, Vec3 vel) {
        double horiz = Math.sqrt(vel.x * vel.x + vel.z * vel.z);
        float yaw = (float) (Mth.atan2(vel.x, vel.z) * (180.0D / Math.PI));
        float pitch = (float) (Mth.atan2(vel.y, Math.max(1.0E-4D, horiz)) * (180.0D / Math.PI));
        proj.setYRot(yaw);
        proj.setXRot(pitch);
    }

    /**
     * Pure look-at gaze target acquisition (shared identically by server lock &amp; client Kiroshi preview):
     * casts an exact occluded eye-ray and returns the living target the player is actually looking at.
     */
    public static LivingEntity findLookedAtTarget(Level level, Player shooter, double range) {
        if (level == null || shooter == null) {
            return null;
        }
        Vec3 eye = shooter.getEyePosition();
        Vec3 look = shooter.getLookAngle().normalize();
        Vec3 maxEnd = eye.add(look.scale(range));

        // Clamp ray to solid blocks so we never lock through walls
        HitResult blockHit = level.clip(new ClipContext(
                eye, maxEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter
        ));
        Vec3 end = blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation() : maxEnd;
        double maxDist = eye.distanceTo(end);
        if (maxDist < 0.75D) {
            return null;
        }

        AABB searchBox = new AABB(eye, end).inflate(1.35D);
        List<LivingEntity> candidates = level.getEntitiesOfClass(
                LivingEntity.class, searchBox, e -> isValidSmartTarget(e, shooter)
        );
        if (candidates.isEmpty()) {
            return null;
        }

        // Priority 1: Exact gaze ray intersection with target hitbox (slight +0.45 inflate for smooth moving-target lock)
        LivingEntity bestDirect = null;
        double bestDirectDistSq = Double.MAX_VALUE;
        for (LivingEntity candidate : candidates) {
            AABB box = candidate.getBoundingBox().inflate(0.45D);
            Optional<Vec3> hit = box.clip(eye, end);
            if (hit.isPresent()) {
                double dSq = eye.distanceToSqr(hit.get());
                if (dSq < bestDirectDistSq) {
                    bestDirectDistSq = dSq;
                    bestDirect = candidate;
                }
            }
        }
        if (bestDirect != null) {
            return bestDirect;
        }

        // Priority 2: Ultra-tight gaze fallback (~7 deg max) ONLY for tiny mobs near the exact look line
        double minDot = lockConeDot();
        LivingEntity bestTight = null;
        double bestAngleScore = Double.MAX_VALUE;
        for (LivingEntity candidate : candidates) {
            Vec3 center = candidate.getBoundingBox().getCenter();
            Vec3 toC = center.subtract(eye);
            double d = toC.length();
            if (d < 0.75D || d > maxDist + 0.75D) {
                continue;
            }
            double dot = toC.scale(1.0D / d).dot(look);
            if (dot < minDot) {
                continue;
            }
            double lateral = Math.sqrt(Math.max(0.0D, 1.0D - dot * dot)) * d;
            if (lateral > 0.95D) {
                continue;
            }
            if (!shooter.hasLineOfSight(candidate)) {
                continue;
            }
            double score = lateral + d * 0.02D;
            if (score < bestAngleScore) {
                bestAngleScore = score;
                bestTight = candidate;
            }
        }
        return bestTight;
    }

    private static LivingEntity resolveRememberedGazeTarget(ServerLevel level, Player shooter, double range) {
        GazeLock lock = GAZE_LOCKS.get(shooter.getUUID());
        if (lock == null || !lock.dimension().equals(level.dimension())) {
            return null;
        }
        int memoryTicks = gazeMemoryTicks();
        if ((level.getGameTime() - lock.lockedAtTick()) > memoryTicks) {
            GAZE_LOCKS.remove(shooter.getUUID());
            return null;
        }
        Entity entity = level.getEntity(lock.entityId());
        if (!(entity instanceof LivingEntity living) || !isValidSmartTarget(living, shooter)) {
            GAZE_LOCKS.remove(shooter.getUUID());
            return null;
        }
        double maxDist = range + 12.0D;
        if (living.distanceToSqr(shooter) > maxDist * maxDist) {
            return null;
        }
        return living;
    }

    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        Entity direct = event.getSource().getDirectEntity();
        boolean taggedSmart = direct != null && direct.getPersistentData().getBoolean(TAG_SMART_SHOT);

        Player attacker = event.getSource().getEntity() instanceof Player p ? p : null;
        boolean firearm = GunCyberware.firearmDamage(event.getSource());
        boolean ranged = !event.getSource().isDirect() || firearm || taggedSmart;
        if (!ranged) {
            return;
        }

        float mult = 1.0F;
        boolean hasLink = taggedSmart || (attacker != null && hasSmartLink(attacker));
        if (hasLink) {
            mult *= ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                    ? ChromewarePlusConfig.SERVER.smartLinkDamageMultiplier.get().floatValue()
                    : 0.80F;
        }
        // Independent Madness ("Delilik") damage bonus for ranged & firearm shots (melee uses Attributes.ATTACK_DAMAGE)
        if (attacker != null && MadnessManager.isActive(attacker)) {
            mult *= (float) (1.0D + MadnessManager.damageBonus());
        }
        if (Math.abs(mult - 1.0F) > 1.0E-4F) {
            event.setAmount(event.getAmount() * mult);
        }
    }

    private static boolean isSmartGuidanceEligible(Entity entity) {
        if (entity instanceof ThrownEnderpearl
                || entity instanceof ThrownExperienceBottle
                || entity instanceof ThrownPotion
                || entity instanceof FishingHook
                || entity instanceof EyeOfEnder
                || entity instanceof FireworkRocketEntity) {
            return false;
        }
        if (entity instanceof Projectile) {
            return true;
        }
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        String path = id.getPath();
        return path.contains("bullet") || path.contains("projectile")
                || path.contains("pellet") || path.contains("shell") || path.contains("slug");
    }

    private static Player resolveShooter(Entity entity) {
        GunCyberware.Shot currentShot = GunCyberware.current();
        if (currentShot != null && currentShot.player != null) {
            return currentShot.player;
        }
        if (entity instanceof Projectile proj && proj.getOwner() instanceof Player p) {
            return p;
        }
        return null;
    }

    private static boolean isValidSmartTarget(LivingEntity candidate, Player shooter) {
        if (candidate == null || candidate instanceof ArmorStand
                || !candidate.isAlive() || candidate.isSpectator() || candidate.isInvisible()) {
            return false;
        }
        if (shooter != null) {
            if (candidate == shooter) {
                return false;
            }
            if (candidate instanceof Player other && (other.isCreative() || shooter.isAlliedTo(other))) {
                return false;
            }
            if (candidate instanceof TamableAnimal pet && pet.isTame() && shooter.getUUID().equals(pet.getOwnerUUID())) {
                return false;
            }
        }
        return true;
    }

    // --- Safe config readers ---

    public static double lockRange() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.smartLinkLockRange.get() : 48.0D;
    }

    private static double maxTurnDegrees() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.smartLinkMaxTurnDegrees.get() : 18.0D;
    }

    private static double lockConeDot() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.smartLinkLockConeDot.get() : 0.992D;
    }

    private static double speedMultiplier() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.smartLinkSpeedMultiplier.get() : 0.45D;
    }

    private static double minCruiseSpeed() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.smartLinkMinCruiseSpeed.get() : 0.58D;
    }

    private static double maxCruiseSpeed() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.smartLinkMaxCruiseSpeed.get() : 1.05D;
    }

    private static double curveKickDegrees() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.smartLinkCurveKickDegrees.get() : 24.0D;
    }

    private static int gazeMemoryTicks() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.smartLinkGazeMemoryTicks.get() : 24;
    }

    /**
     * Exact spherical linear rotation of {@code current} toward {@code target} clamped to {@code maxAngleRad}.
     */
    private static Vec3 steerDirection(Vec3 current, Vec3 target, double maxAngleRad) {
        double dot = Mth.clamp(current.dot(target), -1.0D, 1.0D);
        double angle = Math.acos(dot);
        if (angle <= maxAngleRad || angle < 1.0E-5D) {
            return target;
        }
        double t = maxAngleRad / angle;
        double sinTotal = Math.sin(angle);
        if (sinTotal < 1.0E-5D) {
            return current.lerp(target, t).normalize();
        }
        double w0 = Math.sin((1.0D - t) * angle) / sinTotal;
        double w1 = Math.sin(t * angle) / sinTotal;
        return current.scale(w0).add(target.scale(w1)).normalize();
    }
}
