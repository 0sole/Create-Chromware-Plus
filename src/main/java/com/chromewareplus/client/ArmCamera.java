package com.chromewareplus.client;

import com.chromeware.client.cyberware.CyberwareRig;
import com.chromeware.client.monowire.MonowireFirstPerson;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Vector3f;

/** Places the first-person arm where a clip's camera bone says, including any running fade and mirroring. */
public final class ArmCamera {
    private static final float PIXEL = 1.0F / 16.0F;

    private ArmCamera() {}

    public static void place(PlayerAnimationController clip, String cameraBone, ModelPart armPart) {
        // Not get3DTransformRaw: it skips the modifiers, so the arm would jump whenever the clip changes
        PlayerAnimBone view = clip.get3DTransform(new PlayerAnimBone(cameraBone));
        Vector3f offset = new Vector3f(view.positionX, -view.positionY, view.positionZ).mul(PIXEL);
        Vector3f turn = new Vector3f(view.rotX, view.rotY, view.rotZ);
        MonowireFirstPerson.cameraArm(armPart, new CyberwareRig.Transform(offset, turn, new Vector3f(1.0F)));
    }
}
