package io.github.heatwaveqc.tyr.progression.runtime.relics;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.item.ItemStack;

/** Ownership transfers the paid stack, retaining native research, settings, charges and cooldowns.
 * No item handler, extraction or refund API is exposed. */
public record InnerRelic(String slot, ItemStack stack, Dynamic<?> dormant) {
    public InnerRelic(String slot, ItemStack stack) { this(slot,stack,null); }

    // A temporarily missing item or component must not discard the entire map.
    // Retain the original tag verbatim and retry ordinary decoding on the next load.
    private InnerRelic(String slot, Either<ItemStack,Dynamic<?>> value) {
        this(slot,value.left().orElse(ItemStack.EMPTY),value.right().orElse(null));
    }
    private Either<ItemStack,Dynamic<?>> saved() {
        return dormant==null ? Either.left(stack) : Either.right(dormant);
    }
    public static final Codec<InnerRelic> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("slot").forGetter(InnerRelic::slot),
            Codec.either(ItemStack.CODEC,Codec.PASSTHROUGH).fieldOf("relic").forGetter(InnerRelic::saved)
    ).apply(instance, InnerRelic::new));
}
