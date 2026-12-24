package com.chromewareplus.profile;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

public enum CapacityTier implements StringRepresentable {
    FRAGILE("fragile", 0),
    STANDARD("standard", 1),
    RESILIENT("resilient", 2),
    SUPERIOR("superior", 3),
    ANOMALY("anomaly", 4);

    public static final Codec<CapacityTier> CODEC = StringRepresentable.fromEnum(CapacityTier::values);

    private final String serializedName;
    private final int rank;

    CapacityTier(String serializedName, int rank) {
        this.serializedName = serializedName;
        this.rank = rank;
    }

    public int rank() {
        return rank;
    }

    public String translationKey() {
        return "tier.chromeware_plus.capacity." + serializedName;
    }

    @Override
    public String getSerializedName() {
        return serializedName;
    }
}
