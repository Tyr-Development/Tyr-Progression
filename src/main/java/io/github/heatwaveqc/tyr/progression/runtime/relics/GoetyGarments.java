package io.github.heatwaveqc.tyr.progression.runtime.relics;

import com.google.common.collect.Multimap;
import io.github.heatwaveqc.tyr.library.attribute.OwnedAttributeModifiers;
import io.github.heatwaveqc.tyr.progression.runtime.EquipmentExclusion;
import static io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect.call;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;

/** Keep Goety's own school, servant, resource and drawback logic. A robe and
 * a headdress can each be selected independently, just as their Curio slots allow. */
public final class GoetyGarments {
    private GoetyGarments() {}
    public static final String ROOT = "tyr_progression:unlimited/goety_gear/";
    static boolean matches(ResourceLocation id) { return id.getNamespace().equals("goety"); }

    static boolean eligible(ServerPlayer player,ResourceLocation id, ItemStack stack) {
        if (!matches(id)) return false;
        String advancement = id.getPath().startsWith("nameless_") ? "read_forbidden_scroll"
                : id.getPath().startsWith("unholy_") ? "kill_a_apostle" : "";
        if (!advancement.isEmpty()) {
            var required = player.server.getAdvancements().get(ResourceLocation.parse("goety:goety/" + advancement));
            if (required == null || !player.getAdvancements().getOrStartProgress(required).isDone()) {
                player.displayClientMessage(Component.literal("Complete Goety’s " + advancement.replace('_',' ') + " advancement first."),true);
                return false;
            }
        }
        if (id.getPath().equals("ring_of_want")) {
            var wanting = player.registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                    .getHolder(ResourceLocation.parse("goety:wanting"));
            if (wanting.isEmpty() || stack.getEnchantmentLevel(wanting.get()) < 3) {
                player.displayClientMessage(Component.literal("Offer the Ring of Want with Wanting III."),true);
                return false;
            }
        }
        return true;
    }

    static boolean conflicts(ServerPlayer player,String name) {
        if (name.endsWith("_robe"))
            return EquipmentExclusion.wearing(player,List.of("#goety:robes"));
        if (name.endsWith("_hat") || name.endsWith("_crown") || name.endsWith("_turban"))
            return EquipmentExclusion.wearing(player,List.of("#goety:crowns","#goety:witches_hat","goety:crone_hat"));
        if (name.endsWith("_cape"))
            return EquipmentExclusion.wearing(player,List.of("goety:nameless_cape","goety:necro_cape"));
        return false;
    }

    static void attributes(ServerPlayer player,ResourceLocation id,ItemStack stack,
                           Object context,Map<ResourceLocation,String> desired) {
        var source = ResourceLocation.fromNamespaceAndPath("tyr_progression",ArsAccessories.matches(id) ? "ars_gear/" + ArsAccessories.key(id) : "goety_gear/" + id.getPath());
        var nativeEffects = call(stack.getItem(),"getAttributeModifiers",context,source,stack);
        if (!(nativeEffects instanceof Multimap<?,?> modifiers)) return;
        int index = 0;
        for (var pair : modifiers.entries()) {
            if (!(pair.getKey() instanceof Holder<?> holder) || !(holder.value() instanceof Attribute attr)
                    || !(pair.getValue() instanceof AttributeModifier modifier)) continue;
            var name = BuiltInRegistries.ATTRIBUTE.getKey(attr);
            if (name == null) continue;
            var target = BuiltInRegistries.ATTRIBUTE.getHolder(name);
            if (target.isEmpty()) continue;
            var instance = player.getAttribute(target.get());
            if (instance == null) continue;
            var key = ResourceLocation.fromNamespaceAndPath("tyr_progression",source.getPath() + "/" + index++);
            OwnedAttributeModifiers.reconcileTransient(instance,key,modifier.amount(),modifier.operation());
            desired.put(key,name.toString());
        }
    }
}
