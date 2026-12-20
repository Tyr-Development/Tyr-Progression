package io.github.heatwaveqc.tyr.progression.runtime.paths.night;

import java.math.BigDecimal;

/** Arithmetic shared by the two native Path listeners. Times are server ticks. */
final class NightRules {
    private NightRules() {}

    /** Carry only a fraction of a unit. A full pool cannot bank overflow for later. */
    record Gain(int units, int remainder) {}
    static Gain gain(int accepted, int room, double fraction, int carry) {
        if (accepted <= 0 || room <= 0 || !Double.isFinite(fraction) || fraction <= 0)
            return new Gain(0, carry);
        long scaled = BigDecimal.valueOf(Math.min(1, fraction)).movePointRight(6).longValue();
        long total = accepted * scaled + carry;
        return new Gain((int) Math.min(room, total / 1_000_000), (int) (total % 1_000_000));
    }

    static boolean exposed(boolean open, int previous, int ticks) {
        return open && previous>=0 && ticks>previous;
    }

    static double melee(int fang, int duelist, int claws, int fury, int focus) {
        return .20 * (fang + claws + focus) + .30 * duelist + .40 * fury;
    }

    static double resistance(boolean silver, boolean physical, boolean wounded, int hide, int tempered) {
        if (silver) return 1 - .04 * tempered;
        return physical && wounded ? 1 - .08 * hide : 1;
    }

    static double pursuit(double distance, double step, double toward) {
        // Reject teleports and circling in place. Count only real approach.
        return step > 0 && step <= 8 && toward > 0 ? distance + Math.min(step, toward) : distance;
    }

    /** Invert the ordinary movement integrator so a jump adds height, not a velocity percentage. */
    static double leap(double initial, double gravity, int ranks) {
        if (initial <= 0 || initial >= 2 || gravity <= 0 || ranks <= 0) return initial;
        double goal = height(initial, gravity) + .5 * ranks;
        double low = initial, high = initial + .5 * ranks;
        for (int i = 0; i < 20; i++) {
            double mid = (low + high) / 2;
            if (height(mid, gravity) < goal) low = mid;
            else high = mid;
        }
        return high;
    }
    static double height(double speed, double gravity) {
        double height = 0;
        for (int tick = 0; tick < 128 && speed > 0; tick++) {
            height += speed;
            speed = (speed - gravity) * .98;
        }
        return height;
    }
}
