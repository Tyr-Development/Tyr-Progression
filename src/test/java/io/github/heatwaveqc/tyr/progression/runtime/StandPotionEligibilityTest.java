package io.github.heatwaveqc.tyr.progression.runtime;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StandPotionEligibilityTest {
    @Test void replacementDropsRemovedRecipesAndNeverLicensesAnAddedEffect() {
        var potion = new PotionContents(Potions.SWIFTNESS);
        var mixed = potion.withEffectAdded(new MobEffectInstance(MobEffects.REGENERATION, 200));
        var ids = new HashSet<>(Set.of("minecraft:swiftness"));
        var before = new StandPotionEligibility.Recipes(ids, Set.of());
        ids.clear();
        var removed = new StandPotionEligibility.Recipes(ids, Set.of());
        assertTrue(before.contains(potion));
        assertFalse(before.contains(mixed));
        assertFalse(removed.contains(potion));
        assertFalse(removed.contains(null));
        var restored = new StandPotionEligibility.Recipes(Set.of("minecraft:swiftness"), Set.of(mixed));
        assertTrue(restored.contains(potion));
        assertTrue(restored.contains(mixed));
        assertFalse(restored.contains(potion.withEffectAdded(new MobEffectInstance(MobEffects.REGENERATION, 201))));
    }
}
