package com.chromewareplus.item;

import com.chromeware.ChromewareTabs;
import com.chromewareplus.ChromewarePlus;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ChromewarePlus.MOD_ID);

    public static final DeferredItem<CyberClawsItem> CYBER_CLAWS = ITEMS.register(
            "cyber_claws",
            () -> new CyberClawsItem(new Item.Properties().stacksTo(1))
    );

    public static final DeferredItem<SmartLinkItem> SMART_LINK = ITEMS.register(
            "smart_link",
            () -> new SmartLinkItem(new Item.Properties().stacksTo(1))
    );

    public static final DeferredItem<OverclockShardItem> OVERCLOCK_SHARD = ITEMS.register(
            "overclock_shard",
            () -> new OverclockShardItem(new Item.Properties().stacksTo(1))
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
        } else if (event.getTabKey().equals(ChromewareTabs.NETRUNNING.getKey())) {
            event.accept(OVERCLOCK_SHARD.get());
        }
    }
}
