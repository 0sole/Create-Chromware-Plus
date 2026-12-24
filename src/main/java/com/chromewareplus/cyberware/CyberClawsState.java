package com.chromewareplus.cyberware;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.HumanoidArm;

/**
 * Tracks left/right deployed state and per-arm slash cooldown timestamps for Cyber Claws.
 * Synced to clients so HUD/render hooks know when claws are deployed.
 */
public record CyberClawsState(boolean leftDeployed, boolean rightDeployed, long leftReadyTick, long rightReadyTick) {
    public static final CyberClawsState EMPTY = new CyberClawsState(false, false, 0L, 0L);

    public static final Codec<CyberClawsState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.fieldOf("left_deployed").forGetter(CyberClawsState::leftDeployed),
            Codec.BOOL.fieldOf("right_deployed").forGetter(CyberClawsState::rightDeployed),
            Codec.LONG.fieldOf("left_ready").forGetter(CyberClawsState::leftReadyTick),
            Codec.LONG.fieldOf("right_ready").forGetter(CyberClawsState::rightReadyTick)
    ).apply(instance, CyberClawsState::new));

    public static final StreamCodec<ByteBuf, CyberClawsState> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, CyberClawsState::leftDeployed,
            ByteBufCodecs.BOOL, CyberClawsState::rightDeployed,
            ByteBufCodecs.VAR_LONG, CyberClawsState::leftReadyTick,
            ByteBufCodecs.VAR_LONG, CyberClawsState::rightReadyTick,
            CyberClawsState::new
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

    public CyberClawsState withDeployed(HumanoidArm arm, boolean value) {
        return arm == HumanoidArm.LEFT
                ? new CyberClawsState(value, rightDeployed, leftReadyTick, rightReadyTick)
                : new CyberClawsState(leftDeployed, value, leftReadyTick, rightReadyTick);
    }

    public CyberClawsState withReadyTick(HumanoidArm arm, long tick) {
        return arm == HumanoidArm.LEFT
                ? new CyberClawsState(leftDeployed, rightDeployed, tick, rightReadyTick)
                : new CyberClawsState(leftDeployed, rightDeployed, leftReadyTick, tick);
    }
}
