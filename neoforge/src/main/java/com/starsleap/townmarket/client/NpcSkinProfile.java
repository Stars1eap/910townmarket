package com.starsleap.townmarket.client;

public record NpcSkinProfile(
        String skinType,
        String hairStyle,
        String outfitType,
        String accessory,
        float widthScale,
        float bodyTilt
) {
    public static NpcSkinProfile fallback() {
        return new NpcSkinProfile(
                "male_light",
                "short_dark",
                "commoner",
                "none",
                1.0F,
                0.0F
        );
    }
}
