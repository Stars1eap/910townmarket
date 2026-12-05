package com.starsleap.townmarket.client;

import net.minecraft.client.renderer.entity.state.HumanoidRenderState;

public final class TownResidentRenderState extends HumanoidRenderState {
    public int variant;
    public boolean female;
    public boolean child;
    public boolean elder;
    public boolean specialQuestGiver;
    public float widthScale = 1.0F;
    public float bodyTilt;
}
