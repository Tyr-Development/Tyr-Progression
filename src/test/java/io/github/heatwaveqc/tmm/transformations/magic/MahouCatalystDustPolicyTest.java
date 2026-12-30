package io.github.heatwaveqc.tmm.transformations.magic;

import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MahouCatalystDustPolicyTest {
    @Test void onlyThreeSharedMaterialsMapInBothDirections() {
        assertEquals(Set.of("neovitae:iron_dust", "neovitae:gold_dust", "neovitae:quartz_dust"),
            MahouCatalystDustPolicy.acceptedInputs());
        for (String material : Set.of("iron", "gold", "quartz")) {
            String nativePowder = "mahoutsukai:powdered_" + material;
            String dust = "neovitae:" + material + "_dust";
            assertEquals(nativePowder, MahouCatalystDustPolicy.nativePowder(dust));
            assertEquals(dust, MahouCatalystDustPolicy.canonicalDust(nativePowder));
            assertNull(MahouCatalystDustPolicy.nativePowder(nativePowder));
            assertNull(MahouCatalystDustPolicy.canonicalDust(dust));
        }
    }

    @Test void unrelatedItemsAndMagicalPowdersRemainSeparate() {
        for (String id : Set.of("mahoutsukai:powdered_ender", "mahoutsukai:powdered_eye",
                "mahoutsukai:powdered_diamond", "mahoutsukai:powdered_emerald",
                "neovitae:diamond_dust", "neovitae:emerald_dust", "neovitae:copper_dust",
                "neovitae:silver_dust", "neovitae:lead_dust", "minecraft:iron_ingot",
                "other:iron_dust", "other:powdered_iron", "minecraft:air")) {
            assertNull(MahouCatalystDustPolicy.nativePowder(id));
            assertNull(MahouCatalystDustPolicy.canonicalDust(id));
        }
    }
}
