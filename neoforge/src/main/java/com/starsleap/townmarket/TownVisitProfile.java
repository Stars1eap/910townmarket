package com.starsleap.townmarket;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

final class TownVisitProfile {
    enum Identity {
        TRAVELER("过路旅人", 1, "欢迎借道。沿主街进去，旅店里有热饮。"),
        TRADER("行商", 2, "阿玖在等商队。大宗货物先到市场报备。"),
        SUPPLIER("补给帮手", 3, "来得正好。仓库总管和公会知道城里缺什么。"),
        EXPLORER("探访者", 2, "若你想打听附近旧迹，可以问遗迹里的司祭和北门值守。");

        String gateTitle() {
            return switch (this) {
                case TRAVELER -> "路过但想吃两口的闲人";
                case TRADER -> "猪灵公司离职采购员";
                case SUPPLIER -> "末地团建幸存者";
                case EXPLORER -> "末影龙差评售后专员";
            };
        }

        int gateAffinity() { return 2 + ordinal() * 2; }

        String requirement() {
            return switch (this) {
                case TRAVELER -> "无进度要求";
                case TRADER -> "曾获得下界合金升级锻造模板";
                case SUPPLIER -> "曾进入末地";
                case EXPLORER -> "曾击败末影龙";
            };
        }

        boolean eligible(boolean template, boolean end, boolean dragon) {
            return switch (this) {
                case TRAVELER -> true;
                case TRADER -> template;
                case SUPPLIER -> end;
                case EXPLORER -> dragon;
            };
        }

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
                case EXPLORER -> role.equals("priest") || role.equals("gatekeeper") ? 3 : 1;
            };
        }
    }

    record Acquaintance(String name, String role, int topics) {}

    private Identity identity;
    // Zero in older saves: retain their original names and affinity exactly.
    private int gateAffinity;

    boolean registerAtGate(Identity choice) {
        if (!register(choice)) return false;
        gateAffinity = choice.gateAffinity();
        return true;
    }

    void undoGateRegistration() {
        identity = null;
        gateAffinity = 0;
    }

    String identityTitle() { return gateAffinity > 0 ? identity.gateTitle() : identity.title; }

    int standing() { return gateAffinity > 0 ? gateAffinity : identity.standing; }
    private Map<String, Acquaintance> acquaintances = new LinkedHashMap<>();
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
        return !knows(role) ? -1 : affinity(role, 0);
    }

    int affinity(Acquaintance person) {
        return affinity(person.role(), person.topics());
    }

    private int affinity(String role, int topics) {
        return (identity == null ? 1 : identity.affinity(role) + gateAffinity) + Integer.bitCount(topics);
    }

    boolean meetPerson(String key, String name, String role) {
        if (acquaintances == null) acquaintances = new LinkedHashMap<>();
        if (acquaintances.containsKey(key)) return false;
        acquaintances.put(key, new Acquaintance(name, role, 0));
        return true;
    }

    Acquaintance person(String key) {
        return acquaintances == null ? null : acquaintances.get(key);
    }

    java.util.List<Acquaintance> acquaintances() {
        return acquaintances == null ? java.util.List.of() : java.util.List.copyOf(acquaintances.values());
    }

    boolean discuss(String key, int topic) {
        Acquaintance previous = person(key);
        int bit = 1 << topic;
        if (previous == null || (previous.topics() & bit) != 0) return false;
        acquaintances.put(key, new Acquaintance(previous.name(), previous.role(), previous.topics() | bit));
        return true;
    }
}
