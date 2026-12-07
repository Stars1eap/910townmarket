package com.starsleap.townmarket;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.starsleap.townmarket.TownChapterRules.*;

/** Live only on the server thread. Reads never create or import a different world's progress. */
final class TownChapterStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final Path file;
    private State state;

    private record State(int schema, Map<UUID, Personal> players, Map<String, Works> works) {}

    private TownChapterStore(Path file, State state) {
        this.file = file;
        this.state = state;
    }

    static TownChapterStore open(Path world) throws IOException {
        Path file = world.resolve("data/townmarket910/chapter-two.json");
        if (Files.notExists(file)) return new TownChapterStore(file, new State(1, Map.of(), Map.of()));
        try {
            State read = GSON.fromJson(Files.readString(file), State.class);
            if (read == null || read.schema != 1 || read.players == null || read.works == null) {
                throw new IOException("Invalid 910 chapter save: " + file);
            }
            return new TownChapterStore(file, new State(1, Map.copyOf(read.players), Map.copyOf(read.works)));
        } catch (JsonParseException | IllegalArgumentException | NullPointerException error) {
            throw new IOException("Could not read 910 chapter save: " + file, error);
        }
    }

    Personal player(UUID player) { return state.players.getOrDefault(player, Personal.FRESH); }
    Works works(long town, Project project) { return state.works.getOrDefault(key(town, project), Works.OPEN); }

    void writePlayer(UUID player, Personal personal) throws IOException {
        if (player(player).equals(personal)) return;
        var players = new HashMap<>(state.players);
        players.put(player, personal);
        commit(new State(1, players, state.works));
    }

    void writeWorks(long town, Project project, Works works) throws IOException {
        if (works(town, project).equals(works)) return;
        var updates = new HashMap<>(state.works);
        updates.put(key(town, project), works);
        commit(new State(1, state.players, updates));
    }

    private void commit(State next) throws IOException {
        AtomicFiles.writeString(file, GSON.toJson(next) + "\n", true);
        state = next;
    }

    private static String key(long town, Project project) { return town + ":" + project.name(); }
}
