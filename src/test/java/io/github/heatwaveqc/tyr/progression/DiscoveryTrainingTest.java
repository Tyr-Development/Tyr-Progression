package io.github.heatwaveqc.tyr.progression;

import io.github.heatwaveqc.tyr.progression.core.ProgressionMath;
import io.github.heatwaveqc.tyr.progression.core.Signal;
import io.github.heatwaveqc.tyr.progression.model.Definition;
import io.github.heatwaveqc.tyr.progression.state.Track;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DiscoveryTrainingTest {
    @Test void firstTastesRemainDistinctWhenLocalDiscoveryRestarts() {
        var discovery = new Definition.Criterion("food_discovered", "*", 3);
        var meal = new Definition.Criterion("food_consumed", "*", 5);
        var vitality = new Definition.Milestone("test:vitality", List.of(discovery), List.of(), 0, 0);
        var hunger = new Definition.Milestone("test:hunger", List.of(meal, discovery), List.of(), 0, 0);
        var path = new Definition.Path("test:training", "", List.of(0L), 0, List.of(),
                List.of(vitality, hunger), List.of());
        var apple = new Signal("food_discovered", "minecraft:apple", Set.of());
        var eat = new Signal("food_consumed", "minecraft:apple", Set.of());
        var fresh = ProgressionMath.join(path, Track.empty());
        var first = ProgressionMath.collectMilestoneCriteria(path, fresh, apple);
        var fed = ProgressionMath.collectMilestoneCriteria(path, first, eat);

        // Respec and rejoin can both emit a new local first taste with the old deed counters.
        var departed = new Track(false, 0, 0, 0, Map.of(), fed.milestones(), fed.counters());
        for (var restored : List.of(ProgressionMath.refundAll(path, fed), ProgressionMath.join(path, departed))) {
            var again = ProgressionMath.collectMilestoneCriteria(path, restored, apple);
            assertEquals(restored, again);
            var second = ProgressionMath.collectMilestoneCriteria(path, again, eat);
            assertEquals(2, second.criterionCount(ProgressionMath.counterKey(hunger.id(), 0)));
            var carrot = new Signal("food_discovered", "minecraft:carrot", Set.of());
            var varied = ProgressionMath.collectMilestoneCriteria(path, second, carrot);
            assertEquals(2, varied.criterionCount(ProgressionMath.counterKey(vitality.id(), 0)));
            assertEquals(2, varied.criterionCount(ProgressionMath.counterKey(hunger.id(), 1)));
        }
        assertEquals(1, ProgressionMath.collectMilestoneCriteria(path, fresh, apple)
                .criterionCount(ProgressionMath.counterKey(vitality.id(), 0)));
    }
}
