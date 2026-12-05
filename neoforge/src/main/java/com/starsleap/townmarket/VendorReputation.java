package com.starsleap.townmarket;

final class VendorReputation {
    private static final double[] THRESHOLDS = {20.0, 60.0, 90.0};

    private VendorReputation() {
    }

    static int tier(double progress) {
        int tier = 0;
        for (double threshold : THRESHOLDS) {
            if (progress >= threshold) {
                tier++;
            }
        }
        return tier;
    }

    static String tierName(double progress) {
        return switch (tier(progress)) {
            case 1 -> "熟客";
            case 2 -> "常客";
            case 3 -> "内圈客人";
            default -> "陌生商客";
        };
    }

    static double contributionGain(double value, int count) {
        double amountFactor = Math.sqrt(Math.max(0.0, value));
        double countFactor = Math.min(64, Math.max(1, count)) * 0.045;
        return Math.max(0.5, Math.min(12.0, 1.2 + amountFactor * 0.38 + countFactor));
    }

    static int dailyStockCount(double progress) {
        return 8 + tier(progress);
    }

    static double salvageMultiplier(double progress) {
        return 0.24 + tier(progress) * 0.045;
    }

    static double giftGain(String itemId) {
        String value = itemId.toLowerCase(java.util.Locale.ROOT);
        if (value.endsWith(":netherite_ingot")
                || value.endsWith(":netherite_scrap")
                || value.endsWith(":diamond_block")
                || value.endsWith(":emerald_block")
                || value.endsWith(":nether_star")) {
            return 6.0;
        }
        if (value.endsWith(":diamond")
                || value.endsWith(":emerald")
                || value.endsWith(":gold_block")) {
            return 4.0;
        }
        return 2.0;
    }
}
