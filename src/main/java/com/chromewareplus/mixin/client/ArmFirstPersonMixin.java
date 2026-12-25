package com.chromewareplus.mixin.client;

import com.chromeware.client.cyberware.ArmFirstPerson;
import com.chromeware.client.cyberware.CyberwareRig;
import com.chromeware.client.mantis.MantisAnimation;
import com.chromeware.client.monowire.MonowireFirstPerson;
import com.chromewareplus.client.ArmInspectClient;
import com.chromewareplus.client.CyberClawsAnimation;
import com.chromewareplus.client.CyberClawsClientRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hooks Cyber Claws into all 4 stages of Create: Chromeware's {@code ArmFirstPerson} pipeline
 * ({@code hardwareRendering}, {@code ownsArm}, {@code pose}, {@code hardware}) so 1st-person
 * animated combat stance, slashes, LimbRenderContext, Faceplate, and Engram all work natively.
 */
@Mixin(value = ArmFirstPerson.class, remap = false)
public final class ArmFirstPersonMixin {

    @Inject(method = "hardwareRendering", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$clawsHardwareRendering(
            AbstractClientPlayer player, CallbackInfoReturnable<Boolean> cir
    ) {
        if (CyberClawsAnimation.rendering(player)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "ownsArm", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$clawsOwnsArm(
            AbstractClientPlayer player, HumanoidArm arm, CallbackInfoReturnable<Boolean> cir
    ) {
        if (CyberClawsAnimation.rendering(player, arm)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "pose", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$poseMantisInspectFirstPerson(
            PlayerModel<?> model, AbstractClientPlayer player, CallbackInfo ci
    ) {
        if (!ArmInspectClient.isPlayingMantisInspect(player)) {
            return;
        }
        MonowireFirstPerson.prepareCameraModel(model);
        boolean posedAny = false;
        for (HumanoidArm arm : HumanoidArm.values()) {
            if (!ArmInspectClient.isPlayingMantisInspect(player, arm) || !MantisAnimation.rendering(player, arm)) {
                continue;
            }
            ModelPart armPart = (arm == HumanoidArm.LEFT) ? model.leftArm : model.rightArm;
            ModelPart sleevePart = (arm == HumanoidArm.LEFT) ? model.leftSleeve : model.rightSleeve;
            armPart.visible = true;
            sleevePart.visible = true;
            String viewBone = (arm == HumanoidArm.LEFT) ? "mantis_left_view" : "mantis_right_view";
            CyberwareRig.Transform tf = MantisAnimation.transform(player, viewBone);
            MonowireFirstPerson.cameraArm(armPart, tf);
            sleevePart.copyFrom(armPart);
            posedAny = true;
        }
        if (posedAny) {
            ci.cancel();
        }
    }

    @Inject(method = "pose", at = @At("TAIL"))
    private static void chromewarePlus$poseClawsFirstPerson(
            PlayerModel<?> model, AbstractClientPlayer player, CallbackInfo ci
    ) {
        for (HumanoidArm arm : HumanoidArm.values()) {
            if (!CyberClawsAnimation.rendering(player, arm)) {
                continue;
            }
            ModelPart armPart = (arm == HumanoidArm.LEFT) ? model.leftArm : model.rightArm;
            ModelPart sleevePart = (arm == HumanoidArm.LEFT) ? model.leftSleeve : model.rightSleeve;
            armPart.visible = true;
            sleevePart.visible = true;
            CyberClawsAnimation.cameraArm(player, arm, armPart);
            sleevePart.copyFrom(armPart);
        }
    }

    @Inject(method = "hardware", at = @At("TAIL"))
    private static void chromewarePlus$renderFirstPersonClaws(
            AbstractClientPlayer player,
            ResourceLocation skin,
            HumanoidArm arm,
            ModelPart armPart,
            ModelPart sleevePart,
            PoseStack pose,
            MultiBufferSource buffers,
            int packedLight,
            boolean vanillaHand,
            CallbackInfo ci
    ) {
        CyberClawsClientRenderer.renderFullArm(player, skin, arm, armPart, pose, buffers, packedLight, true);
    }
}
