package com.starsleap.townmarket.client;

import com.google.gson.FieldNamingPolicy;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.starsleap.townmarket.TownMarketMod;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

final class NpcSkinProfiles {
    private static final Gson GSON = new GsonBuilder()
            .setFieldNamingPolicy(FieldNamingPolicy.LOWER_CASE_WITH_UNDERSCORES)
            .create();
    private static final Identifier CONFIG = Identifier.fromNamespaceAndPath(
            TownMarketMod.MOD_ID, "npc_skins/profiles.json"
    );
    private static volatile Config config;

    private NpcSkinProfiles() {
    }

    static NpcSkinProfile get(int variant, String role) {
        Config current = load();
        for (Profile profile : current.roleProfiles) {
            if (role.equals(profile.role)) {
                return profile.toProfile();
            }
        }
        for (Profile profile : current.specialProfiles) {
            if (role.equals(profile.role)
                    || ("special_quest_giver".equals(role) && profile.variant == variant)) {
                return profile.toProfile();
            }
        }
        for (Profile profile : current.profiles) {
            if (profile.id == variant) {
                return profile.toProfile();
            }
        }
        return NpcSkinProfile.fallback();
    }

    static void clear() {
        config = null;
    }

    private static Config load() {
        Config current = config;
        if (current != null) {
            return current;
        }
        synchronized (NpcSkinProfiles.class) {
            if (config != null) {
                return config;
            }
            try (InputStream input = Minecraft.getInstance().getResourceManager()
                    .getResourceOrThrow(CONFIG).open();
                 InputStreamReader reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
                current = GSON.fromJson(reader, Config.class);
            } catch (Exception exception) {
                TownMarketMod.LOGGER.warn("Failed to load 910 NPC skin profiles", exception);
            }
            config = current == null ? new Config() : current;
            return config;
        }
    }

    private static final class Config {
        List<Profile> profiles = List.of();
        List<Profile> specialProfiles = List.of();
        List<Profile> roleProfiles = List.of();
    }

    private static final class Profile {
        int id;
        int variant;
        String role;
        String skinType;
        String hairStyle;
        String outfitType;
        String accessory;
        String regalia;
        float widthScale = 1.0F;
        float bodyTilt;

        NpcSkinProfile toProfile() {
            return new NpcSkinProfile(
                    skinType == null ? "male_light" : skinType,
                    hairStyle == null ? "short_dark" : hairStyle,
                    outfitType == null ? "commoner" : outfitType,
                    accessory == null ? "none" : accessory,
                    regalia == null || regalia.isBlank() ? null : regalia,
                    widthScale <= 0.0F ? 1.0F : widthScale,
                    bodyTilt
            );
        }
    }
}
