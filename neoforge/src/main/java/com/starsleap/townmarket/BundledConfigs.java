package com.starsleap.townmarket;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

public final class BundledConfigs {
    private static final String RESOURCE_ROOT = "/910/defaults/";
    public static final List<String> FILES = List.of(
            "910-core.json",
            "910-ae2.json",
            "910-storage.json",
            "910-tools.json",
            "910-weapons.json",
            "910-furniture.json",
            "910-architecture.json",
            "910-economy.json",
            "910-template-mod.json"
    );

    private BundledConfigs() {
    }

    public static void installMissing(Path directory) throws IOException {
        Files.createDirectories(directory);
        for (String name : FILES) {
            Path target = directory.resolve(name);
            if (Files.exists(target)) {
                migrateAePack(directory, target);
                continue;
            }
            copyResource(name, target);
        }
    }

    public static void copyResource(String name, Path target) throws IOException {
        try (InputStream input = BundledConfigs.class.getResourceAsStream(RESOURCE_ROOT + name)) {
            if (input == null) {
                throw new IOException("Missing bundled config resource " + RESOURCE_ROOT + name);
            }
            Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void migrateAePack(Path directory, Path target) {
        if (!target.getFileName().toString().equals("910-ae2.json")) {
            return;
        }
        try {
            String current = Files.readString(target);
            if (!current.contains("\"module_ae_basic\"")
                    || current.contains("\"module_ae_processing\"")) {
                return;
            }
            Files.copy(
                    target,
                    directory.resolve("910-ae2.json.bak-v1"),
                    StandardCopyOption.REPLACE_EXISTING
            );
            copyResource("910-ae2.json", target);
            TownMarketMod.LOGGER.info(
                    "Migrated legacy AE unlock pack to normal three-stage defaults; backup={}",
                    directory.resolve("910-ae2.json.bak-v1")
            );
        } catch (IOException exception) {
            TownMarketMod.LOGGER.error("Failed to migrate legacy AE config {}", target, exception);
        }
    }
}
