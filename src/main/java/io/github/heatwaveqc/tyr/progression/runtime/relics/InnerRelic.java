package io.github.heatwaveqc.tyr.progression.runtime.relics;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.item.ItemStack;

/** Ownership transfers the paid stack, retaining native research, settings, charges and cooldowns.
 * No item handler, extraction or refund API is exposed. */
public record InnerRelic(String slot, ItemStack stack) {
    public static final Codec<InnerRelic> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("slot").forGetter(InnerRelic::slot),
            ItemStack.OPTIONAL_CODEC.fieldOf("relic").forGetter(InnerRelic::stack)
    ).apply(instance, InnerRelic::new));
}
