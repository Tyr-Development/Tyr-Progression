package io.github.heatwaveqc.tyr.progression.foundation;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IntrinsicCastingTest {
    static final String IRON = "test:iron", ARS = "test:ars";
    static final class Player {
        boolean thread = true, empty = true, busy, refuse;
        String selected = IntrinsicCasting.OFF;
        Set<String> grants = new HashSet<>(Set.of(IRON, ARS));
    }
    static final class Host implements IntrinsicCasting.Host<Player> {
        public boolean serverThread(Player p) { return p.thread; }
        public boolean emptyHand(Player p) { return p.empty; }
        public boolean granted(Player p, String id) { return p.grants.contains(id); }
        public boolean busy(Player p) { return p.busy; }
        public String selected(Player p) { return p.selected; }
        public boolean select(Player p, String id) {
            if (p.refuse) return false;
            p.selected = id; return true;
        }
    }
    static final class Adapter implements IntrinsicCasting.Adapter<Player> {
        final String id;
        boolean available = true, accepted = true;
        int calls;
        Adapter(String id) { this.id = id; }
        public String id() { return id; }
        public boolean available(Player p) { return available; }
        public boolean supports(IntrinsicCasting.Input input) {
            return input == IntrinsicCasting.Input.NATIVE_KEY;
        }
        public boolean initiate(Player p, IntrinsicCasting.Input input) {
            calls++; if (accepted) p.busy = true; return accepted;
        }
    }
    final Adapter iron = new Adapter(IRON), ars = new Adapter(ARS);
    final IntrinsicCasting<Player> core = new IntrinsicCasting<>(new Host(), List.of(iron, ars));
    final Player p = new Player();

    @Test void wheelReflectsLiveAvailabilityWithoutCasting() {
        assertEquals(List.of(ARS,IRON),core.available(p));
        p.grants.remove(IRON);
        assertEquals(List.of(ARS),core.available(p));
        ars.available=false;
        assertTrue(core.available(p).isEmpty());
        assertEquals(IntrinsicCasting.Result.DENIED,core.select(p,p.selected,ARS));
        assertEquals(0,ars.calls+iron.calls);
    }

    @Test void exclusiveSelectionAndDispatch() {
        assertEquals(IntrinsicCasting.Result.SELECTED, core.select(p, IntrinsicCasting.OFF, IRON));
        assertEquals(IRON, core.effective(p).orElseThrow());
        assertEquals(IntrinsicCasting.Result.INITIATED, core.cast(p, IRON, IntrinsicCasting.Input.NATIVE_KEY));
        assertEquals(IntrinsicCasting.Result.BUSY, core.cast(p, IRON, IntrinsicCasting.Input.NATIVE_KEY));
        assertEquals(IntrinsicCasting.Result.BUSY, core.select(p, IRON, ARS));
        assertEquals(1, iron.calls); assertEquals(0, ars.calls);
        p.busy = false;
        assertEquals(IntrinsicCasting.Result.SELECTED, core.select(p, IRON, ARS));
        assertEquals(IntrinsicCasting.Result.STALE, core.cast(p, IRON, IntrinsicCasting.Input.NATIVE_KEY));
        assertEquals(IntrinsicCasting.Result.INITIATED, core.cast(p, ARS, IntrinsicCasting.Input.NATIVE_KEY));
        assertEquals(1, ars.calls);
    }
    @Test void failClosedAndNoFallback() {
        assertEquals(IntrinsicCasting.Result.SELECTED, core.select(p, IntrinsicCasting.OFF, IRON));
        iron.accepted = false;
        assertEquals(IntrinsicCasting.Result.DENIED, core.cast(p, IRON, IntrinsicCasting.Input.NATIVE_KEY));
        assertEquals(1, iron.calls); assertEquals(0, ars.calls);
        p.empty = false;
        assertTrue(core.effective(p).isEmpty());
        assertEquals(IntrinsicCasting.Result.DENIED, core.cast(p, IRON, IntrinsicCasting.Input.NATIVE_KEY));
        p.empty = true; p.grants.remove(IRON);
        assertEquals(IntrinsicCasting.Result.DENIED, core.cast(p, IRON, IntrinsicCasting.Input.NATIVE_KEY));
        p.grants.add(IRON); iron.available = false;
        assertTrue(core.effective(p).isEmpty());
        assertEquals(IntrinsicCasting.Result.DENIED, core.cast(p, IRON, IntrinsicCasting.Input.NATIVE_KEY));
        assertEquals(1, iron.calls);
        assertEquals(IntrinsicCasting.Result.SELECTED, core.select(p, IRON, IntrinsicCasting.OFF));
    }
    @Test void perPlayerAndExtensionIsolation() {
        Player other = new Player();
        assertEquals(IntrinsicCasting.Result.SELECTED, core.select(p, IntrinsicCasting.OFF, IRON));
        assertTrue(core.effective(other).isEmpty());
        assertEquals(IntrinsicCasting.Result.SELECTED, core.select(other, IntrinsicCasting.OFF, ARS));
        assertEquals(IRON, core.effective(p).orElseThrow());
        assertEquals(ARS, core.effective(other).orElseThrow());
        Adapter psi = new Adapter("test:psi");
        var extended = new IntrinsicCasting<>(new Host(), List.of(iron, ars, psi));
        other.grants.add(psi.id);
        assertEquals(IntrinsicCasting.Result.SELECTED, extended.select(other, ARS, psi.id));
        assertEquals(IntrinsicCasting.Result.INITIATED, extended.cast(other, psi.id, IntrinsicCasting.Input.NATIVE_KEY));
        assertEquals(1, psi.calls);
        assertEquals(0, iron.calls); assertEquals(0, ars.calls);
    }
    @Test void invalidInputAndRegistration() {
        assertThrows(IllegalArgumentException.class, () -> new IntrinsicCasting<>(new Host(), List.of(iron, iron)));
        assertThrows(IllegalArgumentException.class, () -> new IntrinsicCasting<>(new Host(), List.of(new Adapter(IntrinsicCasting.OFF))));
        assertThrows(IllegalArgumentException.class, () -> new IntrinsicCasting<>(new Host(), List.of(new Adapter("invalid"))));
        assertEquals(IntrinsicCasting.Result.DENIED, core.select(p, IntrinsicCasting.OFF, "test:missing"));
        p.refuse = true;
        assertEquals(IntrinsicCasting.Result.DENIED, core.select(p, IntrinsicCasting.OFF, IRON));
        p.refuse = false;
        assertEquals(IntrinsicCasting.Result.SELECTED, core.select(p, IntrinsicCasting.OFF, IRON));
        assertEquals(IntrinsicCasting.Result.DENIED, core.cast(p, IRON, IntrinsicCasting.Input.EMPTY_HAND_USE));
        p.thread = false;
        assertEquals(IntrinsicCasting.Result.WRONG_THREAD, core.cast(p, IRON, IntrinsicCasting.Input.NATIVE_KEY));
        assertEquals(IntrinsicCasting.Result.WRONG_THREAD, core.select(p, IRON, ARS));
        assertEquals(0, iron.calls);
    }
}
