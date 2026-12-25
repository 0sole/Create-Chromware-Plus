package com.chromewareplus.compat;

import com.chromeware.compat.guns.GunCyberware;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.fml.ModList;

import java.util.Locale;

/**
 * Soft-dependency bridge for TaCZ, Point Blank, and other gun mods supported by Create: Chromeware.
 * Never hard-links optional gun mod classes so the mod works cleanly whether gun mods are installed or not.
 */
public final class GunCompatBridge {
    private static final String TACZ_MOD_ID = "tacz";
    private static final String POINTBLANK_MOD_ID = "pointblank";

    private static final String[] SHOTGUN_TOKENS = {
            "shotgun", "m870", "r870", "remington", "spas", "aa12", "db_short", "db_long",
            "double_barrel", "doublebarrel", "blunderbuss", "scattergun", "pump_action",
            "mossberg", "m590", "m500", "benelli", "m1014", "m4_super", "saiga", "s12k",
            "ksg", "dp12", "dbs", "super_shorty", "coach_gun", "breacher", "trench_gun",
            "boomstick", "sawed_off", "sawnoff", "ithaca", "striker", "usas", "vepr12",
            "origin12", "w1200", "hs12", "krm", "jackhammer", "buckshot", "12gauge", "12g",
            "12ga", "charlie725", "citoricxs", "olympia", "model680", "jak12"
    };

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
        if (GunCyberware.gun(stack)) {
            return true;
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

    public static boolean isShotgunStack(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        StringBuilder probe = new StringBuilder();
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        probe.append(id.toString().toLowerCase(Locale.ROOT)).append(' ');
        probe.append(stack.getHoverName().getString().toLowerCase(Locale.ROOT)).append(' ');

        // Inspect TaCZ / Point Blank / Scorched custom NBT GunId / GunType tags
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData != null && !customData.isEmpty()) {
            CompoundTag tag = customData.copyTag();
            if (tag.contains("GunId")) {
                probe.append(tag.getString("GunId").toLowerCase(Locale.ROOT)).append(' ');
            }
            if (tag.contains("GunType")) {
                probe.append(tag.getString("GunType").toLowerCase(Locale.ROOT)).append(' ');
            }
            if (tag.contains("type")) {
                probe.append(tag.getString("type").toLowerCase(Locale.ROOT)).append(' ');
            }
            if (tag.contains("ammo_type")) {
                probe.append(tag.getString("ammo_type").toLowerCase(Locale.ROOT)).append(' ');
            }
        }

        String text = probe.toString();
        for (String token : SHOTGUN_TOKENS) {
            if (text.contains(token)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isShotgunAttack(Player attacker, DamageSource source) {
        if (attacker == null) {
            return false;
        }
        ItemStack main = attacker.getMainHandItem();
        ItemStack off = attacker.getOffhandItem();
        // Check the actively held firearm: if mainhand is a gun/weapon, do NOT falsely match an offhand shotgun!
        boolean usingShotgun;
        if (isGunStack(main) || isCombatWeapon(main)) {
            usingShotgun = isShotgunStack(main);
        } else {
            usingShotgun = isShotgunStack(off);
        }
        if (usingShotgun) {
            // Confirm it's a firearm / ranged shot (not punching a mob with a shotgun)
            if (GunCyberware.firearmDamage(source)) {
                return true;
            }
            String msgId = source.getMsgId().toLowerCase(Locale.ROOT);
            if (msgId.contains("bullet") || msgId.contains("gun") || msgId.contains("shot")
                    || msgId.contains("pellet") || msgId.contains("projectile") || msgId.contains("tacz")
                    || msgId.contains("pointblank") || source.getDirectEntity() != attacker) {
                return true;
            }
        }
        return false;
    }

    public static boolean isCombatWeapon(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (isGunStack(stack) || stack.getItem() instanceof SwordItem || stack.getItem() instanceof AxeItem
                || stack.getItem() instanceof BowItem || stack.getItem() instanceof CrossbowItem
                || stack.getItem() instanceof TridentItem) {
            return true;
        }
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().toLowerCase(Locale.ROOT);
        return path.contains("blade") || path.contains("katana") || path.contains("claw")
                || path.contains("knife") || path.contains("rifle") || path.contains("pistol")
                || path.contains("shotgun") || path.contains("smg") || path.contains("sniper");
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
            if (isCombatWeapon(s)) {
                return i;
            }
        }
        return -1;
    }
}
