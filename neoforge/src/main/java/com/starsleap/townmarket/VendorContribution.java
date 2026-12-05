package com.starsleap.townmarket;

final class VendorContribution {
    static final double REQUIRED = 100.0;

    private VendorContribution() {
    }

    static Result apply(double current, double donated, boolean rewarded) {
        double progress = Math.max(0.0, current) + Math.max(0.0, donated);
        if (!rewarded && progress >= REQUIRED) {
            return new Result(roundTwo(progress - REQUIRED), true);
        }
        return new Result(roundTwo(progress), false);
    }

    private static double roundTwo(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    record Result(double progress, boolean reward) {
    }
}
