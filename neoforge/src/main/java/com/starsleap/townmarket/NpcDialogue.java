package com.starsleap.townmarket;

import java.util.List;

/**
 * Forward-compatible dialogue schema. The current resident UI only executes
 * SHOW_TEXT, while the remaining action types are reserved for quest updates
 * without changing stored dialogue-node identifiers or player progress.
 */
final class NpcDialogue {
    enum ActionType {
        SHOW_TEXT,
        GIVE_ITEM,
        SET_FLAG,
        OPEN_TRADE,
        START_QUEST
    }

    record Condition(String key, String operator, String value) {
    }

    record Action(ActionType type, String target, int amount) {
    }

    record Option(
            String id,
            String label,
            List<String> replyLines,
            List<Condition> conditions,
            List<Action> actions,
            String nextNode
    ) {
    }

    record Node(
            String id,
            String speaker,
            List<String> text,
            List<Option> options
    ) {
    }

    private NpcDialogue() {
    }
}
