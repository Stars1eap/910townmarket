package com.starsleap.townmarket.client;

import com.google.gson.Gson;
import com.starsleap.townmarket.TownMarketMod;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

final class NpcSkinProfiles {
    private static final Gson GSON = new Gson();
    private static final Identifier CONFIG = Identifier.fromNamespaceAndPath(
            TownMarketMod.MOD_ID,
            "npc_skins/profiles.json"
    );
    private static volatile Config config;

    private NpcSkinProfiles() {
    }

    static NpcSkinProfile get(int variant, boolean special) {
        Config current = load();
        if (special) {
            for (Profile profile : current.specialProfiles) {
                if (profile.variant == variant) {
                    return profile.toProfile();
                }
            }
        }
        for (Profile profile : current.profiles) {
            if (profile.id == variant) {
                return profile.toProfile();
            }
        }
        return NpcSkinProfile.fallback();
    }

    private static Config load() {
        Config current = config;
        if (current != null) {
            return current;
        }
        synchronized (NpcSkinProfiles.class) {
            current = config;
            if (current != null) {
                return current;
            }
            try {
                var resource = Minecraft.getInstance()
                        .getResourceManager()
                        .getResource(CONFIG)
                        .orElseThrow();
                try (InputStream input = resource.open();
                     InputStreamReader reader = new InputStreamReader(
                             input,
                             StandardCharsets.UTF_8
                     )) {
                    current = GSON.fromJson(reader, Config.class);
                }
                if (current == null) {
                    current = fallbackConfig();
                }
            } catch (Exception exception) {
                TownMarketMod.LOGGER.warn(
                        "Failed to load 910 NPC skin profile configuration",
                        exception
                );
                current = fallbackConfig();
            }
            config = current;
            return current;
        }
    }

    private static Config fallbackConfig() {
        Config fallback = new Config();
        fallback.profiles = new ArrayList<>();
        fallback.specialProfiles = new ArrayList<>();
        Profile profile = new Profile();
        profile.id = 0;
        profile.skinType = "male_light";
        profile.hairStyle = "short_dark";
        profile.outfitType = "commoner";
        profile.accessory = "none";
        profile.widthScale = 1.0F;
        fallback.profiles.add(profile);
        return fallback;
    }

    private static final class Config {
        List<Profile> profiles = List.of();
        List<Profile> specialProfiles = List.of();
    }

    private static final class Profile {
        int id;
        int variant;
        String skinType;
        String hairStyle;
        String outfitType;
        String accessory;
        float widthScale = 1.0F;
        float bodyTilt;

        NpcSkinProfile toProfile() {
            return new NpcSkinProfile(
                    skinType == null ? "male_light" : skinType,
                    hairStyle == null ? "short_dark" : hairStyle,
                    outfitType == null ? "commoner" : outfitType,
                    accessory == null ? "none" : accessory,
                    widthScale <= 0.0F ? 1.0F : widthScale,
                    bodyTilt
            );
        }
    }
}
