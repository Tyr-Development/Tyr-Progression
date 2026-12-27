package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.foundation.IntrinsicCasting;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Only scrolls with the standard release, initial quote and self-contained doSpell.
 * No world circles, channeled spells, paid reagents or caster-owned links. */
public record MahouFocus(String scroll) implements IntrinsicCasting.Adapter<ServerPlayer> {
    private static final String ROOT=IntrinsicFocus.ROOT+"mahou/";
    static void register(List<IntrinsicCasting.Adapter<ServerPlayer>> adapters) {
        for (String name:List.of("mystic_eyes","reversion_eyes","black_flame","fay_sight","prediction",
                "insight","death_collection","borrowed_authority","rho_aias","damage_exchange",
                "immunity_exchange","protective_displacement")) adapters.add(new MahouFocus("scroll_"+name));
    }
    public static boolean accepts(ServerPlayer player,String skill,ItemStack stack) {
        if (!skill.startsWith(ROOT)) return true;
        Object data=MxpReflect.staticCall("stepsword.mahoutsukai.util.Utils","getScrollMahou",stack);
        if (data!=null && Boolean.TRUE.equals(MxpReflect.staticCall(
                "stepsword.mahoutsukai.item.spells.SpellScroll","matchCaster",player,data))) return true;
        player.displayClientMessage(Component.literal("Offer an unbound scroll or one bound to you."),true);
        return false;
    }
    private ResourceLocation item() { return ResourceLocation.fromNamespaceAndPath("mahoutsukai",scroll); }
    @Override public String id() { return ROOT+scroll; }
    @Override public boolean supports(IntrinsicCasting.Input input) { return input==IntrinsicCasting.Input.DEDICATED_KEY; }
    @Override public boolean available(ServerPlayer player) { return BuiltInRegistries.ITEM.containsKey(item()); }
    @Override public boolean initiate(ServerPlayer p,IntrinsicCasting.Input input) {
        var item=BuiltInRegistries.ITEM.getOptional(item()).orElse(null);
        if (item==null || p.getCooldowns().isOnCooldown(item)) return false;
        var stack=new ItemStack(item);
        // Same native payment and outcome observer as a physical release. The
        // scratch stack never enters a hand, a container or a drop.
        item.releaseUsing(stack,p.level(),p,stack.getUseDuration(p)-1);
        return true;
    }
}
