package com.starsleap.townmarket;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class ProcurementRules {
    static final String FORTRESS = "minecraft:nether/find_fortress";
    static final String END_CITY = "minecraft:end/find_end_city";
    static final String BASIC = "basic";
    static final String WORKSHOP = "workshop";
    static final String RARE = "rare";
    private static final int LEGACY_CONTRIBUTION_PER_DELIVERY = 20;
    private static final Contribution DEFAULT_CONTRIBUTION = new Contribution(14, 10, 7, 3);
    private static final List<Contract> DEFAULT_CONTRACTS = List.of(
            new Contract("farm", "农产补给", "minecraft:wheat", 32, 80),
            new Contract("fishing", "渔获补给", "minecraft:salmon", 12, 100),
            new Contract("ranch", "牧场补给", "minecraft:egg", 16, 100),
            new Contract("workshop", "工坊补给", "minecraft:resin_brick", 16, 120)
    );

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String SETTINGS = "910-procurement-preview.json";
    private static final String CATALOG = "910-procurement-catalog.json";
    private static final Qualifications DEFAULT_QUALIFICATIONS = new Qualifications(100, 8, 6, 2, 16);
    // Fingerprint of the untouched, populated v9 preview catalog, omitting JSON whitespace.
    private static final String PREVIOUS_STOCK_CATALOG =
            "d7c7d075420feea17a5501b1a46ae5721ca9de17417fe3542efbe3ad93f4b930";
    private static final String PREVIOUS_PRICING_CATALOG = "812505aca9984b7124f98af2efc1c6955d07443e4022ef9f718162ecf1b21e3a";
    private Config config = new Config(false, Map.of(), null, Map.of(), null, null, null);
    private List<Contract> contracts = DEFAULT_CONTRACTS;
    private Qualifications qualifications = DEFAULT_QUALIFICATIONS;
    private Contribution contribution = DEFAULT_CONTRIBUTION;
    private ProcurementPricing.Settings pricing = ProcurementPricing.DEFAULTS;

    static ProcurementRules load(Path directory) throws IOException {
        Path file = worldDefault(directory, SETTINGS);
        ProcurementRules rules = new ProcurementRules();
        try {
            var values = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            var defaults = JsonParser.parseString(bundledDefault(SETTINGS)).getAsJsonObject();
            boolean changed = false;
            for (String section : List.of("branches", "qualifications", "contracts", "pricing", "ajiuStock", "contribution")) {
                if (!values.has(section)) {
                    values.add(section, defaults.get(section));
                    changed = true;
                }
            }
            if (values.get("pricing") instanceof JsonObject pricing) {
                JsonObject defaultPricing = defaults.getAsJsonObject("pricing");
                for (String key : List.of("purchaseUnitLimits", "buybackUnitLimits", "counterBuyDiscountPercent", "counterSellBonusPercent")) {
                    if (!pricing.has(key)) {
                        pricing.add(key, defaultPricing.get(key));
                        changed = true;
                    }
                }
            }
            if (values.get("contracts") instanceof JsonObject contracts) {
                JsonObject defaultContracts = defaults.getAsJsonObject("contracts");
                changed |= replaceOldContract(contracts, defaultContracts, "fishing", "cod", 12, 100);
                changed |= replaceOldContract(contracts, defaultContracts, "ranch", "leather", 12, 100);
                changed |= replaceOldContract(contracts, defaultContracts, "workshop", "brick", 32, 120);
            }
            Config saved = GSON.fromJson(values, Config.class);
            rules.config = saved;
            rules.qualifications = Qualifications.effective(saved.qualifications());
            rules.contribution = Contribution.effective(saved.contribution());
            if (saved.pricing() != null) {
                rules.pricing = saved.pricing().effective();
            }
            if (saved.contracts() != null) {
                rules.contracts = DEFAULT_CONTRACTS.stream()
                        .map(contract -> contract.withSettings(saved.contracts().get(contract.id())))
                        .toList();
            }
            if (changed) {
                replaceWorldFile(file, GSON.toJson(values) + System.lineSeparator());
            }
        } catch (JsonParseException | IllegalStateException exception) {
            throw new IOException("Invalid procurement settings: " + file, exception);
        }
        return rules;
    }

    static Path catalogFile(Path directory) throws IOException {
        Path file = worldDefault(directory, CATALOG);
        if (previousDefault(file)) {
            replaceWorldFile(file, bundledDefault(CATALOG));
        }
        return file;
    }

    private static boolean previousDefault(Path file) throws IOException {
        try (var reader = Files.newBufferedReader(file)) {
            var json = JsonParser.parseReader(reader);
            if (!json.isJsonObject()) {
                return false;
            }
            var object = json.getAsJsonObject();
            var version = object.get("version");
            var items = object.get("items");
            if (version == null || !version.isJsonPrimitive() || !version.getAsJsonPrimitive().isNumber()) {
                return false;
            }
            return switch (version.getAsString()) {
                case "8" -> object.size() == 2 && items instanceof JsonObject entries && entries.isEmpty();
                case "9" -> PREVIOUS_STOCK_CATALOG.equals(sha256(object.toString()));
                case "10" -> PREVIOUS_PRICING_CATALOG.equals(sha256(object.toString()));
                default -> false;
            };
        } catch (JsonParseException ignored) {
            return false;
        }
    }

    private static boolean replaceOldContract(JsonObject contracts, JsonObject defaults, String id,
                                              String oldItem, int oldAmount, int oldPayout) {
        var old = new JsonObject();
        old.addProperty("itemId", "minecraft:" + oldItem);
        old.addProperty("amount", oldAmount);
        old.addProperty("payout", oldPayout);
        if (!old.equals(contracts.get(id))) {
            return false;
        }
        contracts.add(id, defaults.get(id));
        return true;
    }

    private static String sha256(String content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(content.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new AssertionError(exception);
        }
    }

    private static Path worldDefault(Path directory, String name) throws IOException {
        Path file = directory.resolve(name);
        if (Files.notExists(file)) {
            Files.createDirectories(directory);
            try (InputStream bundled = openDefault(name)) {
                Files.copy(bundled, file);
            }
        }
        return file;
    }

    private static InputStream openDefault(String name) throws IOException {
        InputStream bundled = ProcurementRules.class.getResourceAsStream("/910/defaults/" + name);
        if (bundled == null) {
            throw new IOException("Missing bundled 910 default: " + name);
        }
        return bundled;
    }

    private static String bundledDefault(String name) throws IOException {
        try (InputStream bundled = openDefault(name)) {
            return new String(bundled.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static void replaceWorldFile(Path file, String content) throws IOException {
        Path temporary = Files.createTempFile(file.getParent(), "procurement-", ".tmp");
        try {
            Files.writeString(temporary, content);
            try {
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    ProcurementPricing.Settings pricing() {
        return pricing;
    }

    Map<String, List<String>> ajiuSettings() {
        return config.ajiuStock() == null ? Map.of() : config.ajiuStock();
    }

    List<Contract> contracts() {
        return contracts;
    }

    Qualifications qualifications() {
        return qualifications;
    }

    int nextContribution(Progress progress, Contract contract, long day) {
        if (!contracts.contains(contract) || !progress.canDeliver(contract, day)) return 0;
        long deliveriesOfSupply = contracts.stream().filter(entry -> entry.itemId().equals(contract.itemId()))
                .mapToLong(entry -> progress.count(entry.id())).sum();
        var schedule = contribution;
        int value = switch ((int) Math.min(6, deliveriesOfSupply)) {
            case 0 -> schedule.first();
            case 1 -> schedule.repeat();
            case 2 -> schedule.routine();
            default -> Math.max(schedule.minimum(), schedule.routine() - (int) Math.min(20, deliveriesOfSupply - 1));
        };
        long progressPercent = Math.min(progress.contribution(), qualifications.terminalContribution()) * 100L
                / qualifications.terminalContribution();
        int latePenalty = progressPercent >= 85 ? 4 : progressPercent >= 60 ? 2 : 0;
        return Math.max(schedule.minimum(), value - latePenalty);
    }

    int recordDelivery(Progress progress, Contract contract, long day) {
        int earned = nextContribution(progress, contract, day);
        if (earned == 0) return 0;
        // Capture the legacy total before incrementing the order count. Once
        // migrated, later config edits affect future deliveries only.
        long previous = progress.contribution();
        progress.counts.merge(contract.id(), 1L, Long::sum);
        progress.lastDeliveryDays.put(contract.id(), day);
        progress.earnedContribution = Math.min(previous, Long.MAX_VALUE - earned) + earned;
        return earned;
    }

    boolean qualified(Progress progress) {
        return progress.fortress && progress.contribution() >= qualifications.terminalContribution();
    }

    boolean workshop(Progress progress) {
        return qualified(progress) && (progress.total() >= qualifications.workshopDeliveries()
                || progress.total() >= qualifications.workshopAlternateDeliveries()
                && progress.count(WORKSHOP) >= qualifications.workshopContractDeliveries());
    }

    boolean rare(Progress progress) {
        return workshop(progress) && (progress.total() >= qualifications.rareDeliveries() || progress.endCity);
    }

    boolean enabled() {
        return config.enabled();
    }

    Map<String, Branch> branches() {
        return config.branches() == null ? Map.of() : config.branches();
    }

    boolean hasStage(String stage) {
        return stage != null && (BASIC.equals(stage) || WORKSHOP.equals(stage)
                || RARE.equals(stage) || branches().get(stage) != null);
    }

    boolean allows(Progress progress, String stage) {
        if (!enabled() || !qualified(progress) || !hasStage(stage)) {
            return false;
        }
        return switch (stage) {
            case BASIC -> true;
            case WORKSHOP -> workshop(progress);
            case RARE -> rare(progress);
            default -> rare(progress) && progress.total() >= Math.max(1, branches().get(stage).deliveries());
        };
    }

    String stageLabel(String stage) {
        if (stage == null || stage.isBlank()) {
            return "待配置";
        }
        return switch (stage) {
            case BASIC -> "基础采购";
            case WORKSHOP -> "工坊采购";
            case RARE -> "稀有采购";
            default -> {
                Branch branch = branches().get(stage);
                if (branch != null && branch.label() != null && !branch.label().isBlank()) {
                    yield branch.label();
                }
                yield "module_ae2".equals(stage) ? "AE2 采购" : stage;
            }
        };
    }

    int tradeLimit(String itemId, MarketCatalog.Entry entry, boolean buying) {
        return reservedForContracts(itemId) ? 0 : ProcurementPricing.dailyLimit(entry, buying);
    }

    boolean reservedForContracts(String itemId) {
        return contracts.stream().anyMatch(contract -> contract.itemId().equals(itemId));
    }

    private static int positive(int configured, int fallback) {
        return configured > 0 ? configured : fallback;
    }

    record Contract(String id, String title, String itemId, int amount, int payout) {
        private Contract withSettings(ContractSettings settings) {
            if (settings == null) {
                return this;
            }
            String configuredItem = settings.itemId();
            String item = configuredItem != null && configuredItem.matches("[a-z0-9_.-]+:[a-z0-9_/.-]+")
                    ? configuredItem : itemId;
            return new Contract(id, title, item, positive(settings.amount(), amount), positive(settings.payout(), payout));
        }
    }

    record Branch(int deliveries, String label) {}

    record Qualifications(int terminalContribution, int workshopDeliveries, int workshopAlternateDeliveries,
                          int workshopContractDeliveries, int rareDeliveries) {
        private static Qualifications effective(Qualifications settings) {
            if (settings == null) {
                return DEFAULT_QUALIFICATIONS;
            }
            return new Qualifications(
                    positive(settings.terminalContribution, DEFAULT_QUALIFICATIONS.terminalContribution),
                    positive(settings.workshopDeliveries, DEFAULT_QUALIFICATIONS.workshopDeliveries),
                    positive(settings.workshopAlternateDeliveries, DEFAULT_QUALIFICATIONS.workshopAlternateDeliveries),
                    positive(settings.workshopContractDeliveries, DEFAULT_QUALIFICATIONS.workshopContractDeliveries),
                    positive(settings.rareDeliveries, DEFAULT_QUALIFICATIONS.rareDeliveries)
            );
        }
    }

    private record Contribution(int first, int repeat, int routine, int minimum) {
        static Contribution effective(Contribution raw) {
            if (raw == null) return DEFAULT_CONTRIBUTION;
            int first = Math.clamp(positive(raw.first, DEFAULT_CONTRIBUTION.first), 1, 100);
            int repeat = Math.clamp(positive(raw.repeat, DEFAULT_CONTRIBUTION.repeat), 1, first);
            int routine = Math.clamp(positive(raw.routine, DEFAULT_CONTRIBUTION.routine), 1, repeat);
            int minimum = Math.clamp(positive(raw.minimum, DEFAULT_CONTRIBUTION.minimum), 1, routine);
            return new Contribution(first, repeat, routine, minimum);
        }
    }

    private record ContractSettings(String itemId, int amount, int payout) {}

    private record Config(boolean enabled, Map<String, Branch> branches, Qualifications qualifications,
                          Map<String, ContractSettings> contracts, ProcurementPricing.Settings pricing,
                          Map<String, List<String>> ajiuStock, Contribution contribution) {}

    static final class Progress {
        private final Map<String, Long> counts = new LinkedHashMap<>();
        private final Map<String, Long> lastDeliveryDays = new LinkedHashMap<>();
        private Long earnedContribution; // absent on pre-r2 saves
        boolean fortress;
        boolean endCity;

        long total() {
            return DEFAULT_CONTRACTS.stream().mapToLong(contract -> count(contract.id())).sum();
        }

        long count(String contract) {
            return counts.getOrDefault(contract, 0L);
        }

        long contribution() {
            if (earnedContribution != null) return Math.max(0, earnedContribution);
            return Math.clamp(total(), 0, Long.MAX_VALUE / LEGACY_CONTRIBUTION_PER_DELIVERY)
                    * LEGACY_CONTRIBUTION_PER_DELIVERY;
        }

        boolean canDeliver(Contract contract, long day) {
            return day > lastDeliveryDays.getOrDefault(contract.id(), -1L);
        }

    }
}
