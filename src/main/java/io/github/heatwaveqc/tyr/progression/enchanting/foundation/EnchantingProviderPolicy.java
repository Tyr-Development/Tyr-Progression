package io.github.heatwaveqc.tyr.progression.enchanting.foundation;

import java.util.function.Function;
import io.github.heatwaveqc.tyr.library.compat.ProviderVersions;

/** Product-owned, exact reviewed provider compatibility. No loader or game linkage. */
public final class EnchantingProviderPolicy {
    private EnchantingProviderPolicy() {}
    /** Only native drops and break speed are involved, independent of portable enchanting. */
    public static boolean techniques(Function<String,String> version) {
        return ProviderVersions.from(version).exact("apothic_enchanting","1.6.4");
    }
    public static boolean spawners(Function<String,String> version) {
        return ProviderVersions.from(version).exact("apothic_spawners","1.4.0");
    }
    public static boolean enchanting(Function<String,String> version) {
        return ProviderVersions.from(version).exact("improvableskills","21.0.2")
            && ProviderVersions.from(version).exact("apotheosis","8.9.0")
            && techniques(version);
    }
    public static boolean anvil(Function<String,String> version) {
        return enchanting(version) && ProviderVersions.from(version).exact("occultism","1.227.0");
    }
    public static boolean eidolon(Function<String,String> version) {
        return enchanting(version) && ProviderVersions.from(version).exact("eidolon_repraised","0.5.0.8");
    }
}
