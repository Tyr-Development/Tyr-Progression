package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.data.MechanicalSpec;
import io.github.heatwaveqc.tyr.progression.foundation.BoundedVein;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import io.github.heatwaveqc.tyr.progression.network.PassivePowerNetwork.Palm;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

/** Server-owned mining/scan. Native block destruction is the only secondary break path. */
public final class MiningUtilities {
    private MiningUtilities(){}
    @FunctionalInterface public interface Guard { boolean permits(ServerPlayer player,BlockPos pos,boolean reveal); }
    private static final List<Guard> GUARDS=new CopyOnWriteArrayList<>();
    public static void registerGuard(Guard guard){GUARDS.add(Objects.requireNonNull(guard));}
    // One snapshot per native START. A preview never grants permission to break a block.
    private record Selection(ServerLevel level,ItemStack hand,EffectRuntime.Active power,
                             Map<BlockPos,BlockState> blocks,Palm view){}
    private static final Map<UUID,Selection> MINING=new HashMap<>();
    private static final Map<UUID,Palm> SENT=new HashMap<>();
    private static final Map<UUID,Long> NEXT=new HashMap<>();
    private static final ThreadLocal<NativeBreak> NATIVE=new ThreadLocal<>();
    private static final class NativeBreak {
        final ServerPlayer player;
        final BlockPos pos;
        BlockDropsEvent drops;
        boolean bulk;
        NativeBreak(ServerPlayer player,BlockPos pos){this.player=player;this.pos=pos;}
    }
    private static boolean usable(ServerPlayer p){return p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&!NewbieMode.isNewbie(p)
        &&p.getServer()!=null&&p.getServer().getPlayerList().getPlayer(p.getUUID())==p;}
    private static boolean allowed(ServerPlayer p,ServerLevel level,BlockPos pos,boolean reveal){
        if(!level.hasChunkAt(pos)||level.isOutsideBuildHeight(pos)||!level.getWorldBorder().isWithinBounds(pos)||!level.mayInteract(p,pos))return false;
        return guardsPermit(p,pos,reveal);
    }
    private static boolean guardsPermit(ServerPlayer p,BlockPos pos,boolean reveal){
        for(var guard:GUARDS)try{if(!guard.permits(p,pos,reveal))return false;}catch(RuntimeException|LinkageError bad){return false;}
        return true;
    }
    private static boolean eligible(EffectRuntime.Active a,ServerPlayer p,BlockState state,ItemStack hand){
        var fx=a.effect();
        return (fx.type().equals("vein_mining")&&state.is(Tags.Blocks.ORES)||fx.type().equals("radial_mining"))
            &&Selectors.block(fx.selector(),state)
            &&(fx.emptyHand()?hand.isEmpty():!hand.isEmpty()&&Selectors.item(fx.weapon(),hand))
            &&(!MechanicalSpec.bool(fx.params(),"sneak_only",true)||p.isCrouching());
    }
    private static BlockHitResult aim(ServerPlayer p){
        var eye=p.getEyePosition();
        var end=eye.add(p.getLookAngle().scale(p.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE)));
        return p.serverLevel().clip(new ClipContext(eye,end,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
    }
    private static boolean permitted(ServerPlayer p,BlockPos pos,boolean preview){
        if(p.distanceToSqr(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5)>64||!allowed(p,p.serverLevel(),pos,false))return false;
        // The native break event still performs authorization at completion.
        return !preview||!p.blockActionRestricted(p.serverLevel(),pos,p.gameMode.getGameModeForPlayer())&&guardsPermit(p,pos,true);
    }
    private static boolean harvest(ServerPlayer p,BlockPos pos,BlockState state,EffectRuntime.Active a){
        ItemStack hand=p.getMainHandItem();
        return !state.isAir()&&!state.hasBlockEntity()&&eligible(a,p,state,hand)
            &&(hand.isEmpty()||hand.isCorrectToolForDrops(state))&&state.canHarvestBlock(p.serverLevel(),pos,p);
    }
    private static void vein(BlockPos center,int budget,EffectRuntime.Active power,java.util.function.Predicate<BlockPos> accept){
        BoundedVein.vein(center,budget,MechanicalSpec.bool(power.effect().params(),"diagonals",false),
            (pos,o)->pos.offset(o.x(),o.y(),o.z()),accept);
    }
    private static Selection select(ServerPlayer p,BlockHitResult hit,List<EffectRuntime.Active> powers){
        var level=p.serverLevel();
        var center=hit.getBlockPos();
        if(hit.getType()!=HitResult.Type.BLOCK||!permitted(p,center,true))return null;
        var origin=level.getBlockState(center);
        var a=powers.stream().filter(x->x.effect().amountPerRank()>0&&harvest(p,center,origin,x))
            .min(Comparator.comparingInt((EffectRuntime.Active x)->x.effect().type().equals("vein_mining")?0:
                    MechanicalSpec.bool(x.effect().params(),"same_block_only",false)?1:2)
                .thenComparing(EffectRuntime.Active::id)).orElse(null);
        if(a==null)return null;
        float hardness=origin.getDestroySpeed(level,center);
        if(!Float.isFinite(hardness)||hardness<=0)return null;
        var fx=a.effect();
        boolean radial=fx.type().equals("radial_mining");
        boolean sameBlock=!radial||MechanicalSpec.bool(fx.params(),"same_block_only",false);
        var blocks=new LinkedHashMap<BlockPos,BlockState>();
        var total=new DoubleSummaryStatistics();
        total.accept(hardness);
        blocks.put(center,origin);
        double ratio=radial&&MechanicalSpec.bool(fx.params(),"limit_hardness",true)
            ?MechanicalSpec.number(fx.params(),"hardness_multiplier",3,1,3):0;
        java.util.function.Predicate<BlockPos> add=pos->{
            if(!permitted(p,pos,true))return false;
            var state=level.getBlockState(pos);
            if((sameBlock&&state.getBlock()!=origin.getBlock())||!harvest(p,pos,state,a))return false;
            float h=state.getDestroySpeed(level,pos);
            if(!Float.isFinite(h)||h<0||radial&&!BoundedVein.radialHardness(hardness,h,ratio))return false;
            total.accept(h);
            blocks.put(pos,state);
            return true;
        };
        if(radial){
            int radius=(int)MechanicalSpec.scaled(fx.amountPerRank(),a.rank(),MechanicalSpec.integer(fx.params(),"max_radius",3,1,3));
            if(radius<1)return null;
            var axis=BoundedVein.Axis.valueOf(hit.getDirection().getAxis().name());
            boolean raised=p.onGround()&&!p.isFallFlying()&&!p.getAbilities().flying
                &&MechanicalSpec.bool(fx.params(),"grounded_wall_anchor",false);
            for(var offset:BoundedVein.plane(axis,radius,raised))
                add.test(center.offset(offset.x(),offset.y(),offset.z()));
        }else{
            int radius=MechanicalSpec.integer(fx.params(),"radius",6,1,8);
            int budget=(int)MechanicalSpec.scaled(fx.amountPerRank(),a.rank(),MechanicalSpec.integer(fx.params(),"max_blocks",16,1,32));
            vein(center,budget,a,
                pos->pos.distSqr(center)<=radius*radius&&add.test(pos));
        }
        var view=new Palm(level.dimension().location().toString(),List.copyOf(blocks.keySet()),(float)(hardness/total.getSum()));
        return new Selection(level,p.getMainHandItem(),a,blocks,view);
    }
    private static boolean active(ServerPlayer p,Selection s){
        return usable(p)&&p.serverLevel()==s.level()&&p.getMainHandItem()==s.hand()
            &&ActiveEffects.type(p,s.power().effect().type()).contains(s.power());
    }
    private static void show(ServerPlayer p,Palm view){
        if(view.equals(SENT.getOrDefault(p.getUUID(),Palm.CLEAR)))return;
        if(view.blocks().isEmpty())SENT.remove(p.getUUID());
        else SENT.put(p.getUUID(),view);
        PacketDistributor.sendToPlayer(p,view);
    }
    private static void update(ServerPlayer p,BlockPos start){
        var id=p.getUUID();
        if(usable(p)&&p.serverLevel().getGameTime()>=NEXT.getOrDefault(id,0L)){
            var powers=new ArrayList<>(ActiveEffects.type(p,"vein_mining"));
            powers.addAll(ActiveEffects.type(p,"radial_mining"));
            if(!powers.isEmpty()){
                var hit=aim(p);
                if(start==null||start.equals(hit.getBlockPos())){
                    var selection=select(p,hit,powers);
                    if(selection!=null){
                        if(start!=null&&selection.blocks().size()>1)MINING.put(id,selection);
                        show(p,selection.view());
                        return;
                    }
                }
                // A single block is an explicit native-speed answer for an unpredicted START.
                if(start!=null){
                    show(p,new Palm(p.serverLevel().dimension().location().toString(),List.of(start),1));
                    return;
                }
            }
        }
        show(p,Palm.CLEAR);
    }
    public static void click(LeftClickBlock event){
        if(!(event.getEntity() instanceof ServerPlayer p))return;
        if(event.getAction()==LeftClickBlock.Action.ABORT){MINING.remove(p.getUUID());return;}
        if(event.getAction()!=LeftClickBlock.Action.START)return;
        MINING.remove(p.getUUID());
        if(!event.isCanceled()&&p.canInteractWithBlock(event.getPos(),1.0))update(p,event.getPos());
    }
    public static void speed(PlayerEvent.BreakSpeed event){
        if(!(event.getEntity() instanceof ServerPlayer p)||event.getNewSpeed()<=0)return;
        var s=MINING.get(p.getUUID());
        if(s!=null&&event.getPosition().filter(s.view().blocks().getFirst()::equals).isPresent())
            event.setNewSpeed(event.getNewSpeed()*s.view().scale());
    }
    /** Finish inside the same native call. No delayed origin or independent loot operation. */
    public static boolean nativeBreak(ServerPlayer p,BlockPos pos,java.util.function.BooleanSupplier original){
        var prior=NATIVE.get();
        if(prior!=null){
            if(prior.player==p)prior.bulk=true;
            return original.getAsBoolean();
        }
        if(SpellMiningScope.captures(p.serverLevel(),pos))return original.getAsBoolean();
        var s=MINING.remove(p.getUUID());
        if(s==null||!s.view().blocks().getFirst().equals(pos))
            return original.getAsBoolean();
        if(!valid(p,s,pos))return false;
        var root=new NativeBreak(p,pos);
        NATIVE.set(root);
        try{
            boolean result=original.getAsBoolean();
            if(result&&!root.bulk&&root.drops!=null&&!root.drops.isCanceled()&&s.level().hasChunkAt(pos)
                &&VerifiedMiningXp.removed(s.blocks().get(pos),s.level().getBlockState(pos))){
                var fx=s.power().effect();
                int cooldown=MechanicalSpec.integer(fx.params(),"cooldown_ticks",20,0,200);
                if(cooldown>0)NEXT.put(p.getUUID(),s.level().getGameTime()+cooldown);
                if(fx.type().equals("radial_mining")){
                    for(var next:s.blocks().keySet())if(!pos.equals(next))commit(p,s,next);
                }else{
                    // A vetoed ore can't bridge to otherwise disconnected blocks.
                    int budget=s.blocks().size()-1;
                    vein(pos,budget,s.power(),next->commit(p,s,next));
                }
            }
            return result;
        }finally{NATIVE.remove();}
    }
    private static boolean valid(ServerPlayer p,Selection s,BlockPos pos){
        var state=s.blocks().get(pos);
        return state!=null&&active(p,s)&&permitted(p,pos,false)&&s.level().getBlockState(pos)==state
            &&harvest(p,pos,state,s.power());
    }
    private static boolean commit(ServerPlayer p,Selection s,BlockPos pos){
        return valid(p,s,pos)&&p.gameMode.destroyBlock(pos)&&s.level().hasChunkAt(pos)
            &&VerifiedMiningXp.removed(s.blocks().get(pos),s.level().getBlockState(pos));
    }
    public static void observe(BlockDropsEvent event){
        var root=NATIVE.get();
        if(root==null||event.getBreaker()!=root.player||root.bulk)return;
        if(!root.pos.equals(event.getPos())||root.drops!=null){root.bulk=true;return;}
        var hand=root.player.getMainHandItem();
        if(hand.isEmpty()!=event.getTool().isEmpty()||!hand.isEmpty()&&hand.getItem()!=event.getTool().getItem())return;
        if(event.getLevel()==root.player.serverLevel()&&event.getBlockEntity()==null&&!event.isCanceled()
            &&!SpellMiningScope.captures(event.getLevel(),event.getPos()))root.drops=event;
    }
    public static void forget(ServerPlayer p){MINING.remove(p.getUUID());NEXT.remove(p.getUUID());SENT.remove(p.getUUID());}
    public static void tick(ServerPlayer p){
        var s=MINING.get(p.getUUID());
        if(s!=null){
            var center=s.view().blocks().getFirst();
            if(!active(p,s)||!permitted(p,center,false)||s.level().getBlockState(center)!=s.blocks().get(center)
                ||!p.canInteractWithBlock(center,1.0)){
                MINING.remove(p.getUUID());
                show(p,Palm.CLEAR);
            }
        }else if(p.tickCount%4==0)update(p,null);
        if(p.tickCount%20!=0||!usable(p))return;
        // One scan per player interval, even if several trees provide the mechanic.
        for(var a:ActiveEffects.type(p,"ore_sense")){
            var fx=a.effect();
            int interval=MechanicalSpec.integer(fx.params(),"interval_ticks",60,40,200);
            if(p.tickCount%(((interval+19)/20)*20)!=0)continue;
            scan(p,a);break;
        }
    }
    static void attune(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event){
        if(event.isCanceled()||!(event.getEntity() instanceof ServerPlayer p)||!usable(p)
                ||event.getHand()!=net.minecraft.world.InteractionHand.MAIN_HAND||!p.isShiftKeyDown()
                ||!p.getMainHandItem().isEmpty()||!p.getOffhandItem().isEmpty()
                ||!allowed(p,p.serverLevel(),event.getPos(),true))return;
        for(var power:ActiveEffects.type(p,"ore_sense")){
            String rod=power.effect().params().get("rod");
            if(rod==null||!Divination.attune(p,rod,p.serverLevel().getBlockState(event.getPos())))return;
            p.displayClientMessage(Component.literal(Divination.status(p,rod)),true);
            event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            event.setCanceled(true);
            return;
        }
    }
    private record Seen(BlockPos pos,double distance){}
    private static void scan(ServerPlayer p,EffectRuntime.Active a){
        var level=p.serverLevel();var center=p.blockPosition();var fx=a.effect();
        int radius=(int)MechanicalSpec.scaled(fx.amountPerRank(),a.rank(),12);
        if(radius<1)return;
        var matches=Divination.targets(p,fx);
        if(matches==null)return;
        int cap=MechanicalSpec.integer(fx.params(),"max_targets",8,1,16);
        var nearest=new PriorityQueue<Seen>(Comparator.comparingDouble(Seen::distance).reversed());
        for(var cursor:BlockPos.betweenClosed(center.offset(-radius,-radius,-radius),center.offset(radius,radius,radius))){
            double d=center.distSqr(cursor);
            if(d>radius*radius||level.isOutsideBuildHeight(cursor)||!level.hasChunkAt(cursor))continue;
            if(nearest.size()==cap&&nearest.peek().distance()<=d)continue;
            var state=level.getBlockState(cursor);
            if(state.isAir()||!matches.test(state)||!allowed(p,level,cursor,true))continue;
            if(nearest.size()==cap)nearest.remove();
            nearest.add(new Seen(cursor.immutable(),d));
        }
        if(nearest.isEmpty()){p.displayClientMessage(Component.literal("No matching material nearby"),true);return;}
        var sorted=nearest.stream().sorted(Comparator.comparingDouble(Seen::distance)).toList();
        for(var seen:sorted){
            var pos=seen.pos();
            level.sendParticles(p,ParticleTypes.END_ROD,true,pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,3,.2,.2,.2,.01);
        }
        var first=sorted.getFirst().pos();
        // A short directional cue near the owner remains useful when the ore is behind rock.
        var eye=p.getEyePosition();var vector=net.minecraft.world.phys.Vec3.atCenterOf(first).subtract(eye).normalize();
        for(int n=1;n<=4;n++){
            var point=eye.add(vector.scale(n*.4));
            level.sendParticles(p,ParticleTypes.END_ROD,true,point.x,point.y,point.z,1,0,0,0,0);
        }
        p.displayClientMessage(Component.literal("Nearest material at "+first.getX()+", "+first.getY()+", "+first.getZ()),true);
    }
}
