package io.github.heatwaveqc.tyr.progression.foundation;

import java.util.Map;
import java.util.function.BooleanSupplier;

/** The three cauldron infusions share one registry ID. Compare the native HagType,
 * not the item name, display text or a client-supplied mode. */
public final class WitcheryGear {
    private WitcheryGear() {}
    public static final String RING="witchery:hags_ring";
    public static final String BARK="witchery:bark_belt";
    public static final String GULG="witchery:gulgs_gurdle";
    public static final String MINER="witchery_hag_miner";
    public static final String LUMBER="witchery_hag_lumber";
    public static final String REACH="witchery_hag_reach";
    public static final Map<String,String> RINGS=Map.of(MINER,"MINER",LUMBER,"LUMBER",REACH,"REACH");

    public static boolean accepts(String skill,String item,String component) {
        String expected=RINGS.get(skill);
        return expected!=null && RING.equals(item) && expected.equals(component);
    }

    /** The native tracker emits drops before removal. The intrinsic path must
     * suppress that emission and allow only the server game mode to award drops. */
    public static void drops(boolean intrinsic,Runnable original) {
        if (!intrinsic) original.run();
    }
    public static boolean remove(boolean intrinsic,BooleanSupplier permitted,
                                 BooleanSupplier destroy,BooleanSupplier original) {
        return intrinsic ? permitted.getAsBoolean() && destroy.getAsBoolean() : original.getAsBoolean();
    }

    /** A physical belt owns its own attachment. Only tear down our own projection. */
    public enum Bark { NONE, EQUIP, REMOVE, YIELD }
    public static Bark transition(boolean active,boolean projected,boolean physical,int capacity) {
        if (physical) return projected ? Bark.YIELD : Bark.NONE;
        if (!active) return projected ? Bark.REMOVE : Bark.NONE;
        return projected && capacity==10 ? Bark.NONE : Bark.EQUIP;
    }
}
