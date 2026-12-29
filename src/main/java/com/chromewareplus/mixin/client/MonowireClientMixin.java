package com.chromewareplus.mixin.client;

import com.chromeware.client.monowire.MonowireClient;
import com.chromewareplus.client.ArmInspectClient;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Shapes the wire between the hands into a heart during the Monowire inspect. Chromeware still draws and tints it. */
@Mixin(value = MonowireClient.class, remap = false)
public abstract class MonowireClientMixin {
    private static final String HELD = "Lcom/chromeware/client/monowire/MonowireClient$MonowireRenderCurve;"
            + "held(Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;)[Lnet/minecraft/world/phys/Vec3;";

    /** Both the wire held by a free hand and the one between two Monowire arms. */
    @Redirect(method = "drawPlayer", at = @At(value = "INVOKE", target = HELD), require = 2)
    private static Vec3[] chromewarePlus$drawHeart(
            Vec3 root, Vec3 grip, Vec3 down,
            LivingEntity entity, PoseStack pose, Camera camera, float partialTick, MultiBufferSource buffers
    ) {
        return ArmInspectClient.monowireHeart(entity, MonowireClient.MonowireRenderCurve.held(root, grip, down), down, partialTick);
    }

    /** Afterimages copy the wire from here. */
    @Redirect(method = "currentWire", at = @At(value = "INVOKE", target = HELD))
    private static Vec3[] chromewarePlus$copyHeart(
            Vec3 root, Vec3 grip, Vec3 down, AbstractClientPlayer player, HumanoidArm arm, float partialTick
    ) {
        return ArmInspectClient.monowireHeart(player, MonowireClient.MonowireRenderCurve.held(root, grip, down), down, partialTick);
    }
}
