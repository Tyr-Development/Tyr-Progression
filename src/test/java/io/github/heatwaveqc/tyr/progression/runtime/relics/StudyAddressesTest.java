package io.github.heatwaveqc.tyr.progression.runtime.relics;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StudyAddressesTest {
    @Test void addressesFollowOnlyThePaidOwnersCurrentActivation() {
        var server=new StudyAddresses<String>();
        var other=new StudyAddresses<String>();
        var client=new StudyAddresses<String>();
        server.allocate("jellyfish");
        server.allocate("cloak");
        int slot=server.address("jellyfish");
        assertTrue(StudyAddresses.internal(slot));
        assertNotEquals(slot,server.address("cloak"));
        assertNull(other.resolve(slot));
        client.bind("jellyfish",slot);
        assertEquals("jellyfish",client.resolve(slot));
        assertEquals("jellyfish",server.resolve(slot));
        for(int physical:new int[]{0,1,36,100,-1,-999}) {
            assertFalse(StudyAddresses.internal(physical));
            assertNull(server.resolve(physical));
        }
        server.remove("jellyfish");
        assertNull(server.resolve(slot));
        assertEquals("cloak",server.resolve(server.address("cloak")));
        client.bind("jellyfish",0);
        assertNull(client.resolve(slot));
    }
}
