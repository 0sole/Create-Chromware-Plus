package com.chromewareplus.mixin.client;

import com.chromewareplus.client.CyberClawsClientRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Renders 3D Cyber Claws directly onto the player's real first-person arm inside PlayerRenderer.renderHand.
 */
@Mixin(PlayerRenderer.class)
public abstract class PlayerHandClawsMixin {

    @Inject(method = "renderHand", at = @At("TAIL"))
    private void chromewarePlus$renderFirstPersonClaws(
            PoseStack pose,
            MultiBufferSource buffers,
            int packedLight,
            AbstractClientPlayer player,
            ModelPart armPart,
            ModelPart sleevePart,
            CallbackInfo ci
    ) {
        PlayerRenderer self = (PlayerRenderer) (Object) this;
        PlayerModel<AbstractClientPlayer> model = self.getModel();
        HumanoidArm side = (armPart == model.leftArm) ? HumanoidArm.LEFT : HumanoidArm.RIGHT;
        CyberClawsClientRenderer.renderOnArm(player, side, armPart, pose, buffers, packedLight);
    }
}
