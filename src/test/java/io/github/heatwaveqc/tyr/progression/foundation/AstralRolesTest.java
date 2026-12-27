package io.github.heatwaveqc.tyr.progression.foundation;

import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AstralRolesTest {
    @Test void handReplacementNeverOccupiesTwoRoles() {
        var data=Set.of("hand","helmet","tyr_progression:unlimited/resplendent_prism");
        assertTrue(AstralRoles.canBind(2,data,"melee"));
        assertTrue(AstralRoles.canBind(2,data,"tool"));
        assertFalse(AstralRoles.canBind(2,data,"boots"));
        assertFalse(AstralRoles.canBind(3,data,"ranged"));
        assertFalse(AstralRoles.hasCapacity(1,data));
        assertTrue(AstralRoles.hasCapacity(2,data));
        assertFalse(AstralRoles.canBind(0,Set.of(),"helmet"));
    }

    @Test void singleCrystalNeverOverfillsOrPaysForFullStorage() {
        assertEquals(2000,AstralRoles.fill(0,2000));
        assertEquals(0,AstralRoles.fill(2000,2000));
        assertEquals(2000,AstralRoles.fill(50,2000));
        assertEquals(2500,AstralRoles.fill(500,5000));
        assertEquals(Integer.MAX_VALUE,AstralRoles.fill(Integer.MAX_VALUE-1,Integer.MAX_VALUE));
    }
}
