package io.github.heatwaveqc.tmm.transformations.magic;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

/** Keep native item identities if the other provider or its item is absent. */
public final class MahouCatalystDustBridge {
    private MahouCatalystDustBridge() {}
    public static List<Item> explicitDustItems() {
        List<Item> items = new ArrayList<>();
        for (String id : MahouCatalystDustPolicy.acceptedInputs()) {
            BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).ifPresent(item -> {
                if (eligibilityItem(item) != item) items.add(item);
            });
        }
        return items;
    }
    public static Item eligibilityItem(Item original) {
        String powder = MahouCatalystDustPolicy.nativePowder(BuiltInRegistries.ITEM.getKey(original).toString());
        if (powder == null) return original;
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(powder)).orElse(original);
    }
    public static Item canonicalOutput(Item original) {
        String dust = MahouCatalystDustPolicy.canonicalDust(BuiltInRegistries.ITEM.getKey(original).toString());
        if (dust == null) return original;
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(dust)).orElse(original);
    }
}
