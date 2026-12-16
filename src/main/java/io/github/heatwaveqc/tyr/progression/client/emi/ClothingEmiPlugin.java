package io.github.heatwaveqc.tyr.progression.client.emi;

import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiCraftingRecipe;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import io.github.heatwaveqc.tyr.progression.ProgressionMod;
import io.github.heatwaveqc.tyr.progression.foundation.GarmentPalette;
import io.github.heatwaveqc.tyr.progression.foundation.TartanPalette;
import io.github.heatwaveqc.tyr.progression.foundation.TrainingWeight;
import io.github.heatwaveqc.tyr.progression.runtime.ClothingApi;
import io.github.heatwaveqc.tyr.progression.runtime.clothing.ClothingComponents;
import io.github.heatwaveqc.tyr.progression.runtime.clothing.ClothingItems;
import io.github.heatwaveqc.tyr.progression.runtime.clothing.TartanCrafting;
import io.github.heatwaveqc.tyr.progression.runtime.clothing.WeightGarmentRecipe;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Function;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Optional client-only plugin, discovered by EMI's NeoForge annotation scanner.
 * Synthetic examples describe the three actual server recipes, never grant
 * items or implement a second crafting transaction. */
@EmiEntrypoint
public final class ClothingEmiPlugin implements EmiPlugin {
    private static ResourceLocation id(String path){
        return ResourceLocation.fromNamespaceAndPath(ProgressionMod.MOD_ID,path);
    }
    private static boolean exists(EmiRegistry registry,String path,Class<?> type){
        return registry.getRecipeManager().byKey(id(path))
                .map(entry->type.isInstance(entry.value())).orElse(false);
    }
    private static EmiStack stack(Item item){return EmiStack.of(item);}
    private static EmiIngredient alternatives(List<Item> items){
        return EmiIngredient.of(items.stream().map(ClothingEmiPlugin::stack).toList());
    }
    private static ItemStack colored(Item item,int packed,TrainingWeight tier){
        var result=new ItemStack(item);
        result.set(ClothingComponents.GARMENT_PALETTE.get(),new GarmentPalette(packed));
        if(tier!=TrainingWeight.NORMAL)result.set(ClothingComponents.TRAINING_WEIGHT.get(),tier);
        return result;
    }
    private static final List<Integer> KILT_SLOTS=List.of(0,1,2,4);
    private static final List<Integer> RECOLOR_SLOTS=List.of(0,1,3,4);

    @Override public void register(EmiRegistry registry){
        if(exists(registry,"tartan_kilt",io.github.heatwaveqc.tyr.progression.runtime.clothing.TartanKiltRecipe.class)){
            var wool=TartanCrafting.woolItems();
            var any=alternatives(wool);
            var example=new ItemStack(ClothingItems.TARTAN_KILT.get());
            example.set(ClothingComponents.TARTAN_PALETTE.get(),TartanPalette.of(6,8,15,12));
            registry.addRecipe(new Preview(id("/clothing/kilt"),
                    List.of(any,any,any,EmiStack.EMPTY,any),EmiStack.of(example),
                    KILT_SLOTS,(r,i)->{
                        var palette=new TartanPalette(r.nextInt(65536));
                        if(i<4)return stack(wool.get(palette.dye(i)));
                        var result=new ItemStack(ClothingItems.TARTAN_KILT.get());
                        result.set(ClothingComponents.TARTAN_PALETTE.get(),palette);
                        return EmiStack.of(result);
                    }));
        }
        boolean recolor=exists(registry,"garment_recolor",io.github.heatwaveqc.tyr.progression.runtime.clothing.GarmentRecolorRecipe.class);
        boolean weight=exists(registry,"garment_weight",WeightGarmentRecipe.class);
        var dyes=new ArrayList<Item>();
        for(int i=0;i<16;i++)dyes.add(DyeItem.byColor(DyeColor.byId(i)));
        var anyDye=alternatives(dyes);
        for(var garment:ClothingItems.trainingGarments()){
            if(!ClothingApi.isNonProtective(new ItemStack(garment)))continue;
            String name=BuiltInRegistries.ITEM.getKey(garment).getPath();
            if(recolor){
                registry.addRecipe(new Preview(id("/clothing/recolor/"+name),
                        List.of(stack(garment),anyDye,EmiStack.EMPTY,anyDye,anyDye),
                        EmiStack.of(colored(garment,GarmentPalette.of(11,4,9).packed(),TrainingWeight.NORMAL)),
                        RECOLOR_SLOTS,(r,i)->{
                            int before=r.nextInt(4096),after=r.nextInt(4096);
                            var tier=TrainingWeight.byId(r.nextInt(4));
                            if(i==0)return EmiStack.of(colored(garment,before,tier));
                            if(i<4)return stack(dyes.get(new GarmentPalette(after).dye(i-1)));
                            return EmiStack.of(colored(garment,after,tier));
                        }));
            }
            if(weight)for(var tier:TrainingWeight.values()){
                if(tier==TrainingWeight.NORMAL)continue;
                // Use exactly the same tag classification as the real recipe.
                // Empty or ambiguous tags must not advertise impossible upgrades.
                var lead=EmiIngredient.of(WeightGarmentRecipe.leadTag(tier)).getEmiStacks().stream()
                        .filter(s->!s.isEmpty()&&WeightGarmentRecipe.leadTier(s.getItemStack())==tier).toList();
                if(lead.isEmpty())continue;
                var prior=TrainingWeight.byId(tier.id()-1);
                int sample=GarmentPalette.of(11,4,9).packed();
                var center=EmiStack.of(colored(garment,sample,prior));
                var unit=EmiIngredient.of(lead);
                registry.addRecipe(new Preview(id("/clothing/weight/"+name+"/"+tier.id()),
                        List.of(unit,unit,unit,unit,center,unit,unit,unit,unit),
                        EmiStack.of(colored(garment,sample,tier)),
                        List.of(0,1,2,3,4,5,6,7,8),(r,i)->{
                            int palette=r.nextInt(4096);
                            if(i==4)return EmiStack.of(colored(garment,palette,prior));
                            if(i==9)return EmiStack.of(colored(garment,palette,tier));
                            return lead.get(r.nextInt(lead.size()));
                        }));
            }
        }
    }
    @FunctionalInterface private interface Frame { EmiIngredient get(Random random,int slot); }

    /** EMI generated widgets sharing a seed use the same one-second frame.
     * All input/output channels therefore derive from the same sample.
     * Recipe tree/fill disabled: arbitrary component-bearing recipes are not
     * safe to treat as fixed transactions. Actual crafting remains native. */
    private static final class Preview extends EmiCraftingRecipe{
        private final List<Integer> slots;
        private final Frame frame;
        private final int seed;
        Preview(ResourceLocation id,List<EmiIngredient> inputs,EmiStack output,
                List<Integer> slots,Frame frame){
            super(inputs,output,id,false);
            this.slots=slots;this.frame=frame;this.seed=id.hashCode();
        }
        @Override public boolean supportsRecipeTree(){return false;}
        @Override public boolean hideCraftable(){return true;}
        @Override public void addWidgets(WidgetHolder widgets){
            widgets.addTexture(EmiTexture.EMPTY_ARROW,60,18);
            for(int cell=0;cell<9;cell++){
                int index=slots.indexOf(cell);
                int x=cell%3*18,y=cell/3*18;
                if(index<0)widgets.addSlot(EmiStack.EMPTY,x,y);
                else widgets.addGeneratedSlot(r->frame.get(r,index),seed,x,y);
            }
            widgets.addGeneratedSlot(r->frame.get(r,slots.size()),seed,92,14)
                    .large(true).recipeContext(this);
        }
    }
}
