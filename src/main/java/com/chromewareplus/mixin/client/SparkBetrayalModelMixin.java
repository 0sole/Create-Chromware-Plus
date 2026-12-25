package com.chromewareplus.mixin.client;

import com.chromewareplus.client.SparkClientHandler;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client-only 3D pose manipulation for the "Betrayal Spark" hallucination.
 * Makes an innocent nearby player/humanoid visually lock their head and raise both arms
 * in a two-handed aiming stance toward the affected player (or their tamed pet).
 */
@Mixin(HumanoidModel.class)
public abstract class SparkBetrayalModelMixin<T extends LivingEntity> {

    @Shadow
    @Final
    public ModelPart head;

    @Shadow
    @Final
    public ModelPart hat;

    @Shadow
    @Final
    public ModelPart rightArm;

    @Shadow
    @Final
    public ModelPart leftArm;

    @Inject(
            method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",
            at = @At("TAIL")
    )
    private void chromewarePlus$applyBetrayalAim(
            T entity,
            float limbSwing,
            float limbSwingAmount,
            float ageInTicks,
            float netHeadYaw,
            float headPitch,
            CallbackInfo ci
    ) {
        if (!SparkClientHandler.isBetrayalSubject(entity)) {
            return;
        }
        Entity target = SparkClientHandler.betrayalAimTarget();
        if (target == null || target == entity) {
            return;
        }

        Vec3 diff = target.getEyePosition().subtract(entity.getEyePosition());
        double horiz = Math.sqrt(diff.x * diff.x + diff.z * diff.z);
        if (horiz < 1.0E-4D && Math.abs(diff.y) < 1.0E-4D) {
            return;
        }

        float worldYawDeg = (float) (Mth.atan2(diff.z, diff.x) * (180.0D / Math.PI)) - 90.0F;
        float relYawRad = Mth.wrapDegrees(worldYawDeg - entity.yBodyRot) * Mth.DEG_TO_RAD;
        float pitchRad = (float) (-Mth.atan2(diff.y, Math.max(1.0E-4D, horiz)));

        float clampedYaw = Mth.clamp(relYawRad, -1.25F, 1.25F);
        float clampedPitch = Mth.clamp(pitchRad, -0.95F, 0.95F);

        this.head.yRot = clampedYaw;
        this.head.xRot = clampedPitch;
        this.hat.yRot = clampedYaw;
        this.hat.xRot = clampedPitch;

        boolean rightMain = entity.getMainArm() == HumanoidArm.RIGHT;
        if (rightMain) {
            this.rightArm.yRot = -0.10F + clampedYaw;
            this.leftArm.yRot = 0.52F + clampedYaw;
            this.rightArm.xRot = -((float) Math.PI / 2.0F) + clampedPitch;
            this.leftArm.xRot = -1.36F + clampedPitch;
        } else {
            this.leftArm.yRot = 0.10F + clampedYaw;
            this.rightArm.yRot = -0.52F + clampedYaw;
            this.leftArm.xRot = -((float) Math.PI / 2.0F) + clampedPitch;
            this.rightArm.xRot = -1.36F + clampedPitch;
        }
        this.rightArm.zRot = 0.0F;
        this.leftArm.zRot = 0.0F;
    }
}
