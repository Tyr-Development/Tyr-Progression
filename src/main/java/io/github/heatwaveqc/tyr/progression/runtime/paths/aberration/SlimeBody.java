package io.github.heatwaveqc.tyr.progression.runtime.paths.aberration;

/** One bit per closed threshold, from half health down to a thirty-second at Growth II. */
final class SlimeBody {
    private SlimeBody() {}
    static final int CHILDREN = 3;

    static float boundary(float max, int line) {
        return Math.scalb(max, -line - 1);
    }

    static int crossed(float max, float before, float after, int growth) {
        int mask = 0;
        if (after > 0) {
            for (int i = 0; i < 3 + growth; i++) {
                float line = boundary(max, i);
                if (before > line && after <= line) mask |= 1 << i;
            }
        }
        return mask;
    }

    static float ceiling(float max, int closed) {
        return closed == 0 ? max : boundary(max, 31 - Integer.numberOfLeadingZeros(closed));
    }

    static int afterMeal(float max, float hp, int closed) {
        while (closed != 0 && hp > ceiling(max, closed)) closed ^= Integer.highestOneBit(closed);
        return closed;
    }

    static double scale(int growth, int closed) {
        return Math.scalb(1.0, growth - Integer.bitCount(closed));
    }
}
