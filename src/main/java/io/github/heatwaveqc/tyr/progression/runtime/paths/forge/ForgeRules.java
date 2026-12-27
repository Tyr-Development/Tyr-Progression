package io.github.heatwaveqc.tyr.progression.runtime.paths.forge;

/** Pure bounds at the native movement, health and workbench boundaries. */
final class ForgeRules {
    static final int FIT_TICKS = 200;
    private ForgeRules() {}

    static boolean settled(boolean inputTaken,int before,int after,int seed,int nextSeed) {
        return inputTaken && before>after && seed!=nextSeed;
    }

    static boolean bottom(int y,int floor,boolean bedrock,boolean grounded) {
        return grounded && bedrock && y>=floor && y-floor<5;
    }

    // Relative to the dimension's sea level and build floor. Reach full resistance
    // three quarters of the way down, never by walking above sea level.
    static float resistance(double y,int sea,int floor,int rank) {
        if (rank<=0 || sea<=floor || y>=sea) return 0;
        double depth=Math.min(.75,(sea-y)/(sea-floor));
        return (float)(Math.min(rank,10)*.05*(depth<=.5 ? depth : 2*depth-.5));
    }

    static int beardCooldown(int rank) {
        return (65-5*Math.clamp(rank,1,10))*20;
    }

    static int spareXp(int available,float missing,int rank) {
        if (available<=0 || !(missing>0)) return 0;
        return Math.min(available,(int)Math.ceil(missing/hpPerXp(rank)));
    }

    static float hpPerXp(int rank) {
        return 1+.2f*Math.clamp(rank,0,10);
    }

    static int anvilCost(int levels,int rank) {
        if (levels<=0) return levels;
        return Math.max(1,(int)(levels*(100L-4*Math.clamp(rank,0,10))/100));
    }

    static int enchantmentLevel(int rank,int bonus,int limit) {
        return Math.min(limit,1+(rank-1)/3+bonus);
    }
}
