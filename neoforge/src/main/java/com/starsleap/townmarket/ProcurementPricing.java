package com.starsleap.townmarket;

final class ProcurementPricing {
    static final Settings DEFAULTS = new Settings(4, 3, 85, 120, 20,
            new UnitLimits(1, 200), new UnitLimits(0.85, 10), 8, 8);
    private static final int MAX_DAILY_LIMIT = 4096;

    private ProcurementPricing() {}

    record Settings(int maxRisePercent, int maxFallPercent, int floorPercent, int ceilingPercent,
                    int returnPercent, UnitLimits purchaseUnitLimits, UnitLimits buybackUnitLimits,
                    Integer counterBuyDiscountPercent, Integer counterSellBonusPercent) {
        private static int counterPercent(Integer value, int fallback) {
            return value == null ? fallback : valid(value, 0, 20, fallback);
        }
        Settings effective() {
            return new Settings(valid(maxRisePercent, 2, 15, DEFAULTS.maxRisePercent),
                    valid(maxFallPercent, 2, 15, DEFAULTS.maxFallPercent),
                    valid(floorPercent, 60, 100, DEFAULTS.floorPercent),
                    valid(ceilingPercent, 100, 160, DEFAULTS.ceilingPercent),
                    valid(returnPercent, 10, 100, DEFAULTS.returnPercent),
                    UnitLimits.effective(purchaseUnitLimits, DEFAULTS.purchaseUnitLimits),
                    UnitLimits.effective(buybackUnitLimits, DEFAULTS.buybackUnitLimits),
                    counterPercent(counterBuyDiscountPercent, DEFAULTS.counterBuyDiscountPercent),
                    counterPercent(counterSellBonusPercent, DEFAULTS.counterSellBonusPercent));
        }

        private static int valid(int value, int min, int max, int fallback) {
            return value >= min && value <= max ? value : fallback;
        }
    }

    record UnitLimits(double min, double max) {
        private static UnitLimits effective(UnitLimits configured, UnitLimits defaults) {
            if (configured == null) {
                return defaults;
            }
            double min = valid(configured.min) ? configured.min : defaults.min;
            double max = valid(configured.max) ? configured.max : defaults.max;
            return min <= max ? new UnitLimits(min, max) : defaults;
        }

        private static boolean valid(double value) {
            return Double.isFinite(value) && value >= 0.50 && value <= 100_000;
        }

        long minCents() {
            return Math.round(min * 100);
        }

        long maxCents() {
            return Math.round(max * 100);
        }
    }

    private static long catalogBaseCents(MarketCatalog.Entry entry) {
        if (entry == null || !Double.isFinite(entry.basePrice) || entry.basePrice < 1.0
                || entry.basePrice > 100_000.0) {
            return 0;
        }
        return Math.round(entry.basePrice * 100);
    }

    static long baseCents(MarketCatalog.Entry entry, Settings rules) {
        long base = catalogBaseCents(entry);
        if (base == 0) {
            return 0;
        }
        UnitLimits limits = limitsFor(entry, rules);
        return Math.clamp(base, limits.minCents(), limits.maxCents());
    }

    private static UnitLimits limitsFor(MarketCatalog.Entry entry, Settings rules) {
        return dailyLimit(entry, false) > 0 ? rules.buybackUnitLimits : rules.purchaseUnitLimits;
    }

    static int dailyLimit(MarketCatalog.Entry entry, boolean buying) {
        if (catalogBaseCents(entry) == 0) {
            return 0;
        }
        int buyLimit = positiveLimit(entry.dailyBuyLimit);
        int sellLimit = positiveLimit(entry.dailySellLimit);
        if (buyLimit > 0 && sellLimit > 0) {
            return 0;
        }
        return buying ? buyLimit : sellLimit;
    }

    private static int positiveLimit(Integer value) {
        return value == null ? 0 : Math.clamp(value, 0, MAX_DAILY_LIMIT);
    }

    static long unitCents(MarketState.PriceData price, MarketCatalog.Entry entry, Settings rules) {
        long base = baseCents(entry, rules);
        return base > 0 && price.procurementBaseCents == base && price.procurementUnitCents > 0
                ? clamp(price.procurementUnitCents, base, rules, limitsFor(entry, rules)) : base;
    }

    static long quoteCents(MarketState.PriceData price, MarketCatalog.Entry entry, Settings rules,
                           boolean buying, int count) {
        return quoteCents(price, entry, rules, buying, count, false);
    }

    static long quoteCents(MarketState.PriceData price, MarketCatalog.Entry entry, Settings rules,
                           boolean buying, int count, boolean counter) {
        if (count <= 0 || dailyLimit(entry, buying) == 0) {
            return 0;
        }
        long unit = unitCents(price, entry, rules);
        if (counter) {
            int percentage = buying ? 100 - rules.counterBuyDiscountPercent : 100 + rules.counterSellBonusPercent;
            unit = clamp((unit * percentage + 50) / 100, baseCents(entry, rules), rules, limitsFor(entry, rules));
        }
        return unit * count;
    }

    static void advance(MarketState.PriceData price, MarketCatalog.Entry entry, Settings rules, long elapsed) {
        long base = baseCents(entry, rules);
        long unit = unitCents(price, entry, rules);
        UnitLimits limits = limitsFor(entry, rules);
        for (long day = 0; base > 0 && day < elapsed; day++) {
            long rise = unit * rules.maxRisePercent / 100;
            long fall = unit * rules.maxFallPercent / 100;
            long demand = day == 0 ? pressure(price.boughtToday, dailyLimit(entry, true), rise)
                    - pressure(price.soldToday, dailyLimit(entry, false), fall) : 0;
            long gap = base - unit;
            long drift = Long.signum(gap) * ((Math.abs(gap) * rules.returnPercent + 99) / 100);
            // Keep idle movement towards the base within the same daily price limits.
            long next = clamp(unit + Math.clamp(demand + drift, -fall, rise), base, rules, limits);
            if (day > 0 && next == unit) {
                break;
            }
            unit = next;
        }
        price.procurementBaseCents = base;
        price.procurementUnitCents = unit;
        price.boughtToday = 0;
        price.soldToday = 0;
    }

    private static long pressure(long traded, int limit, long swing) {
        return limit == 0 ? 0 : Math.clamp(traded, 0L, limit) * swing / limit;
    }

    private static long clamp(long unit, long base, Settings rules, UnitLimits limits) {
        long floor = Math.max(limits.minCents(), (base * rules.floorPercent + 99) / 100);
        long ceiling = Math.min(limits.maxCents(), base * rules.ceilingPercent / 100);
        return Math.clamp(unit, floor, ceiling);
    }
}
