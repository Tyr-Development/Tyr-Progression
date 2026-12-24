package io.github.heatwaveqc.tyr.progression.compat.jade;

import io.github.heatwaveqc.tyr.progression.client.ClientTooltipMilestones;
import io.github.heatwaveqc.tyr.progression.client.NativeProjecteKnowledge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import snownee.jade.api.Accessor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.ui.IBoxElement;

/**
 * Client-only optional Jade adapter for ProjectE 1.21.1's JadeDataProvider.
 *
 * ProjectE registers a provider with UID projecte:emc_provider, which adds
 * precisely one translated block valuation line. Jade automatically tags
 * provider elements with the UID; this post-collection callback removes only
 * that element, leaving all other Jade providers, block labels, stored matter,
 * machine status and hover information untouched.
 *
 * Jade discovers @WailaPlugin only when Jade itself is present; the annotation
 * also requires ProjectE before loading the class. The Jade dependency is
 * compile-only, so neither mod is required by Progression at runtime.
 */
@WailaPlugin("projecte")
public final class ProjecteEmcJadePlugin implements IWailaPlugin {

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.addTooltipCollectedCallback(Integer.MAX_VALUE, Client::filter);
    }

    /** Jade discovers the plugin on both sides. Only the client callback resolves LocalPlayer. */
    private static final class Client {
        private static final ResourceLocation PROJECTE_BLOCK_EMC =
            ResourceLocation.fromNamespaceAndPath("projecte", "emc_provider");

        private static void filter(IBoxElement root, Accessor<?> accessor) {
            if (!(accessor instanceof BlockAccessor block)) return;
            ITooltip tooltip = root.getTooltip();
            if (tooltip.get(PROJECTE_BLOCK_EMC).isEmpty()) return;

            // ProjectE prices the block itself, not the picked stack.
            LocalPlayer local = Minecraft.getInstance().player;
            if (local == null || local != accessor.getPlayer()
                || !ClientTooltipMilestones.mayShowProjecteNumber(
                    NativeProjecteKnowledge.hasKnowledge(local, new ItemStack(block.getBlock().asItem())), true)) {
                tooltip.remove(PROJECTE_BLOCK_EMC);
            }
        }
    }
}
