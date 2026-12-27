package io.github.heatwaveqc.tyr.progression.runtime.relics;

import io.github.heatwaveqc.tyr.progression.ProgressionMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Owner-only native prediction, one changed relic per packet. No serverbound data. */
public final class RelicNetwork {
    private RelicNetwork() {}
    private record Update(ResourceLocation id, String slot, ItemStack stack, int address) implements CustomPacketPayload {
        private static final Type<Update> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
                ProgressionMod.MOD_ID,"active_relic"));
        private static final StreamCodec<RegistryFriendlyByteBuf,Update> CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, Update::id, ByteBufCodecs.stringUtf8(64), Update::slot,
                ItemStack.OPTIONAL_STREAM_CODEC, Update::stack, ByteBufCodecs.INT, Update::address, Update::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("2").playToClient(Update.TYPE, Update.CODEC, (payload,context) ->
                context.enqueueWork(() -> RelicAssimilation.accept(context.player(), payload.id(),
                        new InnerRelic(payload.slot(),payload.stack()),payload.address())));
    }
    static void send(ServerPlayer player, ResourceLocation id, InnerRelic relic, int address) {
        PacketDistributor.sendToPlayer(player,new Update(id,relic.slot(),relic.stack().copy(),address));
    }
    static void remove(ServerPlayer player, ResourceLocation id) {
        PacketDistributor.sendToPlayer(player,new Update(id,"",ItemStack.EMPTY,0));
    }
}
