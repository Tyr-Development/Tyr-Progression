package io.github.heatwaveqc.tyr.progression.data;

import com.google.gson.JsonObject;
import io.github.heatwaveqc.tyr.progression.TestFiles;
import io.github.heatwaveqc.tyr.progression.compat.physiology.NativeCompatibilityDeclarations;
import io.github.heatwaveqc.tyr.progression.compat.physiology.NativePhysiologyGateway;
import io.github.heatwaveqc.tyr.progression.compat.physiology.NativePhysiologyPolicy;
import io.github.heatwaveqc.tyr.progression.compat.physiology.NativePhysiologyPolicy.*;
import io.github.heatwaveqc.tyr.progression.core.BaselinePaths;
import io.github.heatwaveqc.tyr.progression.core.IdentityRules;
import io.github.heatwaveqc.tyr.progression.model.Definition;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.*;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static io.github.heatwaveqc.tyr.progression.data.BundledPathsTest.*;
import static org.junit.jupiter.api.Assertions.*;

/** TMM #916 and the #232 forge extension. Only the admission fields are needed
 * here. Companion tests cover tree assembly, provider behavior and slot state. */
class EffectiveCompatibilityMatrixTest {
    private static final String FIXTURE = "src/test/resources/compatibility/admissions.txt";
    private static final String CONFIG = "config/tyr_progression/paths";
    private static final Set<String> JOBS = Set.of("monk","ronin","hunter","scholar","smith",
        "beastfriend","hearthkeeper","bare_zerker");
    private static final Map<String,Set<String>> SHARED = Map.of(
        "dragon", Set.of("cave_dragon","forest_dragon","sea_dragon"),
        "lich", Set.of("goety_lich","forbidden_magic_lich"));
    @TempDir Path directory;

    private static Set<String> identities(String path) {
        String local = path.substring(NS.length());
        return SHARED.getOrDefault(local, Set.of(local));
    }

    private static String identity(Form form) {
        return form.name().toLowerCase(Locale.ROOT).replaceFirst("^jawr_", "");
    }

    private static Map<String,JsonObject> effective(Path directory) throws Exception {
        var raw = new TreeMap<String,JsonObject>();
        Path base = DATA.resolve("paths");
        try (var files = Files.walk(base)) {
            for (Path file : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                String id = NS + base.relativize(file).toString().replace('\\','/').replaceFirst("\\.json$", "");
                assertNull(raw.put(id, resource(file)), id);
            }
        }
        // Mirror PathRegistry.withConfiguredPaths for the admission fields only.
        var configured = PathAssembly.configured(directory, catalog());
        for (var entry : configured.entrySet()) {
            String path = entry.getKey();
            var row = entry.getValue();
            if (row.has("extends_existing")) {
                assertTrue(raw.containsKey(path), path);
                if (row.has("native_compatible_forms"))
                    raw.get(path).add("native_compatible_forms", row.get("native_compatible_forms"));
            } else assertNull(raw.put(path, row), path);
        }
        assertEquals(configured.keySet(), raw.keySet(), "Every bundled Path has a TOML");
        return raw;
    }

    private static Set<String> strings(JsonObject row, String field) {
        var values = new TreeSet<String>();
        for (var value : row.getAsJsonArray(field)) assertTrue(values.add(value.getAsString()), field);
        return values;
    }

    private static void verifyNative(AdmissionReview review, Map<String,JsonObject> raw) {
        var pairs = new TreeMap<String,Set<Form>>();
        raw.forEach((id,row) -> {
            if (BaselinePaths.isSpecialist(id)) pairs.put(id, NativeCompatibilityDeclarations.read(row));
        });
        var rules = NativePhysiologyGateway.withApprovedPairData(pairs);
        assertEquals(Set.of("vampire","werewolf","cave_dragon","sea_dragon","forest_dragon",
            "goety_lich","forbidden_magic_lich"),
            Arrays.stream(Form.values()).map(EffectiveCompatibilityMatrixTest::identity).collect(Collectors.toSet()));
        for (Form form : Form.values()) {
            String nativeId = identity(form);
            assertTrue(review.identities().contains(nativeId), nativeId);
            var states = new EnumMap<>(Snapshot.allAbsent().states());
            states.put(form, Presence.UNKNOWN);
            var unknown = new Snapshot(states);
            for (String path : pairs.keySet()) {
                String label = path + " / " + nativeId;
                // The declaration must cover even exception-only co-membership
                // (e.g. Slime Dracolich). Admission still checks the whole set.
                boolean expected = review.groups().stream().anyMatch(group ->
                    group.contains(nativeId) && !Collections.disjoint(group, identities(path)));
                assertEquals(expected, rules.permits(path, form), label);
                assertEquals(Decision.DENY_UNVERIFIED, NativePhysiologyPolicy.mayJoin(false,path,unknown,rules), label);
                assertEquals(Decision.DENY_UNVERIFIED,
                    NativePhysiologyPolicy.mayAcquire(false,Set.of(path),unknown,form,rules), label);
            }
        }
    }

    private static void provenance(Path out) throws Exception {
        var inputs = new TreeMap<String,Path>();
        for (String name : List.of(CONFIG,"data/tyr_progression/tyr_progression/paths",
                "data/tyr_progression/tyr_progression/skill_catalog")) {
            var root = TestFiles.processed(name);
            try (var files = Files.walk(root)) {
                for (var file : files.filter(Files::isRegularFile).toList())
                    inputs.put(name + "/" + root.relativize(file).toString().replace('\\','/'), file);
            }
        }
        for (String name : List.of("combinations.json","unlimited_companions.json","skill_catalog.json"))
            inputs.put(name,DATA.resolve(name));
        String module = "java/io/github/heatwaveqc/tyr/progression/";
        for (String name : List.of("core/IdentityRules", "core/DedicatedHuman", "core/BaselinePaths",
                "data/PathRegistry", "data/PathAssembly", "data/PathCompatibility",
                "compat/physiology/NativeCompatibilityDeclarations", "compat/physiology/NativePhysiologyGateway",
                "compat/physiology/NativePhysiologyPolicy")) {
            String file = "src/main/" + module + name + ".java";
            inputs.put(file, TestFiles.source(file));
        }
        for (String name : List.of("AdmissionReview", "EffectiveCompatibilityMatrixTest", "BundledPathsTest")) {
            String file = "src/test/" + module + "data/" + name + ".java";
            inputs.put(file, TestFiles.source(file));
        }
        inputs.put(FIXTURE,TestFiles.source(FIXTURE));
        var hashes = new StringBuilder();
        var digest = MessageDigest.getInstance("SHA-256");
        for (var entry : inputs.entrySet()) {
            String hash = HexFormat.of().formatHex(digest.digest(Files.readAllBytes(entry.getValue())));
            hashes.append(hash).append("  ").append(entry.getKey()).append('\n');
        }
        Files.writeString(out.resolve("identity-inputs.sha256"), hashes);
    }

    @Test void allDirectedTransitionsFromEveryApprovedSet() throws Exception {
        var raw = effective(directory);
        var paths = new TreeMap<String,Definition.Path>();
        var roster = new TreeSet<String>();
        raw.forEach((id,row) -> {
            assertTrue(id.startsWith(NS), id);
            String group = row.has("exclusive_group") ? row.get("exclusive_group").getAsString() : "";
            paths.put(id, new Definition.Path(id, group, List.of(), 0, List.of(), List.of(), List.of()));
            if (BaselinePaths.isSpecialist(id))
                for (String member : identities(id)) assertTrue(roster.add(member), member);
        });
        var compatibility = PathCompatibility.parse(raw, paths);
        assertEquals(JOBS.stream().map(name -> NS + name).collect(Collectors.toSet()), compatibility.professions());
        var json = resource(DATA.resolve("combinations.json"));
        var policy = IdentityRules.read(json,resource(DATA.resolve("unlimited_companions.json")),
            compatibility.professions(),(first,second)->compatibility.canCoexist(paths,first,second));
        var expectedCompanions=Set.of(NS+"beastfriend",NS+"hearthkeeper",NS+"hunter",NS+"scholar",NS+"smith");
        assertEquals(expectedCompanions,policy.unlimitedCompanions());
        var expectedUnlimited=new java.util.HashSet<Set<String>>();
        for(String first:expectedCompanions){
            expectedUnlimited.add(Set.of(first));
            for(String second:expectedCompanions)if(!first.equals(second))expectedUnlimited.add(Set.of(first,second));
        }
        assertEquals(15,expectedUnlimited.size());
        assertEquals(expectedUnlimited,policy.unlimitedCompanionSets(),
            "The five solo companions and ten two-companion Classic predecessors require the ordinary filter");
        assertEquals(JOBS, strings(json,"professions"));
        assertEquals(roster, policy.identities());
        var review = AdmissionReview.read(Files.readAllLines(TestFiles.source(FIXTURE)), roster);
        assertEquals(roster,review.groups().stream().flatMap(Set::stream).collect(Collectors.toSet()),
            "Every specialization must have explicit review");
        verifyNative(review, raw);
        for (var first : paths.keySet()) for (var second : paths.keySet()) {
            if (first.compareTo(second) >= 0 || compatibility.canCoexist(paths,first,second)) continue;
            assertFalse(review.groups().stream().anyMatch(group ->
                !Collections.disjoint(group,identities(first)) && !Collections.disjoint(group,identities(second))),
                "Pair filter would block an approved group: " + first + " and " + second);
        }

        var cases = review.cases();
        var table = new StringBuilder("case\texpected\tactual\tstatus\n");
        var differences = new ArrayList<String>();
        for (var edge : cases) {
            boolean actual = policy.permits(edge.held(), edge.next(), edge.family());
            boolean ok = actual == edge.expected();
            if (!ok) differences.add(edge.id() + " expected " + edge.expected() + ", observed " + actual);
            table.append(edge.id()).append('\t').append(edge.expected()).append('\t').append(actual)
                .append(ok ? "\tMATCH\n" : "\tDIFFERENCE\n");
        }
        Path out = Files.createDirectories(TestFiles.source("build/reports/compatibility"));
        Files.writeString(out.resolve("identity-cases.tsv"), table);
        provenance(out);
        Files.writeString(out.resolve("identity-summary.md"), """
            # Whole-set admission · TMM #916 and Progression #232

            %d effective bundled trees, %d specialization identities, %d reviewed groups,
            %d directed transitions, %d differences. See identity-cases.tsv and identity-inputs.sha256.

            Roster: %s

            Each case is a held set, the next requested identity, and optionally a Slime family.
            Membership and ordered exceptions use IdentityRules.permits. A match only checks this
            admission layer. The default Unlimited companion whitelist permits five individual\n            companions and ten exact compatible pre-graduation pairs. A third profession requires Dedicated Human. Core and lifecycle
            baselines do not consume specialization slots. Unspecified ritual order remains open.

            - A · Verify release pins and packaged overrides. Compare cases.tsv for legacy filters.
            - B · Check native providers, faction obligations, capacity and original acquisition
              receipts. Confirm Classic mastery timing before the first and subsequent Dragon rites.
            - C · Test both directions of Unlimited, rejected costs, state isolation, death and relog.
              Cure one lichdom of Gilded Archlich + Scholar. Verify Piglich stays active, Scholar
              remains owned and greyed out with a recovery reason, and lawful restoration preserves
              all ranks and purchases. Check actual equipment, skills, physiology and faction gates.

            """.formatted(raw.size(),roster.size(),review.groups().size(),cases.size(),differences.size(),roster)
            + String.join("", differences.stream().limit(20).map(s -> "- `" + s + "`\n").toList()));
        assertTrue(differences.isEmpty(), () -> differences.stream().limit(8).toList().toString());
        assertEquals(review.groups(), policy.combinations(), "Reject even unreachable extra groups");
    }

    @Test void reviewedCasesRejectOmissionsSubstitutionsAndDuplicates() {
        var roster = Set.of("a","b","c");
        var one = AdmissionReview.read(List.of("a b"), roster);
        var two = AdmissionReview.read(List.of("a c"), roster);
        assertEquals(one.cases().size(), two.cases().size());
        assertNotEquals(one.cases(), two.cases());
        assertTrue(one.cases().stream().anyMatch(edge -> edge.id().equals("a>b") && edge.expected()));
        assertTrue(two.cases().stream().anyMatch(edge -> edge.id().equals("a>b") && !edge.expected()));
        assertThrows(IllegalArgumentException.class, () -> AdmissionReview.read(List.of("a x"), roster));
        assertThrows(IllegalArgumentException.class, () -> AdmissionReview.read(List.of("a b","b a"), roster));
        assertThrows(IllegalArgumentException.class, () -> AdmissionReview.read(List.of("a a"), roster));
        assertThrows(IllegalStateException.class, () -> AdmissionReview.read(List.of("a b c"), roster).cases());
    }
}
