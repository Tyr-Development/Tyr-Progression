package io.github.heatwaveqc.tyr.progression.runtime.relics;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/** Owner-local, transient Relics screen addresses. Never expose inventory slot
 * numbers or reuse a paid identity's old address when it becomes active again. */
public final class StudyAddresses<K> {
    private final Map<K,Integer> addresses = new HashMap<>();
    public static boolean internal(int address) { return address < -1_000_000_000; }

    void allocate(K id) {
        int address;
        do address = ThreadLocalRandom.current().nextInt(Integer.MIN_VALUE,-1_000_000_000);
        while (addresses.containsValue(address));
        bind(id,address);
    }
    void bind(K id, int address) {
        if (internal(address)) addresses.put(id,address);
        else remove(id);
    }
    void remove(K id) { addresses.remove(id); }
    int address(K id) { return addresses.getOrDefault(id,0); }
    K resolve(int address) {
        if (internal(address)) for (var entry : addresses.entrySet())
            if (entry.getValue()==address) return entry.getKey();
        return null;
    }
}
