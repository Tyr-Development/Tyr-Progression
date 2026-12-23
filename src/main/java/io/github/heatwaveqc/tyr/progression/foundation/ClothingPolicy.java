package io.github.heatwaveqc.tyr.progression.foundation;

import java.util.function.Predicate;

/** Pure, deliberately fail-closed clothing policy. Allowlisting is necessary but never
 * sufficient when a stack carries protection, enchantments or augmentation. */
public final class ClothingPolicy {
    private ClothingPolicy(){}
    public static boolean allows(boolean listed,boolean denied,boolean durability,
                                  boolean enchanted,boolean modifiedAttributes,boolean augmented){
        return listed&&!denied&&!durability&&!enchanted&&!modifiedAttributes&&!augmented;
    }
    /** Remove only clothing's share of native coverage, keeping empty slots in the denominator. */
    public static <T> float discountClothing(float coverage, Iterable<T> armorSlots, Predicate<T> isClothing) {
        int slots = 0;
        int garments = 0;
        for (T stack : armorSlots) {
            slots++;
            if (isClothing.test(stack)) garments++;
        }
        return garments == 0 ? coverage : Math.max(0F, coverage - (float) garments / slots);
    }

    public static boolean augmentationComponent(String id){
        return switch(id){
            case "apotheosis:affixes","apotheosis:rarity","apotheosis:affix_name",
                 "apotheosis:sockets","apotheosis:socketed_gems","apotheosis:durability_bonus",
                 "apotheosis:malice_marker","apotheosis:touched_by_malice" -> true;
            default -> false;
        };
    }
}
