package io.github.heatwaveqc.tyr.progression.foundation;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static io.github.heatwaveqc.tyr.progression.foundation.CurioSacrifice.Result.*;
import static org.junit.jupiter.api.Assertions.*;

class CurioSacrificeTest {
    private static final String SLOT = "tyr_progression:curious_scroll/ring/";
    private static final class Slot implements CurioSacrifice.Slot {
        final Set<String> paid = new HashSet<>(Set.of(SLOT+"1",SLOT+"3"));
        final Set<String> transientIds = new HashSet<>(Set.of("tyr_progression:curio_capacity/ring", "external:native"));
        int size = 5;
        boolean occupied, ineffective, failedRestore;
        public CurioSacrifice.Snapshot read() {
            var all = new HashSet<>(paid);
            all.addAll(transientIds);
            return new CurioSacrifice.Snapshot(size,all,paid);
        }
        public boolean canRemoveLast(int index) { return index == size - 1 && !occupied; }
        public void remove(String id) { if (paid.remove(id) && !ineffective) size--; }
        public void restore(String id) { if (!failedRestore) paid.add(id); }
    }

    @Test void onlyPaidMatchingSlotsAreSacrificedAndEachPaymentFreesOneReceipt() {
        Slot slot = new Slot();
        assertEquals(UNAVAILABLE,CurioSacrifice.pay("necklace",slot));
        assertEquals(PAID,CurioSacrifice.pay("ring",slot));
        assertEquals(Set.of(SLOT+"1"),slot.paid);
        assertEquals(PAID,CurioSacrifice.pay("ring",slot));
        assertEquals(UNAVAILABLE,CurioSacrifice.pay("ring",slot));
        assertEquals(3,slot.size);
        assertEquals(2,slot.transientIds.size());
    }

    @Test void occupiedTailTransientAndMalformedReceiptsFailClosed() {
        Slot slot = new Slot();
        slot.occupied = true;
        assertEquals(UNAVAILABLE,CurioSacrifice.pay("ring",slot));
        slot.occupied = false;
        slot.transientIds.add(SLOT+"2");
        assertEquals(UNAVAILABLE,CurioSacrifice.pay("ring",slot));
        slot.transientIds.remove(SLOT+"2");
        slot.paid.add(SLOT+"02");
        assertEquals(UNAVAILABLE,CurioSacrifice.pay("ring",slot));
        assertEquals(5,slot.size);
    }

    @Test void nativeNonUnitChangesNeverPayAndFailedRecoveryIsDistinct() {
        Slot slot = new Slot();
        slot.ineffective = true;
        var before = slot.read();
        assertEquals(UNAVAILABLE,CurioSacrifice.pay("ring",slot));
        assertEquals(before,slot.read());
        slot.failedRestore = true;
        assertEquals(ROLLBACK_FAILED,CurioSacrifice.pay("ring",slot));
    }
}
