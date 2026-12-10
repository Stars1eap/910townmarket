package com.starsleap.townmarket.mixin;

import com.starsleap.townmarket.TownVillagerAppearance;
import net.minecraft.client.model.npc.VillagerModel;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VillagerModel.class)
abstract class VillagerSeatedPose {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/VillagerRenderState;)V", at = @At("TAIL"))
    private void townmarket910$seatAlleySeller(VillagerRenderState state, CallbackInfo callback) {
        if (!Boolean.TRUE.equals(state.getRenderData(TownVillagerAppearance.SEATED_VENDOR))) return;
        var root = ((VillagerModel) (Object) this).root();
        root.y += 10.0F;
        root.getChild("left_leg").xRot = -1.35F;
        root.getChild("right_leg").xRot = -1.35F;
        root.getChild("left_leg").yRot = -0.24F;
        root.getChild("right_leg").yRot = 0.24F;
    }
}
