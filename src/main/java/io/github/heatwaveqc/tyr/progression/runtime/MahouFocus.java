package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.foundation.IntrinsicCasting;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.MahouDirectActions;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Individual learned scrolls use their standard release. Mystic Code instead
 * casts from a live owned implement with its real inventory, wear and blacklist. */
public record MahouFocus(String scroll) implements IntrinsicCasting.Adapter<ServerPlayer> {
    private static final String ROOT=IntrinsicFocus.ROOT+"mahou/";
    private static final String CODE="mystic_code";
    static void register(List<IntrinsicCasting.Adapter<ServerPlayer>> adapters) {
        adapters.add(new MahouFocus(CODE));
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
    static boolean releaseOnly(Class<?> type) {
        for (;type!=null;type=type.getSuperclass()) {
            switch(type.getName()) {
                case "stepsword.mahoutsukai.item.spells.boundary.BoundarySpellScroll",
                     "stepsword.mahoutsukai.item.spells.secret.GandrSpellScroll",
                     "stepsword.mahoutsukai.item.spells.secret.FallenDownSpellScroll": return false;
                case "stepsword.mahoutsukai.item.spells.SpellScroll": return true;
            }
        }
        return false;
    }

    private static boolean castCode(ServerPlayer p) {
        // No copy, temporary equip or fallback. Re-resolve the agreed slot at every use.
        var code=p.getInventory().getItem(0);
        if (code.getCount()!=1 || !MahouDirectActions.codeItem(BuiltInRegistries.ITEM.getKey(code.getItem()).toString())) {
            p.displayClientMessage(Component.literal("Put your loaded Mystic Code in hotbar slot 1."),true);
            return false;
        }
        if (p.getCooldowns().isOnCooldown(code.getItem())) return false;
        var loaded=MahouDirectActions.selectedScroll(code);
        if (loaded.isEmpty() || p.getCooldowns().isOnCooldown(loaded.getItem())) return false;
        if (!releaseOnly(loaded.getItem().getClass())) {
            p.displayClientMessage(Component.literal("Use the held Code for block or sustained spells."),true);
            return false;
        }
        // MysticCode.releaseUsing invokes SpellScroll.useAction with the Code's own
        // consumption flag, writes the slot back, and applies First Sorcery wear.
        code.getItem().releaseUsing(code,p.level(),p,code.getUseDuration(p)-1);
        p.getInventory().setChanged();
        return true;
    }

    private ResourceLocation item() { return ResourceLocation.fromNamespaceAndPath("mahoutsukai",scroll); }
    @Override public String id() { return ROOT+scroll; }
    @Override public boolean supports(IntrinsicCasting.Input input) { return input==IntrinsicCasting.Input.DEDICATED_KEY; }
    @Override public boolean available(ServerPlayer player) { return BuiltInRegistries.ITEM.containsKey(item()); }
    @Override public boolean initiate(ServerPlayer p,IntrinsicCasting.Input input) {
        if (CODE.equals(scroll)) return castCode(p);
        var item=BuiltInRegistries.ITEM.getOptional(item()).orElse(null);
        if (item==null || p.getCooldowns().isOnCooldown(item)) return false;
        var stack=new ItemStack(item);
        // Same native payment and outcome observer as a physical release. The
        // scratch stack never enters a hand, a container or a drop.
        item.releaseUsing(stack,p.level(),p,stack.getUseDuration(p)-1);
        return true;
    }
}
