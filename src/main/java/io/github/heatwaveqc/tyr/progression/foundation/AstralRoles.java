package io.github.heatwaveqc.tyr.progression.foundation;

import java.util.Set;

/** A tool and a melee weapon compete for the same empty hand. No ranged role. */
public final class AstralRoles {
    private AstralRoles() {}
    public static final Set<String> BODY=Set.of("helmet","chestplate","leggings","boots");

    public static String slot(String role) {
        return switch (role) {
            case "melee","tool" -> "hand";
            default -> BODY.contains(role) ? role : "";
        };
    }

    public static boolean hasCapacity(int capacity,Set<String> saved) {
        return capacity>0 && capacity<=5 && used(saved)<=capacity;
    }

    private static long used(Set<String> saved) {
        return saved.stream().filter(k -> BODY.contains(k) || k.equals("hand")).count();
    }

    public static boolean canBind(int capacity,Set<String> saved,String role) {
        String slot=slot(role);
        if (slot.isEmpty() || capacity<1 || capacity>5) return false;
        long used=used(saved);
        return used<capacity || used==capacity && saved.contains(slot);
    }

    /** LiquidStarlightOutputBindLumen and LiquidStarlightOutputFillLumen both transfer 2,000. */
    public static int fill(int current,int maximum) {
        if (current<0 || current>=maximum) return 0;
        return (int)Math.min(maximum,(long)current+2000);
    }
}
