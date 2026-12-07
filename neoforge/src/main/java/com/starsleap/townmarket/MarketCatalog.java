package com.starsleap.townmarket;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

final class MarketCatalog {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final double MAX_BASE_PRICE = 500_000.0;

    record Group(String id, String label, Item icon, Set<String> categories) {
    }

    static List<Group> groups() {
        return Groups.ALL;
    }

    private static final class Groups {
        private static final List<Group> ALL = List.of(
                new Group("all", "全部商品", Items.CHEST,
                        Set.of()),
                new Group("building", "建筑材料", Items.BRICKS,
                        Set.of("building")),
                new Group("materials", "矿物与原料", Items.IRON_INGOT,
                        Set.of("materials", "general")),
                new Group("furniture", "家具与装饰", Items.OAK_STAIRS,
                        Set.of("furniture")),
                new Group("fish", "鱼类水产", Items.COD,
                        Set.of("fish")),
                new Group("food", "食物农庄", Items.BREAD,
                        Set.of("food", "beekeeping")),
                new Group("mods", "Mod 物品", Items.CRAFTING_TABLE,
                        Set.of())
        );
    }

    record ModEntry(String id, String label, Item icon, int itemCount) {
    }

    public int version = 8;
    public int valuationVersion = 0;
    public String description = "910菜市场只收录基础原料、农渔牧物资、基础建材和家具装饰；工具、武器、护甲、机器与高级功能物品不进入交易目录。";
    public Map<String, Entry> items = new LinkedHashMap<>();
    private static volatile List<Item> cachedItems;
    private static volatile List<SearchEntry> cachedSearchIndex;
    private static final Map<String, List<Item>> GROUP_CACHE = new LinkedHashMap<>();
    private static List<ModEntry> cachedModEntries;
    private static final Map<String, List<Item>> SEARCH_CACHE =
            new LinkedHashMap<>(32, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, List<Item>> eldest) {
                    return size() > 32;
                }
            };

    public MarketCatalog() {
    }

    public static MarketCatalog load(Path file) {
        if (!Files.isRegularFile(file)) {
            return new MarketCatalog();
        }
        try {
            return loadChecked(file);
        } catch (Exception exception) {
            TownMarketMod.LOGGER.error("Failed to load 910 market catalog {}", file, exception);
            return new MarketCatalog();
        }
    }

    static MarketCatalog loadChecked(Path file) throws IOException {
        MarketCatalog catalog = GSON.fromJson(
                Files.readString(file, StandardCharsets.UTF_8),
                MarketCatalog.class
        );
        if (catalog == null) {
            throw new IOException("Empty market catalog: " + file);
        }
        if (catalog.items == null) {
            catalog.items = new LinkedHashMap<>();
        }
        catalog.items.entrySet().removeIf(entry ->
                entry.getKey() == null
                        || entry.getKey().isBlank()
                        || entry.getValue() == null
        );
        for (Map.Entry<String, Entry> mapEntry : catalog.items.entrySet()) {
            String itemId = mapEntry.getKey();
            Entry entry = mapEntry.getValue();
            if (entry.category == null) {
                entry.category = "";
            }
            if (!Double.isFinite(entry.basePrice)) {
                entry.basePrice = 0.5;
            }
            double minimum = "ae2:creative_energy_cell".equals(itemId) ? 0.0 : 0.5;
            entry.basePrice = Math.max(
                    minimum,
                    Math.min(MAX_BASE_PRICE, entry.basePrice)
            );
        }
        return catalog;
    }

    public void ensureInitialGeneration(Path file) {
        if (items.isEmpty() || !Files.isRegularFile(file)) {
            syncInstalledItems(file);
            return;
        }
        if (version < 8) {
            pruneDisallowedItems();
            syncInstalledItems(file);
            refreshCategories();
            version = 8;
            valuationVersion = 0;
            save(file);
        }
    }

    public int syncInstalledItems(Path file) {
        int added = 0;
        for (Item item : BuiltInRegistries.ITEM) {
            Identifier id = BuiltInRegistries.ITEM.getKey(item);
            if (id == null || !TownMarketMod.isBaseTradableId(id.toString())) {
                continue;
            }
            String itemId = id.toString();
            if (items.containsKey(itemId)) {
                continue;
            }
            Entry entry = new Entry();
            entry.category = MarketClassifier.classify(item);
            entry.basePrice = MarketState.basePrice(
                    itemId,
                    item.getDefaultInstance().getMaxStackSize()
            );
            entry.enabled = true;
            items.put(itemId, entry);
            added++;
        }
        if (added > 0) {
            valuationVersion = 0;
        }
        clearCache();
        save(file);
        return added;
    }

    public int revalueFromRecipes(net.minecraft.server.MinecraftServer server, Path file) {
        if (valuationVersion >= 5) {
            return 0;
        }
        int updates = MarketValuation.updateRecipeValues(this, server);
        valuationVersion = 5;
        for (Entry entry : items.values()) {
            if (entry != null) {
                entry.basePrice = Math.max(
                        0.5,
                        Math.min(MAX_BASE_PRICE, entry.basePrice)
                );
            }
        }
        save(file);
        return updates;
    }

    public Entry entry(String itemId) {
        Entry entry = items.get(itemId);
        return entry == null || !entry.enabled ? null : entry;
    }

    boolean hasProcurementItem(String itemId, ProcurementRules rules, Predicate<String> registered) {
        Entry entry = entry(itemId);
        return entry != null && rules.hasStage(entry.procurementStage) && registered.test(itemId)
                && (rules.tradeLimit(itemId, entry, true) > 0 || rules.tradeLimit(itemId, entry, false) > 0);
    }

    public boolean contains(String itemId) {
        return entry(itemId) != null;
    }

    private void refreshCategories() {
        for (Item item : BuiltInRegistries.ITEM) {
            Identifier id = BuiltInRegistries.ITEM.getKey(item);
            if (id == null) {
                continue;
            }
            Entry entry = items.get(id.toString());
            if (entry != null) {
                entry.category = MarketClassifier.classify(item);
            }
        }
    }

    private void pruneDisallowedItems() {
        items.entrySet().removeIf(entry ->
                entry.getKey() == null || !TownMarketMod.isBaseTradableId(entry.getKey())
        );
        clearCache();
    }

    public void save(Path file) {
        try {
            AtomicFiles.writeString(file, GSON.toJson(this), true);
        } catch (IOException exception) {
            TownMarketMod.LOGGER.error("Failed to save 910 market catalog {}", file, exception);
        }
    }

    static Group group(String reference) {
        String normalized = normalizeGroup(reference);
        for (Group group : groups()) {
            if (group.id().equals(normalized)) {
                return group;
            }
        }
        return null;
    }

    static String normalizeGroup(String reference) {
        String value = reference == null ? "all" : reference.toLowerCase(Locale.ROOT);
        if (value.startsWith("mod:")) {
            return value;
        }
        return switch (value) {
            case "architecture", "blocks", "wood" -> "building";
            case "ores", "mining", "materials" -> "materials";
            case "tools", "module_tools", "weapons", "wardrobe", "equipment" -> "equipment";
            case "fish", "fishing" -> "fish";
            case "farming", "crops", "seeds", "food", "ranch", "animals",
                    "products", "prepared_food" -> "food";
            case "furnishing" -> "furniture";
            case "ae2_processing", "ae2_network", "ae2_automation", "storage" -> "technology";
            case "exploration", "town_services" -> "general";
            default -> value;
        };
    }

    static List<Item> itemsForGroup(ServerPlayer player, String reference) {
        String cacheKey = reference == null ? "all" : reference.toLowerCase(Locale.ROOT);
        List<Item> cached = GROUP_CACHE.get(cacheKey);
        if (cached != null) {
            return cached;
        }
        boolean modLookup = cacheKey.startsWith("mod:");
        String family = modLookup ? cacheKey.substring(cacheKey.indexOf(':') + 1) : "";
        Group group = group(reference);
        String normalized = group == null ? normalizeGroup(reference) : group.id();
        List<Item> matches = new ArrayList<>();
        for (Item item : tradableItems()) {
            Identifier id = BuiltInRegistries.ITEM.getKey(item);
            if (id == null) {
                continue;
            }
            if (modLookup) {
                if (modFamily(id.getNamespace()).equals(family)) {
                    matches.add(item);
                }
                continue;
            }
            MarketCatalog.Entry entry = TownMarketMod.catalogEntry(id.toString());
            String itemCategory = entry == null ? "general" : entry.category;
            if (group != null
                    && !group.id().equals("all")
                    && !group.categories().contains(itemCategory)) {
                continue;
            }
            if (group == null
                    && !normalized.equals("all")
                    && !normalized.equals(itemCategory)) {
                continue;
            }
            matches.add(item);
        }
        List<Item> result = List.copyOf(matches);
        GROUP_CACHE.put(cacheKey, result);
        return result;
    }

    static List<ModEntry> modEntries(ServerPlayer player) {
        if (cachedModEntries != null) {
            return cachedModEntries;
        }
        Map<String, List<Item>> grouped = new LinkedHashMap<>();
        for (Item item : tradableItems()) {
            Identifier id = BuiltInRegistries.ITEM.getKey(item);
            if (id == null) {
                continue;
            }
            grouped.computeIfAbsent(modFamily(id.getNamespace()), ignored -> new ArrayList<>())
                    .add(item);
        }
        cachedModEntries = grouped.entrySet().stream()
                .filter(entry -> !entry.getValue().isEmpty())
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> new ModEntry(
                        entry.getKey(),
                        modLabel(entry.getKey()),
                        entry.getValue().getFirst(),
                        entry.getValue().size()
                ))
                .toList();
        return cachedModEntries;
    }

    static String modLabel(String family) {
        String localized = MarketLocalization.modName(family);
        if (!localized.isBlank()) {
            return localized;
        }
        String installedName = net.neoforged.fml.ModList.get()
                .getModContainerById(family)
                .map(container -> container.getModInfo().getDisplayName())
                .orElse("");
        if (!installedName.isBlank()) {
            return installedName;
        }
        return switch (family) {
            case "minecraft" -> "Minecraft";
            case "ae2" -> "Applied Energistics 2";
            case "sophisticatedstorage" -> "Sophisticated Storage";
            case "macaws" -> "Macaw建筑系列";
            case "farmersdelight" -> "Farmer's Delight";
            default -> family;
        };
    }

    private static String modFamily(String namespace) {
        String value = namespace.toLowerCase(Locale.ROOT);
        if (value.startsWith("ae2") || value.startsWith("aeinfinity")
                || value.startsWith("megacells") || value.startsWith("applied")) {
            return "ae2";
        }
        if (value.startsWith("sophisticated")) {
            return "sophisticatedstorage";
        }
        if (value.startsWith("mcw") || value.contains("macaw")) {
            return "macaws";
        }
        if (value.contains("farmersdelight") || value.contains("farmers_delight")) {
            return "farmersdelight";
        }
        return value;
    }

    static List<Item> search(ServerPlayer player, String query) {
        String cacheKey = query == null ? "" : query.toLowerCase(Locale.ROOT).trim();
        List<Item> cached = SEARCH_CACHE.get(cacheKey);
        if (cached != null) {
            return cached;
        }
        String needle = PinyinSearch.normalizeQuery(cacheKey);
        List<Item> matches = new ArrayList<>();
        for (SearchEntry entry : searchIndex()) {
            if (matches(entry.idIndex(), needle) || matches(entry.nameIndex(), needle)) {
                matches.add(entry.item());
            }
        }
        List<Item> result = List.copyOf(matches);
        SEARCH_CACHE.put(cacheKey, result);
        return result;
    }

    private static boolean matches(PinyinSearch.MatchIndex index, String needle) {
        return index.source().contains(needle)
                || index.pinyin().contains(needle)
                || index.initials().contains(needle);
    }

    static List<String> availableChannels(Group group) {
        if (group.id().equals("fish")) {
            return List.of("fishing");
        }
        if (group.id().equals("food")) {
            return List.of("farming", "ranch");
        }
        if (group.id().equals("furniture")) {
            return List.of("furnishing");
        }
        if (group.id().equals("technology")) {
            return List.of(
                    "module_ae_processing",
                    "module_ae_network",
                    "module_ae_automation",
                    "module_storage"
            );
        }
        if (group.id().equals("materials")) {
            return List.of("mining");
        }
        Set<String> channels = new LinkedHashSet<>();
        for (String category : group.categories()) {
            String channel = TownMarketMod.requiredChannel(category);
            channels.add(channel.isBlank() ? "basic" : channel);
        }
        return List.copyOf(channels);
    }

    static boolean isGroupUnlocked(ServerPlayer player, Group group) {
        if (group.id().equals("all") || group.id().equals("mods")) {
            return true;
        }
        if (TownMarketMod.procurementEnabled()) {
            return itemsForGroup(player, group.id()).stream().map(TownMarketMod::itemId)
                    .anyMatch(id -> TownMarketMod.isItemMarketUnlocked(player, id));
        }
        if (group.id().equals("building") || group.id().equals("materials")
                || group.id().equals("furniture")
                || group.id().equals("fish") || group.id().equals("food")) {
            // Each basic category has a small starter assortment even before
            // its specialist stage is unlocked.
            return true;
        }
        for (String channel : availableChannels(group)) {
            if (TownMarketMod.isChannelUnlocked(player, channel)) {
                return true;
            }
        }
        return false;
    }

    static List<Group> visibleGroups(ServerPlayer player) {
        return groups().stream()
                .filter(group -> isGroupUnlocked(player, group))
                .toList();
    }

    static String label(String reference) {
        Group group = group(reference);
        if (group != null) {
            return group.label();
        }
        return categoryName(normalizeGroup(reference));
    }

    static String categoryName(String category) {
        return switch (category) {
            case "building" -> "建筑材料";
            case "materials" -> "矿物材料";
            case "equipment" -> "工具装备";
            case "food" -> "食物农庄";
            case "beekeeping" -> "养蜂与蜂产";
            case "furniture" -> "家具陈设";
            case "technology" -> "科技存储";
            case "general" -> "探索与城镇";
            case "seeds" -> "种子";
            case "crops" -> "作物";
            case "fish" -> "鱼类";
            case "prepared_food" -> "料理成品";
            case "animals" -> "动物";
            case "products" -> "动物产品";
            case "ores" -> "矿物";
            case "wood" -> "木材";
            case "blocks" -> "基础建材";
            case "tools" -> "工具";
            case "farming" -> "农庄厨房";
            case "furnishing" -> "家具陈设";
            case "architecture" -> "城镇建材";
            case "exploration" -> "自然探索";
            case "wardrobe" -> "服饰护甲";
            case "town_services" -> "城镇服务";
            case "ae2_processing" -> "AE 压印基础";
            case "ae2_network" -> "AE 网络存储";
            case "ae2_automation" -> "AE 自动化";
            case "storage" -> "精妙存储";
            case "module_tools" -> "多功能工具";
            case "weapons" -> "武器";
            case "legend" -> "终局珍品";
            default -> category;
        };
    }

    private static List<Item> tradableItems() {
        List<Item> local = cachedItems;
        if (local != null) {
            return local;
        }
        synchronized (MarketCatalog.class) {
            if (cachedItems == null) {
                List<Item> discovered = new ArrayList<>();
                for (Item item : BuiltInRegistries.ITEM) {
                    Identifier id = BuiltInRegistries.ITEM.getKey(item);
                    if (id != null && TownMarketMod.isTradableId(id.toString())) {
                        discovered.add(item);
                    }
                }
                discovered.sort(Comparator.comparing(
                        item -> BuiltInRegistries.ITEM.getKey(item).toString()
                ));
                cachedItems = List.copyOf(discovered);
            }
            return cachedItems;
        }
    }

    private static List<SearchEntry> searchIndex() {
        List<SearchEntry> local = cachedSearchIndex;
        if (local != null) {
            return local;
        }
        synchronized (MarketCatalog.class) {
            if (cachedSearchIndex == null) {
                List<SearchEntry> prepared = new ArrayList<>();
                for (Item item : tradableItems()) {
                    Identifier id = BuiltInRegistries.ITEM.getKey(item);
                    if (id == null) {
                        continue;
                    }
                    String name = MarketLocalization.itemName(item.getDefaultInstance());
                    prepared.add(new SearchEntry(
                            item,
                            PinyinSearch.index(id.toString()),
                            PinyinSearch.index(name)
                    ));
                }
                cachedSearchIndex = List.copyOf(prepared);
            }
            return cachedSearchIndex;
        }
    }

    static void warmIndexes() {
        long started = System.nanoTime();
        int itemCount = tradableItems().size();
        searchIndex();
        for (Group group : groups()) {
            itemsForGroup(null, group.id());
        }
        modEntries(null);
        TownMarketMod.LOGGER.info(
                "910 market caches warmed: items={}, elapsedMs={}",
                itemCount,
                (System.nanoTime() - started) / 1_000_000L
        );
    }

    static void clearCache() {
        cachedItems = null;
        cachedSearchIndex = null;
        cachedModEntries = null;
        GROUP_CACHE.clear();
        SEARCH_CACHE.clear();
    }

    private record SearchEntry(
            Item item,
            PinyinSearch.MatchIndex idIndex,
            PinyinSearch.MatchIndex nameIndex
    ) {
    }

    public static final class Entry {
        public String category = "";
        String procurementStage;
        Integer dailyBuyLimit;
        Integer dailySellLimit;
        public double basePrice = 0.0;
        public boolean enabled = true;

        Integer procurementDailyLimit(boolean buying) {
            return buying ? dailyBuyLimit : dailySellLimit;
        }
    }
}

