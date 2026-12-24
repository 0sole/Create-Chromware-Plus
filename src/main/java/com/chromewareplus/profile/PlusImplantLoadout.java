package com.chromewareplus.profile;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Tracks Create: Chromeware Plus implants installed onto the player's body,
 * integrated into Create: Chromeware's CyberwareCapacity.used(Player) calculation.
 */
public record PlusImplantLoadout(boolean smartLinkInstalled) {
    public static final int SMART_LINK_CAPACITY = 10;

    public static final PlusImplantLoadout EMPTY = new PlusImplantLoadout(false);

    public static final Codec<PlusImplantLoadout> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.fieldOf("smart_link").forGetter(PlusImplantLoadout::smartLinkInstalled)
    ).apply(instance, PlusImplantLoadout::new));

    public int usedCapacity() {
        return smartLinkInstalled ? SMART_LINK_CAPACITY : 0;
    }

    public PlusImplantLoadout withSmartLink(boolean installed) {
        return new PlusImplantLoadout(installed);
    }
}
