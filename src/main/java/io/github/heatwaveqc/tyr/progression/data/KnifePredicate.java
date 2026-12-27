package io.github.heatwaveqc.tyr.progression.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

/** Only the exact unqualified attacker hand predicates from Occultism 1.227.0.
 * Any new limits on equipment or the attacker must be evaluated by the provider. */
public final class KnifePredicate {
    private KnifePredicate(){}
    private static JsonElement hand(String tag){
        return JsonParser.parseString("""
            {"condition":"minecraft:entity_properties","entity":"attacker",
             "predicate":{"equipment":{"mainhand":{"items":"#occultism:tools/knife%s"}}}}
            """.formatted(tag));
    }
    private static final JsonElement BASIC=hand("");
    private static final JsonElement IESNIUM=hand("/iesnium");
    public static boolean accepts(JsonElement first){
        return BASIC.equals(first)||IESNIUM.equals(first);
    }
}
