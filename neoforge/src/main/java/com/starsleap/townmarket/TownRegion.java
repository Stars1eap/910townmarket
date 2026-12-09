package com.starsleap.townmarket;

/** Wire IDs stay stable even when more locations are added. */
public enum TownRegion {
    NONE(0, "none", 0),
    NORTH_GATE(1, "north_gate", 0xD7B489),
    SOUTH_GATE(2, "south_gate", 0xD7B489),
    MARKET(3, "market", 0xFFD28D),
    NORTH_VILLAGE(4, "north_village", 0xDACC85),
    SOUTH_VILLAGE(5, "south_village", 0xDACC85),
    HARBOR(6, "harbor", 0x9ED5DE),
    INNER_CIVIC(7, "inner_civic", 0xFFD28D),
    INNER_RESIDENTIAL(8, "inner_residential", 0xF3ADCB),
    INNER_INDUSTRY(9, "inner_industry", 0xD6AB83),
    OUTER_FIELDS(10, "outer_fields", 0xDACC85),
    OUTER_BORDER(11, "outer_border", 0xB5C4CD),
    OUTER_ROAD(12, "outer_road", 0xABCFAC);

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
