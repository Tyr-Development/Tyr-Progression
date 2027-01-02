package io.github.heatwaveqc.tyr.progression.network;
import io.github.heatwaveqc.tyr.progression.ProgressionMod;
import io.github.heatwaveqc.tyr.progression.client.ClientVision;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** One-way visual permission projection. Clients never submit a vision grant. */
public final class VisionNetwork {
    private VisionNetwork(){}
    public record State(String dimension,int nightAmplifier,int lavaRange,int astralStage,int otherworldTier,int flags) implements CustomPacketPayload{
        public static final Type<State> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(ProgressionMod.MOD_ID,"vision_state"));
        public static final StreamCodec<RegistryFriendlyByteBuf,State> CODEC=StreamCodec.composite(
            ByteBufCodecs.stringUtf8(128),State::dimension,ByteBufCodecs.VAR_INT,State::nightAmplifier,
            ByteBufCodecs.VAR_INT,State::lavaRange,
            ByteBufCodecs.VAR_INT,State::astralStage,ByteBufCodecs.VAR_INT,State::otherworldTier,
            ByteBufCodecs.VAR_INT,State::flags,State::new);
        @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    public static void register(RegisterPayloadHandlersEvent event){
        ScholarWaypoint.register(event);
        event.registrar("6").playToClient(State.TYPE,State.CODEC,(payload,context)->
            context.enqueueWork(()->ClientVision.accept(payload.dimension(),payload.nightAmplifier(),payload.lavaRange(),payload.astralStage(),payload.otherworldTier(),payload.flags())));
    }
    public static void send(ServerPlayer player,int nightAmplifier,int lavaRange,int astralStage,int otherworldTier,int flags){
        PacketDistributor.sendToPlayer(player,new State(player.level().dimension().location().toString(),nightAmplifier,lavaRange,astralStage,otherworldTier,flags));
    }
}
