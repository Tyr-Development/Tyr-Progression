package io.github.heatwaveqc.tyr.progression.runtime;

import static io.github.heatwaveqc.tyr.progression.foundation.WitcheryGear.*;
import static io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect.*;

import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.foundation.WitcheryGear;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** JAWR 0.5.42. Project only the paid equipment checks. The provider still owns
 * recharge, damage, partner search, vein selection, timing and native limits. */
public final class JawrAccessories {
    private static final String ATTACHMENT="dev.sterner.witchery.feature.bark_belt.BarkBeltPlayerAttachment";
    private static final String PROJECTED="tyr_progression:witchery/projected_bark";
    private static final TagKey<Block> ORES=TagKey.create(Registries.BLOCK,ResourceLocation.parse("witchery:vein_mineable"));
    private static final ResourceLocation INFUSION=ResourceLocation.parse("witchery:hag_ring_type");
    private JawrAccessories() {}

    static boolean accepts(String skill,ItemStack offered) {
        var type=BuiltInRegistries.DATA_COMPONENT_TYPE.getOptional(INFUSION);
        return type.isPresent() && offered.get(type.get()) instanceof Enum<?> infusion
            && WitcheryGear.accepts(skill,BuiltInRegistries.ITEM.getKey(offered.getItem()).toString(),infusion.name());
    }

    private static boolean active(ServerPlayer p,String power) {
        return JawrFocus.supported() && p.getServer()!=null && p.getServer().isSameThread()
            && NewbieMode.mayInitiate(p) && PathPowers.rank(p,"monk/"+power)>0;
    }

    public static boolean gulg(LivingEntity wearer,Item item) {
        return wearer instanceof ServerPlayer p && GULG.equals(BuiltInRegistries.ITEM.getKey(item).toString())
            && active(p,"witchery_gulg");
    }

    /** Run before native tick and hurt so suspension cannot leave one extra protected hit.
     * Match onEquip/onUnequip once. Never synthesize current bark or advance its counter. */
    public static void bark(LivingEntity wearer) {
        if (!(wearer instanceof ServerPlayer p) || !JawrFocus.supported()
                || p.getServer()==null || !p.getServer().isSameThread()) return;
        boolean projected="on".equals(ProgressionApi.mode(p,PROJECTED,"off"));
        boolean enabled=active(p,"witchery_bark");
        if (!enabled && !projected) return;
        var data=staticCall(ATTACHMENT,"getData",p);
        if (!(call(data,"getMaxBark") instanceof Integer capacity)) return;
        boolean physical=!enabled && EquipmentExclusion.wearing(p,List.of(BARK));
        var action=transition(enabled,projected,physical,capacity);
        if (action==Bark.NONE) return;
        if (action!=Bark.YIELD) {
            int max=action==Bark.EQUIP ? 10 : 0;
            var replacement=call(data,"copy",0,max,1,0);
            if (replacement==null) return;
            staticCall(ATTACHMENT,"setData",p,replacement);
            if (!Integer.valueOf(max).equals(call(staticCall(ATTACHMENT,"getData",p),"getMaxBark"))) return;
        }
        ProgressionApi.setMode(p,PROJECTED,action==Bark.EQUIP ? "on" : "off");
    }

    /** A disabled optional mixin must never route a virtual ring to unguarded removal. */
    public interface GuardedTracker {}
    private static final class TrackerBinding {
        private static final boolean READY=guarded();
        private static boolean guarded() {
            try {
                return GuardedTracker.class.isAssignableFrom(Class.forName(
                    "dev.sterner.witchery.feature.hags_ring.VeinMiningTracker",false,JawrAccessories.class.getClassLoader()));
            } catch (ClassNotFoundException | LinkageError unavailable) {
                return false;
            }
        }
    }

    private record Request(ServerPlayer player,String skill) {}
    private record Vein(Object tracker,String skill,ServerLevel level,Map<BlockPos,BlockState> blocks) {}
    private static final ThreadLocal<Request> REQUEST=new ThreadLocal<>();
    private static final Map<UUID,Vein> VEINS=new HashMap<>();

    /** The infusion's native onRightClick still takes precedence over either ring. */
    static InteractionResult useHand(ServerPlayer p,Item hand,UseOnContext context) {
        if (p.isShiftKeyDown()) return hand.useOn(context);
        var state=p.serverLevel().getBlockState(context.getClickedPos());
        var skill=state.is(ORES) && active(p,MINER) ? MINER
            : state.is(BlockTags.LOGS) && active(p,LUMBER) ? LUMBER : "";
        if (skill.isEmpty() || REQUEST.get()!=null || mining(p) || !TrackerBinding.READY) return InteractionResult.PASS;
        REQUEST.set(new Request(p,skill));
        try {
            return hand.useOn(context);
        } finally {
            REQUEST.remove();
        }
    }

    public static boolean ring(UseOnContext context,String skill) {
        var request=REQUEST.get();
        return request!=null && context.getPlayer()==request.player() && request.skill().equals(skill);
    }

    // The native tracker selects blocks and times its animation. A virtual ring must
    // never drop/remove a block directly. Revalidate the original state and invoke
    // the server game mode once, inside the shared scope that prevents nested palms.
    private static boolean live(ServerPlayer p,Vein vein) {
        return p.serverLevel()==vein.level() && JawrFocus.hand(p) && active(p,vein.skill());
    }

    private static boolean permitted(ServerPlayer p,ServerLevel level,BlockPos pos) {
        return MiningUtilities.allowed(p,level,pos,false)
            && !p.blockActionRestricted(level,pos,p.gameMode.getGameModeForPlayer());
    }

    public static boolean begin(Object tracker,ServerPlayer p,List<BlockPos> positions) {
        var request=REQUEST.get();
        if (request==null || request.player()!=p) return true;
        var vein=new Vein(tracker,request.skill(),p.serverLevel(),new HashMap<>());
        if (positions.isEmpty() || !live(p,vein)) return false;
        for (var pos:positions) {
            if (!permitted(p,vein.level(),pos)) return false;
            var state=vein.level().getBlockState(pos);
            if (state.hasBlockEntity() || !state.is(vein.skill().equals(MINER) ? ORES : BlockTags.LOGS)) return false;
            vein.blocks().put(pos.immutable(),state);
        }
        VEINS.put(p.getUUID(),vein);
        return true;
    }

    public static boolean mining(ServerPlayer p) { return VEINS.containsKey(p.getUUID()); }

    public static boolean validate(ServerPlayer p) {
        var vein=VEINS.get(p.getUUID());
        if (vein==null) return true;
        if (Boolean.FALSE.equals(call(vein.tracker(),"isVeinMining",p))) {
            VEINS.remove(p.getUUID());
            return true;
        }
        if (!vein.blocks().isEmpty() && live(p,vein)) return true;
        cancel(p);
        return false;
    }

    public static boolean remove(ServerPlayer p,Level level,BlockPos pos,java.util.function.BooleanSupplier original) {
        var vein=VEINS.get(p.getUUID());
        boolean result=WitcheryGear.remove(vein!=null,()-> {
            var expected=vein.blocks().remove(pos);
            return expected!=null && vein.level()==level && live(p,vein) && permitted(p,vein.level(),pos)
                && level.getBlockState(pos)==expected && expected.canHarvestBlock(vein.level(),pos,p);
        },()->SpellMiningScope.claim(p,level,pos,()->p.gameMode.destroyBlock(pos)),original);
        // A veto must not act as a bridge to more remote connected blocks.
        if (!result && vein!=null) vein.blocks().clear();
        return result;
    }

    static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) cancel(p);
    }
    static void cloned(PlayerEvent.Clone event) {
        if (event.getOriginal() instanceof ServerPlayer p) cancel(p);
    }
    private static void cancel(ServerPlayer p) {
        var vein=VEINS.get(p.getUUID());
        if (vein==null) return;
        vein.blocks().clear();
        call(vein.tracker(),"cancelVeinMining",p);
        if (Boolean.FALSE.equals(call(vein.tracker(),"isVeinMining",p))) VEINS.remove(p.getUUID());
    }
}
