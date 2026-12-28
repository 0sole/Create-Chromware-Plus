package com.chromewareplus.mixin.client;

import com.chromeware.client.cyberware.CyberwareRig;
import com.chromeware.client.cyberware.GorillaAnimation;
import com.chromeware.client.monowire.MonowireFirstPerson;
import com.chromewareplus.ChromewarePlus;
import com.chromewareplus.client.ArmInspectClient;
import com.chromewareplus.client.CyberClawsAnimation;
import com.chromewareplus.network.ArmInspectBroadcastPayload;
import com.zigythebird.playeranim.animation.PlayerAnimResources;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.animation.PlayerRawAnimationBuilder;
import com.zigythebird.playeranimcore.animation.RawAnimation;
import com.zigythebird.playeranimcore.animation.layered.IAnimation;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import com.zigythebird.playeranimcore.easing.EasingType;
import com.zigythebird.playeranimcore.enums.PlayState;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hooks custom inspect-key Gorilla Arms inspect animation ({@code chromeware_plus:gorilla_inspect})
 * directly into Create: Chromeware's native {@link GorillaAnimation} controller so both
 * 1st-person ({@code gorilla_camera}) and 3rd-person ({@code left_arm} + mirrored right arm)
 * play smoothly and yield immediately if the player punches, blocks, or retracts.
 */
@Mixin(value = GorillaAnimation.class, remap = false)
public abstract class GorillaAnimationMixin extends PlayerAnimationController {

    @Shadow @Final private HumanoidArm side;
    @Shadow private boolean deployed;
    @Shadow private boolean bare;
    @Shadow private boolean charging;
    @Shadow private boolean gripped;
    @Shadow private boolean yielding;
    @Shadow private boolean atRest;
    @Shadow private int transitionTicks;
    @Shadow private int retractTicks;
    @Shadow private int throwTicks;
    @Shadow private int sequence;

    @Shadow
    private static GorillaAnimation controller(AbstractClientPlayer player, HumanoidArm arm) {
        return null;
    }

    @Unique
    private int chromewarePlus$lastInspectSeq = 0;

    @Unique
    private boolean chromewarePlus$inspecting = false;

    @Unique
    private int chromewarePlus$inspectStartSeq = 0;

    protected GorillaAnimationMixin(AbstractClientPlayer player) {
        super(player, (controller, state, setter) -> PlayState.CONTINUE);
    }

    /**
     * Redirects every Gorilla Arms animation clip lookup ({@code gorilla_deploy}, {@code gorilla_guard},
     * {@code gorilla_jab}, {@code gorilla_hook}, {@code gorilla_uppercut}, {@code gorilla_yield},
     * {@code gorilla_charge}, {@code gorilla_charged}, {@code gorilla_smash}, etc.) to our custom
     * {@code chromeware_plus} suite whenever present — 100% immune to resource-pack load order!
     * Skips the layer factory IDs ({@code gorilla_arms}, {@code gorilla_arms_right}).
     */
    @Inject(method = "id", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$redirectGorillaClips(
            String name, CallbackInfoReturnable<ResourceLocation> cir
    ) {
        if (name == null || "gorilla_arms".equals(name) || "gorilla_arms_right".equals(name)) {
            return;
        }
        ResourceLocation custom = ResourceLocation.fromNamespaceAndPath(ChromewarePlus.MOD_ID, name);
        if (PlayerAnimResources.hasAnimation(custom)) {
            cir.setReturnValue(custom);
        }
    }

    /**
     * Prevents Create: Chromeware 1.5.5's 3rd-person {@code BodyMotion.pose} from overwriting
     * the inspecting arm with a zeroed {@code pose_arm}, letting PlayerAnimationLib's
     * {@code left_arm}/{@code right_arm} inspect pose play cleanly in 3rd person.
     */
    @Inject(method = "playing", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$skipBodyMotionDuringGorillaInspect(
            AbstractClientPlayer player, HumanoidArm arm, CallbackInfoReturnable<IAnimation> cir
    ) {
        if (player != null && ArmInspectClient.isPlayingGorillaInspect(player, arm)) {
            cir.setReturnValue(null);
        }
    }

    /**
     * {@code BodyMotion.pose} is the only caller of {@code playing} and asks Gorilla Arms first for each arm.
     * An arm carries one implant, so handing it the Cyber Claws clip here gives claws the same full-body 3rd-person motion.
     */
    @Inject(method = "playing", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$poseBodyWithClaws(
            AbstractClientPlayer player, HumanoidArm arm, CallbackInfoReturnable<IAnimation> cir
    ) {
        IAnimation claws = player != null ? CyberClawsAnimation.playing(player, arm) : null;
        if (claws != null) {
            cir.setReturnValue(claws);
        }
    }

    /**
     * Routes 1st-person {@code gorilla_camera} reads through {@code get3DTransform} (instead of
     * {@code get3DTransformRaw}) so Gorilla Arms fade modifiers apply smoothly in 1st person as well,
     * eliminating 1-frame camera teleports between deploy, guard, punch, inspect, and retract clips.
     */
    @Inject(method = "cameraArm", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$smoothGorillaCameraArm(
            AbstractClientPlayer player, HumanoidArm arm, ModelPart armPart, CallbackInfo ci
    ) {
        GorillaAnimation ctrl = controller(player, arm);
        if (ctrl == null || !ctrl.isActive()) {
            ci.cancel();
            return;
        }
        PlayerAnimBone bone = ctrl.get3DTransform(new PlayerAnimBone("gorilla_camera"));
        CyberwareRig.Transform transform = new CyberwareRig.Transform(
                new Vector3f(bone.positionX / 16.0F, -bone.positionY / 16.0F, bone.positionZ / 16.0F),
                new Vector3f(bone.rotX, bone.rotY, bone.rotZ),
                new Vector3f(1.0F)
        );
        MonowireFirstPerson.cameraArm(armPart, transform);
        ci.cancel();
    }

    @Inject(method = "updateState", at = @At("TAIL"))
    private void chromewarePlus$playGorillaInspect(CallbackInfo ci) {
        if (this.player == null) {
            return;
        }
        if (this.chromewarePlus$inspecting) {
            boolean stillValid = this.deployed
                    && !this.bare
                    && !this.charging
                    && !this.gripped
                    && this.retractTicks == 0
                    && this.throwTicks == 0
                    && this.transitionTicks > 0
                    && !this.atRest
                    && this.sequence == this.chromewarePlus$inspectStartSeq;
            if (!stillValid) {
                this.chromewarePlus$inspecting = false;
                ArmInspectClient.setGorillaInspectPoseActive(this.player, this.side, false);
            }
        }

        int nextSeq = ArmInspectClient.pollInspectSeq(
                this.player,
                ArmInspectBroadcastPayload.KIND_GORILLA,
                this.chromewarePlus$lastInspectSeq
        );
        if (nextSeq == this.chromewarePlus$lastInspectSeq) {
            return;
        }
        this.chromewarePlus$lastInspectSeq = nextSeq;

        ResourceLocation inspectId = (this.side == HumanoidArm.RIGHT
                && PlayerAnimResources.hasAnimation(ArmInspectClient.GORILLA_INSPECT_RIGHT_ID))
                ? ArmInspectClient.GORILLA_INSPECT_RIGHT_ID
                : ArmInspectClient.GORILLA_INSPECT_ID;

        if (!this.deployed
                || this.bare
                || this.charging
                || this.gripped
                || this.retractTicks > 0
                || this.throwTicks > 0
                || !PlayerAnimResources.hasAnimation(inspectId)) {
            return;
        }

        RawAnimation inspectAnim = PlayerRawAnimationBuilder.begin()
                .thenPlayAndHold(inspectId)
                .build();
        if (this.isActive()) {
            this.replaceAnimationWithFade(
                    AbstractFadeModifier.standardFadeIn(3, EasingType.EASE_IN_OUT_SINE),
                    inspectAnim,
                    false
            );
        } else {
            this.triggerAnimation(inspectAnim);
        }
        this.transitionTicks = ArmInspectClient.durationTicks(
                inspectId, ArmInspectClient.GORILLA_INSPECT_TICKS
        );
        this.yielding = false;
        this.atRest = false;
        this.chromewarePlus$inspecting = true;
        this.chromewarePlus$inspectStartSeq = this.sequence;
        ArmInspectClient.setGorillaInspectPoseActive(this.player, this.side, true);
    }
}
