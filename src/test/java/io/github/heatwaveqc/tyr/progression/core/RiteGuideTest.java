package io.github.heatwaveqc.tyr.progression.core;

import io.github.heatwaveqc.tyr.progression.compat.physiology.NativePhysiologyPolicy.Form;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RiteGuideTest {
    private static final String NS = "tyr_progression:";

    @Test void directoryFollowsRegisteredSpecialistsAndKeepsTheCarouselSmall() throws Exception {
        try (var index = getClass().getResourceAsStream("/config/tyr_progression/paths/index.txt")) {
            assertNotNull(index);
            var ids = new String(index.readAllBytes(), StandardCharsets.UTF_8).lines()
                .filter(s -> s.endsWith(".toml")).map(s -> NS + s.replace(".toml", "")).toList();
            var active = Set.of(BaselinePaths.CORE, BaselinePaths.NORMIE);
            assertEquals(List.of(BaselinePaths.CORE), BaselinePaths.visibleSkillTrees(ids, active::contains, id -> true));
            var all = RiteGuide.visible(ids, active::contains);
            assertEquals(21, all.size());
            assertTrue(all.containsAll(List.of(NS+"monk", NS+"hunter", NS+"gilded", NS+"spawn")));
            assertFalse(RiteGuide.visible(ids, id -> id.equals(NS+"hunter")).contains(NS+"hunter"));
            assertEquals(List.of("extra:apprentice"), RiteGuide.visible(List.of("extra:apprentice"), id -> false));
        }
    }

    @Test void nativeChoicesAndWarningsFollowTheAvailableProviders() {
        assertEquals(List.of(), RiteGuide.nativeOptions(NS+"vampire", id -> false));
        assertEquals(List.of(Form.GOETY_LICH), RiteGuide.nativeOptions(NS+"lich", "goety"::equals));
        assertEquals(2, RiteGuide.nativeOptions(NS+"lich", id -> true).size());
        assertEquals(3, RiteGuide.nativeOptions(NS+"dragon", "dragonsurvival"::equals).size());
        assertTrue(RiteGuide.instructions(NS+"hunter", "").contains("before lichdom"));
        assertTrue(RiteGuide.instructions(NS+"spawn", "Rite.").contains("replaces Hunter"));
        assertEquals("Server rite", RiteGuide.instructions("extra:apprentice", "Server rite"));
    }
}
