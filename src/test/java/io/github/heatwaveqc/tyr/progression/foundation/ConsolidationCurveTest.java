package io.github.heatwaveqc.tyr.progression.foundation;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ConsolidationCurveTest {
    @Test void nativeScaleAndCumulativePayments(){
        var c=new ConsolidationCurve(400,.2,5_000_000,List.of(100d,150d,350d,5_000_000d));
        var first=c.step(1);
        assertEquals(40,first.damage());
        assertFalse(first.eligible(184,0));
        assertTrue(first.eligible(185,0));
        assertEquals(0,c.step(2).bosses());
        assertEquals(1,c.step(3).bosses());
        var last=c.step(25);
        assertEquals(5_000_000,last.damage());
        assertEquals(24_999_985,last.paidKills());
        assertFalse(last.eligible(24_999_985,2));
        assertTrue(last.eligible(24_999_985,3));
        for(int i=2;i<=25;i++){
            assertTrue(c.step(i).damage()>c.step(i-1).damage());
            assertTrue(c.step(i).bosses()>=c.step(i-1).bosses());
        }
    }
    @Test void nativeOrderIsNotSortedAndAbsentTiersNeedNoBoss(){
        assertEquals(0,new ConsolidationCurve(400,.2,500,List.of()).step(25).bosses());
        var nonmonotone=new ConsolidationCurve(400,.2,500,List.of(100d,500d,101d));
        assertEquals(1,nonmonotone.step(25).bosses());
        var shortList=new ConsolidationCurve(400,.2,500,List.of(100d));
        assertFalse(shortList.step(25).eligible(1_000_000,100));
        var small=new ConsolidationCurve(400,.2,30,List.of());
        assertTrue(small.step(1).damage()>20 && small.step(1).damage()<30);
        assertThrows(IllegalArgumentException.class,()->new ConsolidationCurve(400,0,500,List.of()));
    }
}
