package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.core.MiningPredictionRules.Rule;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Virtual vanilla tools are context-only stacks: never equipped, granted or persisted. */
public final class ToolForms {
    private ToolForms(){}
    private static final ThreadLocal<PlayerInteractEvent> USING=new ThreadLocal<>();
    static final Rule WEB_SHEARS=new Rule("native","minecraft:cobweb","minecraft:shears",0,true,false);
    static boolean usable(ServerPlayer p){
        return p.getMainHandItem().isEmpty()&&NativeHarvest.canMine(p);
    }
    private static boolean allowed(ServerPlayer p,BlockPos pos){
        var level=p.serverLevel();
        return level.hasChunkAt(pos)&&!level.isOutsideBuildHeight(pos)
            &&level.getWorldBorder().isWithinBounds(pos)&&level.mayInteract(p,pos);
    }
    static ItemStack stack(String form){
        return switch(form){
            case "axe" -> new ItemStack(Items.IRON_AXE);
            case "shovel" -> new ItemStack(Items.IRON_SHOVEL);
            case "hoe" -> new ItemStack(Items.IRON_HOE);
            case "shears" -> new ItemStack(Items.SHEARS);
            default -> ItemStack.EMPTY;
        };
    }
    private static EffectRuntime.Active selected(ServerPlayer p){
        var forms=ActiveEffects.type(p,"tool_form");
        // A bad cross-path configuration must not execute multiple actions.
        return forms.size()==1?forms.getFirst():null;
    }
    static ItemStack shearTool(ServerPlayer p,BlockState state){
        if(!usable(p))return ItemStack.EMPTY;
        var active=selected(p);
        if(active==null||!active.effect().params().get("form").equals("shears")
            ||!Selectors.block(active.effect().selector(),state))return ItemStack.EMPTY;
        var tool=stack("shears");
        // Loot tables decide whether shears matter. A form cannot bypass a required tool.
        return !state.requiresCorrectToolForDrops()||tool.isCorrectToolForDrops(state)?tool:ItemStack.EMPTY;
    }
    // A nested break must not inherit the right-click tool from another player or position.
    static ItemStack cuttingTool(ServerPlayer player,BlockState state,BlockPos pos){
        var tool=shearTool(player,state);
        if(tool.isEmpty()||!state.is(Blocks.COBWEB))return tool;
        return USING.get() instanceof PlayerInteractEvent.RightClickBlock use
            &&use.getEntity()==player&&use.getPos().equals(pos)?tool:new ItemStack(Items.IRON_SWORD);
    }
    private static final class VirtualContext extends UseOnContext {
        VirtualContext(ServerPlayer p,ItemStack tool,BlockHitResult hit){
            super(p.serverLevel(),p,InteractionHand.MAIN_HAND,tool,hit);
        }
    }
    public static void blockInteract(PlayerInteractEvent.RightClickBlock event){
        if(event.isCanceled()||event.getUseItem()==TriState.FALSE||event.getUseBlock()==TriState.FALSE
            ||event.getHand()!=InteractionHand.MAIN_HAND||!event.getEntity().getMainHandItem().isEmpty())return;
        if(event.getLevel().isClientSide()){
            // Consume the predicted use so the client cannot also use its offhand.
            if(event.getLevel().getBlockState(event.getPos()).is(Blocks.COBWEB)
                &&ClientPowerSnapshot.mining(event.getEntity()).contains(WEB_SHEARS)){
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
            }
            return;
        }
        if(!(event.getEntity() instanceof ServerPlayer p)||!usable(p)||USING.get()!=null||!allowed(p,event.getPos()))return;
        var athame=EidolonTechniques.forage(p);
        if(!athame.isEmpty() && p.canInteractWithBlock(event.getPos(),0)
                && athame.getItem().isEnabled(p.level().enabledFeatures())
                && !p.getCooldowns().isOnCooldown(athame.getItem())){
            USING.set(event);
            try{
                var result=athame.useOn(new VirtualContext(p,athame,event.getHitVec()));
                if(result!=InteractionResult.PASS){
                    event.setCanceled(true);
                    event.setCancellationResult(result);
                    return;
                }
            }finally{USING.remove();}
        }
        var active=selected(p);
        if(active==null)return;
        var state=p.serverLevel().getBlockState(event.getPos());
        if(!Selectors.block(active.effect().selector(),state))return;
        var tool=stack(active.effect().params().get("form"));
        if(tool.isEmpty())return;
        USING.set(event);
        try{
            if(tool.is(Items.IRON_HOE)&&ApothicTechniques.bless(p,tool,event.getPos())){
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
                return;
            }
            if(tool.is(Items.SHEARS)&&state.is(Blocks.COBWEB)){
                // Keep native BreakEvent, harvest checks, removal and loot in a single player break.
                boolean cut=p.canInteractWithBlock(event.getPos(),0)&&p.gameMode.destroyBlock(event.getPos());
                event.setCanceled(true);
                event.setCancellationResult(cut?InteractionResult.CONSUME:InteractionResult.FAIL);
                return;
            }
            // These block handlers own carving and honey collection. Never offer a
            // temporary stack to arbitrary storage or item-transfer callbacks.
            var result=InteractionResult.PASS;
            if(tool.is(Items.SHEARS)&&(state.is(Blocks.PUMPKIN)||state.is(BlockTags.BEEHIVES)))
                result=state.useItemOn(tool,p.serverLevel(),p,InteractionHand.MAIN_HAND,event.getHitVec()).result();
            // Native item use owns trimming, stripping, paths, dousing and tilling.
            if(result==InteractionResult.PASS)
                result=tool.useOn(new VirtualContext(p,tool,event.getHitVec()));
            if(result!=InteractionResult.PASS){
                event.setCanceled(true);
                event.setCancellationResult(result);
            }
        }finally{USING.remove();}
    }
    /** An eligible shears form takes precedence over barehand animal friendship. */
    public static boolean entityInteract(ServerPlayer p,PlayerInteractEvent.EntityInteract event){
        if(event.isCanceled()||event.getHand()!=InteractionHand.MAIN_HAND||!usable(p)||USING.get()!=null
            ||!(event.getTarget() instanceof LivingEntity target)||!target.isAlive()
            ||target.level()!=p.serverLevel()||!allowed(p,target.blockPosition()))return false;
        var active=selected(p);
        if(active==null||!active.effect().params().get("form").equals("shears"))return false;
        var selector=active.effect().params().getOrDefault("entity_target","");
        if(selector.isEmpty()||!Selectors.entity(selector,target))return false;
        var tool=stack("shears");
        if (target instanceof net.minecraft.world.entity.animal.Sheep) ApothicTechniques.shearing(p,tool);
        USING.set(event);
        try{
            var result=tool.getItem().interactLivingEntity(tool,p,target,InteractionHand.MAIN_HAND);
            if(result!=InteractionResult.PASS){
                event.setCanceled(true);
                event.setCancellationResult(result);
            }
            // Never breed an animal the player attempted to shear.
            return true;
        }finally{USING.remove();}
    }
}
