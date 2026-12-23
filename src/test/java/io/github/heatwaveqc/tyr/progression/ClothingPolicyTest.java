package io.github.heatwaveqc.tyr.progression;

import io.github.heatwaveqc.tyr.progression.foundation.ClothingPolicy;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ClothingPolicyTest {
    @Test void onlyExplicitlyAllowedUnmodifiedGarmentsQualify(){
        assertTrue(ClothingPolicy.allows(true,false,false,false,false,false));
        assertFalse(ClothingPolicy.allows(false,false,false,false,false,false));
        assertFalse(ClothingPolicy.allows(true,true,false,false,false,false));
        assertFalse(ClothingPolicy.allows(true,false,true,false,false,false));
        assertFalse(ClothingPolicy.allows(true,false,false,true,false,false));
        assertFalse(ClothingPolicy.allows(true,false,false,false,true,false));
        assertFalse(ClothingPolicy.allows(true,false,false,false,false,true));
    }
    @Test void loneDruidCountsOnlyRealArmorAndDeniedGearAcrossAllLoadouts() {
        enum Slot { EMPTY, GARMENT, WEIGHTED, ARMOR, DENIED }
        for (var head : Slot.values()) for (var chest : Slot.values())
            for (var legs : Slot.values()) for (var feet : Slot.values()) {
                var slots = List.of(head, chest, legs, feet);
                long occupied = slots.stream().filter(s -> s != Slot.EMPTY).count();
                long covered = slots.stream().filter(s -> s == Slot.ARMOR || s == Slot.DENIED).count();
                float actual = ClothingPolicy.discountClothing(occupied / 4F, slots,
                    s -> s == Slot.GARMENT || s == Slot.WEIGHTED);
                assertEquals(covered / 4F, actual, slots::toString);
            }
    }

    @Test void discountUsesActualSlotCountAndPreservesNativeCoverageWithoutClothing() {
        assertEquals(.5F, ClothingPolicy.discountClothing(1F, List.of(true, false), Boolean::booleanValue));
        assertEquals(.75F, ClothingPolicy.discountClothing(.75F, List.of(false, false), Boolean::booleanValue));
        assertEquals(0F, ClothingPolicy.discountClothing(0F, List.of(), Boolean::booleanValue));
    }

    @Test void rejectsNativeAugmentationComponentsWithoutOptionalDependency(){
        for(String key:new String[]{"affixes","rarity","affix_name","sockets","socketed_gems","durability_bonus","malice_marker","touched_by_malice"})
            assertTrue(ClothingPolicy.augmentationComponent("apotheosis:"+key));
        assertFalse(ClothingPolicy.augmentationComponent("minecraft:custom_name"));
        assertFalse(ClothingPolicy.augmentationComponent("tyr_progression:tartan_palette"));
    }
}
