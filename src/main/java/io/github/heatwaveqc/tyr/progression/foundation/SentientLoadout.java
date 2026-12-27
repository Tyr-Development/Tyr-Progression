package io.github.heatwaveqc.tyr.progression.foundation;

import java.util.Collection;
import java.util.Set;

/** A trained tome is a single native level, paid once against the plate's loaded cost table. */
public final class SentientLoadout {
    private SentientLoadout() {}
    public static final Set<String> TOMES=Set.of("deus_sanguinis","experienced","physical_protect","sprint_attack",
        "melee_damage","health","self_sacrifice","netherite_protect");

    public static boolean fits(int capacity,Collection<Integer> costs) {
        if (capacity<=0) return false;
        long sum=0;
        for (int cost:costs) {
            if (cost<0) return false;
            sum+=cost;
            if (sum>capacity) return false;
        }
        return true;
    }

    public static float scaled(float original,float specialist) {
        if (!Float.isFinite(specialist) || specialist<0) return original;
        return original+.8f*(specialist-original);
    }

    /** Native weapons include their own +5 attack and -2.4 speed. Keep only the aspect delta. */
    public static double damage(double weapon,float strength) {
        if (!Double.isFinite(weapon) || strength<0 || strength>1) return 0;
        return Math.max(0,weapon-5)*.8*(.2+.8*strength*strength);
    }

    public static double attackSpeed(double weapon) { return Double.isFinite(weapon) ? .8*(weapon+2.4) : 0; }
}
