package io.github.heatwaveqc.tyr.progression.runtime;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class IdeaspaceTest {
    @Test void distinctTypesOnlyAndNoNativeDowngrade(){
        for(int i=0;i<4;i++){
            int threshold=256<<i;
            assertEquals(i,Ideaspace.achieved(threshold-1));
            assertEquals(i+1,Ideaspace.achieved(threshold));
            assertEquals(threshold*2,Ideaspace.capacity(256,i+1));
            assertEquals(8192,Ideaspace.capacity(8192,i+1));
        }
        assertEquals(4,Ideaspace.achieved(Integer.MAX_VALUE));
        assertEquals(128,Ideaspace.capacity(128,0));
        assertEquals(256,Ideaspace.capacity(256,5));
    }
}
