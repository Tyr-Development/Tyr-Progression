package io.github.heatwaveqc.tyr.progression;
import io.github.heatwaveqc.tyr.progression.foundation.CurioCapacityMath;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
class CurioSpellbookCapacityTest {
    @Test void recoveryAndHolesPreserveLegalSecondaryIdentity(){
        for(int slots=0;slots<=4;slots++)for(boolean primary:new boolean[]{false,true}){
            var order=new java.util.ArrayList<String>();
            CurioCapacityMath.visitSecondary(slots,primary,true,i->order.add(CurioCapacityMath.bookId(i)));
            order.add("native");
            CurioCapacityMath.visitSecondary(slots,primary,false,i->order.add(CurioCapacityMath.bookId(i)));
            assertEquals(Math.max(1,slots),order.size());
            assertEquals(primary?0:order.size()-1,order.indexOf("native"));
            for(int i=1;i<slots;i++)
                assertEquals(i,CurioCapacityMath.bookSlot(order.get(primary?i:i-1)));
        }
        assertEquals(0,CurioCapacityMath.bookSlot("spellbook"));
        for(String invalid:new String[]{"spellbook_0","spellbook_01","spellbook_-1","spellbook_+1","ring_1","spellbook_2147483648"})
            assertEquals(-1,CurioCapacityMath.bookSlot(invalid));
    }

    @Test void acquisitionAndTwoRanks() {
        assertEquals(0, CurioCapacityMath.spellbookCapacity(false,0));
        assertEquals(0, CurioCapacityMath.spellbookCapacity(false,2));
        assertEquals(1, CurioCapacityMath.spellbookCapacity(true,0));
        assertEquals(2, CurioCapacityMath.spellbookCapacity(true,1));
        assertEquals(3, CurioCapacityMath.spellbookCapacity(true,2));
        assertEquals(3, CurioCapacityMath.spellbookCapacity(true,100));
        assertEquals(1, CurioCapacityMath.spellbookCapacity(true,-1));
    }
}
