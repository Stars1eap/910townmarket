package com.starsleap.townmarket;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class UnlockRules {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final List<String> NON_RULE_FILES = List.of(
            "910-stage-icons.json",
            "910-economy.json",
            "910-market-catalog.json"
    );

    public int version = 1;
    public String packName = "";
    public String description = "";
    public String modId = "";
    public boolean enabled = true;
    public Map<String, Stage> channels = new LinkedHashMap<>();

    public static UnlockRules loadDirectory(Path directory) {
        UnlockRules merged = new UnlockRules();
        merged.packName = "910 merged";
        try {
            BundledConfigs.installMissing(directory);
            List<Path> files;
            try (var stream = Files.list(directory)) {
                files = stream
                        .filter(Files::isRegularFile)
                        .filter(path -> path.getFileName().toString().endsWith(".json"))
                        .filter(path -> !NON_RULE_FILES.contains(
                                path.getFileName().toString()
                        ))
                        .sorted(Comparator.comparing(path -> path.getFileName().toString()))
                        .toList();
            }
            for (Path file : files) {
                try {
                    UnlockRules pack = GSON.fromJson(Files.readString(file), UnlockRules.class);
                    if (pack == null || !pack.enabled) {
                        continue;
                    }
                    if (pack.modId != null
                            && !pack.modId.isBlank()
                            && !net.neoforged.fml.ModList.get().isLoaded(pack.modId)) {
                        TownMarketMod.LOGGER.info(
                                "Skipping 910 config pack {} because mod {} is not installed",
                                file.getFileName(),
                                pack.modId
                        );
                        continue;
                    }
                    pack.ensureValid();
                    for (Map.Entry<String, Stage> entry : pack.channels.entrySet()) {
                        if (merged.channels.putIfAbsent(entry.getKey(), entry.getValue()) != null) {
                            TownMarketMod.LOGGER.warn(
                                    "Duplicate 910 unlock channel {} in {} ignored",
                                    entry.getKey(),
                                    file.getFileName()
                            );
                        }
                    }
                } catch (Exception exception) {
                    TownMarketMod.LOGGER.error(
                            "Failed to load 910 config pack {}",
                            file,
                            exception
                    );
                }
            }
        } catch (Exception exception) {
            TownMarketMod.LOGGER.error(
                    "Failed to initialize 910 config directory {}",
                    directory,
                    exception
            );
        }
        return merged;
    }

    public void save(Path file) {
        try {
            AtomicFiles.writeString(file, GSON.toJson(this), true);
        } catch (Exception exception) {
            TownMarketMod.LOGGER.error("Failed to save 910 config pack {}", file, exception);
        }
    }

    public List<String> evaluate(MarketState team) {
        for (String channel : TownMarketMod.stageOrder()) {
            Stage stage = channels.get(channel);
            if (stage == null) {
                continue;
            }
            if (team.unlockedChannels.contains(channel)) {
                continue;
            }
            if (team.manuallyLockedChannels.contains(channel) || !stage.modPresent()) {
                return List.of();
            }
            if (!stage.matches(team)) {
                return List.of();
            }
            team.unlockedChannels.add(channel);
            return List.of(channel);
        }
        return List.of();
    }

    public List<String> progress(MarketState team) {
        for (String channel : TownMarketMod.stageOrder()) {
            Stage stage = channels.get(channel);
            if (stage == null || !stage.modPresent()) {
                continue;
            }
            if (team.unlockedChannels.contains(channel)) {
                continue;
            }
            if (team.manuallyLockedChannels.contains(channel)) {
                return List.of(
                        TownMarketMod.displayChannelName(channel)
                                + "：阶段已被管理员暂停"
                );
            }
            return List.of(
                    TownMarketMod.displayChannelName(channel)
                            + "：" + stage.progressText(team)
            );
        }
        return List.of();
    }

    private void ensureValid() {
        if (channels == null) {
            channels = new LinkedHashMap<>();
        }
        channels.entrySet().removeIf(
                entry -> entry.getKey() == null
                        || entry.getKey().isBlank()
                        || entry.getValue() == null
        );
        for (Stage stage : channels.values()) {
            if (stage.mode == null) {
                stage.mode = "ANY";
            }
            if (!"ALL".equalsIgnoreCase(stage.mode)
                    && !"ANY".equalsIgnoreCase(stage.mode)) {
                stage.mode = "ANY";
            }
            if (stage.rules == null) {
                stage.rules = new ArrayList<>();
            } else {
                stage.rules.removeIf(java.util.Objects::isNull);
            }
            for (Rule rule : stage.rules) {
                if (rule.type == null) {
                    rule.type = "";
                }
                if (rule.id == null) {
                    rule.id = "";
                }
                if (rule.category == null) {
                    rule.category = "";
                }
                if (rule.namespace == null) {
                    rule.namespace = "";
                }
                if (rule.description == null) {
                    rule.description = "";
                }
            }
            if (stage.requiresAnyMods == null) {
                stage.requiresAnyMods = new ArrayList<>();
            } else {
                stage.requiresAnyMods.removeIf(value -> value == null || value.isBlank());
            }
        }
    }

    public static final class Stage {
        public String requiresMod = "";
        public List<String> requiresAnyMods = new ArrayList<>();
        public String mode = "ANY";
        public List<Rule> rules = new ArrayList<>();

        public boolean matches(MarketState team) {
            if (rules.isEmpty()) {
                return false;
            }
            if ("ALL".equalsIgnoreCase(mode)) {
                return rules.stream().allMatch(rule -> rule.satisfied(team));
            }
            return rules.stream().anyMatch(rule -> rule.satisfied(team));
        }

        public boolean modPresent() {
            boolean singlePresent = requiresMod == null
                    || requiresMod.isBlank()
                    || net.neoforged.fml.ModList.get().isLoaded(requiresMod);
            if (!singlePresent) {
                return false;
            }
            return requiresAnyMods == null
                    || requiresAnyMods.isEmpty()
                    || requiresAnyMods.stream().anyMatch(
                            modId -> net.neoforged.fml.ModList.get().isLoaded(modId)
                    );
        }

        public String progressText(MarketState team) {
            String joiner = "ALL".equalsIgnoreCase(mode) ? " 且 " : " 或 ";
            return String.join(
                    joiner,
                    rules.stream().map(rule -> rule.progressText(team)).toList()
            );
        }
    }

    public static final class Rule {
        public String type = "";
        public String id = "";
        public String category = "";
        public String namespace = "";
        public long target = 1L;
        public String description = "";

        public boolean satisfied(MarketState team) {
            String typeValue = type.toLowerCase(Locale.ROOT);
            return switch (typeValue) {
                case "advancement" -> team.advancements.contains(id);
                case "dimension" -> team.visitedDimensions.contains(id);
                default -> current(team) >= target;
            };
        }

        public String progressText(MarketState team) {
            String typeValue = type.toLowerCase(Locale.ROOT);
            if (typeValue.equals("advancement") || typeValue.equals("dimension")) {
                return description + (satisfied(team) ? " ✓" : " ○");
            }
            return description + " [" + Math.min(current(team), target) + "/" + target + "]";
        }

        private long current(MarketState team) {
            return switch (type.toLowerCase(Locale.ROOT)) {
                case "acquire_item" -> team.acquiredCounts.getOrDefault(id, 0L);
                case "acquire_category" -> team.categoryCounts.getOrDefault(category, 0L);
                case "acquire_namespace" -> namespaceCount(team.namespaceCounts, namespace);
                case "craft_item" -> team.craftedCounts.getOrDefault(id, 0L);
                case "craft_namespace" -> namespaceCount(team.craftedCounts, namespace);
                case "balance" -> (long) Math.floor(team.balance);
                case "game_day" -> team.currentDay;
                default -> 0L;
            };
        }

        private static long namespaceCount(Map<String, Long> counts, String namespace) {
            return counts.entrySet().stream()
                    .filter(entry -> entry.getKey().equals(namespace)
                            || entry.getKey().startsWith(namespace))
                    .mapToLong(Map.Entry::getValue)
                    .sum();
        }
    }
}
