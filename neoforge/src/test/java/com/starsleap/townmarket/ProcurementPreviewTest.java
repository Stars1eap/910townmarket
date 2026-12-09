package com.starsleap.townmarket;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.UUID;

public final class ProcurementPreviewTest {
    public static void main(String[] args) throws Exception {
        Path root = Files.createTempDirectory("910-procurement-test-").toRealPath();
        try {
            verifyFirstDayRollover(root);
            verifySlowerContribution(root);
            verifyWorldIsolationAndStages(root);
            verifyPricing(root);
            verifyAbsoluteLimits();
            verifyCounterPricingAndStock(root);
            verifyAjiuDailyStock(root);
            verifyVisitorProfiles(root);
            System.out.println("910 procurement preview isolation, progression, pricing and quota checks passed");
        } finally {
            try (var paths = Files.walk(root)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                    if (path.toRealPath().startsWith(root)) {
                        Files.deleteIfExists(path);
                    }
                }
            }
        }
    }

    private static void verifyFirstDayRollover(Path root) {
        Path file = root.resolve("first-day/data/townmarket910/teams.json");
        var actor = UUID.randomUUID();
        var store = TeamStore.load(file);
        var team = store.createTeam(actor, "Day zero");
        team.recordPurchase("minecraft:stone", 64);
        check(store.save(file), "persist first day's purchases");
        team = TeamStore.load(file).teamFor(actor);
        team.rollDay(1);
        check(team.tradePrice("minecraft:stone", false).boughtToday == 0, "day zero's quota is reset on day one");
    }

    private static void verifySlowerContribution(Path root) throws Exception {
        var base = root.resolve("contribution/data/townmarket910");
        var config = base.resolve("config");
        var rules = ProcurementRules.load(config);
        var id = UUID.randomUUID();
        var teamsFile = base.resolve("teams.json");
        var store = TeamStore.load(teamsFile);
        var progress = store.createTeam(id, "Test").procurement;
        progress.fortress = true;
        var farm = rules.contracts().getFirst();
        check(rules.nextContribution(progress, farm, 0) == 14, "first order is worth fourteen points");
        check(rules.recordDelivery(progress, farm, 0) == 14 && progress.contribution() == 14,
                "award agrees with preview and is reflected in the team total");
        check(rules.recordDelivery(progress, farm, 0) == 0, "cannot split or repeat a same-day contract");
        check(rules.nextContribution(progress, farm, 1) == 10, "a repeated contract earns less");
        for (int day = 1; day < 5; day++) rules.recordDelivery(progress, farm, day);
        check(progress.contribution() < 50 && !rules.qualified(progress), "five repeat orders no longer unlock the terminal");
        check(rules.nextContribution(progress, rules.contracts().get(1), 5)
                > rules.nextContribution(progress, farm, 5), "varied supplies earn more than the same staple");
        for (int day = 5; day < 35; day++) rules.recordDelivery(progress, farm, day);
        check(rules.qualified(progress), "steady farming still qualifies eventually");
        check(rules.nextContribution(progress, farm, 35) == 3, "late repeat orders reach the configured floor");
        check(store.save(teamsFile) && TeamStore.load(teamsFile).teamFor(id).procurement.contribution() == progress.contribution(),
                "earned rather than recomputed contribution persists");
        Path oldFile = base.resolve("legacy-teams.json");
        Files.writeString(oldFile, """
                {"teams":{"default":{"id":"default","procurement":{"counts":{"farm":5},"fortress":true}}}}
                """);
        var legacy = TeamStore.load(oldFile).teams.get(TeamStore.DEFAULT_TEAM_ID).procurement;
        check(legacy.contribution() == 100 && rules.qualified(legacy), "upgrading preserves previously earned qualification");
        check(rules.recordDelivery(legacy, farm, 5) == 3 && legacy.contribution() == 103, "subsequent orders use the new rule");
        Path custom = root.resolve("contribution-custom/data/townmarket910/config");
        Files.createDirectories(custom);
        Files.writeString(custom.resolve("910-procurement-preview.json"), "{\"contribution\":{\"first\":9}}");
        check(ProcurementRules.load(custom).nextContribution(new ProcurementRules.Progress(), farm, 0) == 9
                && rules.nextContribution(new ProcurementRules.Progress(), farm, 0) == 14, "world-scoped contribution overrides");
    }

    private static void verifyVisitorProfiles(Path root) {
        UUID player = UUID.randomUUID();
        UUID otherPlayer = UUID.randomUUID();
        Path world = root.resolve("visitor-first/data/townmarket910/teams.json");
        var store = TeamStore.load(world);
        var visitor = store.visitor(player);
        check(visitor.meetPerson("first-guard", "白砚", "guard")
                && visitor.meetPerson("second-guard", "秦禾", "guard"), "guards have separate records");
        check(visitor.discuss("first-guard", 0) && !visitor.discuss("first-guard", 0)
                && visitor.discuss("second-guard", 0), "each topic counts once per person");
        check(visitor.discuss("first-guard", 1) && store.save(world), "visitor conversations can be saved");
        var loadedVisitor = TeamStore.load(world).visitor(player);
        check(loadedVisitor.affinity(loadedVisitor.person("first-guard")) == 3
                && loadedVisitor.affinity(loadedVisitor.person("second-guard")) == 2,
                "personal relationships persist separately");
        check(TeamStore.load(world).visitor(otherPlayer).person("first-guard") == null
                && TeamStore.load(root.resolve("independent/data/townmarket910/teams.json"))
                        .visitor(player).person("first-guard") == null,
                "personal relationships stay with the player and world");
        check(visitor.identity() == null && visitor.affinity("vendor") == -1,
                "an untouched visitor starts with unknown contacts");
        check(visitor.register(TownVisitProfile.Identity.TRADER)
                && !visitor.register(TownVisitProfile.Identity.SUPPLIER), "registration cannot be repeated for other bonuses");
        check(visitor.meet("vendor") && !visitor.meet("vendor") && visitor.affinity("vendor") == 3
                && visitor.affinity("priest") == -1, "identity affects initial standing only after meeting each contact");
        check(store.visitor(otherPlayer).identity() == null && store.save(world), "visitors use separate profiles");
        var saved = TeamStore.load(world).visitor(player);
        check(saved.identity() == TownVisitProfile.Identity.TRADER && saved.knows("vendor") && saved.affinity("vendor") == 3,
                "registration and first contact persist across restart");
        var otherWorld = TeamStore.load(root.resolve("visitor-second/data/townmarket910/teams.json")).visitor(player);
        check(!otherWorld.knows("vendor") && otherWorld.identity() == null, "visitor records are isolated by world");
    }

    private static void verifyAjiuDailyStock(Path root) throws Exception {
        Path first = root.resolve("ajiu-first/data/townmarket910");
        Path second = root.resolve("ajiu-second/data/townmarket910");
        var settings = ProcurementRules.load(first.resolve("config")).ajiuSettings();
        Path teams = first.resolve("teams.json");
        var firstStore = TeamStore.load(teams);
        var stock = firstStore.ajiuStock();
        long beforeMidnight = 17_999L;
        long midnight = 18_000L;
        check(stock.refresh(beforeMidnight, settings, 910L, (item, stage) -> true), "first visit stocks the shop");
        var initial = stock.offers();
        check(initial.size() == 8, "daily shop has five basic, two workshop and one rare item");
        String item = initial.keySet().iterator().next();
        int quantity = initial.get(item);
        long day = stock.day();
        check(stock.take(item, quantity) && !stock.take(item, 1), "world stock can sell out and cannot underflow");
        check(stock.listed(item) && stock.remaining(item) == 0, "sold-out items keep their card");
        check(!stock.refresh(beforeMidnight, settings, 910L, (id, stage) -> true), "reopening does not refill stock");
        check(firstStore.save(teams), "stock saves with team balances and orders");
        var reloaded = TeamStore.load(teams).ajiuStock();
        check(!reloaded.refresh(beforeMidnight, settings, 910L, (id, stage) -> true)
                && reloaded.remaining(item) == 0, "same-day restart preserves stock");
        var otherWorld = TeamStore.load(second.resolve("teams.json")).ajiuStock();
        check(otherWorld.refresh(beforeMidnight, settings, 910L, (id, stage) -> true)
                && otherWorld.offers().equals(initial), "same seed does not share purchases across saves");
        check(reloaded.refresh(midnight, settings, 910L, (id, stage) -> true)
                && reloaded.day() == day + 1 && !reloaded.offers().keySet().equals(initial.keySet())
                && reloaded.offers().values().stream().allMatch(amount -> amount > 0), "midnight rotates and refills the shop");
        check(!reloaded.refresh(beforeMidnight, settings, 910L, (id, stage) -> true),
                "moving the server clock backward cannot refill the shop");
        var limited = TeamStore.load(root.resolve("ajiu-limited/teams.json")).ajiuStock();
        limited.refresh(midnight, settings, 910L, (id, stage) -> ProcurementRules.BASIC.equals(stage));
        check(limited.offers().size() == 5, "ineligible catalog items are excluded before selection");
        check(!TownCounter.permitsAjiuPurchase(19, ProcurementRules.BASIC, false)
                && TownCounter.permitsAjiuPurchase(20, ProcurementRules.BASIC, false)
                && !TownCounter.permitsAjiuPurchase(320, ProcurementRules.RARE, false)
                && TownCounter.permitsAjiuPurchase(320, ProcurementRules.RARE, true),
                "basic goods open at 20 affinity and rare goods still require their procurement stage");
        check(otherWorld.refresh(24_000L, settings, 910L, (id, stage) -> true)
                && otherWorld.day() == day + 1, "sleep can skip over midnight into the next stock day");
        check(!otherWorld.refresh(41_999L, settings, 910L, (id, stage) -> true)
                && otherWorld.refresh(42_000L, settings, 910L, (id, stage) -> true),
                "morning does not move the midnight reset boundary");
        String customConfig = "{\"ajiuStock\":{\"basic\":[\"minecraft:sand\"]}}";
        Path config = second.resolve("config");
        Files.createDirectories(config);
        Files.writeString(config.resolve("910-procurement-preview.json"), customConfig);
        var customSettings = ProcurementRules.load(config).ajiuSettings();
        check(customSettings.size() == 1 && customSettings.get("basic").equals(java.util.List.of("minecraft:sand"))
                && ProcurementRules.load(first.resolve("config")).ajiuSettings().equals(settings),
                "custom stock pools stay scoped to their own world");
    }

    private static void verifyWorldIsolationAndStages(Path root) throws Exception {
        Path first = root.resolve("first/data/townmarket910");
        Path second = root.resolve("second/data/townmarket910");
        Path firstConfig = first.resolve("config");
        Path secondConfig = second.resolve("config");
        check(!ProcurementRules.load(firstConfig).enabled(), "preview defaults to disabled");
        Path settings = firstConfig.resolve("910-procurement-preview.json");
        Files.writeString(settings, """
                {"enabled":true,"branches":{"module_ae2":{"requiresMod":"ae2","deliveries":20}}}
                """);
        ProcurementRules rules = ProcurementRules.load(firstConfig);
        check(rules.enabled(), "first world can opt in");
        String migratedSettings = Files.readString(settings);
        check(migratedSettings.contains("\"qualifications\"") && migratedSettings.contains("\"contracts\""),
                "older world settings expose the new options while preserving the opt-in");
        check(!ProcurementRules.load(secondConfig).enabled(), "first world setting does not affect second world");
        check(Files.notExists(secondConfig.resolve("910-procurement-catalog.json")), "disabled world has no preview catalog");

        Path legacyCatalog = firstConfig.resolve("910-market-catalog.json");
        String oldGoods = "{\"items\":{\"minecraft:iron_ingot\":{\"basePrice\":80}}}";
        Files.writeString(legacyCatalog, oldGoods);
        Path firstCatalogFile = firstConfig.resolve("910-procurement-catalog.json");
        Files.writeString(firstCatalogFile, "{\"version\":8,\"items\":{}}");
        Path secondCatalogFile = ProcurementRules.catalogFile(secondConfig);
        MarketCatalog migrated = MarketCatalog.load(ProcurementRules.catalogFile(firstConfig));
        MarketCatalog fresh = MarketCatalog.load(secondCatalogFile);
        check(migrated.version == 11 && migrated.items.size() == 54 && fresh.items.size() == 54,
                "both the former empty default and a fresh world receive the curated catalog");
        check(migrated.entry("minecraft:iron_ingot").procurementDailyLimit(true) == 64,
                "configured purchase quota is loaded from the world file");
        check(migrated.entry("minecraft:iron_ingot").procurementDailyLimit(false) == 0,
                "purchased iron is never an eligible buyback item");
        check("module_ae2".equals(migrated.entry("ae2:fluix_crystal").procurementStage)
                && migrated.hasProcurementItem("ae2:fluix_crystal", rules, "ae2:fluix_crystal"::equals)
                && !migrated.hasProcurementItem("ae2:fluix_crystal", rules, item -> false),
                "catalog availability depends on the registered item ID");
        var alias = new MarketCatalog.Entry();
        alias.procurementStage = "module_ae2";
        alias.basePrice = 4;
        alias.dailyBuyLimit = 16;
        migrated.items.put("independent_namespace:processor", alias);
        check(migrated.hasProcurementItem("independent_namespace:processor", rules,
                "independent_namespace:processor"::equals), "the item namespace need not match the configured branch");
        check(!migrated.hasProcurementItem("independent_namespace:unlisted", rules, item -> true),
                "discovery never imports unlisted registered items");
        for (var contract : rules.contracts()) {
            check(migrated.entry(contract.itemId()) == null, "default goods exclude contract inputs");
        }
        Files.writeString(firstCatalogFile, """
                {"version":8,"items":{"minecraft:iron_ingot":{"basePrice":80,"procurementStage":"workshop",
                "dailyBuyLimit":7,"dailySellLimit":3}}}
                """);
        MarketCatalog firstCatalog = MarketCatalog.load(ProcurementRules.catalogFile(firstConfig));
        var customIron = firstCatalog.entry("minecraft:iron_ingot");
        check(firstCatalog.items.size() == 1 && "workshop".equals(customIron.procurementStage)
                && customIron.basePrice == 80 && customIron.procurementDailyLimit(true) == 7
                && customIron.procurementDailyLimit(false) == 3, "custom goods, prices and quotas survive reopening the world");
        check(!firstCatalog.hasProcurementItem("minecraft:iron_ingot", rules, item -> true),
                "an unsafe two-way entry is unavailable while its configuration is preserved");
        check(MarketCatalog.load(secondCatalogFile).entry("minecraft:iron_ingot").basePrice == 10,
                "editing one world does not change the other world's iron price");
        Files.writeString(firstCatalogFile, "{\"version\":9,\"items\":{}}");
        check(MarketCatalog.load(ProcurementRules.catalogFile(firstConfig)).items.isEmpty(),
                "a catalog deliberately emptied after stocking stays empty");
        check(oldGoods.equals(Files.readString(legacyCatalog)), "legacy catalog was preserved");

        UUID founder = UUID.randomUUID();
        UUID partner = UUID.randomUUID();
        Path firstStoreFile = first.resolve("teams.json");
        Path secondStoreFile = second.resolve("teams.json");
        TeamStore store = TeamStore.load(firstStoreFile);
        MarketState team = store.createTeam(founder, "采购测试");
        check(store.joinTeam(partner, team), "second player joined the same team");
        var progress = team.procurement;
        check(!rules.qualified(progress), "new team cannot craft");
        for (var contract : rules.contracts()) {
            check(rules.recordDelivery(progress, contract, 0) == 14, "first orders can be delivered once per day");
            check(rules.reservedForContracts(contract.itemId()), "contract inputs are reserved from direct purchase");
            check(rules.recordDelivery(store.teamFor(partner).procurement, contract, 0) == 0, "same-day quota is shared by team");
        }
        check(progress.contribution() == 56 && !rules.qualified(progress), "four contracts do not qualify");
        for (int day = 1; day < 4; day++) for (var contract : rules.contracts()) {
            check(rules.recordDelivery(progress, contract, day) > 0, "next day clears individual delivery quotas");
        }
        check(progress.total() == 16 && progress.contribution() >= 100 && !rules.qualified(progress),
                "contribution alone does not replace the fortress milestone");
        progress.fortress = true;
        check(rules.qualified(progress) && rules.allows(progress, "basic"), "qualified with threshold plus fortress");
        check(rules.allows(progress, "workshop") && rules.allows(progress, "rare"), "stage requirements still use completed contracts");
        check(!rules.allows(progress, "module_ae2"), "optional branch still needs its delivery threshold");
        var farm = rules.contracts().getFirst();
        MarketState otherTeam = store.createTeam(UUID.randomUUID(), "另一采购组");
        check(rules.recordDelivery(otherTeam.procurement, farm, 1) == 14, "another team has its own quota for the same contract");
        for (int day : new int[]{4, 5, 6, 15}) {
            check(rules.recordDelivery(progress, farm, day) > 0, "repeat farming can advance later stages");
        }
        check(rules.allows(progress, "module_ae2"), "optional branch opens at twenty without a mod-ID prerequisite");
        check(!rules.allows(progress, "unknown"), "unconfigured stage cannot authorize goods");
        check(!ProcurementRules.load(secondConfig).allows(progress, "basic"), "disabled world cannot grant preview stages");

        team.recordPurchase("minecraft:iron_ingot", 16, true);
        store.teamFor(partner).recordPurchase("minecraft:iron_ingot", 10, true);
        check(team.tradePrice("minecraft:iron_ingot", true).boughtToday == 26,
                "ordinary and AE purchases recorded by team members share the same item counter");
        check(progress.total() == 20, "purchases do not count as contracts");
        store.procurementSuspensions.add(partner.toString());
        check(store.save(firstStoreFile), "world persistence saved");
        TeamStore reopened = TeamStore.load(firstStoreFile);
        check(reopened.teamFor(partner).procurement.total() == 20, "shared contribution survives save and reopen");
        check(rules.rare(reopened.teamFor(partner).procurement), "milestones survive save and reopen");
        check(!reopened.teamFor(partner).procurement.canDeliver(farm, 15), "shared cooldown survives save and reopen");
        check(reopened.procurementSuspensions.contains(partner.toString()), "suspension survives save and reopen");
        TeamStore otherWorld = TeamStore.load(secondStoreFile);
        check(!otherWorld.hasTeam(founder) && otherWorld.defaultTeam().procurement.total() == 0,
                "same player in another world has no first-world contribution");
        check(otherWorld.procurementSuspensions.isEmpty(), "suspension stays in the first world");

        Files.writeString(settings, """
                {"enabled":true,"qualifications":{"terminalContribution":60},
                "contracts":{"farm":{"itemId":"minecraft:carrot","amount":40,"payout":115},
                "fishing":{"itemId":"minecraft:cod","amount":12,"payout":100},
                "ranch":{"itemId":"minecraft:leather","amount":12,"payout":125}},
                "pricing":{"maxRisePercent":6,"floorPercent":30,"purchaseUnitLimits":{"min":2,"max":150}}}
                """);
        var customized = ProcurementRules.load(firstConfig);
        var farmOverride = customized.contracts().getFirst();
        check(farmOverride.amount() == 40 && farmOverride.payout() == 115
                && customized.reservedForContracts("minecraft:carrot")
                && !customized.reservedForContracts("minecraft:wheat"), "contract overrides drive both hand-in and purchase exclusion");
        check(customized.contracts().get(1).itemId().equals("minecraft:salmon")
                && customized.contracts().get(2).itemId().equals("minecraft:leather")
                && customized.contracts().get(2).payout() == 125, "only untouched contract defaults are updated");
        check(customized.tradeLimit("minecraft:carrot", alias, true) == 0,
                "contract items cannot be bought even as explicitly configured listings");
        var otherPricing = ProcurementRules.load(secondConfig).pricing();
        check(customized.pricing().maxRisePercent() == 6 && customized.pricing().floorPercent() == 85
                && customized.pricing().purchaseUnitLimits().minCents() == 200
                && customized.pricing().purchaseUnitLimits().maxCents() == 15000
                && customized.pricing().buybackUnitLimits().maxCents() == 1000
                && otherPricing.maxRisePercent() == 4 && otherPricing.purchaseUnitLimits().maxCents() == 20000,
                "absolute limit overrides and pricing validation are local to the save");
        check(Files.readString(settings).contains("\"buybackUnitLimits\""),
                "existing pricing files receive any missing absolute limit settings");
        var shortProgress = new ProcurementRules.Progress();
        shortProgress.fortress = true;
        for (int day = 0; day < 20; day++) {
            check(customized.recordDelivery(shortProgress, farmOverride, day) > 0, "configured contract earns ordinary progression");
        }
        check(customized.qualified(shortProgress) && shortProgress.contribution() < rules.qualifications().terminalContribution(), "world-specific qualification is respected");
        check(ProcurementRules.load(secondConfig).qualifications().terminalContribution() == 100,
                "other world keeps its qualification defaults");
    }

    private static void verifyPricing(Path root) throws Exception {
        Path first = root.resolve("first/data/townmarket910");
        Path second = root.resolve("second/data/townmarket910");
        MarketCatalog catalog = MarketCatalog.load(ProcurementRules.catalogFile(second.resolve("config")));
        var settings = ProcurementPricing.DEFAULTS;
        for (var listing : catalog.items.entrySet()) {
            var entry = listing.getValue();
            int buyLimit = ProcurementPricing.dailyLimit(entry, true);
            int sellLimit = ProcurementPricing.dailyLimit(entry, false);
            check((buyLimit != 0) != (sellLimit != 0), listing.getKey() + " has exactly one trade direction");
            boolean buying = buyLimit > 0;
            var price = new MarketState.PriceData();
            long base = ProcurementPricing.baseCents(entry, settings);
            for (int day = 0; day < 90; day++) {
                long before = ProcurementPricing.unitCents(price, entry, settings);
                price.boughtToday = buyLimit;
                price.soldToday = sellLimit;
                ProcurementPricing.advance(price, entry, settings, 1);
                long after = ProcurementPricing.unitCents(price, entry, settings);
                check(after * 100 >= base * 85 && after * 100 <= base * 120, "price stays within band");
                check(after * 100 >= before * 97 && after * 100 <= before * 104, "daily bounds hold to the cent");
                check(buying ? after >= base : after <= base, "volume pushes the listing in the expected direction");
                long one = ProcurementPricing.quoteCents(price, entry, settings, buying, 1);
                check(one * 17 == ProcurementPricing.quoteCents(price, entry, settings, buying, 17),
                        "splitting a settled quote cannot change the price");
                check(ProcurementPricing.quoteCents(price, entry, settings, !buying, 17) == 0,
                        "reverse trade stays closed at every price");
            }
            ProcurementPricing.advance(price, entry, settings, 1000);
            check(ProcurementPricing.unitCents(price, entry, settings) == base, "idle quote returns to base");
        }
        check(catalog.entry("minecraft:emerald") == null, "default procurement excludes villager currency");
        check(ProcurementPricing.dailyLimit(catalog.entry("minecraft:rotten_flesh"), false) == 32,
                "default buyback is active and bounded");

        String iron = "minecraft:iron_ingot";
        var team = new MarketState();
        team.recordPurchase(iron, 64, true);
        check(team.rollProcurementDay(1, catalog, settings), "first procurement day rolls over from day zero");
        var price = team.tradePrice(iron, true);
        check(price.boughtToday == 0 && ProcurementPricing.unitCents(price, catalog.entry(iron), settings) == 1040,
                "day zero volume raises the quote only after rollover");
        team.recordPurchase(iron, 12, true);
        check(!team.rollProcurementDay(0, catalog, settings) && !team.rollProcurementDay(1, catalog, settings)
                && price.boughtToday == 12 && team.tradePrice(iron, false).boughtToday == 0,
                "same-day repeat, clock rollback and legacy mode cannot reset preview quota");
        team.setBalance(MarketState.MAX_BALANCE);
        long before = team.balanceCents();
        check(team.spendBalance(0.01) && team.balanceCents() == before - 1, "wallet debits a cent even at maximum balance");
        team.addBalance(0.01);
        check(team.balanceCents() == before, "matching refund restores the exact balance");
        team.setBalance(10.40);
        check(!team.spendBalance(10.41) && team.balanceCents() == 1040, "insufficient funds cannot debit partially");
        team.setBalance(52);
        check(team.spendBalance(52), "reserve five items before delivery");
        team.addBalance(52 - 20.80);
        check(team.balanceCents() == 3120, "refund only the three undelivered items");
        Path saved = first.resolve("price-test.json");
        team.save(saved);
        MarketState reopened = MarketState.load(saved);
        var restored = reopened.tradePrice(iron, true);
        check(restored.boughtToday == 12 && restored.procurementUnitCents == 1040
                && reopened.balanceCents() == 3120, "wallet, quota and quote survive reload");
        MarketState otherWorld = MarketState.load(second.resolve("price-test.json"));
        check(otherWorld.tradePrice(iron, true).boughtToday == 0 && otherWorld.balanceCents() == 0
                && ProcurementPricing.unitCents(otherWorld.tradePrice(iron, true), catalog.entry(iron), settings) == 1000,
                "price history and balances stay isolated by world");
    }

    private static void verifyAbsoluteLimits() {
        var defaults = ProcurementPricing.DEFAULTS;
        var buy = new MarketCatalog.Entry();
        buy.dailyBuyLimit = 8;
        buy.basePrice = 199;
        var high = new MarketState.PriceData();
        high.boughtToday = 8;
        ProcurementPricing.advance(high, buy, defaults, 1);
        check(ProcurementPricing.unitCents(high, buy, defaults) == 20000,
                "absolute ceiling overrides a wider relative band");
        check(ProcurementPricing.quoteCents(high, buy, defaults, true, 8) == 160000,
                "bulk totals use the capped per-item quote");
        buy.basePrice = 500;
        check(ProcurementPricing.unitCents(high, buy, defaults) == 20000,
                "base above ceiling anchors to the absolute ceiling");

        var tight = new ProcurementPricing.Settings(4, 3, 85, 120, 20,
                new ProcurementPricing.UnitLimits(2, 100), new ProcurementPricing.UnitLimits(0.99, 4), null, null).effective();
        buy.basePrice = 1.20;
        check(ProcurementPricing.unitCents(new MarketState.PriceData(), buy, tight) == 200,
                "base below floor anchors to the absolute floor");
        var sell = new MarketCatalog.Entry();
        sell.dailySellLimit = 8;
        sell.basePrice = 1;
        var low = new MarketState.PriceData();
        low.soldToday = 8;
        ProcurementPricing.advance(low, sell, tight, 1);
        check(ProcurementPricing.quoteCents(low, sell, tight, false, 1) == 99,
                "absolute floor overrides the relative band for buyback quotes");
        low.procurementUnitCents = 85;
        check(ProcurementPricing.unitCents(low, sell, tight) == 99,
                "saved quote obeys changed bounds before the next daily settlement");
        sell.basePrice = 12;
        check(ProcurementPricing.unitCents(low, sell, tight) == 400,
                "buyback ceiling uses its own configured range");
        var invalid = new ProcurementPricing.Settings(4, 3, 85, 120, 20,
                new ProcurementPricing.UnitLimits(4, 2), null, null, null).effective();
        check(invalid.purchaseUnitLimits().equals(defaults.purchaseUnitLimits())
                && invalid.buybackUnitLimits().equals(defaults.buybackUnitLimits()),
                "inverted or missing ranges fall back to safe defaults");
    }

    private static void verifyCounterPricingAndStock(Path root) throws Exception {
        Path directory = root.resolve("second/data/townmarket910/config");
        var settings = ProcurementRules.load(directory).pricing();
        MarketCatalog catalog = MarketCatalog.load(ProcurementRules.catalogFile(directory));
        for (var listing : catalog.items.entrySet()) {
            var entry = listing.getValue();
            boolean buying = ProcurementPricing.dailyLimit(entry, true) > 0;
            var price = new MarketState.PriceData();
            for (int day = 0; day < 40; day++) {
                long terminal = ProcurementPricing.quoteCents(price, entry, settings, buying, 1, false);
                long counter = ProcurementPricing.quoteCents(price, entry, settings, buying, 1, true);
                check(buying ? counter <= terminal : counter >= terminal, "counter must favor the visiting player");
                var limits = buying ? settings.purchaseUnitLimits() : settings.buybackUnitLimits();
                check(counter >= limits.minCents() && counter <= limits.maxCents(), "counter obeys the same hard limits");
                check(ProcurementPricing.quoteCents(price, entry, settings, buying, 16, true) == counter * 16,
                        "local discount is rounded per item and cannot be exploited by splitting orders");
                check(ProcurementPricing.quoteCents(price, entry, settings, !buying, 1, true) == 0,
                        "local bonus cannot open a reverse trade");
                price.boughtToday = ProcurementPricing.dailyLimit(entry, true);
                price.soldToday = ProcurementPricing.dailyLimit(entry, false);
                ProcurementPricing.advance(price, entry, settings, 1);
            }
        }
        var price = new MarketState.PriceData();
        check(ProcurementPricing.quoteCents(price, catalog.entry("minecraft:iron_ingot"), settings, true, 1, true) == 920,
                "10 credits at the terminal quotes 9.20 at the counter");
        check(ProcurementPricing.quoteCents(price, catalog.entry("minecraft:rotten_flesh"), settings, false, 1, true) == 108,
                "1 credit at the terminal quotes 1.08 at the counter");
        check(!TownCounter.permitsStock("innkeeper", "minecraft:bread", 0, "basic", true)
                && TownCounter.permitsStock("innkeeper", "minecraft:bread", 20, "basic", false),
                "simple supplies open at first shared affinity tier");
        check(!TownCounter.permitsStock("innkeeper", "minecraft:cooked_cod", 99, "basic", true)
                && TownCounter.permitsStock("innkeeper", "minecraft:cooked_cod", 100, "basic", true),
                "innkeeper fish requires additional affinity and unlocked market stage");
        check(!TownCounter.permitsStock("innkeeper", "minecraft:iron_ingot", 320, "basic", true)
                && !TownCounter.permitsStock("guildmaster", "minecraft:shulker_shell", 320, "rare", false)
                && TownCounter.permitsStock("guildmaster", "minecraft:shulker_shell", 320, "rare", true),
                "fixed shelves and rare stage cannot be bypassed by affinity or opening another shop");
        check(!TownCounter.hasShop("captain") && TownCounter.hasShop("fisher"), "service roles can remain non-trading");
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
