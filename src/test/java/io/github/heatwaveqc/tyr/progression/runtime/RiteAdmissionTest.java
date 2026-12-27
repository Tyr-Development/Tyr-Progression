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
}
