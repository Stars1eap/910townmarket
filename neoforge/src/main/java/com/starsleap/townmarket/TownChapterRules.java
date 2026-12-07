package com.starsleap.townmarket;

/** Independently testable clocks and transitions for the two chapters. */
final class TownChapterRules {
    private TownChapterRules() {}

    static long day(long dayTime) {
        // Minecraft's day starts at 06:00; 18000 is the in-world midnight.
        return Math.floorDiv(dayTime, 24_000L) + (Math.floorMod(dayTime, 24_000L) >= 18_000 ? 1 : 0);
    }

    static boolean chapterOne(boolean registered, boolean metAjiu, boolean obtainedTerminal) {
        return registered && metAjiu && obtainedTerminal;
    }

    enum Project {
        BRIDGE("bridgekeeper", "西市木桥"), LAMPS("lamplighter", "东市暖灯");

        final String speaker;
        final String title;

        Project(String speaker, String title) {
            this.speaker = speaker;
            this.title = title;
        }
    }

    enum Phase {
        OPEN("待交料"), FUNDED("已备料"), BUILDING("施工中"), DONE("已完工");

        final String title;

        Phase(String title) { this.title = title; }
    }

    record Works(long fundedDay, Phase phase) {
        static final Works OPEN = new Works(0, Phase.OPEN);

        Works {
            java.util.Objects.requireNonNull(phase);
            // Calendar days are computed from ticks; exclude impossible values on load.
            if (fundedDay < -400_000_000_000_000L || fundedDay > 400_000_000_000_000L) {
                throw new IllegalArgumentException("Invalid in-game funding day");
            }
        }

        static Works funded(long day) { return new Works(day, Phase.FUNDED); }

        Works withPhase(Phase next) { return new Works(fundedDay, next); }

        Phase target(long today) {
            if (phase == Phase.OPEN || phase == Phase.DONE) return phase;
            if (today >= fundedDay + 2) return Phase.DONE;
            if (today >= fundedDay + 1) return Phase.BUILDING;
            return phase;
        }
    }

    enum Beat {
        INN("innkeeper", "听玛拉说说送餐绕路的事"),
        BREAD("baker", "到面包坊问送餐路线"),
        FORGE("blacksmith", "向赫尔曼询问桥梁修法"),
        BRIDGE(Project.BRIDGE.speaker, "到西市木桥找方栎"),
        WATCH("captain", "向城防队长回报西市通行情况"),
        GARDEN("gardener", "问花园管事晚归道怎么布灯"),
        LAMPS(Project.LAMPS.speaker, "到东市晚归道找闻星"),
        RETURN("vendor", "回市政厅向阿玖回报"),
        DONE("", "两处公共工程已归档");

        final String speaker;
        final String goal;

        Beat(String speaker, String goal) {
            this.speaker = speaker;
            this.goal = goal;
        }

        Project project() {
            return switch (this) {
                case BRIDGE -> Project.BRIDGE;
                case LAMPS -> Project.LAMPS;
                default -> null;
            };
        }

        Beat after(String actualSpeaker, Phase sitePhase) {
            if (this == DONE || !speaker.equals(actualSpeaker) || project() != null && sitePhase != Phase.DONE) return this;
            return values()[ordinal() + 1];
        }
    }

    static boolean canFund(Beat beat, Project project, Works works) {
        return beat.project() == project && works.phase == Phase.OPEN;
    }

    record Personal(boolean terminal, Beat beat, int thanked) {
        static final Personal FRESH = new Personal(false, Beat.INN, 0);

        Personal { java.util.Objects.requireNonNull(beat); }

        Personal withTerminal() { return new Personal(true, beat, thanked); }
        Personal withBeat(Beat next) { return new Personal(terminal, next, thanked); }
        Personal withThanks(Project project) { return new Personal(terminal, beat, thanked | (1 << project.ordinal())); }
        boolean hasThanks(Project project) { return (thanked & (1 << project.ordinal())) != 0; }
        boolean knowsProject(Project project) { return beat.ordinal() >= (project == Project.BRIDGE ? Beat.BRIDGE : Beat.LAMPS).ordinal(); }
    }
}
