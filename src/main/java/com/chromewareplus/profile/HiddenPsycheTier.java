package com.chromewareplus.profile;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

public enum HiddenPsycheTier implements StringRepresentable {
    FRACTURED_MIND("fractured_mind", 0),
    BALANCED_MIND("balanced_mind", 1),
    STEADY_MIND("steady_mind", 2),
    ABERRANT_CALM("aberrant_calm", 3),
    VOID_ANCHOR("void_anchor", 4);

    public static final Codec<HiddenPsycheTier> CODEC = StringRepresentable.fromEnum(HiddenPsycheTier::values);

    private final String serializedName;
    private final int rank;

    HiddenPsycheTier(String serializedName, int rank) {
        this.serializedName = serializedName;
        this.rank = rank;
    }

    public int rank() {
        return rank;
    }

    public String translationKey() {
        return "tier.chromeware_plus.hidden_psyche." + serializedName;
    }

    @Override
    public String getSerializedName() {
        return serializedName;
    }
}
