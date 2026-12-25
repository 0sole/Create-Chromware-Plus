package com.chromewareplus.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

/**
 * Renders the 3D Create brass-and-steel mechanical Cyber Claws gauntlet when held in hand,
 * dropped on the ground, or displayed in an item frame (matching Create: Chromeware's
 * {@code HardwareItems} + {@code GorillaArmRenderer.item} pipeline while GUI shows the 16×16 icon).
 */
public final class CyberClawsItemRenderer extends BlockEntityWithoutLevelRenderer {
    // Match Create: Chromeware's HardwareItemGeometry 1.0-block normalization so dropped & held
    // Cyber Claws render at full, crisp, readable scale instead of tiny ant-sized drops!
    private static final float TARGET_SIZE = 1.04F;
    private static CyberClawsItemRenderer instance;

    private CyberClawsItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    public static IClientItemExtensions extensions() {
        return new IClientItemExtensions() {
            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (instance == null) {
                    instance = new CyberClawsItemRenderer();
                }
                return instance;
            }
        };
    }

    @Override
    public void renderByItem(
            ItemStack stack,
            ItemDisplayContext displayContext,
            PoseStack pose,
            MultiBufferSource buffers,
            int packedLight,
            int packedOverlay
    ) {
        CyberClawsMesh.ArmVariant variant = CyberClawsMesh.get(false, false);
        if (variant == null) {
            return;
        }
        float[] b = variant.hardwareBounds();
        float span = Math.max(b[3] - b[0], Math.max(b[4] - b[1], b[5] - b[2]));
        if (span <= 1.0E-5F) {
            return;
        }
        float scale = TARGET_SIZE / span;
        float cx = (b[0] + b[3]) * 0.5F;
        float cy = (b[1] + b[4]) * 0.5F;
        float cz = (b[2] + b[5]) * 0.5F;

        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(CyberClawsClientRenderer.HARDWARE_TEXTURE));

        pose.pushPose();
        try {
            pose.translate(0.5F, 0.56F, 0.48F);
            pose.mulPose(Axis.XP.rotationDegrees(180.0F));
            pose.scale(scale, scale, scale);
            pose.translate(-cx, -cy, -cz);

            CyberClawsMesh.emitPass(variant.forearm(), false, false, true, pose, vc, packedLight, packedOverlay);
            CyberClawsMesh.emitPass(variant.hand(), false, false, true, pose, vc, packedLight, packedOverlay);
            CyberClawsMesh.emitPass(variant.deployed(), false, false, true, pose, vc, packedLight, packedOverlay);
        } finally {
            pose.popPose();
        }
    }
}
