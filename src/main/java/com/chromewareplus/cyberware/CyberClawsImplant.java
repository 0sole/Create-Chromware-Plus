package com.chromewareplus.cyberware;

import com.chromeware.augment.AugmentItem;
import com.chromeware.cyberware.ArmHardware;
import com.chromeware.cyberware.ArmImplants;
import com.chromeware.cyberware.GorillaBleeding;
import com.chromeware.cyberware.ImplantCriticals;
import com.chromeware.cyberware.ImplantEffects;
import com.chromeware.cyberware.QuantumTuner;
import com.chromeware.humanity.Humanity;
import com.chromewareplus.combat.ArmorShred;
import com.chromewareplus.config.ChromewarePlusConfig;
import com.chromewareplus.item.ModItems;
import com.chromewareplus.profile.HiddenSanityManager;
import com.chromewareplus.profile.NeuralProfileAdvancements;
import com.chromewareplus.profile.NeuralProfileAttachments;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Native Arm Implant implementation for Cyber Claws:
 * <ul>
 *   <li>Installed into left/right arm slots via Create: Chromeware's Installing &amp; Surgery flow</li>
 *   <li>Deployed &amp; retracted cleanly via R ({@code ArmControls.toggle} + {@code ArmImplants.retractAll})</li>
 *   <li>Tap arm button: ultra-fast 3-hit alternating slash combo with low armor penetration &amp; Bleed chance</li>
 *   <li>Hold arm button: Predatory Lunge-Rend — coils up on Chromeware's native charge HUD, then lunges forward
 *       into a wide multi-target cleaving shred with partial armor bypass &amp; guaranteed Bleed</li>
 * </ul>
 */
public final class CyberClawsImplant {
    public static final int DEFAULT_CAPACITY_COST = 6;
    public static final float DEFAULT_RAW_DAMAGE = 9.5F;
    public static final int DEFAULT_SLASH_COOLDOWN = 7;
    public static final int DEFAULT_CHARGE_TICKS = 10;
    public static final float DEFAULT_CHARGED_MULTIPLIER = 1.65F;
    public static final int DEFAULT_CHARGED_COOLDOWN = 20;
    public static final double DEFAULT_MAX_ARMOR_PENALTY = 0.55D;
    public static final double DEFAULT_CHARGED_ARMOR_PENALTY = 0.25D;
    public static final double DEFAULT_BLEED_CHANCE = 0.25D;
    public static final double DEFAULT_STRAIN_PER_HIT = 0.08D;
    public static final double DEFAULT_LUNGE_STRENGTH = 0.72D;
    public static final int DEFAULT_BLOODLUST_CAPACITY = 4;
    public static final int DEFAULT_ARMOR_RIPPER_CAPACITY = 4;
    public static final double DEFAULT_ARMOR_RIPPER_PENALTY_MULTIPLIER = 0.5D;
    public static final int DEFAULT_BIO_SIPHON_CAPACITY = 5;
    public static final double DEFAULT_BIO_SIPHON_HIT_HEAL = 0.5D;
    public static final double DEFAULT_BIO_SIPHON_KILL_HEAL = 2.0D;

    public static final double REACH = 3.8D;
    public static final double REND_REACH = 4.6D;
    public static final int REND_MAX_TARGETS = 8;
    private static final int LUNGE_MAX_TICKS = 11;
    /** Bio-Siphon heals from hits at most this often, so sweeping a crowd is not a full heal. */
    private static final int BIO_SIPHON_INTERVAL = 10;

    private static final Map<UUID, ActiveLunge> ACTIVE_LUNGES = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_SIPHON = new ConcurrentHashMap<>();

    private static final class ActiveLunge {
        final ItemStack clawStack;
        final float rawDamage;
        final double armorPenalty;
        final boolean bloodlust;
        final Vec3 initialDir;
        Vec3 lastPos;
        int ticksElapsed = 0;
        final Set<Integer> hitIds = new HashSet<>();
        int hits = 0;
        int combatHits = 0;
        boolean killedCombatTarget = false;
        boolean cooldownResetTriggered = false;

        ActiveLunge(ItemStack clawStack, float rawDamage, double armorPenalty, boolean bloodlust, Vec3 initialDir, Vec3 startPos) {
            this.clawStack = clawStack;
            this.rawDamage = rawDamage;
            this.armorPenalty = armorPenalty;
            this.bloodlust = bloodlust;
            this.initialDir = initialDir;
            this.lastPos = startPos;
        }
    }

    private CyberClawsImplant() {}

    // --- Safe config readers (never crash if called client-side before server config sync) ---

    public static int capacityCost() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.clawsCapacity.get() : DEFAULT_CAPACITY_COST;
    }

    public static float rawDamage() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.clawsDamage.get().floatValue() : DEFAULT_RAW_DAMAGE;
    }

    public static int slashCooldownTicks() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.clawsCooldownTicks.get() : DEFAULT_SLASH_COOLDOWN;
    }

    public static int chargeTicks() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.clawsChargeTicks.get() : DEFAULT_CHARGE_TICKS;
    }

    public static float chargedDamageMultiplier() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.clawsChargedDamageMultiplier.get().floatValue() : DEFAULT_CHARGED_MULTIPLIER;
    }

    public static int chargedCooldownTicks() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.clawsChargedCooldownTicks.get() : DEFAULT_CHARGED_COOLDOWN;
    }

    public static double maxArmorPenalty() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.clawsMaxArmorPenalty.get() : DEFAULT_MAX_ARMOR_PENALTY;
    }

    public static double chargedArmorPenalty() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.clawsChargedArmorPenalty.get() : DEFAULT_CHARGED_ARMOR_PENALTY;
    }

    public static double bleedChance() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.clawsBleedChance.get() : DEFAULT_BLEED_CHANCE;
    }

    public static double strainPerHit() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.clawsStrainPerHit.get() : DEFAULT_STRAIN_PER_HIT;
    }

    public static double lungeStrength() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.clawsLungeStrength.get() : DEFAULT_LUNGE_STRENGTH;
    }

    public static int bloodlustCapacityCost() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.clawsBloodlustCapacity.get() : DEFAULT_BLOODLUST_CAPACITY;
    }

    public static double armorRipperPenaltyMultiplier() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.armorRipperPenaltyMultiplier.get() : DEFAULT_ARMOR_RIPPER_PENALTY_MULTIPLIER;
    }

    public static float bioSiphonHitHeal() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.bioSiphonHitHeal.get().floatValue() : (float) DEFAULT_BIO_SIPHON_HIT_HEAL;
    }

    public static float bioSiphonKillHeal() {
        return ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                ? ChromewarePlusConfig.SERVER.bioSiphonKillHeal.get().floatValue() : (float) DEFAULT_BIO_SIPHON_KILL_HEAL;
    }

    // --- Augments ---

    public static boolean isAugment(Item item) {
        return item == ModItems.CLAWS_BLOODLUST.get()
                || item == ModItems.CLAWS_ARMOR_RIPPER.get()
                || item == ModItems.CLAWS_BIO_SIPHON.get();
    }

    public static int augmentCapacityCost(Item augment) {
        boolean loaded = ChromewarePlusConfig.SERVER_SPEC.isLoaded();
        if (augment == ModItems.CLAWS_BLOODLUST.get()) {
            return bloodlustCapacityCost();
        }
        if (augment == ModItems.CLAWS_ARMOR_RIPPER.get()) {
            return loaded ? ChromewarePlusConfig.SERVER.armorRipperCapacity.get() : DEFAULT_ARMOR_RIPPER_CAPACITY;
        }
        if (augment == ModItems.CLAWS_BIO_SIPHON.get()) {
            return loaded ? ChromewarePlusConfig.SERVER.bioSiphonCapacity.get() : DEFAULT_BIO_SIPHON_CAPACITY;
        }
        return 0;
    }

    /** The claws' own capacity cost plus that of every fitted augment. */
    public static int totalCapacityCost(ItemStack claws) {
        int total = capacityCost();
        for (ItemStack augment : AugmentItem.installed(claws)) {
            total += augmentCapacityCost(augment.getItem());
        }
        return total;
    }

    public static boolean hasAugment(ItemStack claws, Item augment) {
        if (claws == null || claws.isEmpty()) {
            return false;
        }
        for (ItemStack fitted : AugmentItem.installed(claws)) {
            if (fitted.is(augment)) {
                return true;
            }
        }
        return false;
    }

    public static boolean hasBloodlustAugment(ItemStack stack) {
        return hasAugment(stack, ModItems.CLAWS_BLOODLUST.get());
    }

    // --- State queries ---

    public static boolean is(ItemStack stack) {
        return stack.is(ModItems.CYBER_CLAWS.get());
    }

    public static boolean installed(LivingEntity entity) {
        return ArmImplants.has(entity, CyberClawsImplant::is);
    }

    public static boolean installed(LivingEntity entity, HumanoidArm arm) {
        return ArmImplants.has(entity, arm, CyberClawsImplant::is);
    }

    /**
     * Native Create: Chromeware functional-limb check for non-limb-replacing arm hardware
     * (matching {@code MantisImplant.hasHardware}): verifies the implant is installed on {@code arm},
     * the entity is alive &amp; non-spectator, and neither body, arm, nor hand is missing.
     * Note: {@code ArmImplants.active} only returns {@code true} for {@code replacesLimb() == true}
     * (Gorilla Arms) and always returns {@code false} for overlay arm implants!
     */
    public static boolean hasHardware(LivingEntity entity, HumanoidArm arm) {
        return ArmHardware.fitted(entity, arm, ModItems.CYBER_CLAWS.get());
    }

    public static boolean canDeploy(LivingEntity entity, HumanoidArm arm) {
        return hasHardware(entity, arm) && ArmHardware.free(entity, arm);
    }

    public static boolean deployed(LivingEntity entity) {
        CyberClawsState state = entity.getData(NeuralProfileAttachments.CLAWS_STATE);
        return (state.leftDeployed() && installed(entity, HumanoidArm.LEFT))
                || (state.rightDeployed() && installed(entity, HumanoidArm.RIGHT));
    }

    public static boolean deployed(LivingEntity entity, HumanoidArm arm) {
        if (!installed(entity, arm)) {
            return false;
        }
        return entity.getData(NeuralProfileAttachments.CLAWS_STATE).isDeployed(arm);
    }

    public static boolean charging(LivingEntity entity, HumanoidArm arm) {
        return deployed(entity, arm) && entity.getData(NeuralProfileAttachments.CLAWS_STATE).isCharging(arm);
    }

    public static int cooldown(LivingEntity entity, HumanoidArm arm) {
        if (!deployed(entity, arm)) {
            return 0;
        }
        long now = entity.level().getGameTime();
        long rem = entity.getData(NeuralProfileAttachments.CLAWS_STATE).readyTick(arm) - now;
        return rem > 0L ? (int) Math.min(Integer.MAX_VALUE, rem) : 0;
    }

    public static boolean installHeld(Player player) {
        return ArmHardware.installHeld(player, CyberClawsImplant::is, false);
    }

    // --- Deploy / Retract ---

    public static void deploy(LivingEntity entity) {
        boolean left = canDeploy(entity, HumanoidArm.LEFT);
        boolean right = canDeploy(entity, HumanoidArm.RIGHT);
        if (!left && !right) {
            return;
        }
        CyberClawsState state = entity.getData(NeuralProfileAttachments.CLAWS_STATE);
        entity.setData(NeuralProfileAttachments.CLAWS_STATE, state.withBothDeployed(left, right));
        if (entity instanceof ServerPlayer sp) {
            NeuralProfileAdvancements.grantBuiltToBleed(sp);
        }
        // Hydraulic lift sound at 0.0s; the metallic blade snap sound plays client-side at 0.60s when claws burst out!
        entity.level().playSound(null, entity.blockPosition(), SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS, 0.36F, 1.75F);
    }

    public static void retract(LivingEntity entity, HumanoidArm arm) {
        CyberClawsState state = entity.getData(NeuralProfileAttachments.CLAWS_STATE);
        if (state.isDeployed(arm) || state.isCharging(arm)) {
            entity.setData(NeuralProfileAttachments.CLAWS_STATE, state.withDeployed(arm, false));
            entity.level().playSound(null, entity.blockPosition(), SoundEvents.PISTON_CONTRACT, SoundSource.PLAYERS, 0.35F, 1.65F);
        }
    }

    public static void retractAll(LivingEntity entity) {
        CyberClawsState state = entity.getData(NeuralProfileAttachments.CLAWS_STATE);
        if (state.anyDeployed() || state.leftCharging() || state.rightCharging()) {
            entity.setData(NeuralProfileAttachments.CLAWS_STATE, state.withRetractAll());
            entity.level().playSound(null, entity.blockPosition(), SoundEvents.PISTON_CONTRACT, SoundSource.PLAYERS, 0.38F, 1.65F);
        }
    }

    // --- Hold-to-Charge Predatory Rend ---

    public static boolean startCharge(Player player, HumanoidArm arm) {
        if (player.level().isClientSide() || !deployed(player, arm) || !hasHardware(player, arm)) {
            return false;
        }
        long now = player.level().getGameTime();
        CyberClawsState state = player.getData(NeuralProfileAttachments.CLAWS_STATE);
        if (state.isCharging(arm) || now < state.readyTick(arm)) {
            return false;
        }
        player.setData(NeuralProfileAttachments.CLAWS_STATE, state.withCharging(arm, true, now));
        player.level().playSound(null, player.blockPosition(), SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS, 0.25F, 1.55F);
        return true;
    }

    public static void cancelCharge(Player player, HumanoidArm arm) {
        if (player.level().isClientSide()) {
            return;
        }
        CyberClawsState state = player.getData(NeuralProfileAttachments.CLAWS_STATE);
        if (state.isCharging(arm)) {
            player.setData(NeuralProfileAttachments.CLAWS_STATE, state.withCharging(arm, false, 0L));
        }
    }

    public static boolean releaseCharge(Player player, HumanoidArm arm) {
        if (player.level().isClientSide() || !deployed(player, arm) || !hasHardware(player, arm)) {
            cancelCharge(player, arm);
            return false;
        }
        CyberClawsState state = player.getData(NeuralProfileAttachments.CLAWS_STATE);
        if (!state.isCharging(arm)) {
            return false;
        }
        long now = player.level().getGameTime();
        long heldTicks = Math.max(0L, now - state.chargeStartTick(arm));
        int fullCharge = chargeTicks();

        // If released before reaching meaningful charge (~40%), fall back cleanly to a snappy quick slash
        if (heldTicks < Math.max(3, fullCharge / 2)) {
            player.setData(NeuralProfileAttachments.CLAWS_STATE, state.withCharging(arm, false, 0L));
            return slash(player, arm);
        }

        float chargeRatio = Math.min(1.0F, (float) heldTicks / (float) fullCharge);
        float mult = 1.0F + (chargedDamageMultiplier() - 1.0F) * chargeRatio;
        int cd = QuantumTuner.duration(player, chargedCooldownTicks());

        player.setData(NeuralProfileAttachments.CLAWS_STATE, state.withSlash(arm, now + cd, true));

        InteractionHand hand = ArmImplants.hand(player, arm);
        player.swing(hand, true);

        // Agile forward predator pounce impulse along horizontal look direction
        Vec3 look = player.getLookAngle();
        Vec3 lungeDir = new Vec3(look.x, 0.0D, look.z);
        if (lungeDir.lengthSqr() > 1.0E-4D) {
            lungeDir = lungeDir.normalize();
        } else {
            lungeDir = look.normalize();
        }

        double lunge = lungeStrength() * (0.65D + 0.35D * chargeRatio);
        boolean didLunge = false;
        if (lunge > 0.01D && !player.isPassenger()) {
            Vec3 impulse = lungeDir.scale(lunge);
            double lift = player.onGround() ? 0.14D : 0.04D;
            player.setDeltaMovement(player.getDeltaMovement().add(impulse.x, lift, impulse.z));
            player.hurtMarked = true;
            didLunge = true;
        }

        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0F, 0.92F);
        player.level().playSound(null, player.blockPosition(), SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 0.50F, 1.45F);

        ItemStack clawStack = ArmImplants.get(player, arm).item().copy();
        boolean bloodlust = hasBloodlustAugment(clawStack);
        if (player.level() instanceof ServerLevel sl) {
            ActiveLunge active = new ActiveLunge(
                    clawStack, rawDamage() * mult, chargedArmorPenalty(), bloodlust, lungeDir, player.position()
            );
            // Immediate launch cleave so close enemies take damage on frame 0
            sweepLungeSegment(sl, player, active, player.position(), player.position(), false);
            Vec3 front = player.getEyePosition().add(look.normalize().scale(2.1D));
            sl.sendParticles(ParticleTypes.SWEEP_ATTACK, front.x, front.y - 0.15D, front.z, 2, 0.45, 0.15, 0.45, 0.0);

            if (didLunge) {
                // Keep sweeping every tick all the way to the exact final landing spot!
                ACTIVE_LUNGES.put(player.getUUID(), active);
            } else {
                finalizeLunge(player, active);
            }
        }
        return true;
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ActiveLunge lunge = ACTIVE_LUNGES.get(player.getUUID());
        if (lunge == null) {
            return;
        }
        if (!player.isAlive() || !deployed(player) || !(player.level() instanceof ServerLevel sl)) {
            ACTIVE_LUNGES.remove(player.getUUID());
            finalizeLunge(player, lunge);
            return;
        }

        Vec3 curPos = player.position();
        double movedHorizSq = curPos.subtract(lunge.lastPos).horizontalDistanceSqr();
        lunge.ticksElapsed++;

        // Continuous swept hitbox from previous tick position -> current position + forward claw reach
        sweepLungeSegment(sl, player, lunge, lunge.lastPos, curPos, false);

        if ((lunge.ticksElapsed & 1) == 0) {
            Vec3 trail = player.getEyePosition().add(player.getLookAngle().normalize().scale(1.2D));
            sl.sendParticles(ParticleTypes.CRIT, trail.x, trail.y - 0.3D, trail.z, 2, 0.25, 0.15, 0.25, 0.02);
        }

        lunge.lastPos = curPos;

        boolean landedAndSlowed = lunge.ticksElapsed >= 5 && player.onGround() && movedHorizSq < 0.035D;
        boolean timedOut = lunge.ticksElapsed >= LUNGE_MAX_TICKS;
        if (landedAndSlowed || timedOut) {
            // Final landing cleave at the exact stopping point so enemies at the end of the dash NEVER escape!
            sweepLungeSegment(sl, player, lunge, curPos, curPos, true);
            Vec3 endFront = player.getEyePosition().add(player.getLookAngle().normalize().scale(2.2D));
            sl.sendParticles(ParticleTypes.SWEEP_ATTACK, endFront.x, endFront.y - 0.15D, endFront.z, 2, 0.45, 0.15, 0.45, 0.0);
            ACTIVE_LUNGES.remove(player.getUUID());
            finalizeLunge(player, lunge);
        }
    }

    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        ACTIVE_LUNGES.remove(event.getEntity().getUUID());
        LAST_SIPHON.remove(event.getEntity().getUUID());
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        ACTIVE_LUNGES.clear();
        LAST_SIPHON.clear();
    }

    private static boolean isCombatTarget(LivingEntity target) {
        if (target == null || target instanceof ArmorStand) {
            return false;
        }
        if (target instanceof Enemy || target instanceof Player) {
            return true;
        }
        if (HiddenSanityManager.isVictimActuallyChromed(target)) {
            return true;
        }
        return target instanceof Mob mob && mob.getTarget() != null;
    }

    /** Own pets, teammates and villagers are skipped by the wide lunge sweep; aimed tap slashes can still hit them. */
    private static boolean isFriendlyToLunge(Player player, LivingEntity target) {
        return target instanceof AbstractVillager
                || player.isAlliedTo(target)
                || (target instanceof OwnableEntity pet && player.getUUID().equals(pet.getOwnerUUID()));
    }

    private static void sweepLungeSegment(
            ServerLevel sl,
            Player player,
            ActiveLunge lunge,
            Vec3 fromPos,
            Vec3 toPos,
            boolean finalCleave
    ) {
        if (lunge.hits >= REND_MAX_TARGETS) {
            return;
        }
        Vec3 look = player.getLookAngle().normalize();
        double reach = finalCleave ? 3.2D : 2.6D;
        Vec3 fromCenter = fromPos.add(0.0D, player.getBbHeight() * 0.55D, 0.0D);
        Vec3 toTip = toPos.add(0.0D, player.getBbHeight() * 0.55D, 0.0D).add(look.scale(reach));
        AABB sweepBox = new AABB(fromCenter, toTip).inflate(finalCleave ? 1.75D : 1.45D);

        List<LivingEntity> candidates = sl.getEntitiesOfClass(
                LivingEntity.class,
                sweepBox,
                e -> e != player && !(e instanceof ArmorStand) && e.isAlive() && !e.isSpectator() && !lunge.hitIds.contains(e.getId())
                        && !isFriendlyToLunge(player, e)
        );
        candidates.sort(Comparator.comparingDouble(e -> e.distanceToSqr(fromPos)));

        for (LivingEntity target : candidates) {
            if (lunge.hits >= REND_MAX_TARGETS) {
                break;
            }
            Vec3 tc = target.getBoundingBox().getCenter();
            double segDistSq = distanceToSegmentSqr(tc, fromCenter, toTip);
            double maxRadius = (finalCleave ? 2.15D : 1.85D) + target.getBbWidth() * 0.55D;
            if (segDistSq > maxRadius * maxRadius) {
                continue;
            }
            if (!ArmHardware.lineOfSight(player, target)) {
                continue;
            }
            lunge.hitIds.add(target.getId());
            boolean combatTarget = isCombatTarget(target);
            if (strikeTarget(sl, player, target, lunge.clawStack, lunge.rawDamage, lunge.armorPenalty, true)) {
                lunge.hits++;
                if (combatTarget) {
                    lunge.combatHits++;
                }
                if (!target.isAlive() || target.getHealth() <= 0.0F) {
                    if (combatTarget) {
                        lunge.killedCombatTarget = true;
                    }
                    // Bloodlust Actuator Augment: lunge kill immediately resets claw cooldown to 0 for endless chain lunges!
                    if (lunge.bloodlust && !lunge.cooldownResetTriggered) {
                        lunge.cooldownResetTriggered = true;
                        CyberClawsState cur = player.getData(NeuralProfileAttachments.CLAWS_STATE);
                        player.setData(NeuralProfileAttachments.CLAWS_STATE, cur.withCooldownReset());
                        sl.playSound(null, player.blockPosition(), SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 0.55F, 1.95F);
                        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY() + 1.1D, player.getZ(),
                                8, 0.35D, 0.35D, 0.35D, 0.08D);
                    }
                }
            }
        }
    }

    private static double distanceToSegmentSqr(Vec3 point, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double lenSq = ab.lengthSqr();
        if (lenSq < 1.0E-6D) {
            return point.distanceToSqr(a);
        }
        double t = Math.max(0.0D, Math.min(1.0D, point.subtract(a).dot(ab) / lenSq));
        Vec3 proj = a.add(ab.scale(t));
        return point.distanceToSqr(proj);
    }

    private static void finalizeLunge(Player player, ActiveLunge lunge) {
        if (lunge.hits <= 0) {
            return;
        }
        Humanity.strain(player, strainPerHit() * (1.25D + 0.25D * (lunge.hits - 1)));
        Humanity.armHit(player);
        if (player instanceof ServerPlayer sp) {
            HiddenSanityManager.onChromeUsed(sp, 0.25D + 0.08D * (lunge.hits - 1));
            if (lunge.combatHits >= 2 || lunge.killedCombatTarget) {
                NeuralProfileAdvancements.grantPredatoryRend(sp);
            }
        }
    }

    // --- Tap Rapid Slash ---

    public static boolean slash(Player player, HumanoidArm arm) {
        if (player.level().isClientSide() || !deployed(player, arm) || !hasHardware(player, arm)) {
            return false;
        }
        long now = player.level().getGameTime();
        CyberClawsState state = player.getData(NeuralProfileAttachments.CLAWS_STATE);
        if (now < state.readyTick(arm)) {
            return false;
        }

        int interval = ImplantEffects.meleeInterval(player, slashCooldownTicks());
        player.setData(NeuralProfileAttachments.CLAWS_STATE, state.withSlash(arm, now + interval, false));

        InteractionHand hand = ArmImplants.hand(player, arm);
        player.swing(hand, true);
        float pitch = 1.35F + (player.getRandom().nextFloat() * 0.25F);
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.80F, pitch);

        ItemStack clawStack = ArmImplants.get(player, arm).item();
        LivingEntity target = findTarget(player);
        boolean hitAny = false;
        if (target != null && player.level() instanceof ServerLevel sl) {
            hitAny = strikeTarget(sl, player, target, clawStack, rawDamage(), maxArmorPenalty(), false);
        }

        if (hitAny) {
            Humanity.strain(player, strainPerHit());
            Humanity.armHit(player);
            if (player instanceof ServerPlayer sp) {
                HiddenSanityManager.onChromeUsed(sp, 0.10D);
            }
        }
        return true;
    }

    private static boolean strikeTarget(
            ServerLevel sl,
            Player player,
            LivingEntity target,
            ItemStack clawStack,
            float rawBase,
            double maxArmorPenalty,
            boolean chargedRend
    ) {
        DamageSource source = ArmHardware.attack(player);
        float baseDamage = ArmHardware.strikeDamage(player, rawBase);
        float enchantBonus = EnchantmentHelper.modifyDamage(sl, clawStack, target, source, baseDamage) - baseDamage;

        boolean jumpCrit = player.fallDistance > 0.0F
                && !player.onGround()
                && !player.onClimbable()
                && !player.isInWater()
                && !player.isPassenger()
                && !player.isSprinting()
                && !player.hasEffect(MobEffects.BLINDNESS);

        float critMultiplier;
        try (ImplantCriticals.Scope ignored = ImplantCriticals.hit(player, target, ImplantCriticals.Weapon.BLADE)) {
            critMultiplier = ArmHardware.critical(player, target, jumpCrit, jumpCrit ? 1.5F : 1.0F);
        }
        boolean isCrit = critMultiplier > 0.0F;
        float damage = (isCrit ? baseDamage * critMultiplier : baseDamage) + enchantBonus;

        boolean armorRipper = hasAugment(clawStack, ModItems.CLAWS_ARMOR_RIPPER.get());
        if (armorRipper) {
            maxArmorPenalty *= armorRipperPenaltyMultiplier();
        }
        double armor = target.getAttributeValue(Attributes.ARMOR);
        if (armor > 0.0D && maxArmorPenalty > 0.0D) {
            double penalty = Math.min(maxArmorPenalty, (armor / 20.0D) * maxArmorPenalty);
            damage = (float) (damage * (1.0D - penalty));
        }

        // Read before the hit: dying clears a mob's target, and this hit may start the bleeding
        boolean siphon = isCombatTarget(target) && hasAugment(clawStack, ModItems.CLAWS_BIO_SIPHON.get());
        boolean wasBleeding = siphon && GorillaBleeding.active(target);
        target.invulnerableTime = 0;

        final float finalDamage = damage;
        boolean hurt = ArmHardware.withWeapon(player, clawStack, () -> target.hurt(source, finalDamage));
        if (!hurt) {
            return false;
        }

        player.setLastHurtMob(target);
        player.causeFoodExhaustion(ImplantEffects.attackExhaustion(player, chargedRend ? 0.18F : 0.1F));
        ArmHardware.afterHit(player, target, source, clawStack);
        ArmHardware.defended(target, source);
        if (armorRipper) {
            ArmorShred.hit(target);
        }
        if (siphon) {
            siphon(sl, player, target, wasBleeding);
        }

        // Native Create: Chromeware bleeding (guaranteed on charged Rend OR with Bloodlust Actuator augment on normal slashes!)
        if (chargedRend || hasBloodlustAugment(clawStack) || player.getRandom().nextDouble() < bleedChance()) {
            GorillaBleeding.apply(target, player);
        }

        float baseKb = (float) ArmHardware.bareAttribute(player, Attributes.ATTACK_KNOCKBACK, 0.0D)
                + (player.isSprinting() ? 1.0F : 0.0F)
                + (chargedRend ? 0.65F : 0.0F);
        float totalKb = EnchantmentHelper.modifyKnockback(sl, clawStack, target, source, baseKb);
        if (totalKb > 0.0F) {
            double yaw = Math.toRadians(player.getYRot());
            target.knockback(totalKb * 0.45D, Math.sin(yaw), -Math.cos(yaw));
        }

        Vec3 c = target.getBoundingBox().getCenter();
        sl.sendParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y, c.z, 1, 0.0, 0.0, 0.0, 0.0);
        if (isCrit) {
            player.crit(target);
            sl.playSound(null, target.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 0.75F, 1.15F);
        }
        return true;
    }

    private static void siphon(ServerLevel sl, Player player, LivingEntity target, boolean wasBleeding) {
        float heal = 0.0F;
        long now = sl.getGameTime();
        Long last = LAST_SIPHON.get(player.getUUID());
        if (wasBleeding && (last == null || Math.abs(now - last) >= BIO_SIPHON_INTERVAL)) {
            LAST_SIPHON.put(player.getUUID(), now);
            heal += bioSiphonHitHeal();
        }
        if (!target.isAlive()) {
            heal += bioSiphonKillHeal();
        }
        if (heal > 0.0F && player.getHealth() < player.getMaxHealth()) {
            player.heal(heal);
            sl.sendParticles(ParticleTypes.HEART, player.getX(), player.getY() + 1.6D, player.getZ(), 1, 0.25D, 0.1D, 0.25D, 0.0D);
        }
    }

    private static LivingEntity findTarget(Player player) {
        Entity aimed = ArmHardware.aimed(player, REACH);
        if (aimed instanceof LivingEntity living && living != player && living.isAlive() && !living.isSpectator()) {
            return living;
        }
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        Vec3 end = eye.add(look.scale(REACH));
        AABB search = new AABB(eye, end).inflate(1.25D);

        List<LivingEntity> candidates = player.level().getEntitiesOfClass(
                LivingEntity.class,
                search,
                e -> e != player && e.isAlive() && !e.isSpectator()
        );
        candidates.sort(Comparator.comparingDouble(e -> e.distanceToSqr(player)));

        for (LivingEntity candidate : candidates) {
            Vec3 toTarget = candidate.getBoundingBox().getCenter().subtract(eye);
            if (toTarget.length() > REACH + 0.6D) {
                continue;
            }
            if (toTarget.normalize().dot(look) < 0.55D) {
                continue;
            }
            if (ArmHardware.lineOfSight(player, candidate)) {
                return candidate;
            }
        }
        return null;
    }
}
