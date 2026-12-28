package com.chromewareplus.mixin.client;

import com.chromeware.client.body.LimbRenderContext;
import com.chromewareplus.client.CyberClawsClientRenderer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

/**
 * Integrates V6 hollow-forearm Cyber Claws natively into Create: Chromeware's {@code LimbRenderContext}
 * using the exact same {@code MantisForearmCutout} pipeline as Mantis Blades:
 * <ul>
 *   <li>Keeps the player's 100% REAL vanilla upper arm &amp; upper jacket sleeve ({@code Y = -2..+4px})
 *       rendered natively by Minecraft for zero-seam skin continuity across all skins &amp; slim/wide models</li>
 *   <li>Clips chestplate armor sleeves cleanly at the elbow cut line ({@code UPPER_ARM_ARMOR})</li>
 *   <li>Automatically skips cutout when hidden in Customize, dismembered, or when Chrome Arm is installed</li>
 * </ul>
 */
@Mixin(value = LimbRenderContext.class, remap = false)
public final class LimbRenderContextMixin {
    @Shadow
    @Final
    private static LimbRenderContext.Rule UPPER_ARM_ARMOR;

    @Shadow
    @Final
    private Map<ModelPart, LimbRenderContext.Rule> rules;

    @Shadow
    @Final
    private LivingEntity player;

    @Shadow
    @Final
    @Mutable
    private boolean leftMantis;

    @Shadow
    @Final
    @Mutable
    private boolean rightMantis;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void chromewarePlus$enableForearmCutoutForClaws(
            LivingEntity playerArg,
            boolean inherit,
            MultiBufferSource buffers,
            boolean firstPerson,
            CallbackInfo ci
    ) {
        if (this.player == null) {
            return;
        }
        if (CyberClawsClientRenderer.replacesVanillaArm(this.player, HumanoidArm.LEFT)) {
            this.leftMantis = true;
        }
        if (CyberClawsClientRenderer.replacesVanillaArm(this.player, HumanoidArm.RIGHT)) {
            this.rightMantis = true;
        }
    }

    @Inject(method = "arms", at = @At("TAIL"))
    private void chromewarePlus$clipArmorToUpperArmForClaws(
            ModelPart left, ModelPart right, boolean body, boolean blood, CallbackInfo ci
    ) {
        if (body || this.player == null) {
            return;
        }
        if (CyberClawsClientRenderer.replacesVanillaArm(this.player, HumanoidArm.LEFT)) {
            this.rules.put(left, UPPER_ARM_ARMOR);
        }
        if (CyberClawsClientRenderer.replacesVanillaArm(this.player, HumanoidArm.RIGHT)) {
            this.rules.put(right, UPPER_ARM_ARMOR);
        }
    }
}
