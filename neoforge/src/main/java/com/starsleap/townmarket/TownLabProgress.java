package com.starsleap.townmarket;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/** Disposable demo state. These values never enter the actual town relationship or economy. */
record TownLabProgress(int story, int tier, long day, boolean bought, boolean kit) {
    private static final TownLabProgress EMPTY = new TownLabProgress(0, 0, -1, false, false);

    static long day(long time) {
        return Math.floorDiv(time, 24_000) + (Math.floorMod(time, 24_000) >= 18_000 ? 1 : 0);
    }

    TownLabProgress meetMayor() { return story == 0 ? withStory(1) : this; }
    TownLabProgress choose(boolean publicRecord) { return story == 1 ? withStory(publicRecord ? 3 : 2) : null; }
    TownLabProgress listenAtMill() { return story == 2 || story == 3 ? withStory(story + 2) : null; }
    TownLabProgress finishStory() { return story == 4 || story == 5 ? withStory(story + 2) : null; }
    TownLabProgress takeKit() { return kit ? null : new TownLabProgress(story, tier, day, bought, true); }
    TownLabProgress deliver(long today) {
        return tier < 2 && today > day ? new TownLabProgress(story, tier + 1, today, bought, kit) : null;
    }
    TownLabProgress buy() { return tier == 2 && !bought ? new TownLabProgress(story, tier, day, true, kit) : null; }

    private TownLabProgress withStory(int value) { return new TownLabProgress(value, tier, day, bought, kit); }

    static TownLabProgress load(Path dir, UUID id) throws IOException {
        Path file = dir.resolve(id + ".txt");
        if (!Files.exists(file)) return EMPTY;
        String[] parts = Files.readString(file).strip().split(" ");
        try {
            if (parts.length != 5) throw new IllegalArgumentException();
            int story = Integer.parseInt(parts[0]), tier = Integer.parseInt(parts[1]);
            long day = Long.parseLong(parts[2]);
            if (story < 0 || story > 7 || tier < 0 || tier > 2 || day < -1
                    || !parts[3].matches("[01]") || !parts[4].matches("[01]")) throw new IllegalArgumentException();
            return new TownLabProgress(story, tier, day, parts[3].equals("1"), parts[4].equals("1"));
        } catch (IllegalArgumentException e) {
            throw new IOException("Invalid 910 lab player record", e);
        }
    }

    void save(Path dir, UUID id) throws IOException {
        AtomicFiles.writeString(dir.resolve(id + ".txt"), story + " " + tier + " " + day + " "
                + (bought ? 1 : 0) + " " + (kit ? 1 : 0) + "\n", false);
    }

    enum Works {
        BROKEN, SURVEYED, BUILT;

        static Works load(Path dir) throws IOException {
            Path file = dir.resolve("works.txt");
            if (!Files.exists(file)) return BROKEN;
            try {
                return valueOf(Files.readString(file).strip());
            } catch (IllegalArgumentException e) {
                throw new IOException("Invalid 910 public works record", e);
            }
        }

        void save(Path dir) throws IOException {
            AtomicFiles.writeString(dir.resolve("works.txt"), name() + "\n", false);
        }
    }
}
