package io.github.heatwaveqc.tyr.progression.foundation;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class DragonRatesTest {
    @Test void quotesUseFractionalManaAndWholeCooldownTicks() {
        assertEquals(.004f, DragonRates.NONE.price(.004f));
        assertEquals(21, DragonRates.NONE.cooldown(21));
        var core = new DragonRates(.3,.5);
        assertEquals(.7f, core.price(1));
        assertEquals(.0028f, core.price(.004f), 1e-8f);
        assertEquals(11, core.cooldown(21));
        var both = new DragonRates(.6,1);
        assertEquals(4f, both.price(10));
        assertEquals(1, both.cooldown(1));
        assertEquals(0, both.price(0));
        assertEquals(0, both.cooldown(0));
        assertEquals(-1, both.cooldown(-1));
        assertEquals(10f, new DragonRates(Double.NaN,0).price(10));
    }
}
