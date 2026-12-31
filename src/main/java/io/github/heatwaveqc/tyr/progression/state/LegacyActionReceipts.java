package io.github.heatwaveqc.tyr.progression.state;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

/** Remove only the old bundled MXP per-action first keys on save decode.
 * UnifiedMxpSource.receipt produced a lower-case name UUID (version 3, variant 2).
 * Opaque bond, diner, container, discovery and advancement firsts stay durable. */
final class LegacyActionReceipts {
    private LegacyActionReceipts() {}

    private static final Pattern ACTION = Pattern.compile(
        "tyr_progression:mxp\\|tyr_progression:(?:bare_zerker/(?:kill|magic_object)"
        + "|ronin/(?:enemy|contract|quest)|beastfriend/birth)"
        + "\\|first:[0-9a-f]{8}-[0-9a-f]{4}-3[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}");

    static Set<String> retainFirsts(Set<String> saved) {
        var retained = new HashSet<String>();
        for (var key : saved) if (!ACTION.matcher(key).matches()) retained.add(key);
        return retained;
    }
}
