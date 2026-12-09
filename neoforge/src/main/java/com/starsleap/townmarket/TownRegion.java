package com.starsleap.townmarket;

/** Wire IDs stay stable even when more locations are added. */
public enum TownRegion {
    NONE(0, "none", 0),
    NORTH_GATE(1, "north_gate", 0xD7B489),
    SOUTH_GATE(2, "south_gate", 0xD7B489),
    MARKET(3, "market", 0xFFD28D),
    NORTH_VILLAGE(4, "north_village", 0xDACC85),
    SOUTH_VILLAGE(5, "south_village", 0xDACC85),
    HARBOR(6, "harbor", 0x9ED5DE);

    private final int id;
    private final String key;
    private final int accent;

    TownRegion(int id, String key, int accent) {
        this.id = id;
        this.key = key;
        this.accent = accent;
    }

    public int id() { return id; }
    public String translationKey() { return "gui.townmarket910.region." + key; }
    public int accent() { return accent; }

    static TownRegion fromId(int id) {
        for (var region : values()) if (region.id == id) return region;
        return NONE;
    }
}
