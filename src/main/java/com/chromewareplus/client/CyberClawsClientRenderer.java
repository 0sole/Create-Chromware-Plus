package com.chromewareplus.client;

import com.chromewareplus.ChromewarePlus;
import com.chromewareplus.cyberware.CyberClawsImplant;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Textured 3D Cyber Claws renderer mounted directly onto the player's actual arm ModelPart.
 * Matches Create: Chromeware's Gorilla Arms / Mantis Blades visual language:
 * - Andesite-steel riveted forearm cuff + Create brass hydraulic actuator strip
 * - Brushed steel knuckle bridge when installed (retracted or deployed)
 * - Smoothly extending curved razor-chrome predatory claws when deployed with R
 * Renders identically in first-person, third-person (F5), and multiplayer.
 */
public final class CyberClawsClientRenderer {
    public static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(ChromewarePlus.MOD_ID, "textures/entity/cyber_claws.png");

    // Smooth deploy/retract animation progress [0..1] per entity+arm
    private static final Map<String, Float> DEPLOY_ANIM = new ConcurrentHashMap<>();

    // UV tiles in 64x64 atlas (top row, 4 tiles of 16x16 each)
    private static final float U_STEEL_0 = 0.00F, U_STEEL_1 = 0.25F;
    private static final float U_BRASS_0 = 0.25F, U_BRASS_1 = 0.50F;
    private static final float U_KNUCK_0 = 0.50F, U_KNUCK_1 = 0.75F;
    private static final float U_BLADE_0 = 0.75F, U_BLADE_1 = 1.00F;
    private static final float V_0 = 0.00F, V_1 = 0.25F;

    private CyberClawsClientRenderer() {}

    public static void renderOnArm(
            LivingEntity entity,
            HumanoidArm armSide,
            ModelPart armPart,
            PoseStack pose,
            MultiBufferSource buffers,
            int packedLight
    ) {
        if (!CyberClawsImplant.installed(entity, armSide)) {
            return;
        }

        boolean deployed = CyberClawsImplant.deployed(entity, armSide);
        float progress = updateAnim(entity.getUUID(), armSide, deployed);

        boolean slim = entity instanceof AbstractClientPlayer acp
                && acp.getSkin().model() == PlayerSkin.Model.SLIM;

        // Standard Minecraft player arm geometry (in blocks, 1px = 1/16 = 0.0625):
        // Wide arm: X in [-3/16, +1/16] (right) or [-1/16, +3/16] (left), Y in [-2/16, +10/16], Z in [-2/16, +2/16]
        // Slim arm: X width is 3px instead of 4px
        float px = 1.0F / 16.0F;
        float halfW = slim ? (1.5F * px) : (2.0F * px);
        float centerX = (armSide == HumanoidArm.RIGHT)
                ? (slim ? -0.5F * px : -1.0F * px)
                : (slim ? 0.5F * px : 1.0F * px);
        float sideSign = (armSide == HumanoidArm.RIGHT) ? 1.0F : -1.0F;

        pose.pushPose();
        armPart.translateAndRotate(pose);

        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));

        // 1. Dark andesite-steel riveted forearm cuff (sits snugly over lower forearm, Y = 4.2px..9.2px)
        float pad = 0.35F * px;
        drawTexturedBox(pose, vc, packedLight,
                centerX - halfW - pad, 4.4F * px, -2.0F * px - pad,
                centerX + halfW + pad, 9.2F * px, 2.0F * px + pad,
                U_STEEL_0, V_0, U_STEEL_1, V_1);

        // 2. Twin Create-brass hydraulic pistons along the outer/back forearm (signature Gorilla Arms style)
        float pistonOffset = halfW * 0.45F;
        for (int p = -1; p <= 1; p += 2) {
            float cx = centerX + p * pistonOffset;
            drawTexturedBox(pose, vc, packedLight,
                    cx - 0.52F * px, 2.6F * px, 1.85F * px,
                    cx + 0.52F * px, 8.8F * px, 2.65F * px,
                    U_BRASS_0, V_0, U_BRASS_1, V_1);
        }

        // 3. Brushed steel knuckle housing at hand tip (Y = 8.8px..10.4px)
        drawTexturedBox(pose, vc, packedLight,
                centerX - halfW - 0.25F * px, 8.7F * px, -2.15F * px,
                centerX + halfW + 0.25F * px, 10.35F * px, 2.35F * px,
                U_KNUCK_0, V_0, U_KNUCK_1, V_1);

        // 4. Predatory curved razor-chrome claws extending from the fingertips when deployed (R key)
        if (progress > 0.02F) {
            float ext = Mth.clamp(progress, 0.0F, 1.0F);
            // Smooth ease-out curve for crisp deployment feel
            float eased = 1.0F - (1.0F - ext) * (1.0F - ext);

            float[] fingerFracs = {-0.72F, -0.24F, 0.24F, 0.72F};
            float[] bladeScales = {0.88F, 1.08F, 1.02F, 0.84F};

            for (int i = 0; i < 4; i++) {
                float fx = centerX + fingerFracs[i] * halfW;
                float scale = bladeScales[i] * eased;

                pose.pushPose();
                // Anchor at the back-tip of the knuckles (Y = 10.1px, Z = +1.4px)
                pose.translate(fx, 10.1F * px, 1.25F * px);
                // Slight natural splay outward
                pose.mulPose(Axis.ZP.rotationDegrees(fingerFracs[i] * -8.0F));

                // Segment 1: Arched mechanical finger knuckle curving forward-inward
                pose.mulPose(Axis.XP.rotationDegrees(-18.0F * eased));
                float seg1Len = 2.3F * px * scale;
                drawTexturedBox(pose, vc, packedLight,
                        -0.42F * px, 0.0F, -0.45F * px,
                        0.42F * px, seg1Len, 0.45F * px,
                        U_KNUCK_0, V_0, U_KNUCK_1, V_1);

                // Segment 2: Curved razor claw body hooking toward the palm (matching reference arch)
                pose.translate(0.0F, seg1Len - 0.2F * px, 0.0F);
                pose.mulPose(Axis.XP.rotationDegrees(-34.0F * eased));
                float seg2Len = 3.0F * px * scale;
                drawTexturedBox(pose, vc, packedLight,
                        -0.32F * px, 0.0F, -0.50F * px,
                        0.32F * px, seg2Len, 0.35F * px,
                        U_BLADE_0, V_0, U_BLADE_1, V_1);

                // Segment 3: Tapered hooked chrome tip
                pose.translate(0.0F, seg2Len - 0.15F * px, -0.05F * px);
                pose.mulPose(Axis.XP.rotationDegrees(-36.0F * eased));
                float seg3Len = 2.4F * px * scale;
                drawTexturedBox(pose, vc, packedLight,
                        -0.20F * px, 0.0F, -0.32F * px,
                        0.20F * px, seg3Len, 0.20F * px,
                        U_BLADE_0, V_0, U_BLADE_1, V_1);

                pose.popPose();
            }

            // Inner thumb claw curving opposite the fingers
            pose.pushPose();
            pose.translate(centerX - sideSign * (halfW + 0.15F * px), 9.4F * px, -1.1F * px);
            pose.mulPose(Axis.ZP.rotationDegrees(sideSign * 26.0F * eased));
            pose.mulPose(Axis.XP.rotationDegrees(22.0F * eased));
            float tLen1 = 2.2F * px * eased;
            drawTexturedBox(pose, vc, packedLight,
                    -0.34F * px, 0.0F, -0.34F * px,
                    0.34F * px, tLen1, 0.34F * px,
                    U_BLADE_0, V_0, U_BLADE_1, V_1);
            pose.translate(0.0F, tLen1 - 0.15F * px, 0.0F);
            pose.mulPose(Axis.ZP.rotationDegrees(sideSign * 30.0F * eased));
            float tLen2 = 2.0F * px * eased;
            drawTexturedBox(pose, vc, packedLight,
                    -0.20F * px, 0.0F, -0.22F * px,
                    0.20F * px, tLen2, 0.22F * px,
                    U_BLADE_0, V_0, U_BLADE_1, V_1);
            pose.popPose();
        }

        pose.popPose();
    }

    private static float updateAnim(UUID id, HumanoidArm arm, boolean deployed) {
        String key = id.toString() + "_" + arm.name();
        float cur = DEPLOY_ANIM.getOrDefault(key, deployed ? 1.0F : 0.0F);
        float target = deployed ? 1.0F : 0.0F;
        float next = cur + (target - cur) * 0.24F;
        if (Math.abs(target - next) < 0.005F) {
            next = target;
        }
        DEPLOY_ANIM.put(key, next);
        return next;
    }

    private static void drawTexturedBox(
            PoseStack pose, VertexConsumer vc, int light,
            float x0, float y0, float z0, float x1, float y1, float z1,
            float u0, float v0, float u1, float v1
    ) {
        PoseStack.Pose entry = pose.last();
        Matrix4f m = entry.pose();

        // +Y (top / toward tip)
        quad(m, entry, vc, light, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, u0, v0, u1, v1, 0, 1, 0);
        // -Y (bottom / toward shoulder)
        quad(m, entry, vc, light, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, u0, v0, u1, v1, 0, -1, 0);
        // -Z (front / palm side)
        quad(m, entry, vc, light, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, u0, v0, u1, v1, 0, 0, -1);
        // +Z (back of hand)
        quad(m, entry, vc, light, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, u0, v0, u1, v1, 0, 0, 1);
        // -X (left side)
        quad(m, entry, vc, light, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, u0, v0, u1, v1, -1, 0, 0);
        // +X (right side)
        quad(m, entry, vc, light, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, u0, v0, u1, v1, 1, 0, 0);
    }

    private static void quad(
            Matrix4f m, PoseStack.Pose entry, VertexConsumer vc, int light,
            float x0, float y0, float z0, float x1, float y1, float z1,
            float x2, float y2, float z2, float x3, float y3, float z3,
            float u0, float v0, float u1, float v1,
            float nx, float ny, float nz
    ) {
        vc.addVertex(m, x0, y0, z0).setColor(255, 255, 255, 255).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(entry, nx, ny, nz);
        vc.addVertex(m, x1, y1, z1).setColor(255, 255, 255, 255).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(entry, nx, ny, nz);
        vc.addVertex(m, x2, y2, z2).setColor(255, 255, 255, 255).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(entry, nx, ny, nz);
        vc.addVertex(m, x3, y3, z3).setColor(255, 255, 255, 255).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(entry, nx, ny, nz);
    }
}
