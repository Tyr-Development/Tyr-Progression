package io.github.heatwaveqc.tyr.progression.data;

import io.github.heatwaveqc.tyr.progression.state.Track;
import java.util.List;
import java.util.function.IntFunction;

/** The three full suits unlock the same four slots. Each further offering buys one slot or one upgrade. */
public final class ArsThreadSlots {
    private static final String ROOT = "tyr_progression:unlimited/ars_";
    private static final List<String> SETS = List.of(ROOT + "arcanist", ROOT + "sorcerer", ROOT + "battlemage");
    private static final String SLOTS = ROOT + "slots", SECOND = ROOT + "blaze", THIRD = ROOT + "end";
    private static final int LIMIT = 12;
    private ArsThreadSlots() {}

    public static boolean thread(String path, String skill) {
        return "tyr_progression:monk".equals(path) && skill.startsWith(ROOT + "thread_");
    }

    public static int capacity(Track track) {
        if (SETS.stream().noneMatch(id -> track.skillRank(id) > 0)) return 0;
        return Math.min(LIMIT, 4 + track.skillRank(SLOTS));
    }

    /** Prevent charging for a second suit, mixed armor payments or an upgrade to a nonexistent slot. */
    public static boolean canOffer(String path, String skill, Track track) {
        if (!"tyr_progression:monk".equals(path) || !skill.startsWith(ROOT)) return true;
        if (SETS.contains(skill)) return SETS.stream().noneMatch(id -> !id.equals(skill) && track.completed(id + "_1"));
        if (SECOND.equals(skill)) return track.skillRank(SECOND) < capacity(track);
        if (THIRD.equals(skill)) return track.skillRank(THIRD) < Math.min(capacity(track), track.skillRank(SECOND));
        return true;
    }

    public static int tier(Track track, int slot) {
        if (slot < 1 || slot > capacity(track)) return 0;
        return slot > track.skillRank(SECOND) ? 1 : slot > track.skillRank(THIRD) ? 2 : 3;
    }

    public static int find(IntFunction<String> lookup, String member, int limit) {
        for (int slot = 1; slot <= Math.min(limit, LIMIT); ++slot)
            if (member.equals(lookup.apply(slot))) return slot;
        return 0;
    }
}
