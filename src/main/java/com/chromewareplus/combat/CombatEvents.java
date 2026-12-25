package com.chromewareplus.combat;

import com.chromeware.compat.guns.GunCyberware;
import com.chromeware.cyberware.ImplantCategory;
import com.chromeware.cyberware.InventoryImplants;
import com.chromewareplus.config.ChromewarePlusConfig;
import com.chromewareplus.item.ModItems;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.EyeOfEnder;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.minecraft.world.entity.projectile.ThrownExperienceBottle;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3f;

import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Smart Link Hands Implant combat engine:
 * <ul>
 *   <li>Real physical mid-air trajectory steering for arrows, crossbow bolts, tridents, and modded gun bullets
 *       (TaCZ, Point Blank, Scorched, Superb, etc.) — shots fired slightly off-center physically curve toward
 *       nearby targets rather than dealing fake hitscan damage.</li>
 *   <li>Cyberpunk 2077 tactical trade-off: ranged &amp; firearm damage is reduced (default -20%) while Smart Link is active.</li>
 * </ul>
 */
public final class CombatEvents {
    private static final String TAG_SMART_SHOT = "chromeware_plus_smart_shot";
    private static final int MAX_TRACKED_SHOTS = 512;
    private static final int MAX_FLIGHT_TICKS = 90;
    private static final DustParticleOptions SMART_TRACER =
            new DustParticleOptions(new Vector3f(0.18F, 0.90F, 0.95F), 0.45F);

    private static final Map<UUID, TrackedSmartShot> TRACKED_SHOTS = new ConcurrentHashMap<>();

    private static final class TrackedSmartShot {
        final ResourceKey<Level> dimension;
        final UUID shooterId;
        int targetEntityId;
        int ticksAlive;

        TrackedSmartShot(ResourceKey<Level> dimension, UUID shooterId, int targetEntityId) {
            this.dimension = dimension;
            this.shooterId = shooterId;
            this.targetEntityId = targetEntityId;
            this.ticksAlive = 0;
        }
    }

    private CombatEvents() {}

    public static boolean hasSmartLink(Player player) {
        return player != null
                && InventoryImplants.get(player, ImplantCategory.HANDS.index).find(ModItems.SMART_LINK.get()).installed();
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        TRACKED_SHOTS.clear();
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

        Vec3 dir = initialDirection(entity, shooter);
        LivingEntity locked = acquireTarget(level, entity.position(), dir, shooter);
        int targetId = locked != null ? locked.getId() : -1;
        TRACKED_SHOTS.put(entity.getUUID(), new TrackedSmartShot(level.dimension(), shooter.getUUID(), targetId));

        // High-velocity gun bullets (TaCZ / Point Blank) cover several blocks on tick 0; apply an initial curve nudge immediately
        if (locked != null && entity.getDeltaMovement().lengthSqr() > 4.5D) {
            double baseTurnDeg = ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                    ? ChromewarePlusConfig.SERVER.smartLinkMaxTurnDegrees.get() : 16.0D;
            steerProjectileToward(entity, locked, baseTurnDeg * 0.75D, false);
        }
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
        double lockRange = ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.smartLinkLockRange.get() : 48.0D;
        double baseTurnDeg = ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.smartLinkMaxTurnDegrees.get() : 16.0D;
        double maxRangeSq = (lockRange + 14.0D) * (lockRange + 14.0D);

        Iterator<Map.Entry<UUID, TrackedSmartShot>> it = TRACKED_SHOTS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, TrackedSmartShot> entry = it.next();
            TrackedSmartShot shot = entry.getValue();
            shot.ticksAlive++;
            if (shot.ticksAlive > MAX_FLIGHT_TICKS) {
                it.remove();
                continue;
            }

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

            Vec3 vel = proj.getDeltaMovement();
            double speedSq = vel.lengthSqr();
            if (speedSq < 0.008D) {
                // Embedded arrow or stopped projectile
                if (shot.ticksAlive > 3) {
                    it.remove();
                }
                continue;
            }
            double speed = Math.sqrt(speedSq);
            Vec3 velDir = vel.scale(1.0D / speed);

            Player shooter = server.getPlayerList().getPlayer(shot.shooterId);

            // Validate or opportunistically acquire a lock target in the first few ticks
            LivingEntity target = null;
            if (shot.targetEntityId >= 0) {
                Entity found = level.getEntity(shot.targetEntityId);
                if (found instanceof LivingEntity living && isValidSmartTarget(living, shooter)) {
                    target = living;
                } else {
                    shot.targetEntityId = -1;
                }
            }
            if (target == null && shot.ticksAlive <= 10) {
                target = acquireTarget(level, proj.position(), velDir, shooter);
                if (target != null) {
                    shot.targetEntityId = target.getId();
                }
            }
            if (target == null) {
                continue;
            }

            // Aim at upper chest + subtle lead prediction for moving enemies
            double dist = proj.position().distanceTo(target.position());
            if (dist * dist > maxRangeSq) {
                shot.targetEntityId = -1;
                continue;
            }
            if (!steerProjectileToward(proj, target, baseTurnDeg, true)) {
                shot.targetEntityId = -1;
                continue;
            }

            // Subtle smart-guidance micro-tracer so the player visibly sees shots curving mid-air!
            if ((shot.ticksAlive & 1) == 0) {
                level.sendParticles(SMART_TRACER, proj.getX(), proj.getY(), proj.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
            }
        }
    }

    private static boolean steerProjectileToward(Entity proj, LivingEntity target, double baseTurnDeg, boolean allowLift) {
        Vec3 vel = proj.getDeltaMovement();
        double speedSq = vel.lengthSqr();
        if (speedSq < 0.008D) {
            return false;
        }
        double speed = Math.sqrt(speedSq);
        Vec3 velDir = vel.scale(1.0D / speed);

        double dist = proj.position().distanceTo(target.position());
        double leadTicks = Math.min(3.5D, dist / Math.max(0.65D, speed));
        Vec3 aimPoint = target.getBoundingBox().getCenter()
                .add(0.0D, target.getBbHeight() * 0.12D, 0.0D)
                .add(target.getDeltaMovement().scale(leadTicks));
        Vec3 toTarget = aimPoint.subtract(proj.position());
        if (toTarget.lengthSqr() < 0.04D) {
            return true;
        }
        Vec3 desiredDir = toTarget.normalize();

        // Stop curving if the projectile has genuinely flown past the target (no cartoonish 180 U-turns!)
        if (velDir.dot(desiredDir) < 0.22D) {
            return false;
        }

        // Smooth physical angular steering: fast gun bullets scale turn rate proportionally so they curve across short flight times
        double speedBoost = Mth.clamp(1.0D + Math.max(0.0D, speed - 1.4D) * 0.28D, 1.0D, 2.35D);
        double maxTurnRad = Math.toRadians(baseTurnDeg * speedBoost);
        Vec3 steeredDir = steerDirection(velDir, desiredDir, maxTurnRad);

        Vec3 newVel = steeredDir.scale(speed);
        if (allowLift && proj instanceof AbstractArrow && !proj.isNoGravity()) {
            newVel = newVel.add(0.0D, 0.028D, 0.0D);
        }

        proj.setDeltaMovement(newVel);
        proj.hasImpulse = true;

        double horiz = Math.sqrt(newVel.x * newVel.x + newVel.z * newVel.z);
        float yaw = (float) (Mth.atan2(newVel.x, newVel.z) * (180.0D / Math.PI));
        float pitch = (float) (Mth.atan2(newVel.y, Math.max(1.0E-4D, horiz)) * (180.0D / Math.PI));
        proj.setYRot(yaw);
        proj.setXRot(pitch);
        return true;
    }

    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        Entity direct = event.getSource().getDirectEntity();
        boolean taggedSmart = direct != null && direct.getPersistentData().getBoolean(TAG_SMART_SHOT);

        Player attacker = event.getSource().getEntity() instanceof Player p ? p : null;
        boolean hasLink = taggedSmart || (attacker != null && hasSmartLink(attacker));
        if (!hasLink) {
            return;
        }

        boolean firearm = GunCyberware.firearmDamage(event.getSource());
        boolean ranged = !event.getSource().isDirect() || firearm || taggedSmart;
        if (!ranged) {
            return;
        }

        float dmgMult = ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.smartLinkDamageMultiplier.get().floatValue()
                : 0.80F;
        event.setAmount(event.getAmount() * dmgMult);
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

    private static Vec3 initialDirection(Entity entity, Player shooter) {
        Vec3 vel = entity.getDeltaMovement();
        if (vel.lengthSqr() > 0.01D) {
            return vel.normalize();
        }
        return shooter.getLookAngle().normalize();
    }

    private static LivingEntity acquireTarget(ServerLevel level, Vec3 origin, Vec3 dir, Player shooter) {
        double range = ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.smartLinkLockRange.get() : 48.0D;
        double minDot = ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.smartLinkLockConeDot.get() : 0.86D;

        Vec3 end = origin.add(dir.scale(range));
        AABB search = new AABB(origin, end).inflate(6.5D);
        List<LivingEntity> candidates = level.getEntitiesOfClass(
                LivingEntity.class, search, e -> isValidSmartTarget(e, shooter)
        );

        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (LivingEntity candidate : candidates) {
            Vec3 center = candidate.getBoundingBox().getCenter();
            Vec3 toCandidate = center.subtract(origin);
            double dist = toCandidate.length();
            if (dist < 0.75D || dist > range) {
                continue;
            }
            Vec3 unit = toCandidate.scale(1.0D / dist);
            double dot = unit.dot(dir);
            // Perpendicular distance from the aimed shot ray to the candidate
            double lateral = Math.sqrt(Math.max(0.0D, 1.0D - dot * dot)) * dist;
            if (dot < minDot && lateral > 3.6D) {
                continue;
            }
            if (dot < 0.65D) {
                continue;
            }
            if (shooter != null && !shooter.hasLineOfSight(candidate)) {
                continue;
            }
            // Prefer targets closest to the shot line (with Kiroshi highlight priority!)
            double score = lateral * 2.4D + dist * 0.14D - (candidate.isCurrentlyGlowing() ? 1.5D : 0.0D);
            if (score < bestScore) {
                bestScore = score;
                best = candidate;
            }
        }
        return best;
    }

    private static boolean isValidSmartTarget(LivingEntity candidate, Player shooter) {
        if (candidate == null || !candidate.isAlive() || candidate.isSpectator() || candidate.isInvisible()) {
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
