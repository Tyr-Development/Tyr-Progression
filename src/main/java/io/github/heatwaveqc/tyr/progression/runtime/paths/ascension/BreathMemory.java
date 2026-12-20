package io.github.heatwaveqc.tyr.progression.runtime.paths.ascension;

/** Per caster and target. The last elemental mark and the three-hit sequence expire independently. */
record BreathMemory(String mark, long markUntil, long lastUse, long cave, long sea, long forest) {
    static final BreathMemory EMPTY = new BreathMemory("", -1, Long.MIN_VALUE, -1, -1, -1);

    /** A preview can modify native damage. Commit the next memory only after actual damage. */
    record Hit(BreathMemory next, String pair, boolean sequence) {}

    Hit hit(String element, long now, long use, int memory, boolean learnedThreefold) {
        long markEnd = now + 160 + 40L * memory;
        long sequenceEnd = now + 300 + 40L * memory;
        String pair = "";
        boolean fresh = use != lastUse;
        if (fresh && !element.equals(mark) && now < markUntil) {
            pair = mark.compareTo(element) < 0 ? mark + "_" + element : element + "_" + mark;
            if (pair.equals("forest_sea")) pair = "sea_forest";
        }
        long fire = fresh && element.equals("cave") ? sequenceEnd : cave;
        long water = fresh && element.equals("sea") ? sequenceEnd : sea;
        long nature = fresh && element.equals("forest") ? sequenceEnd : forest;
        boolean sequence = learnedThreefold && fresh && Math.min(fire, Math.min(water, nature)) > now;
        if (sequence) fire = water = nature = -1;
        return new Hit(new BreathMemory(element, markEnd, use, fire, water, nature), pair, sequence);
    }

    boolean expired(long now) {
        return now >= markUntil && now >= Math.max(cave, Math.max(sea, forest));
    }
}
