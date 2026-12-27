package io.github.heatwaveqc.tyr.progression.foundation;

/** Improve the real, loaded native benefit. A shorter delay is better, absolute
 * native limits still apply and a zero budget never becomes a free effect. */
public final class RelicMastery {
    private RelicMastery() {}
    public static double scale(double value, double initial, double target, double min, double max) {
        if (!Double.isFinite(value) || !Double.isFinite(initial) || !Double.isFinite(target)
                || Double.isNaN(min) || Double.isNaN(max)
                || value < min || value > max || value == 0) return value;
        // The provider derives each scaling model from InitialValue.max and TargetValue.
        // Comparing the rolled stat against level zero gets the direction wrong when
        // both values are clamped at a hard limit.
        boolean inverse = target < initial;
        double scaled = inverse == (value > 0) ? value / 1.10 : value * 1.10;
        return Double.isFinite(scaled) ? Math.clamp(scaled,min,max) : value;
    }
}
