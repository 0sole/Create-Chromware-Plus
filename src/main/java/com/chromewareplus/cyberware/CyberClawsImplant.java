package com.chromewareplus.cyberware;

import com.chromeware.cyberware.ArmImplants;
import com.chromeware.humanity.Humanity;
import com.chromewareplus.item.ModItems;
import com.chromewareplus.profile.NeuralProfileAttachments;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;

/**
 * Native Arm Implant implementation for Cyber Claws:
 * - Installed into left/right arm slots via Create: Chromeware's Installing & Surgery flow.
 * - Toggled into combat state via R (ArmControls.toggle).
 * - Rapid low-armor-penetration slash via arm attack key (ArmControls.act).
 */
public final class CyberClawsImplant {
    public static final int CAPACITY_COST = 14;
    public static final float RAW_DAMAGE = 9.5F;
    public static final int SLASH_COOLDOWN_TICKS = 7; // ~2.85 attacks/sec
    public static final double REACH = 3.8D;
    public static final double STRAIN_PER_HIT = 0.65D;

    private CyberClawsImplant() {}

    public static boolean is(ItemStack stack) {
        return stack.is(ModItems.CYBER_CLAWS.get());
    }

    public static boolean installed(LivingEntity entity) {
        return ArmImplants.has(entity, CyberClawsImplant::is);
    }

    public static boolean installed(LivingEntity entity, HumanoidArm arm) {
        return ArmImplants.has(entity, arm, CyberClawsImplant::is);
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

    public static boolean installHeld(Player player) {
        ItemStack stack = is(player.getMainHandItem()) ? player.getMainHandItem() : player.getOffhandItem();
        if (!is(stack)) {
            return false;
        }
        HumanoidArm side = ArmImplants.installSide(player, stack);
        if (side == null) {
            return false;
        }
        ArmImplants.place(player, side, stack.copyWithCount(1));
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        player.displayClientMessage(
                Component.translatable("message.chromeware.internal_installed", ModItems.CYBER_CLAWS.get().getDescription()),
                true
        );
        return true;
    }

    public static void deploy(LivingEntity entity) {
        boolean left = installed(entity, HumanoidArm.LEFT);
        boolean right = installed(entity, HumanoidArm.RIGHT);
        if (!left && !right) {
            return;
        }
        CyberClawsState state = entity.getData(NeuralProfileAttachments.CLAWS_STATE);
        CyberClawsState next = new CyberClawsState(left, right, state.leftReadyTick(), state.rightReadyTick());
        entity.setData(NeuralProfileAttachments.CLAWS_STATE, next);
        entity.level().playSound(null, entity.blockPosition(), SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 0.7F, 1.8F);
    }

    public static void retract(LivingEntity entity, HumanoidArm arm) {
        CyberClawsState state = entity.getData(NeuralProfileAttachments.CLAWS_STATE);
        if (state.isDeployed(arm)) {
            entity.setData(NeuralProfileAttachments.CLAWS_STATE, state.withDeployed(arm, false));
            entity.level().playSound(null, entity.blockPosition(), SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.PLAYERS, 0.5F, 1.7F);
        }
    }

    public static boolean slash(Player player, HumanoidArm arm) {
        if (player.level().isClientSide() || !deployed(player, arm)) {
            return false;
        }
        long now = player.level().getGameTime();
        CyberClawsState state = player.getData(NeuralProfileAttachments.CLAWS_STATE);
        if (now < state.readyTick(arm)) {
            return false;
        }

        player.setData(NeuralProfileAttachments.CLAWS_STATE, state.withReadyTick(arm, now + SLASH_COOLDOWN_TICKS));

        InteractionHand hand = ArmImplants.hand(player, arm);
        player.swing(hand, true);
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.85F, 1.45F);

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

        boolean hitAny = false;
        for (LivingEntity target : candidates) {
            Vec3 toTarget = target.getBoundingBox().getCenter().subtract(eye);
            double dist = toTarget.length();
            if (dist > REACH + 0.6D) {
                continue;
            }
            if (toTarget.normalize().dot(look) < 0.55D) {
                continue;
            }

            float damage = RAW_DAMAGE;
            double armor = target.getAttributeValue(Attributes.ARMOR);
            if (armor > 0.0D) {
                // Intentionally low armor penetration: up to 55% extra damage loss vs full armor
                double penalty = Math.min(0.55D, (armor / 20.0D) * 0.55D);
                damage = (float) (damage * (1.0D - penalty));
            }

            if (target.hurt(player.damageSources().playerAttack(player), damage)) {
                hitAny = true;
                if (player.level() instanceof ServerLevel sl) {
                    Vec3 c = target.getBoundingBox().getCenter();
                    sl.sendParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y, c.z, 1, 0.0, 0.0, 0.0, 0.0);
                }
                break; // Single-target rapid slash per arm swing
            }
        }

        if (hitAny) {
            Humanity.strain(player, STRAIN_PER_HIT);
            Humanity.armHit(player);
        }
        return true;
    }
}
