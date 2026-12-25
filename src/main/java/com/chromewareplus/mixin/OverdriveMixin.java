package com.chromewareplus.mixin;

import com.chromeware.cyberware.Overdrive;
import com.chromeware.cyberware.TrueDamage;
import com.chromewareplus.config.ChromewarePlusConfig;
import com.chromewareplus.profile.CyberpunkAdvancementEvents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Rebalances Create: Chromeware's Sandevistan Limitbreaker (Overdrive):
 * 1. Movement-speed-scaled heating: standing still/walking slowly heats up much slower,
 *    while sprinting, jumping, Blinking, or Fast-Forwarding ramps heat up faster.
 * 2. Gentler overheat health burn: damps Chromeware's punishing 2^sec exponential HP shred
 *    so players can push past the limit at the cost of Humanity rather than dying in 4 seconds.
 */
@Mixin(value = Overdrive.class, remap = false)
public final class OverdriveMixin {

    @Unique
    private static final Map<UUID, Vec3> CHROMEWARE_PLUS$LAST_POS = new ConcurrentHashMap<>();

    @ModifyVariable(
            method = "heat(Lnet/minecraft/world/entity/LivingEntity;Ljava/lang/String;Lnet/minecraft/world/item/ItemStack;ZI)V",
            at = @At("HEAD"),
            argsOnly = true,
            index = 4
    )
    private static int chromewarePlus$speedScaledHeatCapacity(
            int capacityTicks,
            LivingEntity entity,
            String id,
            ItemStack stack,
            boolean active
    ) {
        if (entity == null || !"sandevistan".equals(id)) {
            return capacityTicks;
        }
        if (!active || !entity.isAlive()) {
            CHROMEWARE_PLUS$LAST_POS.remove(entity.getUUID());
            return capacityTicks;
        }
        if (!ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                || !ChromewarePlusConfig.SERVER.enableLimitbreakerRebalance.get()) {
            return capacityTicks;
        }
        if (CHROMEWARE_PLUS$LAST_POS.size() > 256) {
            CHROMEWARE_PLUS$LAST_POS.clear();
        }

        Vec3 now = entity.position();
        Vec3 prev = CHROMEWARE_PLUS$LAST_POS.put(entity.getUUID(), now);
        double dx = prev != null ? (now.x - prev.x) : (entity.getX() - entity.xo);
        double dz = prev != null ? (now.z - prev.z) : (entity.getZ() - entity.zo);
        double dy = prev != null ? (now.y - prev.y) : (entity.getY() - entity.yo);

        // Guard against teleports / Blink jumps causing absurd single-tick spikes while still rewarding/charging high speed
        double horizStep = Math.min(1.25D, Math.sqrt(dx * dx + dz * dz));
        double deltaHoriz = entity.getDeltaMovement().horizontalDistance();
        double verticalFactor = Math.min(0.18D, Math.abs(dy) * 0.35D);
        double speed = Math.max(horizStep, deltaHoriz) + verticalFactor;

        double ref = Math.max(0.05D, ChromewarePlusConfig.SERVER.referenceSprintSpeed.get());
        double minRate = ChromewarePlusConfig.SERVER.minSpeedHeatRate.get();
        double maxRate = ChromewarePlusConfig.SERVER.maxSpeedHeatRate.get();

        double rate;
        if (speed <= ref) {
            double t = Mth.clamp(speed / ref, 0.0D, 1.0D);
            rate = Mth.lerp(t, minRate, 1.0D);
        } else {
            double t = Mth.clamp((speed - ref) / ref, 0.0D, 1.0D);
            rate = Mth.lerp(t, 1.0D, maxRate);
        }

        return Math.max(1, (int) Math.round(capacityTicks / Math.max(0.05D, rate)));
    }

    @ModifyVariable(
            method = "hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/resources/ResourceKey;F)V",
            at = @At("HEAD"),
            argsOnly = true,
            index = 2
    )
    private static float chromewarePlus$gentlerBurnDamage(
            float amount,
            LivingEntity entity,
            ResourceKey<DamageType> damageType
    ) {
        if (entity == null || amount <= 0.0F || !TrueDamage.SANDEVISTAN_BURNOUT.equals(damageType)) {
            return amount;
        }
        float finalDamage = amount;
        if (ChromewarePlusConfig.SERVER_SPEC.isLoaded()
                && ChromewarePlusConfig.SERVER.enableLimitbreakerRebalance.get()) {
            float maxHp = Math.max(1.0F, entity.getMaxHealth());
            double baseUnit = Math.max(0.5D, maxHp * 0.05D);
            double ratio = Math.max(1.0D, amount / baseUnit);
            double exp = ChromewarePlusConfig.SERVER.burnGrowthExponent.get();
            double mult = ChromewarePlusConfig.SERVER.burnDamageMultiplier.get();
            double maxFrac = ChromewarePlusConfig.SERVER.maxBurnMaxHealthFraction.get();

            double scaled = baseUnit * mult * Math.pow(ratio, exp);
            finalDamage = (float) Math.max(0.25D, Math.min(scaled, maxHp * maxFrac));
        }

        if (entity instanceof ServerPlayer sp && sp.isAlive() && !sp.isCreative() && !sp.isSpectator()) {
            CyberpunkAdvancementEvents.onLimitbreakerBurned(sp);
        }
        return finalDamage;
    }
}
