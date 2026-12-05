package com.starsleap.townmarket.mixin;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.util.List;
import java.util.Set;

public final class TownMarketMixinPlugin implements IMixinConfigPlugin {
    private static final Logger LOGGER = LoggerFactory.getLogger("townmarket910");
    private boolean enabled;

    @Override
    public void onLoad(String mixinPackage) {
        try {
            var file = FMLPaths.CONFIGDIR.get().resolve("910").resolve("910-economy.json");
            if (!Files.isRegularFile(file)) {
                return;
            }
            JsonObject root = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            enabled = root.has("freeAePower") && root.get("freeAePower").getAsBoolean();
            LOGGER.info("AE free-power config decision: {}", enabled);
            if (enabled) {
                LOGGER.info("AE free-power compatibility mixin enabled");
            }
        } catch (Exception exception) {
            enabled = false;
            LOGGER.warn("Could not read AE free-power option; mixin disabled", exception);
        }
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return enabled
                && ModList.get() != null
                && ModList.get().isLoaded("ae2");
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return List.of();
    }

    @Override
    public void preApply(
            String targetClassName,
            ClassNode targetClass,
            String mixinClassName,
            IMixinInfo mixinInfo
    ) {
    }

    @Override
    public void postApply(
            String targetClassName,
            ClassNode targetClass,
            String mixinClassName,
            IMixinInfo mixinInfo
    ) {
    }
}


