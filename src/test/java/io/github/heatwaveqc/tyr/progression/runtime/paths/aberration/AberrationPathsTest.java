package io.github.heatwaveqc.tyr.progression.runtime.paths.aberration;

import static org.junit.jupiter.api.Assertions.*;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.electronwill.nightconfig.toml.TomlParser;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

/** Approved threshold, ownership, organ slot and legal point budget examples. */
class AberrationPathsTest {
    @Test void oneHitClosesMultipleLinesAndOnlyMealsCrossBack() {
        int closed = SlimeBody.crossed(80, 80, 17, 2);
        assertEquals(3, closed);
        assertEquals(6, Integer.bitCount(closed) * SlimeBody.CHILDREN);
        assertEquals(40f / 3, SlimeBody.boundary(80, 0) / SlimeBody.CHILDREN);
        assertEquals(20f / 3, SlimeBody.boundary(80, 1) / SlimeBody.CHILDREN);
        assertEquals(20, SlimeBody.ceiling(80, closed));
        assertEquals(1, SlimeBody.scale(2, closed));
        assertEquals(closed, SlimeBody.afterMeal(80, 20, closed));
        closed = SlimeBody.afterMeal(80, 17 + 12, closed);
        assertEquals(1, closed);
        assertEquals(40, SlimeBody.ceiling(80, closed));
        assertEquals(2, SlimeBody.scale(2, closed));
        assertEquals(0, SlimeBody.afterMeal(80, 41, closed));
    }

    @Test void crossingRequiresDamageFromStrictlyAboveAndGrowthAddsDeeperLines() {
        assertEquals(0, SlimeBody.crossed(20, 10, 9, 0));
        assertEquals(0, SlimeBody.crossed(20, 9, 12, 0));
        assertEquals(1, SlimeBody.crossed(20, 11, 10, 0));
        assertEquals(7, SlimeBody.crossed(20, 20, 2.5f, 0));
        assertEquals(15, SlimeBody.crossed(40, 40, 2.5f, 1));
        assertEquals(31, SlimeBody.crossed(80, 80, 2.5f, 2));
        assertEquals(2.5f, SlimeBody.ceiling(80, 31));
        assertEquals(.125, SlimeBody.scale(2, 31));
        assertEquals(0, SlimeBody.crossed(80, 80, 0, 2));
        assertEquals(0, SlimeBody.afterMeal(80, 80, 31));
    }

    @Test void survivingSiblingsReserveOnlyTheirOwnLineAcrossPersistence() {
        UUID first = UUID.randomUUID(), second = UUID.randomUUID();
        var records = new CompoundTag();
        var broods = new SlimeBroods(records);
        var children = List.of(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        for (UUID child : children) broods.add(first, child, 0);
        broods.add(first, UUID.randomUUID(), 1);
        broods.add(second, UUID.randomUUID(), 0);
        assertFalse(broods.owns(second, children.getFirst()));
        broods.remove(first, children.getFirst());
        broods.remove(first, children.getFirst());
        broods.remove(first, children.get(1));
        var loaded = new SlimeBroods(broods.save(new CompoundTag(), null).getCompound("groups"));
        assertTrue(loaded.occupied(first, 0));
        assertTrue(loaded.owns(first, children.getLast()));
        loaded.remove(first, children.getLast());
        assertFalse(loaded.occupied(first, 0));
        assertTrue(loaded.occupied(first, 1));
        assertTrue(loaded.occupied(second, 0));
    }

    @Test void trunkGatesTwoMajorAndThreeMinorChoices() {
        int[] milestones = {0, 9, 10, 14, 15, 24, 25, 34, 35, 50};
        assertArrayEquals(new int[]{0,0,0,0,1,1,1,1,2,2}, Arrays.stream(milestones).map(n -> Anatomy.slots(true,n)).toArray());
        assertArrayEquals(new int[]{1,1,2,2,2,2,3,3,3,3}, Arrays.stream(milestones).map(n -> Anatomy.slots(false,n)).toArray());
    }

    @Test void pointsCannotBeReinvestedIntoARefundedOrRemoltedSlotTooEarly() {
        assertFalse(Anatomy.trainable(true, 0, 50));
        assertFalse(Anatomy.trainable(true, 1, 0));
        assertTrue(Anatomy.trainable(true, 1, 15));
        assertFalse(Anatomy.trainable(true, 2, 34));
        assertTrue(Anatomy.trainable(true, 2, 35));
        assertTrue(Anatomy.trainable(false, 1, 0));
        assertFalse(Anatomy.trainable(false, 2, 9));
        assertFalse(Anatomy.trainable(false, 3, 24));
        assertTrue(Anatomy.trainable(false, 3, 25));
    }

    private static InputStreamReader resource(String name) {
        var stream = AberrationPathsTest.class.getResourceAsStream(name);
        assertNotNull(stream, name);
        return new InputStreamReader(stream, StandardCharsets.UTF_8);
    }

    @Test void everyOrganAndFamilyHasASelectionGateAndMasteryCostsOneHundred() throws Exception {
        for (String path : List.of("spawn", "sapient_slime")) {
            try (var tree = resource("/config/tyr_progression/paths/" + path + ".toml");
                 var catalog = resource("/data/tyr_progression/tyr_progression/skill_catalog/" + path + ".json")) {
                List<UnmodifiableConfig> rows = new TomlParser().parse(tree).get("skills");
                var abilities = JsonParser.parseReader(catalog).getAsJsonObject().getAsJsonObject("abilities");
                var costs = new HashMap<String,Integer>();
                var ids = new HashSet<String>();
                for (var row : rows) {
                    String id = row.get("id"), lane = row.get("lane"), key = row.get("ability");
                    int levels = row.get("levels");
                    assertTrue(ids.add(id));
                    var ability = abilities.getAsJsonObject(key);
                    assertNotNull(ability, id);
                    costs.merge(lane, levels, Integer::sum);
                    String flag = null;
                    if (lane.endsWith("organs")) {
                        assertEquals(10, levels);
                        assertTrue((lane.startsWith("Major") ? Anatomy.MAJOR : Anatomy.MINOR).contains(id));
                        assertEquals("tyr_progression:spawn/train/" + id, ability.getAsJsonObject("purchase_when").get("id").getAsString());
                        flag = id;
                    } else if (Set.of("Green","Magma","Blood").contains(lane)) flag = lane.toLowerCase(Locale.ROOT);
                    if (flag != null) assertEquals("tyr_progression:" + path + "/" + flag,
                        ability.getAsJsonObject("eligibility").get("id").getAsString());
                }
                if (path.equals("spawn")) {
                    assertEquals(Map.of("Shared trunk",50,"Major organs",80,"Minor organs",80), costs);
                    assertEquals(100, costs.get("Shared trunk") + 10 * (Anatomy.slots(true, 50) + Anatomy.slots(false, 50)));
                } else {
                    assertEquals(Map.of("Body",35,"Colony",35,"Green",30,"Magma",30,"Blood",30), costs);
                    for (String branch : List.of("Green","Magma","Blood"))
                        assertEquals(100, costs.get("Body") + costs.get("Colony") + costs.get(branch));
                }
            }
        }
    }
}
