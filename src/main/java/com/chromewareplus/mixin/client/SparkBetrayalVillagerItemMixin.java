package com.chromewareplus.mixin.client;

import com.chromewareplus.client.BetrayalScene;
import com.chromewareplus.client.SparkClientHandler;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.CrossedArmsItemLayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.AbstractVillager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Villagers fold their arms and have no {@code ItemInHandLayer}, so during the "Betrayal Spark" this layer draws
 * two free arms aiming the weapon instead of the folded-arms item. Client-only, the villager holds nothing.
 */
@Mixin(CrossedArmsItemLayer.class)
public abstract class SparkBetrayalVillagerItemMixin {

    @Inject(
            method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void chromewarePlus$aimBetrayalWeapon(
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            LivingEntity entity,
            float limbSwing,
            float limbSwingAmount,
            float partialTicks,
            float ageInTicks,
            float netHeadYaw,
            float headPitch,
            CallbackInfo ci
    ) {
        if (entity instanceof AbstractVillager && SparkClientHandler.isBetrayalSubject(entity)) {
            BetrayalScene.renderVillagerArms(entity, poseStack, buffer, packedLight, partialTicks);
            ci.cancel();
        }
    }
}
