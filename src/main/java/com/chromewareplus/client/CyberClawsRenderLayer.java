package com.chromewareplus.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;

/**
 * Third-person (F5, Multiplayer, and CyberwareScreen preview) render layer matching
 * Create: Chromeware's {@code GorillaArmRenderer.Layer}.
 */
public final class CyberClawsRenderLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {

    public CyberClawsRenderLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> renderer) {
        super(renderer);
    }

    @Override
    public void render(
            PoseStack pose,
            MultiBufferSource buffers,
            int packedLight,
            AbstractClientPlayer player,
            float limbSwing,
            float limbSwingAmount,
            float partialTick,
            float ageInTicks,
            float netHeadYaw,
            float headPitch
    ) {
        if (player.isInvisible()) {
            return;
        }
        ResourceLocation skin = player.getSkin().texture();
        PlayerModel<AbstractClientPlayer> model = getParentModel();
        CyberClawsClientRenderer.renderFullArm(player, skin, HumanoidArm.LEFT, model.leftArm, pose, buffers, packedLight, false);
        CyberClawsClientRenderer.renderFullArm(player, skin, HumanoidArm.RIGHT, model.rightArm, pose, buffers, packedLight, false);
    }
}
