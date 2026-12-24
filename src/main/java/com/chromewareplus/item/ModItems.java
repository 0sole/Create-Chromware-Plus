package com.chromewareplus.item;

import com.chromewareplus.ChromewarePlus;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ChromewarePlus.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ChromewarePlus.MOD_ID);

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

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN_TAB = CREATIVE_TABS.register(
            "main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.chromeware_plus"))
                    .icon(() -> CYBER_CLAWS.get().getDefaultInstance())
                    .displayItems((params, output) -> {
                        output.accept(CYBER_CLAWS.get());
                        output.accept(SMART_LINK.get());
                        output.accept(OVERCLOCK_SHARD.get());
                    })
                    .build()
    );

    private ModItems() {}
}
