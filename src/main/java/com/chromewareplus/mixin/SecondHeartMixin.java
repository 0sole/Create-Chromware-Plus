package com.chromewareplus.mixin;

import com.chromeware.cyberware.ImplantEffects;
import com.chromewareplus.profile.CyberpunkAdvancementEvents;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Detects genuine Second Heart death-prevention triggers for the "Borrowed Time" advancement.
 * Injects right at {@code ImplantCooldowns.fullyUsed}, which executes ONLY when Second Heart itself
 * actually canceled the death and revived the player (never on unrelated death cancellations).
 */
@Mixin(value = ImplantEffects.class, remap = false)
public final class SecondHeartMixin {

    @Inject(
            method = "preventDeath",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/chromeware/cyberware/ImplantCooldowns;fullyUsed(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/resources/ResourceLocation;)V"
            )
    )
    private static void chromewarePlus$onSecondHeartRevive(LivingDeathEvent event, CallbackInfo ci) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CyberpunkAdvancementEvents.onSecondHeartSaved(player, event.getSource().getEntity());
        }
    }
}
