package com.starsleap.townmarket.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.starsleap.townmarket.TownMarketMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

final class NpcSkinTextures {
    static final int ATLAS_SIZE = 128;
    private static final Map<Identifier, Identifier> CACHE = new ConcurrentHashMap<>();

    private NpcSkinTextures() {
    }

    static Identifier texture(NpcSkinProfile profile) {
        String layers = profile.skinType() + "/" + profile.outfitType()
                + "/" + profile.hairStyle() + "/" + profile.accessory();
        if (profile.regalia() != null) {
            layers += "/" + profile.regalia();
        }
        Identifier id = Identifier.fromNamespaceAndPath(TownMarketMod.MOD_ID, "dynamic/npc/" + layers);
        return CACHE.computeIfAbsent(id, key -> compose(key, profile));
    }

    static void clear() {
        CACHE.values().forEach(Minecraft.getInstance().getTextureManager()::release);
        CACHE.clear();
    }

    private static Identifier compose(Identifier id, NpcSkinProfile profile) {
        NativeImage image = new NativeImage(ATLAS_SIZE, ATLAS_SIZE, true);
        apply(image, load("base", profile.skinType()));
        apply(image, load("outfit", profile.outfitType()));
        apply(image, load("hair", profile.hairStyle()));
        apply(image, load("accessory", profile.accessory()));
        if (profile.regalia() != null) {
            apply(image, load("regalia", profile.regalia()));
        }
        Minecraft.getInstance().getTextureManager().register(
                id,
                new DynamicTexture(() -> "910 NPC " + id, image)
        );
        return id;
    }

    private static NativeImage load(String folder, String name) {
        Identifier id = Identifier.fromNamespaceAndPath(
                TownMarketMod.MOD_ID,
                "textures/entity/resident/" + folder + "/" + name + ".png"
        );
        try (InputStream input = Minecraft.getInstance()
                .getResourceManager()
                .getResource(id)
                .orElseThrow()
                .open()) {
            return NativeImage.read(input);
        } catch (Exception exception) {
            TownMarketMod.LOGGER.warn("Missing 910 NPC skin layer {}", id, exception);
            return new NativeImage(64, 64, true);
        }
    }

    private static void apply(NativeImage target, NativeImage overlay) {
        try (overlay) {
            int width = Math.min(target.getWidth(), overlay.getWidth());
            int height = Math.min(target.getHeight(), overlay.getHeight());
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int color = overlay.getPixel(x, y);
                    int alpha = color >>> 24;
                    if (alpha == 0) {
                        continue;
                    }
                    target.setPixel(x, y, alpha == 255
                            ? color
                            : blend(target.getPixel(x, y), color, alpha));
                }
            }
        }
    }

    private static int blend(int background, int foreground, int alpha) {
        int inverse = 255 - alpha;
        int a = alpha + ((background >>> 24) * inverse / 255);
        int r = (((foreground >>> 16) & 0xFF) * alpha
                + ((background >>> 16) & 0xFF) * inverse) / 255;
        int g = (((foreground >>> 8) & 0xFF) * alpha
                + ((background >>> 8) & 0xFF) * inverse) / 255;
        int b = ((foreground & 0xFF) * alpha
                + (background & 0xFF) * inverse) / 255;
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
