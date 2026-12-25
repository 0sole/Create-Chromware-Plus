package com.chromewareplus.mixin.client;

import com.chromeware.client.cyberware.CyberwareRig;
import com.chromeware.client.cyberware.GorillaAnimation;
import com.chromeware.client.monowire.MonowireFirstPerson;
import com.chromewareplus.client.ArmInspectClient;
import com.chromewareplus.network.ArmInspectBroadcastPayload;
import com.zigythebird.playeranim.animation.PlayerAnimResources;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.animation.PlayerRawAnimationBuilder;
import com.zigythebird.playeranimcore.animation.RawAnimation;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import com.zigythebird.playeranimcore.easing.EasingType;
import com.zigythebird.playeranimcore.enums.PlayState;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hooks custom H-key Gorilla Arms inspect animation ({@code chromeware_plus:gorilla_inspect})
 * directly into Create: Chromeware's native {@link GorillaAnimation} controller so both
 * 1st-person ({@code gorilla_camera}) and 3rd-person ({@code left_arm} + mirrored right arm)
 * play smoothly and yield immediately if the player punches, blocks, or retracts.
 */
@Mixin(value = GorillaAnimation.class, remap = false)
public abstract class GorillaAnimationMixin extends PlayerAnimationController {

    @Shadow private boolean deployed;
    @Shadow private boolean charging;
    @Shadow private boolean gripped;
    @Shadow private boolean yielding;
    @Shadow private boolean atRest;
    @Shadow private int transitionTicks;
    @Shadow private int retractTicks;

    @Shadow
    private static GorillaAnimation controller(AbstractClientPlayer player, HumanoidArm arm) {
        return null;
    }

    @Unique
    private int chromewarePlus$lastInspectSeq = 0;

    protected GorillaAnimationMixin(AbstractClientPlayer player) {
        super(player, (controller, state, setter) -> PlayState.CONTINUE);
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
        int nextSeq = ArmInspectClient.pollInspectSeq(
                this.player,
                ArmInspectBroadcastPayload.KIND_GORILLA,
                this.chromewarePlus$lastInspectSeq
        );
        if (nextSeq == this.chromewarePlus$lastInspectSeq) {
            return;
        }
        this.chromewarePlus$lastInspectSeq = nextSeq;

        if (!this.deployed
                || this.charging
                || this.gripped
                || this.retractTicks > 0
                || !PlayerAnimResources.hasAnimation(ArmInspectClient.GORILLA_INSPECT_ID)) {
            return;
        }

        RawAnimation inspectAnim = PlayerRawAnimationBuilder.begin()
                .thenPlayAndHold(ArmInspectClient.GORILLA_INSPECT_ID)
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
                ArmInspectClient.GORILLA_INSPECT_ID, ArmInspectClient.GORILLA_INSPECT_TICKS
        );
        this.yielding = false;
        this.atRest = false;
    }
}
