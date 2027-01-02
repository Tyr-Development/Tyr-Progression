package io.github.heatwaveqc.tyr.progression.network;

import io.github.heatwaveqc.tyr.progression.ProgressionMod;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect;
import io.github.heatwaveqc.tyr.progression.runtime.paths.domestic.DomesticRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Recipient-only. Use the same native function as AddWaypointPacket without an editor or an OP command. */
public record ScholarWaypoint(ResourceLocation dimension,ResourceLocation structure,BlockPos center)
        implements CustomPacketPayload {
    private static final Type<ScholarWaypoint> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(
            ProgressionMod.MOD_ID,"scholar_waypoint"));
    private static final StreamCodec<RegistryFriendlyByteBuf,ScholarWaypoint> CODEC=StreamCodec.composite(
            ResourceLocation.STREAM_CODEC,ScholarWaypoint::dimension,ResourceLocation.STREAM_CODEC,ScholarWaypoint::structure,
            BlockPos.STREAM_CODEC,ScholarWaypoint::center,ScholarWaypoint::new);

    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}

    static void register(RegisterPayloadHandlersEvent event){
        event.registrar("1").playToClient(TYPE,CODEC,(payload,context)->
            context.enqueueWork(()->payload.show(context.player())));
    }

    public static void send(ServerPlayer player,ResourceLocation id,BlockPos center){
        PacketDistributor.sendToPlayer(player,new ScholarWaypoint(player.level().dimension().location(),id,center));
    }

    private void show(Player player){
        var name=Component.translatableWithFallback(structure.toLanguageKey("structure"),
                DomesticRules.readable(structure.getPath())).getString();
        if(!structure.getNamespace().equals("minecraft"))name+=" ("+DomesticRules.readable(structure.getNamespace())+")";
        var ftb=ModList.get().getModContainerById("ftbchunks");
        if(ftb.isPresent()&&ftb.get().getModInfo().getVersion().toString().equals("2101.1.24")){
            var pos=GlobalPos.of(ResourceKey.create(Registries.DIMENSION,dimension),center);
            try{
                var result=MxpReflect.staticCall("dev.ftb.mods.ftbchunks.client.FTBChunksClient","addWaypoint",name,pos,0x55FFFF);
                if(result!=null)return;
            }catch(RuntimeException|LinkageError unavailable){
                // An unavailable client map cannot veto or duplicate the server discovery.
            }
        }
        player.displayClientMessage(Component.literal("Map unavailable · "+name+" · "+center.toShortString()+" · "+dimension),false);
    }
}
