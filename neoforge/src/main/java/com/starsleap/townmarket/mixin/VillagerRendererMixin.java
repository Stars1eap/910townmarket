package com.starsleap.townmarket.mixin;

import com.starsleap.townmarket.TownVillagerAppearance;
import com.starsleap.townmarket.TownMarketMod;
import net.minecraft.client.renderer.entity.VillagerRenderer;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.npc.villager.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(VillagerRenderer.class)
abstract class VillagerRendererMixin {
    @Unique
    private static final ContextKey<Identifier> townmarket910$SKIN = new ContextKey<>(
            Identifier.fromNamespaceAndPath(TownMarketMod.MOD_ID, "town_villager_skin")
    );

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/npc/villager/Villager;"
            + "Lnet/minecraft/client/renderer/entity/state/VillagerRenderState;F)V", at = @At("TAIL"))
    private void townmarket910$setTownAppearance(
            Villager villager, VillagerRenderState state, float partialTick, CallbackInfo callback
    ) {
        Identifier skin = state.isBaby ? null : TownVillagerAppearance.skin(villager);
        state.setRenderData(townmarket910$SKIN, skin);
        state.setRenderData(TownVillagerAppearance.SEATED_VENDOR, !state.isBaby && TownVillagerAppearance.isSeated(villager));
        if (skin != null) {
            // The town atlas already includes the clothes and hat drawn by the profession layer.
            state.villagerData = null;
        }
    }

    @Inject(method = "getTextureLocation(Lnet/minecraft/client/renderer/entity/state/VillagerRenderState;)"
            + "Lnet/minecraft/resources/Identifier;", at = @At("HEAD"), cancellable = true)
    private void townmarket910$getTownTexture(VillagerRenderState state, CallbackInfoReturnable<Identifier> callback) {
        Identifier skin = state.getRenderData(townmarket910$SKIN);
        if (skin != null) {
            callback.setReturnValue(skin);
        }
    }
}
