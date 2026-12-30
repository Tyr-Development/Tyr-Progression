package io.github.heatwaveqc.tmm.transformations.magic;

import java.util.Map;
import java.util.Set;

/** Fixed identities shared by exchange and Fae feeding. Gem powders stay magical. */
public final class MahouCatalystDustPolicy {
    private static final Map<String, String> POWDERS = Map.of(
        "neovitae:iron_dust", "mahoutsukai:powdered_iron",
        "neovitae:gold_dust", "mahoutsukai:powdered_gold",
        "neovitae:quartz_dust", "mahoutsukai:powdered_quartz"
    );
    private MahouCatalystDustPolicy() {}
    public static Set<String> acceptedInputs() { return POWDERS.keySet(); }
    public static String nativePowder(String key) { return POWDERS.get(key); }
    public static String canonicalDust(String powder) {
        for (var entry : POWDERS.entrySet()) {
            if (entry.getValue().equals(powder)) return entry.getKey();
        }
        return null;
    }
}
