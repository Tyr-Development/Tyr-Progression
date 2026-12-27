package io.github.heatwaveqc.tyr.progression.client;

import io.github.heatwaveqc.tyr.progression.runtime.ClientPowerSnapshot;
import io.github.heatwaveqc.tyr.progression.ProgressionMod;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import io.github.heatwaveqc.tyr.progression.network.PassivePowerNetwork.Palm;
import io.github.heatwaveqc.tyr.progression.runtime.Selectors;
import io.github.heatwaveqc.tyr.progression.network.PassivePowerNetwork.Snapshot;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.neoforge.client.event.AddAttributeTooltipsEvent;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock;
import net.minecraft.client.player.LocalPlayer;

/** Client-only network entrypoint; all gameplay still authorized by the server. */
@EventBusSubscriber(modid = ProgressionMod.MOD_ID, value = Dist.CLIENT)
public final class ClientPassivePowers {
    private ClientPassivePowers() {}

    // Reveal only server-approved neighbors, including ore occluded by the front face.
    private static final RenderType OUTLINE=RenderType.create("tyr_palm_outline",
        DefaultVertexFormat.POSITION_COLOR_NORMAL,VertexFormat.Mode.LINES,1536,false,false,
        RenderType.CompositeState.builder().setShaderState(RenderType.RENDERTYPE_LINES_SHADER)
            .setDepthTestState(RenderType.NO_DEPTH_TEST).setWriteMaskState(RenderType.COLOR_WRITE)
            .setCullState(RenderType.NO_CULL).setTransparencyState(RenderType.TRANSLUCENT_TRANSPARENCY)
            .createCompositeState(false));
    private static Palm selection=Palm.CLEAR;
    private static int stage=-1;
    private static int started=-1;

    public static void preview(Palm incoming){
        cracks(-1);
        selection=incoming;
    }
    private static boolean matches(LocalPlayer player,BlockPos pos){
        return !selection.blocks().isEmpty()&&selection.blocks().getFirst().equals(pos)
            &&player.level().dimension().location().toString().equals(selection.dimension());
    }
    @SubscribeEvent public static void start(LeftClickBlock event){
        if(event.getEntity() instanceof LocalPlayer player&&event.getAction()==LeftClickBlock.Action.START)
            started=player.tickCount;
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void palmSpeed(PlayerEvent.BreakSpeed event){
        if(!(event.getEntity() instanceof LocalPlayer p)||event.getNewSpeed()<=0||event.getPosition().isEmpty())return;
        if(matches(p,event.getPosition().get())){
            event.setNewSpeed(event.getNewSpeed()*selection.scale());
        }else if(started>=0&&p.tickCount-started<5&&p.getMainHandItem().isEmpty()&&!p.isCrouching()){
            // A fast fist can predict an instant break before the first server selection arrives.
            for(var rule:ClientPowerSnapshot.mining(p)){
                if(rule.kind().equals("palm")&&Selectors.block(rule.selector(),event.getState())){
                    event.setNewSpeed(0);
                    break;
                }
            }
        }
    }
    @SubscribeEvent public static void highlight(RenderHighlightEvent.Block event){
        var player=Minecraft.getInstance().player;
        if(player==null||selection.blocks().size()<2||!matches(player,event.getTarget().getBlockPos()))return;
        var eye=event.getCamera().getPosition();
        var lines=event.getMultiBufferSource().getBuffer(OUTLINE);
        for(var pos:selection.blocks())
            LevelRenderer.renderLineBox(event.getPoseStack(),lines,new AABB(pos).inflate(.002).move(-eye.x,-eye.y,-eye.z),
                .35F,.9F,1F,.55F);
    }
    @SubscribeEvent public static void progress(ClientTickEvent.Post event){
        if(selection.blocks().size()<2)return;
        var mc=Minecraft.getInstance();
        boolean mining=mc.player!=null&&mc.gameMode!=null&&mc.gameMode.isDestroying()
            &&mc.hitResult instanceof BlockHitResult hit&&hit.getType()==HitResult.Type.BLOCK
            &&matches(mc.player,hit.getBlockPos());
        cracks(mining?mc.gameMode.getDestroyStage():-1);
    }
    private static void cracks(int next){
        if(stage==next)return;
        stage=next;
        var level=Minecraft.getInstance().level;
        // Vanilla owns the center. Keep secondary overlays local and separate from entity IDs.
        if(level!=null)for(int i=1;i<selection.blocks().size();i++)
            level.destroyBlockProgress(Integer.MIN_VALUE+i,selection.blocks().get(i),next);
    }

    public static void accept(Snapshot snapshot) {
        ClientPowerSnapshot.accept(Minecraft.getInstance().player, snapshot.dimension(), snapshot.active(),
            snapshot.mutations(), snapshot.mining(), snapshot.attackPreviews(), snapshot.spells().affinities(), snapshot.spells().dragon(), snapshot.spells().aurealTicks(), snapshot.spells().carried());
    }

    @SubscribeEvent public static void attackTooltip(AddAttributeTooltipsEvent event) {
        if (!event.shouldShow()) return;
        double amount = ClientPowerSnapshot.attackBonus(event.getContext().player(),
            BuiltInRegistries.ITEM.getKey(event.getStack().getItem()));
        if (amount == 0) return;
        String value = (amount > 0 ? "+" : "") + ItemAttributeModifiers.ATTRIBUTE_MODIFIER_FORMAT.format(amount);
        event.addTooltipLines(Component.translatable("tyr_progression.tooltip.mainhand_damage", value)
            .withStyle(amount > 0 ? ChatFormatting.BLUE : ChatFormatting.RED));
    }

    @SubscribeEvent public static void breakSpeed(net.neoforged.neoforge.event.entity.player.PlayerEvent.BreakSpeed event){
        io.github.heatwaveqc.tyr.progression.runtime.MiningPrediction.breakSpeed(event);
    }
    @SubscribeEvent public static void harvest(net.neoforged.neoforge.event.entity.player.PlayerEvent.HarvestCheck event){
        io.github.heatwaveqc.tyr.progression.runtime.MiningPrediction.harvest(event);
    }
    @SubscribeEvent public static void login(ClientPlayerNetworkEvent.LoggingIn event) {
        preview(Palm.CLEAR);
        started=-1;
        ClientPowerSnapshot.clear();
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        preview(Palm.CLEAR);
        started=-1;
        ClientPowerSnapshot.clear();
    }
    @SubscribeEvent public static void clonePlayer(ClientPlayerNetworkEvent.Clone event) {
        preview(Palm.CLEAR);
        started=-1;
        ClientPowerSnapshot.clear();
    }
}
