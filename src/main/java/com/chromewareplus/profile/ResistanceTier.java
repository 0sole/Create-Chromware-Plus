package com.chromewareplus.profile;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

public enum ResistanceTier implements StringRepresentable {
    UNSTABLE("unstable", 0),
    NORMAL("normal", 1),
    TEMPERED("tempered", 2),
    IRON_WILLED("iron_willed", 3),
    UNYIELDING("unyielding", 4);

    public static final Codec<ResistanceTier> CODEC = StringRepresentable.fromEnum(ResistanceTier::values);

    private final String serializedName;
    private final int rank;

    ResistanceTier(String serializedName, int rank) {
        this.serializedName = serializedName;
        this.rank = rank;
    }

    public int rank() {
        return rank;
    }

    public String translationKey() {
        return "tier.chromeware_plus.resistance." + serializedName;
    }

    @Override
    public String getSerializedName() {
        return serializedName;
    }
}
