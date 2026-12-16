package io.github.heatwaveqc.tyr.progression.runtime.clothing;

import io.github.heatwaveqc.tyr.progression.foundation.TrainingWeight;
import io.github.heatwaveqc.tyr.progression.runtime.ClothingApi;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/** Eight matching lead units around a training garment add one weight tier. */
public final class WeightGarmentRecipe extends CustomRecipe {
    private static final TagKey<Item> NUGGET=lead("nuggets/lead"), INGOT=lead("ingots/lead"), BLOCK=lead("storage_blocks/lead");
    private static TagKey<Item> lead(String id){return TagKey.create(Registries.ITEM,ResourceLocation.fromNamespaceAndPath("c",id));}
    public static TagKey<Item> leadTag(TrainingWeight tier){
        return switch(tier){
            case LIGHT -> NUGGET;
            case HEAVY -> INGOT;
            case EXTREME -> BLOCK;
            case NORMAL -> throw new IllegalArgumentException("Normal is not an upgrade");
        };
    }
    public static TrainingWeight leadTier(ItemStack stack){
        int count=(stack.is(NUGGET)?1:0)+(stack.is(INGOT)?1:0)+(stack.is(BLOCK)?1:0);
        return count!=1?TrainingWeight.NORMAL:stack.is(BLOCK)?TrainingWeight.EXTREME:
                stack.is(INGOT)?TrainingWeight.HEAVY:TrainingWeight.LIGHT;
    }
    public WeightGarmentRecipe(CraftingBookCategory category){super(category);}
    private record Match(ItemStack garment,TrainingWeight tier){}
    private static Match match(CraftingInput input){
        if(input.width()!=3||input.height()!=3)return null;
        var garment=input.getItem(4);
        if(!ClothingItems.isTrainingGarment(garment)||!ClothingApi.isNonProtective(garment))return null;
        var tier=leadTier(input.getItem(0));
        var current=garment.getOrDefault(ClothingComponents.TRAINING_WEIGHT.get(),TrainingWeight.NORMAL);
        if(!current.canUpgradeTo(tier))return null;
        for(int i=1;i<9;i++){
            if(i!=4&&leadTier(input.getItem(i))!=tier)return null;
        }
        return new Match(garment,tier);
    }
    @Override public boolean matches(CraftingInput input,Level level){return match(input)!=null;}
    @Override public boolean canCraftInDimensions(int w,int h){return w>=3&&h>=3;}
    @Override public ItemStack assemble(CraftingInput input,HolderLookup.Provider provider){
        Match match=match(input); if(match==null)return ItemStack.EMPTY;
        ItemStack result=match.garment().copyWithCount(1);
        result.set(ClothingComponents.TRAINING_WEIGHT.get(),match.tier());
        return result;
    }
    @Override public RecipeSerializer<?> getSerializer(){return ClothingRecipeSerializers.GARMENT_WEIGHT.get();}
}
