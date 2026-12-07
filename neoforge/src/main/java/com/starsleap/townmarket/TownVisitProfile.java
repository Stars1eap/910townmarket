package com.starsleap.townmarket;

import java.util.LinkedHashSet;
import java.util.Set;

final class TownVisitProfile {
    enum Identity {
        TRAVELER("过路旅人", 1, "欢迎借道。沿主街进去，旅店里有热饮。"),
        TRADER("行商", 2, "阿九在等商队。大宗货物先到市场报备。"),
        SUPPLIER("补给帮手", 3, "来得正好。仓库总管和公会知道城里缺什么。"),
        EXPLORER("探访者", 2, "若你想打听附近旧迹，司祭和书记知道得最多。");

        final String title;
        final int standing;
        final String welcome;

        Identity(String title, int standing, String welcome) {
            this.title = title;
            this.standing = standing;
            this.welcome = welcome;
        }

        int affinity(String role) {
            return switch (this) {
                case TRAVELER -> role.equals("innkeeper") || role.equals("resident") ? 2 : 1;
                case TRADER -> role.equals("vendor") || role.equals("quartermaster") || role.equals("baker") ? 3 : 1;
                case SUPPLIER -> role.equals("quartermaster") || role.equals("guildmaster") || role.equals("fisher") ? 3 : 1;
                case EXPLORER -> role.equals("priest") || role.equals("clerk") || role.equals("gatekeeper") ? 3 : 1;
            };
        }
    }

    private Identity identity;
    private Set<String> contacts = new LinkedHashSet<>();

    Identity identity() {
        return identity;
    }

    boolean register(Identity choice) {
        if (identity != null || choice == null) return false;
        identity = choice;
        return true;
    }

    boolean meet(String role) {
        if (contacts == null) contacts = new LinkedHashSet<>();
        return contacts.add(role);
    }

    boolean knows(String role) {
        return contacts != null && contacts.contains(role);
    }

    int affinity(String role) {
        return !knows(role) ? -1 : identity == null ? 1 : identity.affinity(role);
    }
}
