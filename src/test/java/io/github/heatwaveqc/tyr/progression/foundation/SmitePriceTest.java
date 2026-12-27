package io.github.heatwaveqc.tyr.progression.foundation;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SmitePriceTest {
    @Test void chargesSeparateApplicationsOnTheNewGainOnly(){
        assertEquals(new SmitePrice.Price(4,220),SmitePrice.forGain(20,.6,2));
        assertEquals(new SmitePrice.Price(5,275),SmitePrice.forGain(20.001,.6,2));
        assertEquals(new SmitePrice.Price(2,320),SmitePrice.forGain(20,0,4));
        assertNull(SmitePrice.forGain(5,1,2));
        assertNull(SmitePrice.forGain(5,1.1,2));
    }
    @Test void preservesTheExactRemainderAtEveryXpCurveBoundary(){
        int points=0;
        for(int i=0;i<20000;i++){
            assertEquals(points,SmitePrice.points(i));
            assertEquals(i,SmitePrice.level(points));
            if(i>0)assertEquals(i-1,SmitePrice.level(points-1L));
            points+=i<15?2*i+7:i<30?5*i-38:9*i-158;
        }
    }
}
