package com.starsleap.townmarket;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class MarketState {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static final String FOUNDER = "founder";
    public static final String ADMIN = "admin";
    public static final String MEMBER = "member";
    public static final double MAX_BALANCE = 1_000_000_000_000_000.0;
    public String id = "";
    public String name = "";
    public String founder = "";
    public long createdAt = 0L;
    public Map<String, String> memberRoles = new LinkedHashMap<>();
    public Map<String, String> memberNames = new LinkedHashMap<>();
    private static final long MAX_BALANCE_CENTS = 100_000_000_000_000_000L;
    public double balance = 0.0;
    private Long balanceCents;
    public long currentDay = 0;
    public Map<String, PriceData> prices = new HashMap<>();
    private long procurementPriceDay;
    private boolean calendarSettlement;
    private Map<String, PriceData> procurementPrices = new HashMap<>();
    public Map<String, Double> categoryTrends = new HashMap<>();
    public List<PendingOrder> orders = new ArrayList<>();
    public Set<String> unlockedChannels = new LinkedHashSet<>(Set.of("basic"));
    public Set<String> manuallyLockedChannels = new LinkedHashSet<>();
    public Set<String> marketCrafters = new HashSet<>();
    public Map<String, Long> acquiredCounts = new HashMap<>();
    public Map<String, Long> namespaceCounts = new HashMap<>();
    public Map<String, Long> categoryCounts = new HashMap<>();
    public Map<String, Long> craftedCounts = new HashMap<>();
    ProcurementRules.Progress procurement = new ProcurementRules.Progress();
    public Set<String> advancements = new LinkedHashSet<>();
    public Set<String> visitedDimensions = new LinkedHashSet<>();
    public String mailboxDimension = "";
    public int mailboxX = 0;
    public int mailboxY = 0;
    public int mailboxZ = 0;
    private static EconomyConfig economy = new EconomyConfig();
    private static MarketCatalog catalog = new MarketCatalog();

    public static void configureEconomy(EconomyConfig config) {
        economy = config == null ? new EconomyConfig() : config.effective();
    }

    public static void configureCatalog(MarketCatalog configuredCatalog) {
        catalog = configuredCatalog == null ? new MarketCatalog() : configuredCatalog;
    }

    public static MarketState load(Path file) {
        if (!Files.isRegularFile(file)) {
            return new MarketState();
        }
        try {
            MarketState state = GSON.fromJson(Files.readString(file), MarketState.class);
            if (state == null) {
                return new MarketState();
            }
            state.ensureLoadedFields();
            return state;
        } catch (Exception exception) {
            TownMarketMod.LOGGER.error("Failed to load market data from {}", file, exception);
            return new MarketState();
        }
    }

    void ensureLoadedFields() {
        if (balanceCents == null) {
            setBalance(balance);
        } else {
            setBalanceCents(balanceCents);
        }
        if (procurementPrices == null) {
            procurementPrices = new HashMap<>();
        }
        procurementPrices.values().removeIf(java.util.Objects::isNull);
        if (prices == null) {
            prices = new HashMap<>();
        }
        prices.entrySet().removeIf(entry -> entry.getKey() == null || entry.getValue() == null);
        if (categoryTrends == null) {
            categoryTrends = new HashMap<>();
        }
        categoryTrends.entrySet().removeIf(entry -> entry.getKey() == null || entry.getValue() == null);
        if (orders == null) {
            orders = new ArrayList<>();
        }
        orders.removeIf(java.util.Objects::isNull);
        for (PendingOrder order : orders) {
            // Purchases are now immediately available; normalize old queued orders.
            order.readyDay = 0L;
            order.count = Math.max(0, order.count);
        }
        orders.removeIf(order -> order.itemId == null || order.itemId.isBlank() || order.count <= 0);
        if (unlockedChannels == null || unlockedChannels.isEmpty()) {
            unlockedChannels = new LinkedHashSet<>(Set.of("basic"));
        } else {
            unlockedChannels.removeIf(value -> value == null || value.isBlank());
            unlockedChannels.add("basic");
        }
        if (manuallyLockedChannels == null) {
            manuallyLockedChannels = new LinkedHashSet<>();
        }
        manuallyLockedChannels.removeIf(value -> value == null || value.isBlank());
        if (marketCrafters == null) {
            marketCrafters = new HashSet<>();
        }
        if (acquiredCounts == null) {
            acquiredCounts = new HashMap<>();
        } else {
            acquiredCounts.entrySet().removeIf(entry -> entry.getKey() == null || entry.getValue() == null);
        }
        if (namespaceCounts == null) {
            namespaceCounts = new HashMap<>();
        } else {
            namespaceCounts.entrySet().removeIf(entry -> entry.getKey() == null || entry.getValue() == null);
        }
        if (categoryCounts == null) {
            categoryCounts = new HashMap<>();
        } else {
            categoryCounts.entrySet().removeIf(entry -> entry.getKey() == null || entry.getValue() == null);
        }
        if (craftedCounts == null) {
            craftedCounts = new HashMap<>();
        } else {
            craftedCounts.entrySet().removeIf(entry -> entry.getKey() == null || entry.getValue() == null);
        }
        if (procurement == null) {
            procurement = new ProcurementRules.Progress();
        }
        if (advancements == null) {
            advancements = new LinkedHashSet<>();
        }
        if (visitedDimensions == null) {
            visitedDimensions = new LinkedHashSet<>();
        }
        if (memberRoles == null) {
            memberRoles = new LinkedHashMap<>();
        } else {
            memberRoles.entrySet().removeIf(entry -> entry.getKey() == null || entry.getValue() == null);
        }
        if (memberNames == null) {
            memberNames = new LinkedHashMap<>();
        } else {
            memberNames.entrySet().removeIf(entry -> entry.getKey() == null || entry.getValue() == null);
        }
        if (mailboxDimension == null) {
            mailboxDimension = "";
        }
    }

    public void setBalance(double value) {
        setBalanceCents(Double.isFinite(value) ? toCents(Math.clamp(value, 0.0, MAX_BALANCE)) : 0);
    }

    void setBalanceCents(long value) {
        balanceCents = Math.clamp(value, 0L, MAX_BALANCE_CENTS);
        balance = balanceCents / 100.0;
    }

    long balanceCents() {
        return balanceCents == null ? toCents(Math.clamp(balance, 0.0, MAX_BALANCE)) : balanceCents;
    }

    long balanceRoomCents() {
        return MAX_BALANCE_CENTS - balanceCents();
    }

    private static long toCents(double value) {
        return BigDecimal.valueOf(value).movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    public void addBalance(double value) {
        if (Double.isFinite(value) && value != 0.0) {
            setBalanceCents(balanceCents() + toCents(Math.clamp(value, -MAX_BALANCE, MAX_BALANCE)));
        }
    }

    public boolean spendBalance(double value) {
        if (!Double.isFinite(value) || value < 0.0 || value > MAX_BALANCE) {
            return false;
        }
        long cost = toCents(value);
        long available = balanceCents();
        if (cost > available || value > 0 && cost == 0) {
            return false;
        }
        setBalanceCents(available - cost);
        return true;
    }

    boolean useCalendarSettlement(long day) {
        if (calendarSettlement) return false;
        // Legacy values measured runtime days. Preserve today's counters when the clock is behind them.
        currentDay = Math.min(currentDay, day);
        procurementPriceDay = Math.min(procurementPriceDay, day);
        calendarSettlement = true;
        return true;
    }

    boolean rollProcurementDay(long day, MarketCatalog catalog, ProcurementPricing.Settings settings) {
        if (day <= procurementPriceDay) {
            return false;
        }
        long elapsed = day - procurementPriceDay;
        procurementPrices.forEach((id, price) -> ProcurementPricing.advance(price, catalog.entry(id), settings, elapsed));
        procurementPriceDay = day;
        return true;
    }

    PriceData tradePrice(String itemId, boolean procurementEnabled) {
        var entries = procurementEnabled ? procurementPrices : prices;
        return entries.computeIfAbsent(itemId, ignored -> new PriceData());
    }

    public void save(Path file) {
        try {
            Path parent = file.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(temporary, GSON.toJson(this), StandardCharsets.UTF_8);
            try {
                Files.move(
                        temporary,
                        file,
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE
                );
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException exception) {
            TownMarketMod.LOGGER.error("Failed to save market data to {}", file, exception);
        }
    }

    public void rollDay(long day) {
        if (day <= currentDay) {
            return;
        }

        long elapsed = Math.min(day - currentDay, 14);
        for (int pass = 0; pass < elapsed; pass++) {
            Map<String, Double> indexTargets = new HashMap<>();
            Map<String, Integer> indexSamples = new HashMap<>();
            for (Map.Entry<String, PriceData> entry : prices.entrySet()) {
                PriceData price = entry.getValue();
                String category = priceCategory(entry.getKey());
                double flow = (price.boughtToday - price.soldToday)
                        / Math.max(1.0, price.boughtToday + price.soldToday + 96.0);
                indexTargets.merge(
                        category,
                        1.0 + clamp(flow, -1.0, 1.0) * economy.categoryDemandImpact,
                        Double::sum
                );
                indexSamples.merge(category, 1, Integer::sum);
            }
            for (Map.Entry<String, Double> entry : indexTargets.entrySet()) {
                double target = entry.getValue() / Math.max(1, indexSamples.get(entry.getKey()));
                double current = categoryTrends.getOrDefault(entry.getKey(), 1.0);
                double noise = deterministicNoise(entry.getKey(), currentDay + pass)
                        * economy.categoryNoise;
                double next = current + clamp(
                        (target - current) * Math.max(0.05, 1.0 - economy.categoryMeanReversion)
                                + noise,
                        -economy.dailyCategoryChange,
                        economy.dailyCategoryChange
                );
                categoryTrends.put(
                        entry.getKey(),
                        clamp(
                                next * (1.0 - economy.categoryMeanReversion)
                                        + economy.categoryMeanReversion,
                                economy.minCategoryIndex,
                                economy.maxCategoryIndex
                        )
                );
            }
            for (Map.Entry<String, PriceData> entry : prices.entrySet()) {
                String itemId = entry.getKey();
                PriceData price = entry.getValue();
                String category = priceCategory(itemId);
                double index = categoryTrends.getOrDefault(category, 1.0);
                double itemFlow = (price.boughtToday - price.soldToday)
                        / Math.max(1.0, price.boughtToday + price.soldToday + 64.0);
                double itemPressure = clamp(itemFlow, -1.0, 1.0)
                        * economy.itemDemandImpact;
                double noise = deterministicNoise(itemId, currentDay + pass)
                        * economy.itemNoise;
                double previous = price.multiplier;
                double proposed = previous
                        + (index - previous) * economy.itemFollowStrength
                        + itemPressure
                        + noise;
                double dailyFloor = Math.max(
                        economy.minItemMultiplier,
                        previous - economy.dailyCategoryChange
                );
                double dailyCeiling = Math.min(
                        economy.maxItemMultiplier,
                        previous + economy.dailyCategoryChange
                );
                price.multiplier = clamp(proposed, dailyFloor, dailyCeiling);
                price.boughtToday = 0;
                price.soldToday = 0;
            }
        }
        currentDay = day;
    }

    public void resetPrices() {
        prices.clear();
        categoryTrends.clear();
        MarketValuation.clearCache();
    }

    public double unitMarketValue(String itemId, int maxStackSize) {
        PriceData data = prices.computeIfAbsent(itemId, ignored -> new PriceData());
        MarketCatalog.Entry configured = catalog.entry(itemId);
        if (configured != null && configured.basePrice > 0.0) {
            data.base = configured.basePrice;
        } else if (data.base <= 0.0) {
            data.base = basePrice(itemId, maxStackSize);
        }
        return data.base
                * economy.categoryBaseMultiplier(priceCategory(itemId))
                * data.multiplier;
    }

    public double sellValue(String itemId, int maxStackSize, int count) {
        double value = unitMarketValue(itemId, maxStackSize) * count * economy.sellMultiplier;
        return Math.max(0.01, roundTwo(value));
    }

    public double buyCost(String itemId, int maxStackSize, int count) {
        double value = unitMarketValue(itemId, maxStackSize) * count * economy.buyMultiplier;
        return Math.max(0.01, roundTwo(value));
    }

    public void recordSale(String itemId, int count) {
        recordSale(itemId, count, false);
    }

    void recordSale(String itemId, int count, boolean procurementEnabled) {
        tradePrice(itemId, procurementEnabled).soldToday += Math.max(0, count);
    }

    public void recordPurchase(String itemId, int count) {
        recordPurchase(itemId, count, false);
    }

    void recordPurchase(String itemId, int count, boolean procurementEnabled) {
        tradePrice(itemId, procurementEnabled).boughtToday += Math.max(0, count);
    }

    public String recordAcquisition(
            String itemId, String namespace, String category, long count
    ) {
        acquiredCounts.merge(itemId, count, Long::sum);
        namespaceCounts.merge(namespace, count, Long::sum);
        categoryCounts.merge(category, count, Long::sum);

        return "";
    }

    public void recordCrafted(String itemId, long count) {
        craftedCounts.merge(itemId, count, Long::sum);
    }

    public void recordAdvancement(String advancementId) {
        advancements.add(advancementId);
    }

    public void recordDimension(String dimensionId) {
        visitedDimensions.add(dimensionId);
    }

    public String roleOf(String playerId) {
        return memberRoles.getOrDefault(playerId, "");
    }

    public boolean isMember(String playerId) {
        return memberRoles.containsKey(playerId);
    }

    public boolean isFounder(String playerId) {
        return FOUNDER.equals(roleOf(playerId));
    }

    public boolean canManage(String playerId) {
        String role = roleOf(playerId);
        return FOUNDER.equals(role) || ADMIN.equals(role);
    }

    public boolean canManageAdmins(String playerId) {
        return isFounder(playerId);
    }

    static double basePrice(String itemId, int maxStackSize) {
        return MarketValuation.estimate(itemId, maxStackSize);
    }

    private static String priceCategory(String itemId) {
        String category = TownMarketMod.categoryOf(itemId);
        return switch (category) {
            case "fish" -> "fish";
            case "seeds", "crops", "farming" -> "farm";
            case "prepared_food", "food" -> "food";
            case "animals", "products", "beekeeping" -> "ranch";
            case "ores" -> "mineral";
            case "furnishing" -> "furnishing";
            case "architecture", "blocks", "wood" -> "building";
            case "exploration" -> "exploration";
            case "wardrobe" -> "wardrobe";
            case "town_services" -> "town_services";
            case "ae2_processing", "ae2_network", "ae2_automation", "storage" -> "technology";
            case "tools", "weapons", "module_tools", "legend" -> "equipment";
            default -> "general";
        };
    }

    private static double deterministicNoise(String key, long day) {
        double value = Math.sin(key.hashCode() * 0.017 + day * 1.61803398875);
        return value;
    }

    private static double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    private static double roundTwo(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    public static final class PriceData {
        public double base = 0.0;
        public double multiplier = 1.0;
        public long boughtToday = 0;
        public long soldToday = 0;
        long procurementBaseCents;
        long procurementUnitCents;
    }

    public static final class PendingOrder {
        public String itemId = "";
        public int count = 1;
        public long readyDay = 0;
    }
}
