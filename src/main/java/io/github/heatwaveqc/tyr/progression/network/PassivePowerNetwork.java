package io.github.heatwaveqc.tyr.progression.network;

import io.github.heatwaveqc.tyr.progression.ProgressionMod;
import io.github.heatwaveqc.tyr.progression.client.ClientPassivePowers;
import io.github.heatwaveqc.tyr.progression.foundation.DragonRates;
import io.github.heatwaveqc.tyr.progression.runtime.CarriedMagic;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Client receives scoped powers and previews. It never sends grant/revoke,
 * owner UUID, skill levels or permission booleans back to the server.
 */
public final class PassivePowerNetwork {
    private PassivePowerNetwork() {}

    public record SpellPreview(Map<ResourceLocation,Integer> affinities, DragonRates dragon, int aurealTicks, CarriedMagic carried) {
        private static final StreamCodec<RegistryFriendlyByteBuf, CarriedMagic> TOOLS=StreamCodec.composite(
            ByteBufCodecs.DOUBLE, CarriedMagic::ember,
            ByteBufCodecs.DOUBLE, CarriedMagic::charge,
            ByteBufCodecs.DOUBLE, CarriedMagic::cooldown,
            ByteBufCodecs.DOUBLE, CarriedMagic::blood,
            ByteBufCodecs.DOUBLE, CarriedMagic::ink,
            ByteBufCodecs.DOUBLE, CarriedMagic::malum,
            CarriedMagic::new);
        static final StreamCodec<RegistryFriendlyByteBuf, SpellPreview> CODEC=StreamCodec.composite(
            ByteBufCodecs.map(HashMap::new, ResourceLocation.STREAM_CODEC, ByteBufCodecs.VAR_INT), SpellPreview::affinities,
            ByteBufCodecs.DOUBLE, preview->preview.dragon().discount(),
            ByteBufCodecs.DOUBLE, preview->preview.dragon().quickening(),
            ByteBufCodecs.VAR_INT, SpellPreview::aurealTicks,
            TOOLS, SpellPreview::carried,
            (bonuses,discount,speed,ticks,tools)->new SpellPreview(bonuses,new DragonRates(discount,speed),ticks,tools));
    }

    public record Snapshot(String dimension, String active,String mutations,String mining,
                           Map<ResourceLocation,Double> attackPreviews, SpellPreview spells) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(ProgressionMod.MOD_ID, "passive_powers"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Snapshot> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.stringUtf8(128), Snapshot::dimension,
                        ByteBufCodecs.stringUtf8(8192), Snapshot::active,
                        ByteBufCodecs.stringUtf8(io.github.heatwaveqc.tyr.progression.core.MutationPowerPolicy.MAX_ENCODED), Snapshot::mutations,
                        ByteBufCodecs.stringUtf8(io.github.heatwaveqc.tyr.progression.core.MiningPredictionRules.MAX_ENCODED), Snapshot::mining,
                        ByteBufCodecs.map(HashMap::new, ResourceLocation.STREAM_CODEC, ByteBufCodecs.DOUBLE), Snapshot::attackPreviews,
                        SpellPreview.CODEC, Snapshot::spells,
                        Snapshot::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Ordered server selection, center first. Only the miner receives these positions. */
    public record Palm(String dimension,List<BlockPos> blocks,float scale) implements CustomPacketPayload {
        public static final Palm CLEAR=new Palm("",List.of(),1);
        static final Type<Palm> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(ProgressionMod.MOD_ID,"palm"));
        static final StreamCodec<RegistryFriendlyByteBuf,Palm> CODEC=StreamCodec.composite(
            ByteBufCodecs.stringUtf8(128),Palm::dimension,
            BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(49)),Palm::blocks,
            ByteBufCodecs.FLOAT,Palm::scale,Palm::new);
        @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(Palm.TYPE,Palm.CODEC,(payload,context)->
            context.enqueueWork(()->ClientPassivePowers.preview(payload)));
        event.registrar("8").playToClient(Snapshot.TYPE, Snapshot.CODEC, (payload, context) ->
                context.enqueueWork(() -> ClientPassivePowers.accept(payload)));
    }
    public static void send(ServerPlayer player, Snapshot value) {
        PacketDistributor.sendToPlayer(player, value);
    }
}
