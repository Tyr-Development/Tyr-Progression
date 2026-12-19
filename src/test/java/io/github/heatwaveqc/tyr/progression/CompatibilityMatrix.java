package io.github.heatwaveqc.tyr.progression;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.heatwaveqc.tmm.transformations.core.ProgressionNativeSnapshot;
import io.github.heatwaveqc.tmm.transformations.core.TransitionKind;
import io.github.heatwaveqc.tmm.transformations.core.TransitionPolicy;
import io.github.heatwaveqc.tyr.progression.compat.physiology.NativeCompatibilityDeclarations;
import io.github.heatwaveqc.tyr.progression.compat.physiology.NativePhysiologyGateway;
import io.github.heatwaveqc.tyr.progression.compat.physiology.NativePhysiologyPolicy;
import io.github.heatwaveqc.tyr.progression.compat.physiology.NativePhysiologyPolicy.*;
import io.github.heatwaveqc.tyr.progression.core.BaselinePaths;
import io.github.heatwaveqc.tyr.progression.data.PathCompatibility;
import io.github.heatwaveqc.tyr.progression.model.Definition;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Pattern;

/** Evaluates only compatibility filters. No enrollment, provider calls or ledger mutation. */
final class CompatibilityMatrix {
    private static final Pattern RESOURCE = Pattern.compile("([a-z0-9_.-]+)/tyr_progression/paths/([a-z0-9_./-]+)\\.json");

    // Active, unpacked data roots in ascending priority. Select whole files before parsing.
    static Map<String, Path> winners(Path... roots) throws IOException {
        var files = new TreeMap<String, Path>();
        for (Path root : roots) {
            try (var paths = Files.walk(root)) {
                for (Path file : paths.filter(Files::isRegularFile).toList()) {
                    var match = RESOURCE.matcher(root.relativize(file).toString().replace('\\', '/'));
                    if (match.matches()) files.put(match.group(1) + ":" + match.group(2), file);
                }
            }
        }
        return files;
    }

    private static Snapshot observed(Form form, Presence presence) {
        var states = new EnumMap<>(Snapshot.allAbsent().states());
        states.put(form, presence);
        return new Snapshot(states);
    }

    private static String nativePair(Form held, Form next) {
        // NativeSpeciesJoinGuard has a separate JAWR double-affliction route.
        if ((held == Form.JAWR_VAMPIRE && next == Form.JAWR_WEREWOLF)
                || (held == Form.JAWR_WEREWOLF && next == Form.JAWR_VAMPIRE)) return "PROVIDER_ONLY";
        var before = observed(held, Presence.PRESENT);
        var proposed = new EnumMap<>(before.states());
        proposed.put(next, Presence.PRESENT);
        var after = ProgressionNativeSnapshot.from(new Snapshot(proposed));
        if (!after.isComplete()) return "UNREPRESENTABLE";
        return TransitionPolicy.assess(ProgressionNativeSnapshot.from(before), after, TransitionKind.NORMAL)
            .allowed() ? "ALLOW" : "DENY";
    }

    static Map<String, String> evaluate(Map<String, Path> files) throws IOException {
        var raw = new TreeMap<String, JsonObject>();
        var paths = new TreeMap<String, Definition.Path>();
        var pairs = new TreeMap<String, Set<Form>>();
        for (var entry : files.entrySet()) {
            String id = entry.getKey();
            var json = JsonParser.parseString(Files.readString(entry.getValue())).getAsJsonObject();
            raw.put(id, json);
            // canCoexist only reads the top-level group from Definition.Path.
            String group = json.has("exclusive_group") ? json.get("exclusive_group").getAsString() : "";
            paths.put(id, new Definition.Path(id, group, List.of(), 0, List.of(), List.of(), List.of()));
            var forms = NativeCompatibilityDeclarations.read(json);
            if (!forms.isEmpty()) pairs.put(id, forms);
        }
        var compatibility = PathCompatibility.parse(raw, paths);
        var rules = NativePhysiologyGateway.withApprovedPairData(pairs);
        var results = new TreeMap<String, String>();
        var specialists = paths.keySet().stream().filter(BaselinePaths::isSpecialist).toList();
        for (String path : specialists) {
            for (String next : specialists) {
                if (!path.equals(next)) results.put(path + ">" + next,
                    compatibility.canCoexist(paths, next, path) ? "ALLOW" : "DENY");
            }
            for (Form form : Form.values()) {
                results.put(path + ">" + form, NativePhysiologyPolicy.mayAcquire(false,
                    Set.of(path), Snapshot.allAbsent(), form, rules).name());
                results.put(form + ">" + path, NativePhysiologyPolicy.mayJoin(false,
                    path, observed(form, Presence.PRESENT), rules).name());
            }
            results.put("unknown_GOETY_LICH>" + path, NativePhysiologyPolicy.mayJoin(false,
                path, observed(Form.GOETY_LICH, Presence.UNKNOWN), rules).name());
        }
        for (Form held : Form.values()) {
            for (Form next : Form.values()) {
                if (held != next) results.put(held + ">" + next, nativePair(held, next));
            }
        }
        for (String id : paths.keySet()) {
            if (!BaselinePaths.isSpecialist(id))
                results.put(id + ">GOETY_LICH", NativePhysiologyPolicy.mayAcquire(
                    BaselinePaths.NEWBIE.equals(id), Set.of(id), Snapshot.allAbsent(), Form.GOETY_LICH, rules).name());
        }
        return results;
    }
}
