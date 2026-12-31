package io.github.heatwaveqc.tyr.progression.runtime;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RiteAdmissionTest {
    @Test void aRejectedFinalActDoesNotBankEligibilityOrEraseAnExistingReceipt() {
        var state=new CompoundTag();
        for (String key : new String[]{"open","tyr_progression:bare_zerker"}) {
            assertFalse(Enrollment.withEntryFlag(state,key,() -> {
                assertTrue(state.getBoolean(key));
                return false;
            }));
            assertFalse(state.contains(key));
            assertThrows(IllegalStateException.class,() -> Enrollment.withEntryFlag(state,key,() -> {
                throw new IllegalStateException();
            }));
            assertFalse(state.contains(key));
            assertTrue(Enrollment.withEntryFlag(state,key,() -> true));
            assertFalse(Enrollment.withEntryFlag(state,key,() -> false));
            assertTrue(state.getBoolean(key));
        }
    }

    @Test void oneActionableReasonComesFromTheConfiguredPotionConditions() {
        var trigger = new io.github.heatwaveqc.tyr.progression.data.PotionEnrollmentTrigger(
            "minecraft:potion", java.util.List.of("minecraft:poison"), "minecraft:regeneration",
            "minecraft:adventure/kill_a_mob", java.util.List.of("minecraft:poison"), "test:rite");
        assertEquals("Earn Monster Hunter first.", Enrollment.missing(trigger, false, false, ""));
        assertEquals("Drink while Regeneration is active.", Enrollment.missing(trigger, false, true, ""));
        assertEquals("", Enrollment.missing(trigger, true, true, ""));
    }
}
