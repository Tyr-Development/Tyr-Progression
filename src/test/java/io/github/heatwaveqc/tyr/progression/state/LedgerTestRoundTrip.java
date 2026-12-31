package io.github.heatwaveqc.tyr.progression.state;

import com.mojang.serialization.JsonOps;

/** Exercise the actual saved player ledger codec from cross-package tests. */
public final class LedgerTestRoundTrip {
    private LedgerTestRoundTrip() {}
    public static Ledger reload(Ledger saved) {
        var json=LedgerCodec.CODEC.encodeStart(JsonOps.INSTANCE,saved).getOrThrow();
        return LedgerCodec.CODEC.parse(JsonOps.INSTANCE,json).getOrThrow();
    }
}
