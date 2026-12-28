package com.chromewareplus.item;

import com.chromeware.ChromewareTabs;
import com.chromeware.augment.AugmentItem;
import com.chromewareplus.ChromewarePlus;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ChromewarePlus.MOD_ID);

    // Stacks to 2 (matching Create: Chromeware's Gorilla Arms, Mantis Blades, Monowire & PLS!)
    public static final DeferredItem<CyberClawsItem> CYBER_CLAWS = ITEMS.register(
            "cyber_claws",
            () -> new CyberClawsItem(new Item.Properties().stacksTo(2))
    );

    // Native Create: Chromeware Augment for Cyber Claws (fits on Augment Table, auto-decorated by AugmentIcons!)
    public static final DeferredItem<AugmentItem> CLAWS_BLOODLUST = ITEMS.register(
            "claws_bloodlust",
            () -> new AugmentItem(CYBER_CLAWS)
    );

    public static final DeferredItem<AugmentItem> CLAWS_ARMOR_RIPPER = ITEMS.register(
            "claws_armor_ripper",
            () -> new AugmentItem(CYBER_CLAWS)
    );

    public static final DeferredItem<AugmentItem> CLAWS_BIO_SIPHON = ITEMS.register(
            "claws_bio_siphon",
            () -> new AugmentItem(CYBER_CLAWS)
    );

    public static final DeferredItem<SmartLinkItem> SMART_LINK = ITEMS.register(
            "smart_link",
            () -> new SmartLinkItem(new Item.Properties().stacksTo(1))
    );

    private ModItems() {}

    /**
     * Injects all Plus items directly into Create: Chromeware's native creative tabs
     * so they blend seamlessly without adding a separate tab.
     */
    public static void onBuildCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(ChromewareTabs.IMPLANTS.getKey())) {
            event.accept(CYBER_CLAWS.get());
            event.accept(SMART_LINK.get());
        } else if (event.getTabKey().equals(ChromewareTabs.AUGMENTS.getKey())) {
            event.accept(CLAWS_BLOODLUST.get());
            event.accept(CLAWS_ARMOR_RIPPER.get());
            event.accept(CLAWS_BIO_SIPHON.get());
        }
    }
}
