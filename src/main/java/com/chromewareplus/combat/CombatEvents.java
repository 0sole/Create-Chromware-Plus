package com.chromewareplus.combat;

import com.chromewareplus.compat.GunCompatBridge;
import com.chromewareplus.item.ModItems;
import com.chromewareplus.profile.NeuralProfileAttachments;
import com.chromewareplus.profile.PlusImplantLoadout;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Combat balance rules for Create: Chromeware Plus items:
 * - Cyber Claws: low armor penetration (heavily reduced vs armored targets)
 * - Smart Link: passive ranged/gun damage bonus when installed in Hands slot (or held)
 */
public final class CombatEvents {
    private CombatEvents() {}

    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof Player attacker)) {
            return;
        }
        LivingEntity target = event.getEntity();
        ItemStack mainHand = attacker.getMainHandItem();
        ItemStack offHand = attacker.getOffhandItem();

        // 1. Cyber Claws low armor penetration rule
        if (mainHand.is(ModItems.CYBER_CLAWS.get()) && event.getSource().isDirect()) {
            double armor = target.getAttributeValue(Attributes.ARMOR);
            if (armor > 0.0D) {
                double penalty = Math.min(0.55D, (armor / 20.0D) * 0.55D);
                event.setAmount((float) (event.getAmount() * (1.0D - penalty)));
            }
        }

        // 2. Smart Link ranged/gun synergy (active when installed as implant OR held)
        PlusImplantLoadout loadout = attacker.getData(NeuralProfileAttachments.PLUS_LOADOUT);
        boolean hasSmartLink = loadout.smartLinkInstalled()
                || offHand.is(ModItems.SMART_LINK.get())
                || mainHand.is(ModItems.SMART_LINK.get());
        if (hasSmartLink && !event.getSource().isDirect()) {
            float multiplier = GunCompatBridge.isHoldingSupportedGun(attacker) ? 1.22F : 1.15F;
            if (target.isCurrentlyGlowing()) {
                multiplier += 0.08F;
            }
            event.setAmount(event.getAmount() * multiplier);
        }
    }
}
