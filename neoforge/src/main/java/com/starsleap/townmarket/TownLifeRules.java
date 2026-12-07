package com.starsleap.townmarket;

import java.util.Set;

final class TownLifeRules {
    private TownLifeRules() {}

    enum Stage {
        START("vendor", "打听北门旧灯", null),
        INN("innkeeper", "从旅店取回旧灯零件", null),
        FORGE("blacksmith", "把旧灯零件交给铁匠", "旧灯零件"),
        GATE("gatekeeper", "把修好的灯送到北门", "修好的北门灯"),
        RETURN("vendor", "回市政厅告诉阿玖北门已经换灯", null),
        DONE("", "", null);

        final String speaker;
        final String option;
        private final String parcel;

        Stage(String speaker, String option, String parcel) {
            this.speaker = speaker;
            this.option = option;
            this.parcel = parcel;
        }

        String parcel() { return parcel; }

        boolean available(Set<String> posts) {
            if (this == DONE) return false;
            for (Stage stage : values()) {
                if (stage != DONE && stage.ordinal() >= ordinal() && !posts.contains(stage.speaker)) return false;
            }
            return true;
        }

        Stage advance(String role, Set<String> posts) {
            return speaker.equals(role) && available(posts) ? values()[ordinal() + 1] : null;
        }

        static Stage read(String value) {
            if (value == null) return START;
            try { return valueOf(value); } catch (IllegalArgumentException ignored) { return START; }
        }
    }
}
