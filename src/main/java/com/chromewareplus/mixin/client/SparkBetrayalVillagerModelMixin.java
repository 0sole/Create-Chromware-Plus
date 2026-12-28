package com.chromewareplus.mixin.client;

import com.chromewareplus.client.SparkClientHandler;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Locks a villager's head onto the "Betrayal Spark" target, matching {@link SparkBetrayalModelMixin} for humanoids,
 * and hides the folded arms while {@link SparkBetrayalVillagerItemMixin} draws two free ones.
 */
@Mixin(VillagerModel.class)
public abstract class SparkBetrayalVillagerModelMixin {

    @Shadow
    @Final
    private ModelPart head;

    @Shadow
    @Final
    private ModelPart root;

    /** The model is shared by all villagers, so the arms must come back for the next one drawn. */
    @Unique
    private boolean chromewarePlus$armsHidden;

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V", at = @At("TAIL"))
    private void chromewarePlus$stareAtTarget(
            Entity entity,
            float limbSwing,
            float limbSwingAmount,
            float ageInTicks,
            float netHeadYaw,
            float headPitch,
            CallbackInfo ci
    ) {
        boolean subject = entity instanceof LivingEntity && SparkClientHandler.isBetrayalSubject(entity);
        if (subject != this.chromewarePlus$armsHidden && this.root.hasChild("arms")) {
            this.root.getChild("arms").visible = !subject;
            this.chromewarePlus$armsHidden = subject;
        }
        if (!subject) {
            return;
        }
        float[] angles = SparkClientHandler.betrayalHeadAngles((LivingEntity) entity);
        if (angles != null) {
            this.head.yRot = angles[0];
            this.head.xRot = angles[1];
            this.head.zRot = 0.0F;
        }
    }
}
