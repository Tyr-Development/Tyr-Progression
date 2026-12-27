package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.library.compat.NeoForgeProviderVersions;
import io.github.heatwaveqc.tyr.progression.enchanting.foundation.EnchantingProviderPolicy;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import java.util.Set;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Forbidden & Arcanus 2.6.1. Use the native Fiery loot condition and one footing adjustment. */
public final class ForbiddenPrisms {
    private ForbiddenPrisms() {}
    private static final String SEA = "tyr_progression:sea_prism";
    private static final String HELPER = "com.stal111.forbidden_arcanus.common.item.modifier.ModifierHelper";
    private static boolean supported;

    public static void register() {
        if (!SoulHarvestRuntime.supported("forbidden_arcanus","2.6.1")) return;
        supported = true;
        PassivePowers.register(SEA,p -> PathPowers.rank(p,"monk/sea_prism")>0 ? Set.of(SEA) : Set.of());
        NeoForge.EVENT_BUS.addListener(ForbiddenPrisms::heal);
        if (!EnchantingProviderPolicy.techniques(NeoForgeProviderVersions.runtime()))
            NeoForge.EVENT_BUS.addListener(ForbiddenPrisms::footing);
    }

    private static boolean submerged(Player p) {
        return supported && p.isEyeInFluidType(NeoForgeMod.WATER_TYPE.value())
            && (p instanceof ServerPlayer server ? PassivePowers.active(server,SEA)
                : ClientPowerSnapshot.leased(p,SEA) && ClothingApi.isUnarmored(p));
    }

    static boolean seaFooting(Player p) { return p.getMainHandItem().isEmpty() && submerged(p); }

    private static void footing(PlayerEvent.BreakSpeed event) {
        if (!event.isCanceled() && !event.getEntity().onGround() && seaFooting(event.getEntity()))
            event.setNewSpeed(event.getNewSpeed()*5);
    }

    private static void heal(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer p && p.tickCount%100==0 && p.getHealth()<p.getMaxHealth()
                && submerged(p)) p.heal(2);
    }

    /** The caller supplies only the scoped, non-Silk, non-shearing harvest carrier. */
    static ItemStack smelter(ServerPlayer p,ItemStack carrier) {
        if (!supported || PathPowers.rank(p,"monk/smelter_prism")<1) return carrier;
        var key=ResourceKey.createRegistryKey(ResourceLocation.parse("forbidden_arcanus:item_modifier"));
        var fiery=p.registryAccess().registry(key).flatMap(r->r.getHolder(ResourceLocation.parse("forbidden_arcanus:fiery")));
        if (fiery.isEmpty()) return carrier;
        var tool=carrier.isEmpty() ? new ItemStack(Items.STICK) : carrier.copy();
        MxpReflect.staticCall(HELPER,"setModifier",tool,fiery.get());
        return Boolean.TRUE.equals(MxpReflect.staticCall(HELPER,"hasModifier",tool,fiery.get())) ? tool : carrier;
    }
}
