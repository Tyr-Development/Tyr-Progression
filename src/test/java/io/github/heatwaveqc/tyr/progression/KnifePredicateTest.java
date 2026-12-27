package io.github.heatwaveqc.tyr.progression;

import com.google.gson.JsonParser;
import io.github.heatwaveqc.tyr.progression.data.KnifePredicate;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class KnifePredicateTest {
    @Test void onlyExactNativeKnifeHandChecksAreReplaceable(){
        String json="""
            {"condition":"minecraft:entity_properties","entity":"attacker",
             "predicate":{"equipment":{"mainhand":{"items":"#occultism:tools/knife"}}}}
            """;
        assertTrue(KnifePredicate.accepts(JsonParser.parseString(json)));
        assertTrue(KnifePredicate.accepts(JsonParser.parseString(json.replace("knife","knife/iesnium"))));
        for(String other:new String[]{json.replace("attacker","this"),json.replace("mainhand","offhand"),
                json.replace("knife","axe"),json.replace("\"items\":","\"count\":1,\"items\":")})
            assertFalse(KnifePredicate.accepts(JsonParser.parseString(other)));
    }
}
