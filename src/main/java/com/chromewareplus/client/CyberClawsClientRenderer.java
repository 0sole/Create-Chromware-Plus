package com.chromewareplus.client;

import com.chromewareplus.cyberware.CyberClawsImplant;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import org.joml.Matrix4f;

/**
 * Renders 3D curved predatory cyber-claws extending from the fingertips in first-person
 * whenever the player has Cyber Claws deployed (toggled via R).
 */
public final class CyberClawsClientRenderer {
    private static final ResourceLocation WHITE_TEX = ResourceLocation.withDefaultNamespace("textures/misc/white.png");

    private CyberClawsClientRenderer() {}

    public static void onRenderHand(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || !event.getItemStack().isEmpty()) {
            return;
        }

        HumanoidArm arm = event.getHand() == InteractionHand.MAIN_HAND
                ? player.getMainArm()
                : player.getMainArm().getOpposite();

        if (!CyberClawsImplant.deployed(player, arm)) {
            return;
        }

        PoseStack pose = event.getPoseStack();
        MultiBufferSource buffers = event.getMultiBufferSource();
        int light = event.getPackedLight();
        float swing = event.getSwingProgress();
        float side = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;

        pose.pushPose();
        // Position arched claw hand in the lower-side first-person combat view
        float swingArc = Mth.sin(Mth.sqrt(swing) * (float) Math.PI);
        float swingPull = Mth.sin(swing * swing * (float) Math.PI);

        pose.translate(
                side * (0.46F - swingArc * 0.24F),
                -0.44F + swingArc * 0.14F,
                -0.68F - swingPull * 0.18F
        );
        pose.mulPose(Axis.YP.rotationDegrees(side * (-18.0F + swingArc * 38.0F)));
        pose.mulPose(Axis.XP.rotationDegrees(-26.0F - swingArc * 42.0F));
        pose.mulPose(Axis.ZP.rotationDegrees(side * (12.0F + swingArc * 22.0F)));

        VertexConsumer vc = buffers.getBuffer(RenderType.entitySolid(WHITE_TEX));

        // Knuckle bridge / cybernetic backplate (Create: Chromeware gunmetal + oxidized copper)
        drawBox(pose, vc, light, -0.095F, -0.025F, -0.08F, 0.095F, 0.028F, 0.06F, 80, 88, 81);
        drawBox(pose, vc, light, -0.082F, 0.015F, -0.06F, 0.082F, 0.036F, 0.04F, 155, 99, 73);

        // 4 arched predatory finger claws curving downward & forward (matching reference silhouette)
        float[] xOffsets = {-0.070F, -0.024F, 0.024F, 0.070F};
        float[] lengths = {0.145F, 0.175F, 0.165F, 0.135F};
        for (int i = 0; i < 4; i++) {
            pose.pushPose();
            pose.translate(xOffsets[i], 0.005F, -0.06F);
            // Slight splay outward like a predatory claw hand
            pose.mulPose(Axis.YP.rotationDegrees((i - 1.5F) * -5.5F));

            // Segment 1: proximal arched cyber-finger (warm muted copper-steel)
            pose.mulPose(Axis.XP.rotationDegrees(-12.0F));
            drawBox(pose, vc, light, -0.013F, -0.013F, -0.09F, 0.013F, 0.013F, 0.0F, 119, 78, 72);

            // Segment 2: curving claw blade (oxidized dark bronze-crimson)
            pose.translate(0.0F, -0.002F, -0.085F);
            pose.mulPose(Axis.XP.rotationDegrees(-28.0F));
            float len = lengths[i];
            drawBox(pose, vc, light, -0.010F, -0.010F, -len * 0.55F, 0.010F, 0.010F, 0.0F, 145, 76, 66);

            // Segment 3: razor-sharp hooked chrome tip
            pose.translate(0.0F, -0.002F, -len * 0.52F);
            pose.mulPose(Axis.XP.rotationDegrees(-32.0F));
            drawBox(pose, vc, light, -0.006F, -0.006F, -len * 0.52F, 0.006F, 0.007F, 0.0F, 210, 212, 192);
            pose.popPose();
        }

        // Thumb claw on inner side
        pose.pushPose();
        pose.translate(-side * 0.095F, -0.030F, -0.02F);
        pose.mulPose(Axis.YP.rotationDegrees(side * 34.0F));
        pose.mulPose(Axis.XP.rotationDegrees(-36.0F));
        drawBox(pose, vc, light, -0.011F, -0.011F, -0.095F, 0.011F, 0.011F, 0.0F, 145, 76, 66);
        pose.translate(0.0F, 0.0F, -0.090F);
        pose.mulPose(Axis.XP.rotationDegrees(-34.0F));
        drawBox(pose, vc, light, -0.006F, -0.006F, -0.075F, 0.006F, 0.006F, 0.0F, 210, 212, 192);
        pose.popPose();

        pose.popPose();
    }

    private static void drawBox(
            PoseStack pose, VertexConsumer vc, int light,
            float x0, float y0, float z0, float x1, float y1, float z1,
            int r, int g, int b
    ) {
        PoseStack.Pose entry = pose.last();
        Matrix4f m = entry.pose();

        // Top (+Y)
        quad(m, entry, vc, light, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0, 1, 0, r, g, b);
        // Bottom (-Y)
        quad(m, entry, vc, light, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0, -1, 0, (int) (r * 0.65F), (int) (g * 0.65F), (int) (b * 0.65F));
        // North (-Z)
        quad(m, entry, vc, light, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0, 0, -1, (int) (r * 0.85F), (int) (g * 0.85F), (int) (b * 0.85F));
        // South (+Z)
        quad(m, entry, vc, light, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0, 0, 1, (int) (r * 0.85F), (int) (g * 0.85F), (int) (b * 0.85F));
        // West (-X)
        quad(m, entry, vc, light, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1, 0, 0, (int) (r * 0.78F), (int) (g * 0.78F), (int) (b * 0.78F));
        // East (+X)
        quad(m, entry, vc, light, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1, 0, 0, (int) (r * 0.92F), (int) (g * 0.92F), (int) (b * 0.92F));
    }

    private static void quad(
            Matrix4f m, PoseStack.Pose entry, VertexConsumer vc, int light,
            float x0, float y0, float z0, float x1, float y1, float z1,
            float x2, float y2, float z2, float x3, float y3, float z3,
            float nx, float ny, float nz, int r, int g, int b
    ) {
        vc.addVertex(m, x0, y0, z0).setColor(r, g, b, 255).setUv(0.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(entry, nx, ny, nz);
        vc.addVertex(m, x1, y1, z1).setColor(r, g, b, 255).setUv(1.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(entry, nx, ny, nz);
        vc.addVertex(m, x2, y2, z2).setColor(r, g, b, 255).setUv(1.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(entry, nx, ny, nz);
        vc.addVertex(m, x3, y3, z3).setColor(r, g, b, 255).setUv(0.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(entry, nx, ny, nz);
    }
}
