package io.github.heatwaveqc.tyr.progression.enchanting;

import io.github.heatwaveqc.tyr.progression.enchanting.foundation.EnchantingProviderPolicy;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EnchantingProviderPolicyTest {
    @Test void weaponAndMiningTechniquesAreIndependentOfPortableEnchanting() {
        var versions = new HashMap<>(Map.of("apothic_enchanting", "1.6.4"));
        assertTrue(EnchantingProviderPolicy.techniques(versions::get));
        assertFalse(EnchantingProviderPolicy.enchanting(versions::get));
        versions.put("apothic_enchanting", "1.6.3");
        assertFalse(EnchantingProviderPolicy.techniques(versions::get));
        versions.clear();
        assertFalse(EnchantingProviderPolicy.techniques(versions::get));
    }
    @Test void absentAndUnverifiedProvidersFailClosed() {
        var versions = new HashMap<>(Map.of("improvableskills","21.0.2","apotheosis","8.9.0",
            "apothic_enchanting","1.6.4","occultism","1.227.0","eidolon_repraised","0.5.0.8"));
        assertTrue(EnchantingProviderPolicy.enchanting(versions::get));
        assertTrue(EnchantingProviderPolicy.anvil(versions::get));
        assertTrue(EnchantingProviderPolicy.eidolon(versions::get));
        for (String provider : new String[]{"improvableskills","apotheosis","apothic_enchanting"}) {
            var missing = new HashMap<>(versions);
            missing.remove(provider);
            assertFalse(EnchantingProviderPolicy.enchanting(missing::get));
            assertFalse(EnchantingProviderPolicy.anvil(missing::get));
            assertFalse(EnchantingProviderPolicy.eidolon(missing::get));
            missing.put(provider,"999.0.0");
            assertFalse(EnchantingProviderPolicy.enchanting(missing::get));
        }
        versions.put("occultism","1.227.1");
        assertTrue(EnchantingProviderPolicy.enchanting(versions::get));
        assertFalse(EnchantingProviderPolicy.anvil(versions::get));
        versions.remove("eidolon_repraised");
        assertFalse(EnchantingProviderPolicy.eidolon(versions::get));
    }
}
