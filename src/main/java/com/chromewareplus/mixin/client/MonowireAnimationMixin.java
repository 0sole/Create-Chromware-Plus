package com.chromewareplus.mixin.client;

import com.chromeware.client.monowire.MonowireAnimation;
import com.chromeware.monowire.MonowireImplant;
import com.chromeware.monowire.MonowireState;
import com.chromewareplus.client.ArmInspectClient;
import com.chromewareplus.network.ArmInspectBroadcastPayload;
import com.zigythebird.playeranim.animation.PlayerAnimResources;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.animation.PlayerRawAnimationBuilder;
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

/** Plays the Monowire inspect in Chromeware's own controller, which goes back to its idle once the clip has ended. */
@Mixin(value = MonowireAnimation.class, remap = false)
public abstract class MonowireAnimationMixin extends PlayerAnimationController {

    @Shadow @Final private HumanoidArm side;
    @Shadow private boolean deployed;
    @Shadow private boolean held;
    @Shadow private boolean atRest;
    @Shadow private boolean yielding;
    @Shadow private int drawTicks;
    @Shadow private int slashTicks;
    @Shadow private int retractTicks;

    @Unique private int chromewarePlus$lastInspectSeq = 0;
    @Unique private boolean chromewarePlus$inspecting = false;

    protected MonowireAnimationMixin(AbstractClientPlayer player) {
        super(player, (controller, state, setter) -> PlayState.CONTINUE);
    }

    /** Without this the body motion would flatten the arms of the inspect in 3rd person. */
    @Inject(method = "playing", at = @At("HEAD"), cancellable = true)
    private static void chromewarePlus$skipBodyMotionDuringInspect(
            AbstractClientPlayer player, HumanoidArm arm, CallbackInfoReturnable<IAnimation> cir
    ) {
        if (player != null && ArmInspectClient.isPlayingMonowireInspect(player, arm)) {
            cir.setReturnValue(null);
        }
    }

    @Inject(method = "updateState", at = @At("TAIL"))
    private void chromewarePlus$playInspect(CallbackInfo ci) {
        if (this.player == null) {
            return;
        }
        boolean ready = this.deployed && this.drawTicks == 0 && this.slashTicks == 0 && this.retractTicks == 0 && !this.yielding
                && MonowireImplant.state(this.player, this.side).action() == MonowireState.IDLE;
        if (this.chromewarePlus$inspecting && (!ready || this.atRest)) {
            this.chromewarePlus$inspecting = false;
            ArmInspectClient.setMonowireInspectPoseActive(this.player, this.side, false);
        }

        int nextSeq = ArmInspectClient.pollInspectSeq(
                this.player, ArmInspectBroadcastPayload.KIND_MONOWIRE, this.chromewarePlus$lastInspectSeq);
        if (nextSeq == this.chromewarePlus$lastInspectSeq) {
            return;
        }
        this.chromewarePlus$lastInspectSeq = nextSeq;
        // The other hand only takes part while it holds the wire
        ResourceLocation clip = this.held ? ArmInspectClient.MONOWIRE_INSPECT_ID : ArmInspectClient.MONOWIRE_INSPECT_ALONE_ID;
        if (!ready || !PlayerAnimResources.hasAnimation(clip)) {
            return;
        }
        this.replaceAnimationWithFade(
                AbstractFadeModifier.standardFadeIn(3, EasingType.EASE_IN_OUT_SINE),
                PlayerRawAnimationBuilder.begin().thenPlayAndHold(clip).build(),
                false
        );
        this.atRest = false;
        this.chromewarePlus$inspecting = true;
        ArmInspectClient.setMonowireInspectPoseActive(this.player, this.side, true);
    }
}
