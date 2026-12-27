package io.github.heatwaveqc.tyr.progression.foundation;

import java.io.UncheckedIOException;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TreeSnapshotTest {
    @Test void fullUtf8TreeAndTruncatedBody(){
        String json="[{\"title\":\"Mage’s sight 魔法\"}"+",{\"id\":\"tyr_progression:unlimited/relic/amulet\"}".repeat(9000)+"]";
        assertTrue(json.length()>262144);
        var wire=TreeSnapshot.encode(json);
        assertTrue(wire.length<TreeSnapshot.WIRE_LIMIT);
        assertEquals(json,TreeSnapshot.decode(wire));
        assertThrows(UncheckedIOException.class,()->TreeSnapshot.decode(Arrays.copyOf(wire,wire.length-1)));
        assertThrows(IllegalArgumentException.class,()->TreeSnapshot.encode("a".repeat(TreeSnapshot.JSON_LIMIT+1)));
    }
}
