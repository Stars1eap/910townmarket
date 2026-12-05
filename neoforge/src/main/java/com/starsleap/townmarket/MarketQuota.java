package com.starsleap.townmarket;

final class MarketQuota {
    private MarketQuota() {
    }

    static int dailyLimit(
            String category,
            String specialChannel,
            boolean starter,
            double basePrice
    ) {
        if ("legend".equals(specialChannel)) {
            return 4;
        }
        if ("end".equals(specialChannel)) {
            return 12;
        }
        if ("nether".equals(specialChannel)) {
            return 24;
        }
        if (starter) {
            return 64;
        }
        return switch (category) {
            case "building", "architecture", "furniture", "furnishing" -> 96;
            case "fish", "food", "beekeeping", "crops", "seeds",
                    "prepared_food" -> 64;
            case "materials", "ores" -> basePrice >= 500.0
                    ? 16
                    : basePrice >= 100.0 ? 32 : 64;
            case "general", "exploration" -> 48;
            default -> 32;
        };
    }
}
