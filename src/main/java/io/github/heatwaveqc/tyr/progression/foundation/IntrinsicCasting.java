package io.github.heatwaveqc.tyr.progression.foundation;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Server-owned exclusive intrinsic focus policy. Native adapters own spell execution,
 * resource costs, cooldowns and completion. This class owns neither inventory nor saves.
 * The host serializes all operations on the server thread and revalidates grants on reload.
 */
public final class IntrinsicCasting<P> {
    public static final String OFF = "tyr_progression:off";
    public enum Input { NATIVE_KEY, EMPTY_HAND_USE, DEDICATED_KEY }
    public enum Result { SELECTED, UNCHANGED, INITIATED, DENIED, BUSY, STALE, WRONG_THREAD }

    public interface Host<P> {
        boolean serverThread(P player);
        boolean emptyHand(P player);
        boolean granted(P player, String focus);
        boolean busy(P player);
        /** Saved selection; absent/unrecognized values resolve to OFF. */
        String selected(P player);
        /** Commit only the selection; return false on refusal. Host reconciles modifiers. */
        boolean select(P player, String focus);
    }

    public interface Adapter<P> {
        String id();
        boolean available(P player);
        boolean supports(Input input);
        /** Native initiation only; true does not mean a completed or XP-eligible cast. */
        boolean initiate(P player, Input input);
    }

    private final Host<P> host;
    private final Map<String, Adapter<P>> adapters;

    public IntrinsicCasting(Host<P> host, Collection<? extends Adapter<P>> providers) {
        this.host = Objects.requireNonNull(host);
        var entries = new LinkedHashMap<String, Adapter<P>>();
        for (Adapter<P> provider : providers) {
            Objects.requireNonNull(provider);
            String id = provider.id();
            if (!valid(id) || OFF.equals(id) || entries.putIfAbsent(id, provider) != null)
                throw new IllegalArgumentException("Invalid or duplicate focus: " + id);
        }
        adapters = Map.copyOf(entries);
    }

    private static boolean valid(String id) {
        return id != null && id.length() <= 128 && id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+");
    }

    public Set<String> registered() { return adapters.keySet(); }

    public java.util.List<String> available(P player) {
        if (!host.serverThread(player)) return java.util.List.of();
        return registered().stream().filter(id->admitted(player,id)).sorted().toList();
    }

    private boolean admitted(P player, String id) {
        if (!valid(id) || OFF.equals(id)) return false;
        var adapter = adapters.get(id);
        return adapter != null && host.granted(player, id) && adapter.available(player);
    }

    /** A stale saved choice never silently selects a different provider. */
    public Optional<String> effective(P player) {
        if (!host.serverThread(player) || !host.emptyHand(player)) return Optional.empty();
        String id = host.selected(player);
        return admitted(player, id) ? Optional.of(id) : Optional.empty();
    }

    /** Expected value is the raw server-acknowledged selection, not a client entitlement. */
    public Result select(P player, String expected, String desired) {
        if (!host.serverThread(player)) return Result.WRONG_THREAD;
        if (!valid(desired)) return Result.DENIED;
        if (!Objects.equals(expected, host.selected(player))) return Result.STALE;
        if (!OFF.equals(desired) && (!host.emptyHand(player) || !admitted(player, desired)))
            return Result.DENIED;
        if (Objects.equals(expected, desired)) return Result.UNCHANGED;
        if (host.busy(player)) return Result.BUSY;
        return host.select(player, desired) ? Result.SELECTED : Result.DENIED;
    }

    /** A packet specifies its intended focus, never a spell level, resource cost or bonus. */
    public Result cast(P player, String expectedFocus, Input input) {
        if (!host.serverThread(player)) return Result.WRONG_THREAD;
        if (!valid(expectedFocus) || input == null) return Result.DENIED;
        if (!Objects.equals(expectedFocus, host.selected(player))) return Result.STALE;
        if (host.busy(player)) return Result.BUSY;
        if (effective(player).isEmpty()) return Result.DENIED;
        Adapter<P> adapter = adapters.get(expectedFocus);
        if (adapter == null || !adapter.supports(input)) return Result.DENIED;
        return adapter.initiate(player, input) ? Result.INITIATED : Result.DENIED;
    }
}
