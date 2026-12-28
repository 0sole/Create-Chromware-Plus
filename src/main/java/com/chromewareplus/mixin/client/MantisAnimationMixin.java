package com.chromewareplus.mixin.client;

import com.chromeware.client.mantis.MantisAnimation;
import com.chromeware.mantis.MantisImplant;
import com.chromewareplus.client.ArmInspectClient;
import com.chromewareplus.network.ArmInspectBroadcastPayload;
import com.zigythebird.playeranim.animation.PlayerAnimResources;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.animation.PlayerRawAnimationBuilder;
import com.zigythebird.playeranimcore.animation.RawAnimation;
import com.zigythebird.playeranimcore.animation.layered.IAnimation;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import com.zigythebird.playeranimcore.easing.EasingType;
import com.zigythebird.playeranimcore.enums.PlayState;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hooks custom inspect-key Mantis Blades ping-pong inspect animations
 * ({@code chromeware_plus:mantis_inspect_left} &amp; {@code mantis_inspect_right})
 * directly into Create: Chromeware's native {@link MantisAnimation} controller so all 27
 * mechanical Mantis bones fold and reverse-unfold cleanly in 1st &amp; 3rd person.
 */
@Mixin(value = MantisAnimation.class, remap = false)
public abstract class MantisAnimationMixin extends PlayerAnimationController {

    @Shadow @Final private HumanoidArm side;
    @Shadow private boolean deployed;
    @Shadow private int deployTicks;
    @Shadow private int retractTicks;
    @Shadow private boolean yielding;
    @Shadow private boolean atRest;

    @Unique
    private int chromewarePlus$lastInspectSeq = 0;

    @Unique
    private boolean chromewarePlus$inspecting = false;

    protected MantisAnimationMixin(AbstractClientPlayer player) {
        super(player, (controller, state, setter) -> PlayState.CONTINUE);
    }

    /**
     * Prevents Create: Chromeware 1.5.5's 3rd-person {@code BodyMotion.pose} from flattening
     * the inspecting arm with a zeroed {@code pose_arm}, letting PlayerAnimationLib's
     * {@code left_arm}/{@code right_arm} and 27 Mantis bones animate cleanly in 3rd person.
     */
    @Inject(method = "playing", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$skipBodyMotionDuringMantisInspect(
            AbstractClientPlayer player, HumanoidArm arm, CallbackInfoReturnable<IAnimation> cir
    ) {
        if (player != null && ArmInspectClient.isPlayingMantisInspect(player, arm)) {
            cir.setReturnValue(null);
        }
    }

    @Inject(method = "updateState", at = @At("TAIL"))
    private void chromewarePlus$playMantisInspect(CallbackInfo ci) {
        if (this.player == null) {
            return;
        }
        // Keep ArmFirstPersonMixin tick-locked to MantisAnimation's actual inspect state
        // so there is zero 1-frame flash at start or end of H-inspect!
        if (this.chromewarePlus$inspecting) {
            boolean stillValid = this.deployed
                    && this.retractTicks == 0
                    && this.deployTicks > 0
                    && !this.atRest
                    && MantisImplant.state(this.player, this.side).resting();
            if (!stillValid) {
                this.chromewarePlus$inspecting = false;
                ArmInspectClient.setMantisInspectPoseActive(this.player, this.side, false);
            }
        }

        int nextSeq = ArmInspectClient.pollInspectSeq(
                this.player,
                ArmInspectBroadcastPayload.KIND_MANTIS,
                this.chromewarePlus$lastInspectSeq
        );
        if (nextSeq == this.chromewarePlus$lastInspectSeq) {
            return;
        }
        this.chromewarePlus$lastInspectSeq = nextSeq;

        ResourceLocation clipId = (this.side == HumanoidArm.LEFT)
                ? ArmInspectClient.MANTIS_INSPECT_LEFT_ID
                : ArmInspectClient.MANTIS_INSPECT_RIGHT_ID;
        if (!this.deployed
                || this.retractTicks > 0
                || !MantisImplant.state(this.player, this.side).resting()
                || !PlayerAnimResources.hasAnimation(clipId)) {
            return;
        }

        RawAnimation inspectAnim = PlayerRawAnimationBuilder.begin()
                .thenPlayAndHold(clipId)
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
        this.deployTicks = ArmInspectClient.durationTicks(clipId, ArmInspectClient.MANTIS_INSPECT_TICKS);
        this.yielding = false;
        this.atRest = false;
        this.chromewarePlus$inspecting = true;
        ArmInspectClient.setMantisInspectPoseActive(this.player, this.side, true);
    }
}
