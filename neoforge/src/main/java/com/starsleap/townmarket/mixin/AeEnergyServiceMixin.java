package com.starsleap.townmarket.mixin;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.me.service.EnergyService;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EnergyService.class)
public abstract class AeEnergyServiceMixin {
    @Inject(method = "extractAEPower", at = @At("HEAD"), cancellable = true, remap = false)
    private void townmarket$makeEnergyFree(
            double amount,
            Actionable mode,
            PowerMultiplier multiplier,
            CallbackInfoReturnable<Double> callback
    ) {
        callback.setReturnValue(amount);
    }

    @Inject(method = "isNetworkPowered", at = @At("HEAD"), cancellable = true, remap = false)
    private void townmarket$alwaysPowered(CallbackInfoReturnable<Boolean> callback) {
        callback.setReturnValue(true);
    }
}
