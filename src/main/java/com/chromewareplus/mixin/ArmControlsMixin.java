package com.chromewareplus.mixin;

import com.chromeware.cyberware.ArmControls;
import com.chromeware.cyberware.DisabledNotice;
import com.chromewareplus.cyberware.CyberClawsImplant;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Integrates Cyber Claws directly into Create: Chromeware's R-key deploy/retract
 * and arm-button tap/hold/release/cancel combat pipeline.
 */
@Mixin(value = ArmControls.class, remap = false)
public final class ArmControlsMixin {

    @Inject(method = "deployable", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$deployable(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (CyberClawsImplant.installed(player)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "anyDeployed", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$anyDeployed(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (CyberClawsImplant.deployed(player)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "deployedOn", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$deployedOn(LivingEntity entity, HumanoidArm arm, CallbackInfoReturnable<Boolean> cir) {
        if (CyberClawsImplant.deployed(entity, arm)) {
            cir.setReturnValue(true);
        }
    }

    /**
     * Inject strictly after GorillaCombat.deploy so early returns (retractAll, disabled, holdingGun)
     * never re-deploy claws right after retracting them.
     */
    @Inject(
            method = "toggle",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/chromeware/cyberware/GorillaCombat;deploy(Lnet/minecraft/world/entity/LivingEntity;)V",
                    shift = At.Shift.AFTER
            )
    )
    private static void chromewarePlus$toggleDeploy(Player player, CallbackInfo ci) {
        if (!player.level().isClientSide() && CyberClawsImplant.installed(player)) {
            CyberClawsImplant.deploy(player);
        }
    }

    @Inject(method = "act", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$actSlash(Player player, HumanoidArm arm, CallbackInfo ci) {
        if (!player.level().isClientSide() && !DisabledNotice.blocked(player, arm) && CyberClawsImplant.deployed(player, arm)) {
            CyberClawsImplant.slash(player, arm);
            ci.cancel();
        }
    }

    @Inject(method = "charge", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$chargeClaws(Player player, HumanoidArm arm, CallbackInfo ci) {
        if (!player.level().isClientSide() && !DisabledNotice.blocked(player, arm) && CyberClawsImplant.deployed(player, arm)) {
            CyberClawsImplant.startCharge(player, arm);
            ci.cancel();
        }
    }

    @Inject(method = "release", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$releaseClaws(Player player, HumanoidArm arm, CallbackInfo ci) {
        if (!player.level().isClientSide() && !DisabledNotice.blocked(player, arm) && CyberClawsImplant.deployed(player, arm)) {
            CyberClawsImplant.releaseCharge(player, arm);
            ci.cancel();
        }
    }

    @Inject(method = "cancel", at = @At("TAIL"))
    private static void chromewarePlus$cancelClaws(Player player, HumanoidArm arm, CallbackInfo ci) {
        if (!player.level().isClientSide()) {
            CyberClawsImplant.cancelCharge(player, arm);
        }
    }
}
