package com.chromewareplus.cyberware;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.VarInt;
import net.minecraft.network.VarLong;
import net.minecraft.world.entity.HumanoidArm;

/**
 * Tracks left/right deployed state, per-arm slash cooldown timestamps, synced slash sequence counters,
 * and hold-to-charge state (used by {@code CyberClawsAnimation}, {@code ArmInput}, and {@code ArmRechargeHud}).
 */
public record CyberClawsState(
        boolean leftDeployed,
        boolean rightDeployed,
        long leftReadyTick,
        long rightReadyTick,
        int leftSequence,
        int rightSequence,
        boolean leftCharging,
        boolean rightCharging,
        long leftChargeStartTick,
        long rightChargeStartTick,
        boolean leftLastHeavy,
        boolean rightLastHeavy
) {
    public static final CyberClawsState EMPTY = new CyberClawsState(
            false, false, 0L, 0L, 0, 0, false, false, 0L, 0L, false, false
    );

    public static final Codec<CyberClawsState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.fieldOf("left_deployed").forGetter(CyberClawsState::leftDeployed),
            Codec.BOOL.fieldOf("right_deployed").forGetter(CyberClawsState::rightDeployed),
            Codec.LONG.fieldOf("left_ready").forGetter(CyberClawsState::leftReadyTick),
            Codec.LONG.fieldOf("right_ready").forGetter(CyberClawsState::rightReadyTick),
            Codec.INT.optionalFieldOf("left_seq", 0).forGetter(CyberClawsState::leftSequence),
            Codec.INT.optionalFieldOf("right_seq", 0).forGetter(CyberClawsState::rightSequence),
            Codec.BOOL.optionalFieldOf("left_charging", false).forGetter(CyberClawsState::leftCharging),
            Codec.BOOL.optionalFieldOf("right_charging", false).forGetter(CyberClawsState::rightCharging),
            Codec.LONG.optionalFieldOf("left_charge_start", 0L).forGetter(CyberClawsState::leftChargeStartTick),
            Codec.LONG.optionalFieldOf("right_charge_start", 0L).forGetter(CyberClawsState::rightChargeStartTick),
            Codec.BOOL.optionalFieldOf("left_heavy", false).forGetter(CyberClawsState::leftLastHeavy),
            Codec.BOOL.optionalFieldOf("right_heavy", false).forGetter(CyberClawsState::rightLastHeavy)
    ).apply(instance, CyberClawsState::new));

    public static final StreamCodec<ByteBuf, CyberClawsState> STREAM_CODEC = StreamCodec.of(
            (buf, s) -> {
                int flags = (s.leftDeployed ? 1 : 0)
                        | (s.rightDeployed ? 2 : 0)
                        | (s.leftCharging ? 4 : 0)
                        | (s.rightCharging ? 8 : 0)
                        | (s.leftLastHeavy ? 16 : 0)
                        | (s.rightLastHeavy ? 32 : 0);
                buf.writeByte(flags);
                VarLong.write(buf, s.leftReadyTick);
                VarLong.write(buf, s.rightReadyTick);
                VarInt.write(buf, s.leftSequence);
                VarInt.write(buf, s.rightSequence);
                VarLong.write(buf, s.leftChargeStartTick);
                VarLong.write(buf, s.rightChargeStartTick);
            },
            buf -> {
                int flags = buf.readUnsignedByte();
                long lReady = VarLong.read(buf);
                long rReady = VarLong.read(buf);
                int lSeq = VarInt.read(buf);
                int rSeq = VarInt.read(buf);
                long lCharge = VarLong.read(buf);
                long rCharge = VarLong.read(buf);
                return new CyberClawsState(
                        (flags & 1) != 0,
                        (flags & 2) != 0,
                        lReady,
                        rReady,
                        lSeq,
                        rSeq,
                        (flags & 4) != 0,
                        (flags & 8) != 0,
                        lCharge,
                        rCharge,
                        (flags & 16) != 0,
                        (flags & 32) != 0
                );
            }
    );

    public boolean isDeployed(HumanoidArm arm) {
        return arm == HumanoidArm.LEFT ? leftDeployed : rightDeployed;
    }

    public boolean anyDeployed() {
        return leftDeployed || rightDeployed;
    }

    public long readyTick(HumanoidArm arm) {
        return arm == HumanoidArm.LEFT ? leftReadyTick : rightReadyTick;
    }

    public int sequence(HumanoidArm arm) {
        return arm == HumanoidArm.LEFT ? leftSequence : rightSequence;
    }

    public boolean isCharging(HumanoidArm arm) {
        return arm == HumanoidArm.LEFT ? leftCharging : rightCharging;
    }

    public long chargeStartTick(HumanoidArm arm) {
        return arm == HumanoidArm.LEFT ? leftChargeStartTick : rightChargeStartTick;
    }

    public boolean lastHeavy(HumanoidArm arm) {
        return arm == HumanoidArm.LEFT ? leftLastHeavy : rightLastHeavy;
    }

    public CyberClawsState withDeployed(HumanoidArm arm, boolean value) {
        return arm == HumanoidArm.LEFT
                ? new CyberClawsState(value, rightDeployed, leftReadyTick, rightReadyTick, leftSequence, rightSequence,
                value && leftCharging, rightCharging, value ? leftChargeStartTick : 0L, rightChargeStartTick, leftLastHeavy, rightLastHeavy)
                : new CyberClawsState(leftDeployed, value, leftReadyTick, rightReadyTick, leftSequence, rightSequence,
                leftCharging, value && rightCharging, leftChargeStartTick, value ? rightChargeStartTick : 0L, leftLastHeavy, rightLastHeavy);
    }

    public CyberClawsState withBothDeployed(boolean left, boolean right) {
        return new CyberClawsState(left, right, leftReadyTick, rightReadyTick, leftSequence, rightSequence,
                false, false, 0L, 0L, leftLastHeavy, rightLastHeavy);
    }

    public CyberClawsState withRetractAll() {
        return new CyberClawsState(false, false, leftReadyTick, rightReadyTick, leftSequence, rightSequence,
                false, false, 0L, 0L, false, false);
    }

    public CyberClawsState withCharging(HumanoidArm arm, boolean charging, long startTick) {
        return arm == HumanoidArm.LEFT
                ? new CyberClawsState(leftDeployed, rightDeployed, leftReadyTick, rightReadyTick, leftSequence, rightSequence,
                charging, rightCharging, charging ? startTick : 0L, rightChargeStartTick, leftLastHeavy, rightLastHeavy)
                : new CyberClawsState(leftDeployed, rightDeployed, leftReadyTick, rightReadyTick, leftSequence, rightSequence,
                leftCharging, charging, leftChargeStartTick, charging ? startTick : 0L, leftLastHeavy, rightLastHeavy);
    }

    public CyberClawsState withSlash(HumanoidArm arm, long nextReadyTick, boolean heavy) {
        return arm == HumanoidArm.LEFT
                ? new CyberClawsState(leftDeployed, rightDeployed, nextReadyTick, rightReadyTick, leftSequence + 1, rightSequence,
                false, rightCharging, 0L, rightChargeStartTick, heavy, rightLastHeavy)
                : new CyberClawsState(leftDeployed, rightDeployed, leftReadyTick, nextReadyTick, leftSequence, rightSequence + 1,
                leftCharging, false, leftChargeStartTick, 0L, leftLastHeavy, heavy);
    }

    public CyberClawsState withCooldownReset() {
        return new CyberClawsState(leftDeployed, rightDeployed, 0L, 0L, leftSequence, rightSequence,
                leftCharging, rightCharging, leftChargeStartTick, rightChargeStartTick, leftLastHeavy, rightLastHeavy);
    }
}
