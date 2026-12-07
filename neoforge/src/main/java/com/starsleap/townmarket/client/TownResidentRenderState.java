package com.starsleap.townmarket.client;

import net.minecraft.client.renderer.entity.state.HumanoidRenderState;

public final class TownResidentRenderState extends HumanoidRenderState {
    NpcSkinProfile skin = NpcSkinProfile.fallback();
    public boolean female;
    public boolean elder;
    public float widthScale = 1.0F;
    public float bodyTilt;
    boolean tavernDrinker;
    boolean tavernAsleep;
    float drinkPhase;

    void useSkin(NpcSkinProfile profile) {
        skin = profile;
        String skinType = profile.skinType();
        female = skinType.endsWith("_female") || skinType.startsWith("female_");
        elder = skinType.startsWith("elder_");
        widthScale = profile.widthScale();
        bodyTilt = profile.bodyTilt();
    }
}
