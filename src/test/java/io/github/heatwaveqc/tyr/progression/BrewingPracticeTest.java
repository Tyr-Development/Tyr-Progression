package io.github.heatwaveqc.tyr.progression;

import io.github.heatwaveqc.tyr.progression.foundation.BrewingPractice;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BrewingPracticeTest {
    @Test void botaniaNeedsTheSameRecipeItsPaidCostAndOneSuccessfulDrinkEjection() {
        UUID owner=UUID.randomUUID();
        Object recipe=new Object();
        var paid=new BrewingPractice.Batch(owner,recipe);
        paid.debit(1500,1500,0);
        assertEquals(owner,paid.finish(recipe,"botania:brew_vial",true));
        assertNull(paid.finish(recipe,"botania:brew_vial",true));
        for(int i=0;i<4;i++) {
            var rejected=new BrewingPractice.Batch(owner,recipe);
            rejected.debit(1500,1500,i==0?1:0);
            assertNull(rejected.finish(i==1 ? new Object() : recipe,
                i==2 ? "botania:incense_stick" : "botania:brew_flask",i!=3));
        }
    }
    @Test void rejectOrdinaryBottlingRefuseUnspentGlassAndSimulatedFluid() {
        assertTrue(BrewingPractice.goety("goety:brew",1,0));
        assertTrue(BrewingPractice.goety("goety:gas_brew",8,7));
        assertFalse(BrewingPractice.goety("goety:refuse_bottle",1,0));
        assertFalse(BrewingPractice.goety("minecraft:potion",1,0));
        assertFalse(BrewingPractice.goety("goety:brew",1,1));
        assertFalse(BrewingPractice.filled(1000,1000,false));
        assertFalse(BrewingPractice.filled(1000,900,true));
        assertFalse(BrewingPractice.filled(0,0,true));
        assertTrue(BrewingPractice.filled(1000,1000,true));
    }
}
