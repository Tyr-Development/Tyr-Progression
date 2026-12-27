package io.github.heatwaveqc.tyr.progression.runtime.forms;

import io.github.heatwaveqc.tyr.progression.compat.physiology.NativePhysiologyPolicy.*;
import java.util.EnumMap;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ProviderFlagsTest {
    @Test void cureAndRestorationInvalidateOnlyThisPlayerDuringTheSameTick() {
        var server = new Object();
        var owner = UUID.randomUUID();
        var other = UUID.randomUUID();
        var states = new EnumMap<>(Snapshot.allAbsent().states());
        states.put(Form.GOETY_LICH, Presence.PRESENT);
        states.put(Form.FORBIDDEN_MAGIC_LICH, Presence.PRESENT);
        var archlich = new Snapshot(states);
        states.put(Form.GOETY_LICH, Presence.ABSENT);
        var piglich = new Snapshot(states);
        try {
            assertSame(archlich, ProviderFlags.observe(owner, server, 42, () -> archlich));
            assertSame(archlich, ProviderFlags.observe(other, server, 42, () -> archlich));
            assertSame(archlich, ProviderFlags.observe(owner, server, 42, () -> piglich));
            ProviderFlags.forget(owner);
            assertSame(piglich, ProviderFlags.observe(owner, server, 42, () -> piglich));
            assertSame(archlich, ProviderFlags.observe(other, server, 42, () -> piglich));
            ProviderFlags.forget(owner);
            assertSame(archlich, ProviderFlags.observe(owner, server, 42, () -> archlich));
        } finally {
            ProviderFlags.forget(owner);
            ProviderFlags.forget(other);
        }
    }
}
