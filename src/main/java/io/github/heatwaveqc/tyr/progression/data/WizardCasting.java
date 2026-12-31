package io.github.heatwaveqc.tyr.progression.data;

import com.google.gson.JsonObject;
import io.github.heatwaveqc.tyr.progression.core.WizardUpgrade;
import io.github.heatwaveqc.tyr.progression.foundation.NativeTimingMath;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.AnsProviderCompatibility;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/** Select existing native quote and timer adapters for the Wizard's two optional focuses. */
final class WizardCasting {
    private WizardCasting() {}

    static final String CRYSTAL = "tyr_progression:crystal_thrift";
    static final String CLOCK = "tyr_progression:clockwork_reprise";
    private static final Set<String> FOUNDATION = Set.of(
        "tyr_progression:tmm_magic_reservoir_1", "tyr_progression:tmm_magic_wellspring_1",
        "tyr_progression:tmm_magic_thrift_1", "tyr_progression:tmm_magic_potency_1",
        "tyr_progression:tmm_magic_quickening", "tyr_progression:expanded_library",
        "tyr_progression:ideaspace");

    /** Upgrade a copied default template in memory. Respect deliberate operator subsets. */
    static List<String> selection(List<String> requested) {
        var kept = new ArrayList<>(requested);
        kept.removeAll(WizardUpgrade.RETIRED);
        if (requested.size() == FOUNDATION.size() + WizardUpgrade.RETIRED.size()
                && requested.containsAll(WizardUpgrade.RETIRED) && kept.containsAll(FOUNDATION)) {
            kept.add(CRYSTAL);
            kept.add(CLOCK);
        }
        return kept;
    }

    /** Drop an unbacked purchase from the candidate, never from saved ownership.
     * The existing providers still own exact action checks, rounding and settlement. */
    static void selectProviders(JsonObject tree, Function<String,String> version) {
        String ars = version.apply("ars_nouveau"), iron = version.apply("irons_spellbooks");
        String ans = version.apply("ars_n_spells");
        boolean managed = ans == null || AnsProviderCompatibility.supportedGroup(
            ans, ars, iron, version.apply("irons_lib"));
        boolean conflux = "0.1.56".equals(version.apply("ars_conflux"));
        boolean goety = "3.2.3".equals(version.apply("goety"));
        tree.getAsJsonArray("skills").asList().removeIf(entry -> {
            var skill = entry.getAsJsonObject();
            String id = skill.get("id").getAsString();
            boolean cost = CRYSTAL.equals(id);
            if (!cost && !CLOCK.equals(id)) return false;
            var effects = skill.getAsJsonArray("effects").asList();
            effects.removeIf(effect -> switch (effect.getAsJsonObject().get("target").getAsString()) {
                case "ars_nouveau:spell" -> !("5.13.5".equals(ars) || "5.14.0".equals(ars))
                    || !(cost ? managed : conflux);
                case "irons_spellbooks:spell" -> !NativeTimingMath.supportedIron(iron) || cost && !managed;
                case "goety:spell" -> !goety;
                default -> throw new IllegalArgumentException("Unknown Wizard spell adapter for " + id);
            });
            return effects.isEmpty();
        });
    }
}
