package com.chromewareplus.client;

import com.chromeware.client.cyberware.BodyMotion;
import com.chromeware.client.sandevistan.FrozenPlayerAnimation;
import com.chromeware.client.sandevistan.PaceClient;
import com.chromeware.cyberware.ArmHardware;
import com.chromewareplus.ChromewarePlus;
import com.chromewareplus.cyberware.CyberClawsImplant;
import com.chromewareplus.cyberware.CyberClawsState;
import com.chromewareplus.network.ArmInspectBroadcastPayload;
import com.chromewareplus.profile.NeuralProfileAttachments;
import com.zigythebird.playeranim.animation.PlayerAnimResources;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.animation.PlayerRawAnimationBuilder;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranim.api.PlayerAnimationFactory;
import com.zigythebird.playeranimcore.animation.Animation;
import com.zigythebird.playeranimcore.animation.RawAnimation;
import com.zigythebird.playeranimcore.animation.layered.IAnimation;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import com.zigythebird.playeranimcore.animation.layered.modifier.MirrorModifier;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonConfiguration;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import com.zigythebird.playeranimcore.easing.EasingType;
import com.zigythebird.playeranimcore.enums.PlayState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/**
 * PlayerAnimationLib controller for Cyber Claws (modeled on Create: Chromeware's {@code GorillaAnimation}).
 * Drives 1st-person and 3rd-person deploy, low-wide predatory guard, alternating 3-hit slash combos,
 * coiled hold-to-charge windup, heavy Predatory Lunge-Rend release, off-arm yield, and smooth retract —
 * including full Sandevistan time-dilation support via {@code PaceClient}.
 * The clips' {@code pose_*} bones drive the 3rd-person torso, hips and legs through {@code BodyMotion}.
 */
public abstract class CyberClawsAnimation extends PlayerAnimationController {
    private static final ResourceLocation LEFT_ID = id("cyber_claws_left");
    private static final ResourceLocation RIGHT_ID = id("cyber_claws_right");

    private static final String[] SLASHES = {"claws_slash_1", "claws_slash_2", "claws_slash_3"};
    private static final int[] SLASH_TICKS = {11, 11, 11};
    private static final int HEAVY_TICKS = 9;
    private static final int YIELD_TICKS = 11;
    private static final int DEPLOY_TICKS = 25;  // 1.23s custom user deploy clip
    private static final int RETRACT_TICKS = 28; // 1.40s custom user retract clip

    private final HumanoidArm side;
    private final MirrorModifier mirror;
    private boolean deployed;
    private boolean charging;
    private boolean rear;
    private boolean atRest;
    private boolean yielding;
    private boolean inspecting;
    private int inspectStartSeq;
    private int transitionTicks;
    private int retractTicks;
    private int sequence;
    private int otherSeq;
    private int otherStrike;
    private int lastInspectSeq;
    private int lastEntityTick = Integer.MIN_VALUE;

    private CyberClawsAnimation(AbstractClientPlayer player, HumanoidArm side) {
        super(player, (controller, state, setter) -> PlayState.CONTINUE);
        this.side = side;
        // The clips are made for the left arm; playClip switches this off for clips made for the right one
        this.mirror = side == HumanoidArm.RIGHT ? new MirrorModifier() : null;
        if (mirror != null) {
            mirror.enabled = true;
            addModifierLast(mirror);
        }
        showBareArmsInFirstPerson();
    }

    private void showBareArmsInFirstPerson() {
        FirstPersonConfiguration arms = new FirstPersonConfiguration();
        arms.setShowLeftItem(false);
        arms.setShowRightItem(false);
        arms.setShowLeftArm(true);
        arms.setShowRightArm(true);
        setFirstPersonConfiguration(arms);
        setFirstPersonFollowsCamera(false);
        setFirstPersonMode(FirstPersonMode.THIRD_PERSON_MODEL);
    }

    @Override
    public void registerBones() {
        super.registerBones();
        registerPlayerAnimBone("claws_camera");
        registerPlayerAnimBone("claws_morph");
        for (String bone : BodyMotion.BONES) {
            registerPlayerAnimBone(bone);
        }
    }

    public static void registerFactories() {
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(
                LEFT_ID, 1003, Left::new
        );
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(
                RIGHT_ID, 1006, Right::new
        );
    }

    public static void tickAll() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) {
            return;
        }
        for (AbstractClientPlayer player : mc.level.players()) {
            if (!PaceClient.extra() || player == mc.player) {
                update(player);
            }
        }
    }

    public static void update(AbstractClientPlayer player) {
        for (HumanoidArm arm : HumanoidArm.values()) {
            CyberClawsAnimation ctrl = controller(player, arm);
            if (ctrl != null && ctrl.lastEntityTick != player.tickCount) {
                ctrl.lastEntityTick = player.tickCount;
                ctrl.updateState();
            }
        }
    }

    public static boolean rendering(AbstractClientPlayer player) {
        return rendering(player, HumanoidArm.LEFT) || rendering(player, HumanoidArm.RIGHT);
    }

    public static boolean rendering(AbstractClientPlayer player, HumanoidArm arm) {
        CyberClawsAnimation ctrl = controller(player, arm);
        return ctrl != null && ctrl.isActive();
    }

    /** The layer that poses this arm's side of the body in 3rd person, or null when the claws are not deployed. */
    public static IAnimation playing(AbstractClientPlayer player, HumanoidArm arm) {
        IAnimation frozen = FrozenPlayerAnimation.layer(player, arm == HumanoidArm.LEFT ? Left.class : Right.class);
        if (frozen != null) {
            return frozen;
        }
        return rendering(player, arm) ? controller(player, arm) : null;
    }

    public static void cameraArm(AbstractClientPlayer player, HumanoidArm arm, ModelPart armPart) {
        if (rendering(player, arm)) {
            ArmCamera.place(controller(player, arm), "claws_camera", armPart);
        }
    }

    /**
     * Reads optional animation-driven claw extension from a {@code claws_morph} bone (positionY 0..16 -> 0..1).
     * Returns {@link Float#NaN} if the currently playing clip does not animate {@code claws_morph}, letting
     * {@link CyberClawsClientRenderer} fall back to its high-precision morph timer seamlessly.
     */
    public static float animatedMorph(AbstractClientPlayer player, HumanoidArm arm) {
        CyberClawsAnimation ctrl = controller(player, arm);
        if (ctrl == null || !ctrl.isActive()) {
            return Float.NaN;
        }
        Animation current = ctrl.getCurrentAnimationInstance();
        if (current == null || current.getBone("claws_morph") == null) {
            return Float.NaN;
        }
        // Read raw transform directly from the active clip so AbstractFadeModifier never blends
        // claws_morph from 0.0 (unanimated in claws_guard) to 16.0 on fade-in!
        PlayerAnimBone bone = ctrl.get3DTransformRaw(new PlayerAnimBone("claws_morph"));
        return Mth.clamp(bone.positionY / 16.0F, 0.0F, 1.0F);
    }

    private static CyberClawsAnimation controller(AbstractClientPlayer player, HumanoidArm arm) {
        IAnimation layer = PlayerAnimationAccess.getPlayerAnimationLayer(
                player, arm == HumanoidArm.LEFT ? LEFT_ID : RIGHT_ID
        );
        return (layer instanceof CyberClawsAnimation anim) ? anim : null;
    }

    private void updateState() {
        if (transitionTicks > 0) {
            transitionTicks--;
        }
        if (retractTicks > 0) {
            retractTicks--;
        }

        CyberClawsState state = player.getData(NeuralProfileAttachments.CLAWS_STATE);
        int seq = state.sequence(side);
        HumanoidArm opposite = side.getOpposite();
        int oppSeq = state.sequence(opposite);

        boolean functional = CyberClawsImplant.hasHardware(player, side);
        if (!functional) {
            stop();
            deployed = false;
            charging = false;
            if (inspecting) {
                inspecting = false;
                ArmInspectClient.setClawsInspectPoseActive(player, side, false);
            }
            transitionTicks = 0;
            retractTicks = 0;
            sequence = seq;
            otherSeq = oppSeq;
            return;
        }
        if (!PlayerAnimResources.hasAnimation(id("claws_guard"))) {
            return;
        }

        boolean shouldBeRear = (side == player.getMainArm());
        if (rear != shouldBeRear) {
            rear = shouldBeRear;
            atRest = false;
        }

        boolean isDeployed = state.isDeployed(side);
        boolean isCharging = isDeployed && state.isCharging(side);
        boolean otherSlashed = (oppSeq != otherSeq) || ArmHardware.striking(player, opposite);

        if (inspecting && otherSlashed) {
            inspecting = false;
            ArmInspectClient.setClawsInspectPoseActive(player, side, false);
            transitionTicks = 0;
        }

        if (isDeployed != deployed) {
            String clipName = clip(isDeployed ? "claws_deploy" : "claws_retract");
            int dur = clipTicks(clipName, isDeployed ? DEPLOY_TICKS : RETRACT_TICKS);
            playClip(clipName, hold(clipName), 4, EasingType.EASE_IN_OUT_SINE);
            transitionTicks = dur;
            retractTicks = isDeployed ? 0 : dur;
            yielding = false;
            atRest = false;
        } else if (isDeployed && seq != sequence) {
            if (state.lastHeavy(side)) {
                String clipName = clip("claws_heavy");
                playClip(clipName, hold(clipName), 2, EasingType.EASE_OUT_SINE);
                transitionTicks = clipTicks(clipName, HEAVY_TICKS);
            } else {
                int idx = Math.floorMod(seq - 1, SLASHES.length);
                String clipName = clip(SLASHES[idx]);
                playClip(clipName, hold(clipName), 2, EasingType.EASE_OUT_SINE);
                transitionTicks = clipTicks(clipName, SLASH_TICKS[idx]);
            }
            yielding = false;
            atRest = false;
        } else if (isCharging && !charging) {
            String clipName = clip("claws_charge");
            String holdName = clip("claws_charge_hold");
            RawAnimation windUpThenHold = PlayerAnimResources.hasAnimation(id(holdName))
                    ? PlayerRawAnimationBuilder.begin().thenPlay(id(clipName)).thenLoop(id(holdName)).build()
                    : hold(clipName);
            playClip(clipName, windUpThenHold, 3, EasingType.EASE_OUT_SINE);
            transitionTicks = 0;
            yielding = false;
            atRest = false;
        } else if (isCharging) {
            // Hold coiled predator windup while charging
            atRest = false;
        } else if (isDeployed && (transitionTicks == 0 || yielding) && otherSlashed
                && !(oppSeq != otherSeq && state.lastHeavy(opposite)) // the free hand stays in guard during a lunge
                && (!yielding || oppSeq != otherSeq || ArmHardware.strike(player, opposite) != otherStrike)) {
            String clipName = clip("claws_yield");
            playClip(clipName, hold(clipName), 2, EasingType.EASE_OUT_SINE);
            // Claws only report the start of a slash, so the clip has to keep itself running
            transitionTicks = oppSeq != otherSeq ? clipTicks(clipName, YIELD_TICKS) : 0;
            yielding = true;
            atRest = false;
        } else if (isDeployed && transitionTicks == 0 && !otherSlashed && !atRest) {
            String clipName = clip("claws_guard");
            RawAnimation loop = PlayerRawAnimationBuilder.begin()
                    .thenLoop(id(clipName))
                    .build();
            playClip(clipName, loop, 4, EasingType.EASE_IN_OUT_SINE);
            yielding = false;
            atRest = true;
        }

        if (inspecting) {
            boolean stillValid = isDeployed
                    && !isCharging
                    && retractTicks == 0
                    && transitionTicks > 0
                    && !atRest
                    && seq == inspectStartSeq;
            if (!stillValid) {
                inspecting = false;
                ArmInspectClient.setClawsInspectPoseActive(player, side, false);
            }
        }

        // Inspect-key Cyber Claws inspect (grindstone self-sharpen + predatory flex)
        int nextInspect = ArmInspectClient.pollInspectSeq(
                player, ArmInspectBroadcastPayload.KIND_CLAWS, lastInspectSeq
        );
        if (nextInspect != lastInspectSeq) {
            lastInspectSeq = nextInspect;
            String inspectClip = clip("claws_inspect");
            if (isDeployed
                    && !isCharging
                    && retractTicks == 0
                    && transitionTicks == 0
                    && PlayerAnimResources.hasAnimation(id(inspectClip))) {
                playClip(inspectClip, hold(inspectClip), 4, EasingType.EASE_IN_OUT_SINE);
                transitionTicks = clipTicks(inspectClip, ArmInspectClient.CLAWS_INSPECT_TICKS);
                yielding = false;
                atRest = false;
                inspecting = true;
                inspectStartSeq = seq;
                ArmInspectClient.setClawsInspectPoseActive(player, side, true);
            }
        }

        if (!isDeployed && retractTicks == 0) {
            stop();
        }

        deployed = isDeployed;
        charging = isCharging;
        sequence = seq;
        otherSeq = oppSeq;
        otherStrike = ArmHardware.strike(player, opposite);
    }

    private String clip(String base) {
        if (side == HumanoidArm.RIGHT) {
            String rightSpecific = base + "_right";
            if (PlayerAnimResources.hasAnimation(id(rightSpecific))) {
                return rightSpecific;
            }
        }
        String rearName = base + "_rear";
        if (rear && PlayerAnimResources.hasAnimation(id(rearName))) {
            return rearName;
        }
        return base;
    }

    private void playClip(String clipName, RawAnimation animation, int fadeTicks, EasingType easing) {
        boolean mirrorFlipped = false;
        if (mirror != null) {
            Animation targetAnim = PlayerAnimResources.getAnimation(id(clipName));
            boolean explicitRightArmOnly = targetAnim != null
                    && targetAnim.getBone("right_arm") != null
                    && targetAnim.getBone("left_arm") == null;
            boolean wantMirror = !explicitRightArmOnly;
            if (mirror.enabled != wantMirror) {
                mirror.enabled = wantMirror;
                mirrorFlipped = true;
            }
        }
        if (isActive() && !mirrorFlipped && fadeTicks > 0) {
            replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(fadeTicks, easing), animation, false);
        } else {
            triggerAnimation(animation);
        }
    }

    private static int clipTicks(String clipName, int fallbackTicks) {
        Animation anim = PlayerAnimResources.getAnimation(id(clipName));
        if (anim != null && anim.length() > 0.0F) {
            return Math.max(1, Math.round(anim.length()));
        }
        return fallbackTicks;
    }

    private static RawAnimation hold(String name) {
        return PlayerRawAnimationBuilder.begin()
                .thenPlayAndHold(id(name))
                .build();
    }

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(ChromewarePlus.MOD_ID, name);
    }

    // Afterimages look their frozen layers up by class, so each arm needs its own
    private static final class Left extends CyberClawsAnimation {
        private Left(AbstractClientPlayer player) {
            super(player, HumanoidArm.LEFT);
        }
    }

    private static final class Right extends CyberClawsAnimation {
        private Right(AbstractClientPlayer player) {
            super(player, HumanoidArm.RIGHT);
        }
    }
}
