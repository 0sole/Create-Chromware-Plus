package com.chromewareplus.combat;

import com.chromeware.cyberware.ImplantCategory;
import com.chromeware.cyberware.InventoryImplants;
import com.chromewareplus.compat.GunCompatBridge;
import com.chromewareplus.item.ModItems;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Passive combat effects for installed Create: Chromeware Plus implants.
 */
public final class CombatEvents {
    private CombatEvents() {}

    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof Player attacker)) {
            return;
        }
        LivingEntity target = event.getEntity();

        // Smart Link installed in Chromeware's native Hands slot
        boolean hasSmartLink = InventoryImplants.get(attacker, ImplantCategory.HANDS.index)
                .find(ModItems.SMART_LINK.get()) != null;
        if (hasSmartLink && !event.getSource().isDirect()) {
            float multiplier = GunCompatBridge.isHoldingSupportedGun(attacker) ? 1.22F : 1.15F;
            if (target.isCurrentlyGlowing()) {
                multiplier += 0.08F;
            }
            event.setAmount(event.getAmount() * multiplier);
        }
    }
}
