package com.chromewareplus.compat;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

/**
 * Soft-dependency bridge for TaCZ and Point Blank gun mods.
 * Never hard-links gun classes so the mod works cleanly whether gun mods are installed or not.
 */
public final class GunCompatBridge {
    private static final String TACZ_MOD_ID = "tacz";
    private static final String POINTBLANK_MOD_ID = "pointblank";

    private GunCompatBridge() {}

    public static boolean isTaczLoaded() {
        return ModList.get().isLoaded(TACZ_MOD_ID);
    }

    public static boolean isPointBlankLoaded() {
        return ModList.get().isLoaded(POINTBLANK_MOD_ID);
    }

    public static boolean isGunStack(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        String ns = id.getNamespace();
        if (TACZ_MOD_ID.equals(ns) && id.getPath().contains("gun")) {
            return true;
        }
        if (POINTBLANK_MOD_ID.equals(ns) && !id.getPath().contains("ammo")) {
            return true;
        }
        return false;
    }

    public static boolean isHoldingSupportedGun(Player player) {
        return isGunStack(player.getMainHandItem()) || isGunStack(player.getOffhandItem());
    }

    public static int findWeaponSlotInHotbar(Player player) {
        for (int i = 0; i < 9; i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (isGunStack(s) || s.getItem() instanceof BowItem || s.getItem() instanceof CrossbowItem) {
                return i;
            }
        }
        for (int i = 0; i < 9; i++) {
            ItemStack s = player.getInventory().getItem(i);
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(s.getItem());
            if (id.getPath().contains("claw") || id.getPath().contains("sword") || id.getPath().contains("blade")) {
                return i;
            }
        }
        return -1;
    }
}
