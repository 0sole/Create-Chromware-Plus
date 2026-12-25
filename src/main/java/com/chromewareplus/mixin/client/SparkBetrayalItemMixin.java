package com.chromewareplus.mixin.client;

import com.chromewareplus.client.SparkClientHandler;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client-only held-item swap during the "Betrayal Spark" hallucination.
 * Renders a loaded crossbow (or gun from the subject's hotbar) in an innocent player's
 * main hand on the hallucinating client ONLY, even if their real hands are empty or holding tools.
 */
@Mixin(ItemInHandLayer.class)
public abstract class SparkBetrayalItemMixin<T extends LivingEntity> {

    @Shadow
    protected abstract void renderArmWithItem(
            LivingEntity entity,
            ItemStack stack,
            ItemDisplayContext displayContext,
            HumanoidArm arm,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight
    );

    @Inject(
            method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void chromewarePlus$renderBetrayalWeapon(
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            T entity,
            float limbSwing,
            float limbSwingAmount,
            float partialTicks,
            float ageInTicks,
            float netHeadYaw,
            float headPitch,
            CallbackInfo ci
    ) {
        if (!SparkClientHandler.isBetrayalSubject(entity)) {
            return;
        }
        ItemStack weapon = SparkClientHandler.betrayalWeaponStack(entity);
        if (weapon.isEmpty()) {
            return;
        }

        boolean rightMain = entity.getMainArm() == HumanoidArm.RIGHT;
        ItemDisplayContext ctx = rightMain
                ? ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                : ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
        HumanoidArm arm = rightMain ? HumanoidArm.RIGHT : HumanoidArm.LEFT;

        poseStack.pushPose();
        try {
            if (entity.isBaby()) {
                poseStack.translate(0.0F, 0.75F, 0.0F);
                poseStack.scale(0.5F, 0.5F, 0.5F);
            }
            this.renderArmWithItem(entity, weapon, ctx, arm, poseStack, buffer, packedLight);
        } finally {
            poseStack.popPose();
        }
        ci.cancel();
    }
}
