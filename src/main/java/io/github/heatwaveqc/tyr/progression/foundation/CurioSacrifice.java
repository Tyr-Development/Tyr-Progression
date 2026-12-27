package io.github.heatwaveqc.tyr.progression.foundation;

import java.util.HashSet;
import java.util.Set;

/** Settlement of one Curious Scroll receipt. Native and temporary slots never qualify. */
public final class CurioSacrifice {
    private CurioSacrifice() {}

    public record Snapshot(int capacity, Set<String> modifiers, Set<String> permanentUnits) {
        public Snapshot {
            modifiers = Set.copyOf(modifiers);
            permanentUnits = Set.copyOf(permanentUnits);
            if (capacity < 0 || !modifiers.containsAll(permanentUnits))
                throw new IllegalArgumentException("Inconsistent Curios capacity");
        }
        private Snapshot minus(String id) {
            var all = new HashSet<>(modifiers);
            var paid = new HashSet<>(permanentUnits);
            all.remove(id);
            paid.remove(id);
            return new Snapshot(capacity - 1, all, paid);
        }
        private String receipt(String slot) {
            if (capacity == 0 || !slot.matches("[a-z0-9_]+")) return null;
            String prefix = "tyr_progression:curious_scroll/" + slot + "/";
            int last = 0;
            for (var id : modifiers) {
                if (!id.startsWith(prefix)) continue;
                if (!permanentUnits.contains(id)) return null;
                try {
                    int n = Integer.parseInt(id.substring(prefix.length()));
                    if (n < 1 || !id.equals(prefix + n)) return null;
                    last = Math.max(n, last);
                } catch (NumberFormatException badOrdinal) { return null; }
            }
            return last == 0 ? null : prefix + last;
        }
    }

    public interface Slot {
        Snapshot read();
        boolean canRemoveLast(int index);
        void remove(String receipt);
        void restore(String receipt);
    }

    public enum Result { PAID, UNAVAILABLE, ROLLBACK_FAILED }

    /** Called on the main thread after validating the skill, held item and proposed reward.
     * Removing the native modifier also frees the purchase against Economy's active cap. */
    public static Result pay(String slot, Slot nativeSlot) {
        Snapshot before;
        String receipt;
        try {
            before = nativeSlot.read();
            receipt = before.receipt(slot);
            if (receipt == null || !nativeSlot.canRemoveLast(before.capacity() - 1)) return Result.UNAVAILABLE;
        } catch (RuntimeException unavailable) { return Result.UNAVAILABLE; }
        try {
            nativeSlot.remove(receipt);
            if (before.minus(receipt).equals(nativeSlot.read())) return Result.PAID;
        } catch (RuntimeException failed) {
            // A native callback may throw after mutation. Inspect before attempting rollback.
        }
        try {
            if (!nativeSlot.read().modifiers().contains(receipt)) nativeSlot.restore(receipt);
            if (nativeSlot.read().equals(before)) return Result.UNAVAILABLE;
        } catch (RuntimeException failed) {
            // Never consume the item or issue a reward after uncertain settlement.
        }
        return Result.ROLLBACK_FAILED;
    }
}
