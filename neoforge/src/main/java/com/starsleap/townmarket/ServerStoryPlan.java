package com.starsleap.townmarket;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

final class ServerStoryPlan {
    record Need(String item, int count) {}
    record Task(int number, String title, String speaker, String evidence, List<Need> supplies,
                String outcome, String hint) {
        String id() { return "townmarket910:server_story/" + String.format(java.util.Locale.ROOT, "%03d", number); }
        String label() { return "专属篇 " + id().substring(id().lastIndexOf('/') + 1) + " · " + title; }
        boolean delivery() { return !supplies.isEmpty(); }
    }
    static final Set<String> OUTCOMES = Set.of("灶间", "河埠", "田牧", "蜂果", "邻里", "工坊", "仓储", "下界", "航记");
    private static final Set<String> EVIDENCE = Set.of("talk", "first_supply", "fish", "harvest", "village",
            "craft", "bridge_sample", "aquarium", "mining", "stock", "public_warehouse", "lookup", "receipt", "nether", "coast", "end",
            "kiln", "travel_kit", "trial_view", "trial_choice", "trial_stock", "trial_delivery", "outcomes", "pack_ending", "opening_choice", "opening");

    static List<Task> load() throws IOException {
        try (var input = ServerStoryPlan.class.getResourceAsStream("/townmarket910/server-story.json")) {
            if (input == null) throw new IOException("Missing server-story definitions");
            List<Task> tasks = new Gson().fromJson(new InputStreamReader(input, StandardCharsets.UTF_8),
                    new TypeToken<List<Task>>() {}.getType());
            if (tasks == null || tasks.size() != 40) throw new IOException("Expected 40 server-story tasks");
            Set<String> found = new java.util.HashSet<>();
            for (int i = 0; i < tasks.size(); i++) {
                var task = tasks.get(i);
                if (task == null || task.number() != i + 1 || task.title() == null || task.title().isBlank()
                        || task.speaker() == null || task.hint() == null || !EVIDENCE.contains(task.evidence())
                        || task.supplies() == null || task.outcome() == null
                        || !task.outcome().isBlank() && (!OUTCOMES.contains(task.outcome()) || !found.add(task.outcome())))
                    throw new IOException("Invalid server-story task " + (i + 1));
                Set<String> distinct = new java.util.HashSet<>();
                for (var need : task.supplies()) {
                    if (need == null || need.count() < 1 || need.count() > 64 || need.item() == null
                            || !need.item().matches("#?[a-z0-9_.-]+:[a-z0-9_./-]+") || !distinct.add(need.item()))
                        throw new IOException("Invalid supply on " + task.id());
                }
            }
            if (!OUTCOMES.equals(found)) throw new IOException("Incomplete server-story deliverables: " + found);
            return List.copyOf(tasks);
        } catch (RuntimeException e) { throw new IOException("Could not load server-story definitions", e); }
    }
}
