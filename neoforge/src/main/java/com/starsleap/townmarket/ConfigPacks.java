package com.starsleap.townmarket;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class ConfigPacks {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private ConfigPacks() {
    }

    public static List<Path> files(Path directory) {
        try {
            Files.createDirectories(directory);
            try (var stream = Files.list(directory)) {
                return stream
                        .filter(Files::isRegularFile)
                        .filter(path -> path.getFileName().toString().endsWith(".json"))
                        .sorted(Comparator.comparing(path -> path.getFileName().toString()))
                        .toList();
            }
        } catch (IOException exception) {
            TownMarketMod.LOGGER.error("Failed to list 910 config packs in {}", directory, exception);
            return List.of();
        }
    }

    public static String summary(Path file) {
        try {
            JsonObject root = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            String packName = string(root, "packName", file.getFileName().toString());
            String modId = string(root, "modId", "");
            boolean enabled = !root.has("enabled") || root.get("enabled").getAsBoolean();
            int channels = root.has("channels") && root.get("channels").isJsonObject()
                    ? root.getAsJsonObject("channels").size()
                    : 0;
            return file.getFileName() + " · " + packName
                    + " · " + (enabled ? "启用" : "停用")
                    + (modId.isBlank() ? "" : " · mod=" + modId)
                    + " · " + channels + " 渠道";
        } catch (Exception exception) {
            return file.getFileName() + " · 解析失败：" + exception.getMessage();
        }
    }

    public static boolean setEnabled(Path directory, String reference, boolean enabled) {
        Path file = find(directory, reference);
        if (file == null) {
            return false;
        }
        try {
            JsonObject root = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            root.addProperty("enabled", enabled);
            AtomicFiles.writeString(file, GSON.toJson(root), true);
            return true;
        } catch (Exception exception) {
            TownMarketMod.LOGGER.error("Failed to update 910 config pack {}", file, exception);
            return false;
        }
    }

    public static Path find(Path directory, String reference) {
        String normalized = reference.toLowerCase(Locale.ROOT);
        if (!normalized.endsWith(".json")) {
            normalized += ".json";
        }
        for (Path file : files(directory)) {
            String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
            String stem = name.substring(0, name.length() - ".json".length());
            if (name.equals(normalized) || stem.equals(normalized)) {
                return file;
            }
        }
        return null;
    }

    public static List<String> names(Path directory) {
        List<String> names = new ArrayList<>();
        for (Path file : files(directory)) {
            String name = file.getFileName().toString();
            names.add(name.substring(0, name.length() - ".json".length()));
        }
        return names;
    }

    private static String string(JsonObject root, String field, String fallback) {
        return root.has(field) && !root.get(field).isJsonNull()
                ? root.get(field).getAsString()
                : fallback;
    }
}
