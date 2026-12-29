package com.chromewareplus.client;

import com.chromeware.client.body.CyberLimbRenderer;
import com.chromeware.client.cyberware.CyberwareRig;
import com.chromeware.client.cyberware.ImplantTint;
import com.chromeware.client.sandevistan.AfterimagePlayerEntity;
import com.chromeware.client.sandevistan.PaceClient;
import com.chromeware.cyberware.ImplantDisplay;
import com.chromewareplus.ChromewarePlus;
import com.chromewareplus.cyberware.CyberClawsImplant;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Renders the 4-variant elbow-down Create brass/steel mechanical Cyber Claws arm in 1st-person
 * (via Create: Chromeware's {@code ArmFirstPerson.hardware}) and 3rd-person / CyberwareScreen preview
 * (via {@link CyberClawsRenderLayer}).
 * <p>
 * Features:
 * <ul>
 *   <li>Authentic Steve (wide) &amp; Alex (slim) variants with proper left/right skin + jacket {@code sleeve} layers</li>
 *   <li>Automatic Chrome Arm ({@code CyberLimbRenderer.chrome}) upper-arm integration</li>
 *   <li>Smooth real-time hydraulic morphing between relaxed fixed claws and flared combat claws</li>
 *   <li>Strictly sequential single-RenderType passes on {@link MultiBufferSource} (MC 1.21.1 crash-safe)</li>
 * </ul>
 */
public final class CyberClawsClientRenderer {
    public static final ResourceLocation HARDWARE_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(ChromewarePlus.MOD_ID, "textures/entity/cyber_claws.png");

    // Synced with user's custom claws_deploy & claws_retract:
    //   Deploy : the clip's own claws_morph opens the blades; these times only cover the case that it does not play
    //   Retract: 0-200ms open (100%), 200-460ms easeInOut (100% -> 47%), 460-600ms easeOut (47% -> 0%) + piston SFX at 200ms
    private static final float DEPLOY_DELAY_MS = 317.0F;
    private static final float DEPLOY_SNAP_MS = 167.0F;
    private static final float RETRACT_DELAY_MS = 200.0F;
    private static final float RETRACT_MID_MS = 260.0F;  // 0.20s -> 0.46s (1.0 -> 0.47)
    private static final float RETRACT_END_MS = 140.0F;  // 0.46s -> 0.60s (0.47 -> 0.0)
    private static final Map<Long, MorphTracker> MORPH_STATE = new ConcurrentHashMap<>();

    private static final class MorphTracker {
        boolean targetDeployed;
        boolean cueSoundPlayed;
        float elapsedMs;
        float progress;
        long lastNs;

        MorphTracker(boolean deployed, long nowNs) {
            this.targetDeployed = deployed;
            this.cueSoundPlayed = true;
            this.elapsedMs = 10000.0F;
            this.progress = deployed ? 1.0F : 0.0F;
            this.lastNs = nowNs;
        }
    }

    private CyberClawsClientRenderer() {}

    public static void clearMorphCache() {
        MORPH_STATE.clear();
    }

    public static boolean shown(LivingEntity entity, HumanoidArm armSide) {
        // Only render/cut out on player-derived entities (LocalPlayer, RemotePlayer,
        // AfterimagePlayerEntity, BuildDraft/Mannequin) — never cut out forearms on a
        // Faceplate mob disguise proxy where CyberClawsRenderLayer does not run.
        if (!(entity instanceof AbstractClientPlayer)) {
            return false;
        }
        // Query `entity` directly (matching 1.5.5 MantisRenderer.shown & ExtendoRenderer.shown):
        //  - FaceplateClient.dress / EngramLook.dress temporarily swap `chromeware:*` attachments
        //    (ARM_IMPLANT, IMPLANT_DISPLAY, IMPLANT_COLORS, LIMBS, FRAMES) onto `entity` itself,
        //    hiding retracted implants in 3rd-person & on disguised afterimages while keeping them
        //    in 1st-person, CyberwareScreen/Customize preview, and when actively deployed.
        //  - AfterimagePlayerEntity.apply already copies all `chromeware:*` attachments onto the
        //    afterimage entity itself.
        //  - CyberClawsImplant.hasHardware delegates to ArmHardware.fitted, which also enforces
        //    isAlive(), !isSpectator(), and missing BODY/arm/hand checks.
        return CyberClawsImplant.hasHardware(entity, armSide)
                && !ImplantDisplay.hidden(entity, "cyber_claws");
    }

    /**
     * Returns {@code true} when V5 skin-integrated Cyber Claws owns the carved biological arm
     * geometry (so {@code LimbRenderContext} hides vanilla arm/sleeve cleanly without interfering
     * with Chrome Arm overlays, Faceplate disguises, or hidden-implant mode).
     */
    public static boolean replacesVanillaArm(LivingEntity entity, HumanoidArm armSide) {
        return shown(entity, armSide) && !CyberLimbRenderer.chrome(entity, armSide);
    }

    private static long morphKey(LivingEntity entity, HumanoidArm armSide) {
        // Key by object identity hash rather than entity.getId() so Sandevistan afterimages
        // or UI preview dummies that reuse the player's numeric entity ID can NEVER collide!
        return (((long) System.identityHashCode(entity)) << 2) | armSide.ordinal();
    }

    private static float peekMorph(LivingEntity source, HumanoidArm armSide, boolean deployed) {
        if (source instanceof AbstractClientPlayer cp) {
            float animMorph = CyberClawsAnimation.animatedMorph(cp, armSide);
            if (!Float.isNaN(animMorph)) {
                return animMorph;
            }
        }
        MorphTracker tracker = MORPH_STATE.get(morphKey(source, armSide));
        if (tracker != null) {
            return tracker.progress;
        }
        return deployed ? 1.0F : 0.0F;
    }

    private static void playSnap(LivingEntity entity) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && entity == mc.player) {
            mc.level.playLocalSound(
                    entity.getX(), entity.getY(), entity.getZ(),
                    SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 0.48F, 1.95F, false
            );
        }
    }

    /** Keeps the timer in step with the clip, so the claws do not open a second time when the clip ends. */
    private static void followClip(MorphTracker tracker, LivingEntity entity, boolean deployed, float animMorph, long nowNs) {
        if (deployed != tracker.targetDeployed) {
            tracker.targetDeployed = deployed;
            tracker.cueSoundPlayed = false;
        }
        if (deployed && !tracker.cueSoundPlayed && animMorph > 0.05F) {
            tracker.cueSoundPlayed = true;
            playSnap(entity);
        }
        tracker.elapsedMs = 10000.0F;
        tracker.progress = animMorph;
        tracker.lastNs = nowNs;
    }

    private static float sampleMorph(LivingEntity entity, HumanoidArm armSide, boolean deployed) {
        long key = morphKey(entity, armSide);
        long nowNs = System.nanoTime();
        if (entity instanceof AbstractClientPlayer cp) {
            float animMorph = CyberClawsAnimation.animatedMorph(cp, armSide);
            if (!Float.isNaN(animMorph)) {
                followClip(MORPH_STATE.computeIfAbsent(key, k -> new MorphTracker(deployed, nowNs)), entity, deployed, animMorph, nowNs);
                return animMorph;
            }
        }
        if (MORPH_STATE.size() > 256) {
            MORPH_STATE.entrySet().removeIf(e -> (nowNs - e.getValue().lastNs) > 30_000_000_000L);
        }
        MorphTracker tracker = MORPH_STATE.computeIfAbsent(key, k -> new MorphTracker(deployed, nowNs));
        Minecraft mc = Minecraft.getInstance();
        float dt = mc.isPaused()
                ? 0.0F
                : (float) Math.min(80.0D, Math.max(0.0D, (nowNs - tracker.lastNs) / 1_000_000.0D));
        tracker.lastNs = nowNs;
        if (entity == mc.player) {
            dt *= (float) Math.max(1.0D, PaceClient.rate());
        }

        if (deployed != tracker.targetDeployed) {
            tracker.targetDeployed = deployed;
            tracker.elapsedMs = 0.0F;
            tracker.cueSoundPlayed = false;
        } else {
            tracker.elapsedMs = Math.min(10000.0F, tracker.elapsedMs + dt);
        }

        if (deployed) {
            if (tracker.elapsedMs < DEPLOY_DELAY_MS) {
                tracker.progress = 0.0F;
            } else {
                if (!tracker.cueSoundPlayed) {
                    tracker.cueSoundPlayed = true;
                    playSnap(entity);
                }
                float u = Math.min(1.0F, (tracker.elapsedMs - DEPLOY_DELAY_MS) / DEPLOY_SNAP_MS);
                float inv = 1.0F - u;
                tracker.progress = 1.0F - inv * inv * inv; // cubic easeOut
            }
        } else {
            if (tracker.elapsedMs < RETRACT_DELAY_MS) {
                tracker.progress = 1.0F;
            } else if (tracker.elapsedMs < RETRACT_DELAY_MS + RETRACT_MID_MS) {
                if (!tracker.cueSoundPlayed) {
                    tracker.cueSoundPlayed = true;
                    if (mc.level != null && entity == mc.player) {
                        mc.level.playLocalSound(
                                entity.getX(), entity.getY(), entity.getZ(),
                                SoundEvents.PISTON_CONTRACT, SoundSource.PLAYERS, 0.42F, 1.70F, false
                        );
                    }
                }
                float u = (tracker.elapsedMs - RETRACT_DELAY_MS) / RETRACT_MID_MS;
                float e = u < 0.5F ? 4.0F * u * u * u : 1.0F - (float) Math.pow(-2.0F * u + 2.0F, 3.0) * 0.5F;
                tracker.progress = 1.0F + (0.47F - 1.0F) * e;
            } else {
                float u = Math.min(1.0F, (tracker.elapsedMs - RETRACT_DELAY_MS - RETRACT_MID_MS) / RETRACT_END_MS);
                float inv = 1.0F - u;
                float e = 1.0F - inv * inv * inv; // cubic easeOut
                tracker.progress = 0.47F * (1.0F - e);
            }
        }
        return tracker.progress;
    }

    public static boolean renderFullArm(
            LivingEntity entity,
            ResourceLocation skinTex,
            HumanoidArm armSide,
            ModelPart armPart,
            PoseStack pose,
            MultiBufferSource buffers,
            int packedLight,
            boolean firstPerson
    ) {
        if (entity.isInvisible() || entity.isSpectator() || !shown(entity, armSide)) {
            return false;
        }
        boolean left = (armSide == HumanoidArm.LEFT);
        CyberwareRig.Fit fit = CyberwareRig.Fit.of(entity, armSide, armPart);
        CyberClawsMesh.ArmVariant variant = CyberClawsMesh.get(left, fit.slim());
        if (variant == null) {
            return false;
        }

        LivingEntity source = AfterimagePlayerEntity.real(entity);
        boolean isAfterimage = (source != entity);
        boolean deployed = CyberClawsImplant.deployed(source, armSide);
        float morph = isAfterimage
                ? peekMorph(source, armSide, deployed)
                : sampleMorph(source, armSide, deployed);
        int packedOverlay = LivingEntityRenderer.getOverlayCoords(entity, 0.0F);

        pose.pushPose();
        try {
            // Exact alignment matching Create: Chromeware's GorillaGeometry.renderArm placement
            // (unmirrored right-arm local geometry mirrored via scale(-1, 1, 1) on left arm,
            // with dedicated left/slim_left Minecraft skin & sleeve UVs!).
            armPart.translateAndRotate(pose);
            pose.translate(fit.center(), 0.0F, 0.0F);
            if (left) {
                pose.scale(-1.0F, 1.0F, 1.0F);
            }

            // CRITICAL MC 1.21.1 RULE: NEVER hold two VertexConsumers simultaneously!
            // Pass 1: Player skin + sealed outer jacket sleeve (upper arm is rendered natively by
            //         Create: Chromeware's MantisForearmCutout; skipped entirely when Chrome Arm is installed!)
            boolean isChrome = CyberLimbRenderer.chrome(entity, armSide);
            if (!isChrome && skinTex != null) {
                boolean showSleeve = CyberwareRig.sleeved(entity, armSide, skinTex);
                VertexConsumer skinVc = buffers.getBuffer(RenderType.entityCutoutNoCull(skinTex));
                CyberClawsMesh.emitPass(variant.upper(), true, showSleeve, false, pose, skinVc, packedLight, packedOverlay);
                CyberClawsMesh.emitPass(variant.forearm(), true, showSleeve, false, pose, skinVc, packedLight, packedOverlay);
                CyberClawsMesh.emitPass(variant.hand(), true, showSleeve, false, pose, skinVc, packedLight, packedOverlay);
                CyberClawsMesh.emitArticulated(
                        variant, morph, true, showSleeve, false,
                        pose, skinVc, packedLight, packedOverlay
                );
            }

            // Pass 2: Cyberware hardware routed through Create: Chromeware's native ImplantTint
            //         for live Customize screen recoloring (blades / chassis / cables / brass / copper) & Glint!
            VertexConsumer hwVc = ImplantTint.hardware(buffers, entity, armSide, "cyber_claws");
            CyberClawsMesh.emitPass(variant.forearm(), false, false, true, pose, hwVc, packedLight, packedOverlay);
            CyberClawsMesh.emitPass(variant.hand(), false, false, true, pose, hwVc, packedLight, packedOverlay);
            CyberClawsMesh.emitArticulated(
                    variant, morph, false, false, true,
                    pose, hwVc, packedLight, packedOverlay
            );
        } finally {
            pose.popPose();
        }
        return true;
    }
}
