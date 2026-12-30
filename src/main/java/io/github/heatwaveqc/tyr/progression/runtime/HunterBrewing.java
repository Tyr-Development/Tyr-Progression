package io.github.heatwaveqc.tyr.progression.runtime;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.alchemy.PotionContents;
import net.neoforged.neoforge.common.brewing.IBrewingRecipe;
import net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent;

/** Only effects resulting from registered ordinary brewing-stand potion recipes. */
public final class HunterBrewing {
    private HunterBrewing() {}
    public static void register(RegisterBrewingRecipesEvent event) {
        event.getBuilder().addRecipe(CONVERSION);
    }
    static final IBrewingRecipe CONVERSION = new IBrewingRecipe() {
        @Override public boolean isInput(ItemStack input) {
            if (!(input.getItem() instanceof PotionItem)
                || input.is(HunterItems.MUTAGENIC_BREW.get())) return false;
            PotionContents contents = input.get(DataComponents.POTION_CONTENTS);
            return StandPotionEligibility.eligible(contents)
                && HunterMutations.hasEligibleEffect(contents);
        }

        @Override public boolean isIngredient(ItemStack ingredient) {
            return ingredient.is(HunterItems.BIO_MUTAGEN.get());
        }

        @Override public ItemStack getOutput(ItemStack input, ItemStack ingredient) {
            if (!isInput(input) || !isIngredient(ingredient)) return ItemStack.EMPTY;
            PotionContents contents = input.get(DataComponents.POTION_CONTENTS);
            if (contents == null) return ItemStack.EMPTY;
            ItemStack result = new ItemStack(HunterItems.MUTAGENIC_BREW.get());
            // A bottled Iron’s mix is eligible under exactly the same rules.
            // No arbitrary custom effects / alt-machine potion components.
            result.set(DataComponents.POTION_CONTENTS,contents);
            return result;
        }
    };
}
