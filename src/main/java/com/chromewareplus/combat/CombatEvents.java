package com.chromewareplus.combat;

import com.chromeware.compat.guns.GunCyberware;
import com.chromeware.cyberware.ImplantCategory;
import com.chromeware.cyberware.ImplantEffects;
import com.chromeware.cyberware.InventoryImplants;
import com.chromewareplus.compat.GunCompatBridge;
import com.chromewareplus.config.ChromewarePlusConfig;
import com.chromewareplus.item.ModItems;
import com.chromewareplus.madness.MadnessManager;
import com.chromewareplus.mixin.AbstractArrowAccessor;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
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

import java.util.ArrayDeque;
import java.util.Deque;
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
 *       high-speed gun bullets (TaCZ, Scorched, Superb) into a clearly visible cruising
 *       arc with a continuous glowing trajectory ribbon, while preserving full vanilla arrow base damage.</li>
 *   <li><b>Obstacle Dodging:</b> Picks a launch arc that reaches the target without hitting terrain and keeps
 *       looking ahead in flight, swerving around trees, posts and cover that get in the way.</li>
 *   <li><b>Scanner Lock:</b> While the Kiroshi scanner outlines a target through a wall, looking at the outline locks it
 *       ({@link ScannerSight}) and the shot leaves cover on a planned route ({@link CoverRoute}).</li>
 *   <li><b>Tactical Trade-Off:</b> Reduces ranged &amp; firearm damage (default -20%) while Smart Link is active.</li>
 * </ul>
 */
public final class CombatEvents {
    private static final String TAG_SMART_SHOT = "chromeware_plus_smart_shot";
    /** Saved on projectiles whose gravity Smart Link switched off, so it can be restored even after a world reload. */
    private static final String TAG_GRAVITY_HELD = "chromeware_plus_smart_gravity_held";
    private static final int MAX_TRACKED_SHOTS = 512;
    static final int MAX_FLIGHT_TICKS = 140; // 7s to support slowed long-range curved arcs
    /** How many ticks of flight are checked for terrain ahead of a guided shot. */
    private static final int LOOKAHEAD_TICKS = 12;
    /** Full swerve searches allowed per server tick, so miniguns cannot flood the level with ray casts. */
    private static final int MAX_DODGES_PER_TICK = 32;
    /** Launch arcs in order of preference: {side multiplier, lift multiplier}. The last one is a straight shot. */
    private static final double[][] LAUNCH_ARCS = {
            {1.0D, 1.0D}, {-1.0D, 1.0D}, {0.0D, 1.8D}, {0.5D, 0.6D}, {-0.5D, 0.6D}, {0.0D, 0.0D}
    };
    private static final double[] DODGE_ANGLES = {12.0D, 25.0D, 50.0D, 80.0D};

    private static final DustParticleOptions SMART_TRACER_CYAN =
            new DustParticleOptions(new Vector3f(0.24F, 0.92F, 0.92F), 0.58F);
    private static final DustParticleOptions SMART_TRACER_GOLD =
            new DustParticleOptions(new Vector3f(0.96F, 0.80F, 0.34F), 0.42F);

    private static final Map<UUID, TrackedSmartShot> TRACKED_SHOTS = new ConcurrentHashMap<>();
    private static final Map<UUID, GazeLock> GAZE_LOCKS = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> SHOT_CURVE_SIGN = new ConcurrentHashMap<>();

    /** Full route searches allowed per server tick; further shots reuse the shooter's last route or wait for a later tick. */
    private static final int MAX_ROUTES_PER_TICK = 2;
    private static final int ROUTE_REUSE_TICKS = 10;
    /** A shot waiting for its route creeps along, so it is still in front of the cover when its turn comes. */
    private static final double ROUTE_WAIT_SPEED = 0.1D;
    private static final int MAX_ROUTE_WAIT_TICKS = 10;
    private static final double ROUTE_TURN_RAD = Math.toRadians(45.0D);

    private static final Map<UUID, PlannedRoute> LAST_ROUTES = new ConcurrentHashMap<>();
    private static int dodgesLeft = MAX_DODGES_PER_TICK;
    private static int routesLeft = MAX_ROUTES_PER_TICK;
    private static long routeTick;

    private record PlannedRoute(int targetId, Vec3 from, Vec3 to, long tick, List<Vec3> corners) {}

    private enum Flight { HITS_TARGET, CLEAR, BLOCKED }
    /** {@code scanned} locks were made through a wall and only hold while the scanner stays on. */
    private record GazeLock(ResourceKey<Level> dimension, int entityId, long lockedAtTick) {}

    private static final class TrackedSmartShot {
        final ResourceKey<Level> dimension;
        final UUID shooterId;
        int targetEntityId;
        final double cruiseSpeed;
        Vec3 lastPos;
        int ticksAlive;
        /** Corner points still to pass on the way around cover; empty for a normal curve. */
        final Deque<Vec3> route;
        boolean routed;
        boolean awaitingRoute;
        /** Where the last steering pointed the shot. Gun bullets add their own gravity to the velocity after that. */
        Vec3 heading;
        /** Point beside an obstacle the shot is swerving to, so it does not pick a new side every tick. */
        Vec3 detour;

        TrackedSmartShot(
                ResourceKey<Level> dimension,
                UUID shooterId,
                int targetEntityId,
                double cruiseSpeed,
                Vec3 startPos,
                List<Vec3> route,
                boolean awaitingRoute,
                Vec3 heading
        ) {
            this.dimension = dimension;
            this.shooterId = shooterId;
            this.targetEntityId = targetEntityId;
            this.cruiseSpeed = cruiseSpeed;
            this.lastPos = startPos;
            this.ticksAlive = 0;
            this.route = new ArrayDeque<>(route);
            this.routed = !route.isEmpty();
            this.awaitingRoute = awaitingRoute;
            this.heading = heading;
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
        if (player.tickCount % SmartLinkTarget.UPDATE_TICKS != 0) {
            return;
        }
        if (ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                && !ChromewarePlusConfig.SERVER.enableSmartLinkHoming.get()) {
            GAZE_LOCKS.remove(player.getUUID());
            SmartLinkTarget.update(player, null);
            return;
        }
        if (!player.isAlive() || player.isSpectator() || !hasSmartLink(player) || !isHoldingRangedOrGun(player)) {
            SmartLinkTarget.update(player, null);
            return;
        }
        ScannerSight.update(player);
        double range = lockRange();
        LivingEntity looked = findLookedAtTarget(player.level(), player, range);
        if (looked != null) {
            GAZE_LOCKS.put(player.getUUID(), new GazeLock(player.level().dimension(), looked.getId(), player.level().getGameTime()));
        }
        SmartLinkTarget.update(player, looked != null ? looked : resolveRememberedGazeTarget(player.serverLevel(), player, range));
    }

    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        GAZE_LOCKS.remove(id);
        SHOT_CURVE_SIGN.remove(id);
        LAST_ROUTES.remove(id);
        ScannerSight.forget(id);
        SmartLinkTarget.forget(id);
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        TRACKED_SHOTS.clear();
        GAZE_LOCKS.clear();
        SHOT_CURVE_SIGN.clear();
        LAST_ROUTES.clear();
        ScannerSight.clear();
        SmartLinkTarget.clear();
        SlowedShot.clearServer();
    }

    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        // A tagged projectile was already launched once (chunk/world reload or dimension change):
        // give its gravity back and never guide or damage-compensate it a second time.
        if (event.getEntity().getPersistentData().getBoolean(TAG_SMART_SHOT)) {
            releaseHeldGravity(event.getEntity());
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

        // The shot goes to whoever the marker shows. Only a shot fired before the first update looks for itself:
        // 1) Exact entity the player is currently looking at
        // 2) Brief gaze memory (1.2s) if the player looked at a target then flicked sideways/upward to curve around cover!
        double range = lockRange();
        LivingEntity locked = SmartLinkTarget.current(shooter);
        if (locked == null) {
            locked = findLookedAtTarget(level, shooter, range);
        }
        if (locked == null) {
            locked = resolveRememberedGazeTarget(level, shooter, range);
        }
        if (locked == null) {
            // Did not look at any valid target -> do NOT randomly hijack onto unrelated mobs!
            return;
        }

        launch(level, entity, shooter, locked);
    }

    /** Slows a fresh projectile down, bends it onto a curved arc and starts guiding it to {@code locked}. */
    public static void launch(ServerLevel level, Entity entity, Player shooter, LivingEntity locked) {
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
        double launchSpeed = cruiseSpeed;
        List<Vec3> route = List.of();
        boolean awaitingRoute = false;
        Vec3 targetDir = dist > 1.0E-3D ? toTarget.scale(1.0D / dist) : baseDir;
        if (baseDir.dot(targetDir) > 0.93D) {
            Vec3 arc = dist > 3.0D
                    ? chooseLaunchArc(level, entity, shooter, locked, targetDir, dist, cruiseSpeed)
                    : isClear(level, entity, entity.position(), targetCenter) ? baseDir : null;
            if (arc != null) {
                launchDir = arc;
            } else {
                List<Vec3> planned = planRoute(level, entity, shooter.getUUID(), locked, targetCenter);
                awaitingRoute = planned == null;
                route = awaitingRoute ? List.of() : planned;
                if (awaitingRoute) {
                    launchDir = targetDir;
                    launchSpeed = ROUTE_WAIT_SPEED;
                } else if (!route.isEmpty()) {
                    Vec3 toCorner = route.getFirst().subtract(entity.position());
                    launchDir = toCorner.normalize();
                    launchSpeed = Mth.clamp(toCorner.length(), 0.25D, cruiseSpeed);
                } else if (dist > 3.0D) {
                    // No way around: keep the normal curve and let the in-flight dodge try
                    launchDir = falsoDirection(targetDir, dist, curveKickDegrees(), SHOT_CURVE_SIGN.getOrDefault(shooter.getUUID(), 1), 1.0D);
                }
            }
        }

        boolean wasNoGravity = entity.isNoGravity();
        entity.setNoGravity(true);
        if (!wasNoGravity) {
            entity.getPersistentData().putBoolean(TAG_GRAVITY_HELD, true);
        }

        Vec3 launchVel = launchDir.scale(launchSpeed);
        entity.setDeltaMovement(launchVel);
        entity.hasImpulse = true;
        updateProjectileRotation(entity, launchVel);
        // Arrows have no short lifetime and already turn along their path
        if (!(entity instanceof AbstractArrow) && origSpeed > launchSpeed) {
            SlowedShot.track(entity, origSpeed);
        }

        TRACKED_SHOTS.put(
                entity.getUUID(),
                new TrackedSmartShot(level.dimension(), shooter.getUUID(), locked.getId(), cruiseSpeed, entity.position(), route, awaitingRoute, launchDir)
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
            releaseAllShots(event.getServer());
            return;
        }

        dodgesLeft = MAX_DODGES_PER_TICK;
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
            if (proj == null || !proj.isAlive()) {
                it.remove();
                continue;
            }
            if (hasLanded(proj, shot)) {
                releaseHeldGravity(proj);
                it.remove();
                continue;
            }

            if (shot.ticksAlive > MAX_FLIGHT_TICKS) {
                releaseHeldGravity(proj);
                it.remove();
                continue;
            }

            Vec3 vel = proj.getDeltaMovement();
            double speedSq = vel.lengthSqr();
            if (speedSq < 0.004D) {
                if (shot.ticksAlive > 3) {
                    releaseHeldGravity(proj);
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
                releaseHeldGravity(proj);
                it.remove();
                continue;
            }

            double distSq = curPos.distanceToSqr(target.position());
            if (distSq > maxRangeSq) {
                releaseHeldGravity(proj);
                it.remove();
                continue;
            }

            if (!steerCurvedProjectile(level, proj, target, shot, baseTurnDeg)) {
                releaseHeldGravity(proj);
                it.remove();
            }
        }
    }

    /** Arrows never report onGround(); they flag inGround instead. Modded projectiles fall back to "stopped moving". */
    private static boolean hasLanded(Entity proj, TrackedSmartShot shot) {
        if (proj.onGround() || (proj instanceof AbstractArrow arrow && ((AbstractArrowAccessor) arrow).chromewarePlus$isInGround())) {
            return true;
        }
        return shot.ticksAlive > 3 && proj.position().distanceToSqr(shot.lastPos) < 1.0E-6D;
    }

    private static void releaseHeldGravity(Entity proj) {
        if (proj.getPersistentData().getBoolean(TAG_GRAVITY_HELD)) {
            proj.setNoGravity(false);
            proj.getPersistentData().remove(TAG_GRAVITY_HELD);
        }
    }

    private static void releaseAllShots(MinecraftServer server) {
        for (Map.Entry<UUID, TrackedSmartShot> entry : TRACKED_SHOTS.entrySet()) {
            ServerLevel level = server.getLevel(entry.getValue().dimension);
            Entity proj = level != null ? level.getEntity(entry.getKey()) : null;
            if (proj != null) {
                releaseHeldGravity(proj);
            }
        }
        TRACKED_SHOTS.clear();
    }

    private static void spawnCurvedRibbon(ServerLevel level, Vec3 from, Vec3 to, int ticksAlive) {
        // Every sendParticles call is a packet, so shotguns and miniguns get a thinner ribbon
        int tracked = TRACKED_SHOTS.size();
        if (tracked > 64 && (ticksAlive & 1) != 0) {
            return;
        }
        int steps = tracked <= 8 ? 3 : tracked <= 24 ? 2 : 1;
        for (int s = 1; s <= steps; s++) {
            double t = (double) s / (double) steps;
            double px = Mth.lerp(t, from.x, to.x);
            double py = Mth.lerp(t, from.y, to.y);
            double pz = Mth.lerp(t, from.z, to.z);
            level.sendParticles(SMART_TRACER_CYAN, px, py, pz, 1, 0.0, 0.0, 0.0, 0.0);
        }
        if (tracked <= 24 && (ticksAlive & 1) == 0) {
            level.sendParticles(SMART_TRACER_GOLD, to.x, to.y, to.z, 1, 0.01, 0.01, 0.01, 0.0);
        }
    }


    /**
     * Picks the "falso" for a shot aimed straight at its target. Sides alternate from shot to shot, but an arc
     * that would end in terrain is skipped for the next one that really reaches the target, down to a straight shot.
     * Null if none of them does.
     */
    private static Vec3 chooseLaunchArc(
            Level level, Entity proj, Player shooter, LivingEntity target, Vec3 targetDir, double dist, double cruise
    ) {
        double kickDeg = curveKickDegrees();
        if (kickDeg <= 0.5D) {
            return isClear(level, proj, proj.position(), proj.position().add(targetDir.scale(dist))) ? targetDir : null;
        }
        int sign = SHOT_CURVE_SIGN.compute(shooter.getUUID(), (k, prev) -> (prev == null || prev < 0) ? 1 : -1);
        double baseTurnDeg = maxTurnDegrees();
        int maxTicks = Math.min(MAX_FLIGHT_TICKS, 12 + (int) Math.ceil(dist * 1.6D / Math.max(0.1D, cruise)));
        for (double[] arc : LAUNCH_ARCS) {
            Vec3 dir = falsoDirection(targetDir, dist, kickDeg, arc[0] * sign, arc[1]);
            if (simulateFlight(level, proj, proj.position(), dir, target, cruise, 0, baseTurnDeg, maxTicks) == Flight.HITS_TARGET) {
                return dir;
            }
        }
        return null;
    }

    /**
     * Way around the cover between a fresh shot and its target, shared by shots fired in quick succession.
     * Empty if there is none, null if this tick's searches are used up.
     */
    private static List<Vec3> planRoute(ServerLevel level, Entity proj, UUID shooterId, LivingEntity target, Vec3 to) {
        Vec3 from = proj.position();
        long now = level.getGameTime();
        PlannedRoute last = LAST_ROUTES.get(shooterId);
        if (last != null && last.targetId() == target.getId() && now >= last.tick() && now - last.tick() <= ROUTE_REUSE_TICKS
                && last.from().distanceToSqr(from) < 0.36D && last.to().distanceToSqr(to) < 1.0D
                && (last.corners().isEmpty() || isClear(level, proj, from, last.corners().getFirst()))) {
            return last.corners();
        }
        if (routeTick != now) {
            routeTick = now;
            routesLeft = MAX_ROUTES_PER_TICK;
        }
        if (routesLeft <= 0) {
            return null;
        }
        routesLeft--;
        List<Vec3> corners = CoverRoute.find(level, proj, from, to);
        LAST_ROUTES.put(shooterId, new PlannedRoute(target.getId(), from, to, now, corners));
        return corners;
    }

    /** Next velocity along the planned route, or null once the shot has left it and can home in normally. */
    private static Vec3 followRoute(Level level, Entity proj, TrackedSmartShot shot, Vec3 velDir, Vec3 aim) {
        Vec3 pos = proj.position();
        while (!shot.route.isEmpty()) {
            Vec3 corner = shot.route.removeFirst();
            Vec3 after = shot.route.isEmpty() ? aim : shot.route.getFirst();
            if (pos.distanceToSqr(corner) > 0.09D && !CoverRoute.isWide(level, proj, pos, after)) {
                shot.route.addFirst(corner);
                break;
            }
        }
        Vec3 point = shot.route.isEmpty() ? aim : shot.route.getFirst();
        if (!isClear(level, proj, pos, point)) {
            return null; // the target moved or a block changed: back to normal steering and dodging
        }
        Vec3 toPoint = point.subtract(pos);
        // Round the corner off where there is room, otherwise head straight for the next point
        Vec3 step = steerDirection(velDir, toPoint.normalize(), ROUTE_TURN_RAD).scale(shot.cruiseSpeed);
        if (toPoint.lengthSqr() > shot.cruiseSpeed * shot.cruiseSpeed * 2.25D
                && CoverRoute.isWide(level, proj, pos, pos.add(step)) && isClear(level, proj, pos.add(step), point)) {
            return step;
        }
        double speed = shot.route.isEmpty() ? shot.cruiseSpeed : Mth.clamp(toPoint.length(), 0.25D, shot.cruiseSpeed);
        return toPoint.normalize().scale(speed);
    }

    /** {@code targetDir} bent sideways and slightly upward so the shot visibly bows out and sweeps into the target. */
    private static Vec3 falsoDirection(Vec3 targetDir, double dist, double kickDeg, double side, double lift) {
        // Scale down gently at very close range so shots never miss point-blank enemies
        double distFactor = Mth.clamp((dist - 2.5D) / 7.5D, 0.35D, 1.0D);
        double sideRad = Math.toRadians(kickDeg * distFactor);
        double liftRad = Math.toRadians(kickDeg * 0.42D * distFactor);
        Vec3 right = rightOf(targetDir);
        Vec3 up = right.cross(targetDir).normalize();
        return targetDir
                .add(right.scale(Math.tan(sideRad) * side))
                .add(up.scale(Math.tan(liftRad) * lift))
                .normalize();
    }

    private static Vec3 rightOf(Vec3 dir) {
        Vec3 right = dir.cross(new Vec3(0.0D, 1.0D, 0.0D));
        return right.lengthSqr() < 1.0E-4D ? new Vec3(1.0D, 0.0D, 0.0D) : right.normalize();
    }

    private static boolean steerCurvedProjectile(
            ServerLevel level,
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
        Vec3 pos = proj.position();
        Vec3 velDir = SlowedShot.isTracked(proj) ? shot.heading : vel.scale(1.0D / Math.sqrt(speedSq));
        double cruise = shot.cruiseSpeed;
        Vec3 toTarget = aimPoint(pos, target, cruise).subtract(pos);
        if (toTarget.lengthSqr() < 0.04D) {
            return true;
        }

        if (shot.awaitingRoute) {
            List<Vec3> planned = planRoute(level, proj, shot.shooterId, target, pos.add(toTarget));
            if (planned == null && shot.ticksAlive < MAX_ROUTE_WAIT_TICKS) {
                fly(proj, shot, velDir.scale(ROUTE_WAIT_SPEED));
                return true;
            }
            shot.awaitingRoute = false;
            if (planned != null && !planned.isEmpty()) {
                shot.route.addAll(planned);
                shot.routed = true;
            }
        }

        if (shot.routed) {
            Vec3 along = followRoute(level, proj, shot, velDir, pos.add(toTarget));
            if (along != null) {
                fly(proj, shot, along);
                return true;
            }
        }

        // Allow wide curved trick-shots during early/mid arc, only drop if it genuinely flew way past late in flight
        if (!shot.routed && shot.ticksAlive > 30 && velDir.dot(toTarget.normalize()) < -0.20D) {
            return false;
        }

        Vec3 steeredDir = null;
        if (shot.detour != null && pos.distanceToSqr(shot.detour) > 2.25D
                && !CoverRoute.isWide(level, proj, pos, pos.add(toTarget))) {
            steeredDir = arcToward(level, proj, pos, velDir, shot.detour, cruise, baseTurnDeg);
        }
        if (steeredDir == null) {
            shot.detour = null;
            steeredDir = curveToward(pos, velDir, target, cruise, shot.ticksAlive, baseTurnDeg);
        }
        boolean lookAhead = TRACKED_SHOTS.size() <= 64 || (shot.ticksAlive & 1) == 0;
        if (shot.detour == null && lookAhead && dodgesLeft > 0 && simulateFlight(
                level, proj, pos, steeredDir, target, cruise, shot.ticksAlive, baseTurnDeg, LOOKAHEAD_TICKS
        ) == Flight.BLOCKED) {
            dodgesLeft--;
            steeredDir = dodge(level, proj, shot, pos, velDir, steeredDir, toTarget, baseTurnDeg);
        }

        // Maintain consistent slowed cruise speed (subtle +10% acceleration in final terminal snap)
        double targetSpeed = pos.distanceTo(target.position()) < 4.0D ? cruise * 1.12D : cruise;
        fly(proj, shot, steeredDir.scale(targetSpeed));
        return true;
    }

    private static void fly(Entity proj, TrackedSmartShot shot, Vec3 vel) {
        proj.setDeltaMovement(vel);
        proj.hasImpulse = true;
        shot.heading = vel.normalize();
        // SlowedShot points its own shots along the path they really flew
        if (!SlowedShot.isTracked(proj)) {
            updateProjectileRotation(proj, vel);
        }
    }

    private static Vec3 aimPoint(Vec3 pos, LivingEntity target, double cruise) {
        double leadTicks = Math.min(4.0D, pos.distanceTo(target.position()) / Math.max(0.45D, cruise));
        return target.getBoundingBox().getCenter()
                .add(0.0D, target.getBbHeight() * 0.10D, 0.0D)
                .add(target.getDeltaMovement().scale(leadTicks));
    }

    /** One tick of the normal curve: the direction a shot at {@code pos} flying along {@code velDir} turns to. */
    private static Vec3 curveToward(
            Vec3 pos, Vec3 velDir, LivingEntity target, double cruise, int ticksAlive, double baseTurnDeg
    ) {
        Vec3 toTarget = aimPoint(pos, target, cruise).subtract(pos);
        if (toTarget.lengthSqr() < 0.04D) {
            return velDir;
        }
        double dist = pos.distanceTo(target.position());

        // Progressive "falso" turn profile:
        // - Early ticks (1..5 at range > 4.5): gentler turn (0.52x) so the shot visibly bows out into a wide curve!
        // - Mid flight: smooth strong hook (1.05x)
        // - Terminal approach (< 7 blocks): tight lock-in (up to 2.5x) so it connects cleanly without orbiting!
        double turnFactor;
        if (ticksAlive <= 5 && dist > 4.5D) {
            turnFactor = 0.52D;
        } else if (dist < 7.0D) {
            double closeT = Mth.clamp((7.0D - dist) / 5.5D, 0.0D, 1.0D);
            turnFactor = Mth.lerp(closeT, 1.10D, 2.55D);
        } else {
            turnFactor = 1.08D;
        }
        return steerDirection(velDir, toTarget.normalize(), Math.toRadians(baseTurnDeg * turnFactor));
    }

    /** Flies the normal curve ahead of time and reports whether it meets the target or terrain first. */
    private static Flight simulateFlight(
            Level level, Entity proj, Vec3 pos, Vec3 dir, LivingEntity target,
            double cruise, int ticksAlive, double baseTurnDeg, int ticks
    ) {
        AABB targetBox = target.getBoundingBox().inflate(0.3D);
        for (int i = 1; i <= ticks; i++) {
            Vec3 next = pos.add(dir.scale(cruise));
            HitResult block = clipTerrain(level, proj, pos, next);
            boolean blocked = block.getType() != HitResult.Type.MISS;
            if (targetBox.contains(pos) || targetBox.clip(pos, blocked ? block.getLocation() : next).isPresent()) {
                return Flight.HITS_TARGET;
            }
            if (blocked) {
                return Flight.BLOCKED;
            }
            pos = next;
            dir = curveToward(pos, dir, target, cruise, ticksAlive + i, baseTurnDeg);
        }
        return Flight.CLEAR;
    }

    /**
     * Swerves around terrain: goes straight for the target if that line is free, otherwise takes the smallest
     * detour that has room to fly and, if possible, sees the target from its far end. The shot keeps to that detour.
     */
    private static Vec3 dodge(
            Level level, Entity proj, TrackedSmartShot shot, Vec3 pos, Vec3 velDir, Vec3 fallback, Vec3 toTarget, double baseTurnDeg
    ) {
        double cruise = shot.cruiseSpeed;
        double maxTurnRad = sharpTurn(baseTurnDeg);
        Vec3 targetPos = pos.add(toTarget);
        Vec3 targetDir = toTarget.normalize();
        double dist = toTarget.length();
        double step = cruise * 1.5D;

        if (isClear(level, proj, pos, targetPos)) {
            Vec3 direct = arcToward(level, proj, pos, velDir, targetPos, cruise, baseTurnDeg);
            if (direct != null) {
                return direct;
            }
        }

        Vec3 right = rightOf(targetDir);
        Vec3 up = right.cross(targetDir).normalize();
        double reach = Mth.clamp(dist, 2.0D, 6.0D);
        Vec3 best = fallback;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (double angleDeg : DODGE_ANGLES) {
            double angle = Math.toRadians(angleDeg);
            for (int i = 0; i < 8; i++) {
                double roll = i * Math.PI / 4.0D;
                Vec3 side = right.scale(Math.cos(roll)).add(up.scale(Math.sin(roll)));
                Vec3 candidate = targetDir.scale(Math.cos(angle)).add(side.scale(Math.sin(angle)));
                Vec3 turned = steerDirection(velDir, candidate, maxTurnRad);
                if (!isClear(level, proj, pos, pos.add(turned.scale(step)))) {
                    continue;
                }
                HitResult ahead = clipTerrain(level, proj, pos, pos.add(candidate.scale(reach)));
                double room = ahead.getType() == HitResult.Type.MISS ? reach : pos.distanceTo(ahead.getLocation());
                // Stop short of whatever is there before looking for the target from that spot
                Vec3 corner = pos.add(candidate.scale(Math.max(0.0D, room - 0.4D)));
                double score = room + velDir.dot(candidate) * 1.5D - angleDeg * 0.03D;
                if (isClear(level, proj, corner, targetPos)) {
                    score += 8.0D;
                }
                if (score > bestScore) {
                    bestScore = score;
                    best = turned;
                    shot.detour = corner;
                }
            }
        }
        Vec3 arc = shot.detour != null ? arcToward(level, proj, pos, velDir, shot.detour, cruise, baseTurnDeg) : null;
        return arc != null ? arc : best;
    }

    /** First step of the gentlest arc that reaches {@code point} without touching terrain, or null if there is none. */
    private static Vec3 arcToward(
            Level level, Entity proj, Vec3 pos, Vec3 velDir, Vec3 point, double cruise, double baseTurnDeg
    ) {
        for (double turnRad : new double[]{
                Math.toRadians(baseTurnDeg * 0.7D), Math.toRadians(baseTurnDeg * 1.3D), sharpTurn(baseTurnDeg)
        }) {
            if (isArcClear(level, proj, pos, velDir, point, cruise, turnRad)) {
                return steerDirection(velDir, point.subtract(pos).normalize(), turnRad);
            }
        }
        return null;
    }

    private static boolean isArcClear(
            Level level, Entity proj, Vec3 pos, Vec3 dir, Vec3 point, double cruise, double turnRad
    ) {
        for (int i = 0; i < LOOKAHEAD_TICKS; i++) {
            Vec3 toPoint = point.subtract(pos);
            if (toPoint.lengthSqr() < cruise * cruise) {
                return true;
            }
            Vec3 aim = toPoint.normalize();
            dir = steerDirection(dir, aim, turnRad);
            if (dir.dot(aim) > 0.9999D) {
                return isClear(level, proj, pos, point);
            }
            Vec3 next = pos.add(dir.scale(cruise));
            if (!isClear(level, proj, pos, next)) {
                return false;
            }
            pos = next;
        }
        return false;
    }

    private static double sharpTurn(double baseTurnDeg) {
        return Math.toRadians(Math.min(60.0D, baseTurnDeg * 2.4D));
    }

    private static HitResult clipTerrain(Level level, Entity proj, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, proj));
    }

    private static boolean isClear(Level level, Entity proj, Vec3 from, Vec3 to) {
        return clipTerrain(level, proj, from, to).getType() == HitResult.Type.MISS;
    }

    static void updateProjectileRotation(Entity proj, Vec3 vel) {
        double horiz = Math.sqrt(vel.x * vel.x + vel.z * vel.z);
        float yaw = (float) (Mth.atan2(vel.x, vel.z) * (180.0D / Math.PI));
        float pitch = (float) (Mth.atan2(vel.y, Math.max(1.0E-4D, horiz)) * (180.0D / Math.PI));
        proj.setYRot(yaw);
        proj.setXRot(pitch);
    }

    /**
     * Pure look-at gaze target acquisition (shared identically by server lock &amp; client Kiroshi preview):
     * casts an exact occluded eye-ray and returns the living target the player is actually looking at.
     * With nothing in plain sight, a target the player's running scanner outlines through the wall counts too.
     */
    public static LivingEntity findLookedAtTarget(Level level, Player shooter, double range) {
        if (level == null || shooter == null) {
            return null;
        }
        LivingEntity visible = findVisibleTarget(level, shooter, range);
        return visible != null ? visible : findOutlinedTarget(shooter, range);
    }

    private static LivingEntity findOutlinedTarget(Player shooter, double range) {
        // The outlines fade a little after the scanner goes off, but the lock ends with the scanner
        if (!ImplantEffects.scanning(shooter)) {
            return null;
        }
        Vec3 eye = shooter.getEyePosition();
        Vec3 look = shooter.getLookAngle().normalize();
        Vec3 end = eye.add(look.scale(range));
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (LivingEntity candidate : ScannerSight.outlined(shooter)) {
            if (!isValidSmartTarget(candidate, shooter)) {
                continue;
            }
            Vec3 toCenter = candidate.getBoundingBox().getCenter().subtract(eye);
            double dist = toCenter.length();
            if (dist > range) {
                continue;
            }
            // Same tolerance as in plain sight: the outline itself, or a hair beside a small one
            double score = dist * 0.02D;
            if (candidate.getBoundingBox().inflate(0.45D).clip(eye, end).isEmpty()) {
                double dot = toCenter.scale(1.0D / Math.max(1.0E-3D, dist)).dot(look);
                double lateral = Math.sqrt(Math.max(0.0D, 1.0D - dot * dot)) * dist;
                if (dot < lockConeDot() || lateral > 0.95D) {
                    continue;
                }
                score += 1.0D + lateral;
            }
            if (score < bestScore) {
                bestScore = score;
                best = candidate;
            }
        }
        return best;
    }

    private static LivingEntity findVisibleTarget(Level level, Player shooter, double range) {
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
                // The wider box can stick out from behind a trunk that hides the target completely
                if (dSq < bestDirectDistSq && TargetSight.inPlainSight(shooter, candidate)) {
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
            if (!TargetSight.inPlainSight(shooter, candidate)) {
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
        if (!TargetSight.perceives(shooter, living)) {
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
        if (!taggedSmart && !isRangedAttack(event.getSource())) {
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

    /** Projectiles and gun shots only: explosions, magic and quickhacks are indirect too, but not ranged weapon damage. */
    public static boolean isRangedAttack(DamageSource source) {
        return source.is(DamageTypeTags.IS_PROJECTILE) || GunCyberware.firearmDamage(source);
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
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        // Point Blank's rockets and grenades fly their own trajectory and overwrite any steering every tick
        if (id.getNamespace().equals("pointblank")) {
            return false;
        }
        if (entity instanceof Projectile) {
            return true;
        }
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

    static boolean isValidSmartTarget(LivingEntity candidate, Player shooter) {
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
