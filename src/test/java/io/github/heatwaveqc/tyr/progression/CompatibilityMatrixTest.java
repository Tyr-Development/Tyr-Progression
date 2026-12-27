package io.github.heatwaveqc.tyr.progression;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** Compare the shipped filters with independently reviewed expectations. */
class CompatibilityMatrixTest {
    private enum Scope {
        PAIR, ORDER, PROVIDER, LINEAGE, CONTROL, UNRESOLVED,
        UNAVAILABLE, WHOLE_SET, MASTERY, CAPACITY, UNLIMITED, RUNTIME
    }

    private record Review(Scope scope, String expected, String known) {
        String compare(String actual) {
            boolean same = expected.equals(actual) || expected.equals("DENY") && actual.equals("DENY_INCOMPATIBLE");
            return switch (scope) {
                case PAIR, CONTROL, ORDER -> {
                    if (same) yield scope == Scope.ORDER ? "ORDER_GAP" : "MATCH";
                    yield actual.equals(known) ? "DIFFERENCE" : "UNEXPECTED";
                }
                case UNRESOLVED -> "UNRESOLVED";
                case PROVIDER -> actual.equals("PROVIDER_ONLY") ? "PROVIDER_ONLY" : "UNEXPECTED";
                case LINEAGE -> actual.equals("UNREPRESENTABLE") ? "LINEAGE_GAP" : "UNEXPECTED";
                default -> actual.equals("NOT_EVALUATED") ? scope.name() : "UNEXPECTED";
            };
        }
    }

    private static Map<String, Review> fixtures(List<String> lines, Set<String> evaluated) {
        var reviews = new TreeMap<String, Review>();
        for (String line : lines) {
            if (line.isBlank() || line.startsWith("#")) continue;
            String[] fields = line.split(" ");
            if (fields.length < 3 || fields.length > 4) throw new IllegalArgumentException(line);
            Scope scope = Scope.valueOf(fields[0]);
            String expected = fields[1];
            String[] sides = fields[2].split("<>|>", -1);
            if (sides.length != 2 || sides[0].isBlank() || sides[1].isBlank()
                    || sides[0].equals(sides[1])) throw new IllegalArgumentException(line);
            boolean both = fields[2].contains("<>");
            boolean valid = switch (scope) {
                case PAIR -> both && Set.of("ALLOW", "DENY").contains(expected);
                case PROVIDER, LINEAGE -> both && expected.equals("ALLOW");
                case UNRESOLVED -> both && expected.equals("UNKNOWN");
                case CONTROL -> !both && Set.of("ALLOW", "DENY_NEWBIE", "DENY_UNVERIFIED").contains(expected);
                case RUNTIME -> !both && Set.of("DORMANT", "RESTORE").contains(expected);
                default -> !both && Set.of("ALLOW", "DENY").contains(expected);
            };
            if (!valid) throw new IllegalArgumentException(line);
            String known = fields.length == 4 ? fields[3] : "";
            if (fields.length == 4) {
                String discrepancy = expected.equals("DENY") ? "ALLOW" : "DENY_INCOMPATIBLE";
                if ((scope != Scope.PAIR && scope != Scope.ORDER) || !known.equals(discrepancy))
                    throw new IllegalArgumentException(line);
            }
            var review = new Review(scope, expected, known);
            add(reviews, evaluated, sides[0] + ">" + sides[1], review);
            if (both) add(reviews, evaluated, sides[1] + ">" + sides[0], review);
        }
        // Shared tree filters are observable. Neither tree denotes a single native identity.
        var sharedTrees = Set.of("tyr_progression:dragon", "tyr_progression:lich");
        for (String id : evaluated) {
            if (!reviews.containsKey(id) && (id.startsWith("unknown_")
                    || Collections.disjoint(sharedTrees, List.of(id.split(">")))))
                throw new IllegalArgumentException("Missing review for " + id);
        }
        return reviews;
    }

    private static void add(Map<String, Review> reviews, Set<String> evaluated, String id, Review review) {
        boolean executable = switch (review.scope()) {
            case UNAVAILABLE, WHOLE_SET, MASTERY, CAPACITY, UNLIMITED, RUNTIME -> false;
            default -> true;
        };
        if (executable != evaluated.contains(id) || reviews.putIfAbsent(id, review) != null)
            throw new IllegalArgumentException("Missing, misclassified or duplicate case " + id);
    }

    private static String digest(Path file) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
    }

    private static void provenance(Path out, Map<String, Path> files, Path fixture) throws Exception {
        var hashes = new StringBuilder();
        for (var entry : files.entrySet())
            hashes.append(digest(entry.getValue())).append("  ").append(entry.getKey()).append('\n');
        String main = "src/main/java/io/github/heatwaveqc/";
        String module = main + "tyr/progression/";
        String nativeCore = main + "tmm/transformations/core/";
        String tests = "src/test/java/io/github/heatwaveqc/tyr/progression/";
        for (String file : List.of(module + "data/PathCompatibility.java", module + "core/BaselinePaths.java",
                module + "compat/physiology/NativeCompatibilityDeclarations.java",
                module + "compat/physiology/NativePhysiologyPolicy.java",
                module + "compat/physiology/NativePhysiologyGateway.java", nativeCore + "TransitionPolicy.java",
                nativeCore + "ProgressionNativeSnapshot.java", nativeCore + "FormResolver.java",
                nativeCore + "StateSnapshot.java", nativeCore + "ProviderState.java",
                tests + "CompatibilityMatrix.java", tests + "CompatibilityMatrixTest.java"))
            hashes.append(digest(TestFiles.source(file))).append("  ").append(file).append('\n');
        hashes.append(digest(fixture)).append("  tmm-916.txt\n");
        Files.writeString(out.resolve("inputs.sha256"), hashes);
    }

    // Use ordinary Jupiter discovery and exercise the entire table even on a mismatch.
    @Test void compareBundledFiltersWithReviewedCases() throws Exception {
        Path fixture = TestFiles.source("src/test/resources/compatibility/tmm-916.txt");
        var files = CompatibilityMatrix.winners(TestFiles.processed("data"));
        assertEquals(CompatibilityMatrix.winners(TestFiles.source("src/main/resources/data")).keySet(), files.keySet());
        var results = CompatibilityMatrix.evaluate(files);
        var reviews = fixtures(Files.readAllLines(fixture), results.keySet());
        reviews.keySet().forEach(id -> results.putIfAbsent(id, "NOT_EVALUATED"));
        var table = new StringBuilder("case\tscope\texpected\tactual\tstatus\n");
        var differences = new ArrayList<String>();
        var errors = new ArrayList<String>();
        var counts = new TreeMap<String, Integer>();
        results.forEach((id, actual) -> {
            Review review = reviews.get(id);
            String status = review == null ? "TREE_ONLY" : review.compare(actual);
            counts.merge(status, 1, Integer::sum);
            table.append(id).append('\t').append(review == null ? "-\t-" : review.scope() + "\t" + review.expected())
                .append('\t').append(actual).append('\t').append(status).append('\n');
            if (status.equals("DIFFERENCE") || status.equals("UNEXPECTED")) {
                String detail = id + " expected " + review.expected() + ", observed " + actual;
                differences.add(detail);
                if (status.equals("UNEXPECTED")) errors.add(detail);
            }
        });

        Path out = Files.createDirectories(TestFiles.source("build/reports/compatibility"));
        Files.writeString(out.resolve("cases.tsv"), table);
        provenance(out, files, fixture);
        Files.writeString(out.resolve("summary.md"), """
            # Offline compatibility filters · [TMM #916](https://github.com/Tyr-Development/Too-Much-Magic-Modpack/issues/916)

            This is the legacy JSON-only comparison. For effective TOML overlays, shared native
            identities and whole-set order gates see identity-summary.md and identity-cases.tsv.
            MATCH covers only a pair filter or control. ORDER_GAP includes coincidental agreement.
            Path IDs are trees. Uppercase forms are independent native observations.
            TREE_ONLY shows shared Dragon/Lich tree filters without inferring species.
            See cases.tsv for every direction and residual scenario.

            """ + counts + "\n\n" + String.join("", differences.stream().limit(20).map(s -> "- `" + s + "`\n").toList()) + """

            ## Remaining checks

            - A · Verify packaged winners and release pins before playtesting.
            - B · Verify available diagnostics against that build before using them to compare states.
            - C · Check rituals, factions, acquisition order, mastery, capacity and Unlimited both ways.
              Denials must preserve ledger, receipts and costs. Compare two players across death and relog.
              Check physiology and abilities. Cure one lichdom, keep Piglich active and Scholar grey
              with reason and recovery hint, no effects or purchases. Restore lawfully with original
              ranks and Scholar-last proof, without repurchase.
            """);
        assertTrue(errors.isEmpty(), () -> "Unexpected compatibility results " + errors.stream().limit(8).toList());
    }

    @TempDir Path temp;

    @Test void activeOverlayReplacesTheFileAndAddsANestedPath() throws IOException {
        Path low = temp.resolve("low"), high = temp.resolve("high");
        String prefix = "sample/tyr_progression/paths/";
        Files.createDirectories(low.resolve(prefix));
        Files.createDirectories(high.resolve(prefix + "extra"));
        Files.writeString(low.resolve(prefix + "first.json"), "{\"native_compatible_forms\":[\"goety_lich\"]}");
        Files.writeString(high.resolve(prefix + "first.json"), "{\"incompatible_paths\":[\"sample:extra/second\"]}");
        Files.writeString(high.resolve(prefix + "extra/second.json"), "{}");
        var base = CompatibilityMatrix.evaluate(CompatibilityMatrix.winners(low));
        assertEquals("ALLOW", base.get("sample:first>GOETY_LICH"));
        var overlay = CompatibilityMatrix.evaluate(CompatibilityMatrix.winners(low, high));
        assertEquals("DENY_INCOMPATIBLE", overlay.get("sample:first>GOETY_LICH"));
        assertEquals("DENY", overlay.get("sample:extra/second>sample:first"));
        Files.move(high.resolve(prefix + "extra/second.json"), high.resolve(prefix + "substitute.json"));
        assertThrows(IllegalArgumentException.class, () -> CompatibilityMatrix.evaluate(
            CompatibilityMatrix.winners(low, high)));
    }

    @Test void aDifferentCaseCannotStandInForAMissingOne() {
        String line = "PAIR ALLOW a<>b";
        assertThrows(IllegalArgumentException.class, () -> fixtures(List.of(line), Set.of("a>b", "c>a")));
        assertThrows(IllegalArgumentException.class, () -> fixtures(List.of(), Set.of("a>b", "b>a")));
        assertThrows(IllegalArgumentException.class, () -> fixtures(List.of(line, line), Set.of("a>b", "b>a")));
        assertThrows(IllegalArgumentException.class, () -> fixtures(List.of("ORDER MAYBE a>b"), Set.of("a>b")));
        assertEquals("UNEXPECTED", new Review(Scope.ORDER, "DENY", "").compare("ALLOW"));
        assertEquals("UNEXPECTED", new Review(Scope.PAIR, "DENY", "").compare("DENY_UNVERIFIED"));
    }
}
