package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.library.scope.InvocationScope;
import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.core.Signal;
import io.github.heatwaveqc.tyr.progression.foundation.SoulHarvestPolicy;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;

/** Malum 1.8.2. Provenance lives on the drop, never on the player's stack. */
public final class CombatSpirits {
    private CombatSpirits(){}
    private static final String UNITS="tyr_progression:harvested_units", KIND="tyr_progression:harvested_spirit";
    private static final InvocationScope<Object> HARVEST=new InvocationScope<>();
    private record Delivery(Entity drop,ItemStack stack,String kind){}
    private static final InvocationScope<Delivery> DELIVERY=new InvocationScope<>();

    public static void harvest(Object spawner,Runnable spawn){
        HARVEST.run(spawner,spawn);
    }

    private static String kind(ItemStack stack){
        var id=BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id.getNamespace().equals("malum")?SoulHarvestPolicy.combatSignal(id.toString()):"";
    }

    public static void created(Object spawner,ItemStack stack,Entity drop){
        if(HARVEST.current()!=spawner||drop==null||!(drop.level() instanceof ServerLevel)
                ||!SoulHarvestRuntime.supported("malum","1.8.2"))return;
        String kind=kind(stack);
        if(!kind.isEmpty())mark(drop,kind,stack.getCount());
    }

    private static void mark(Entity drop,String kind,int units){
        var data=drop.getPersistentData();
        if(units<=0){
            data.remove(KIND);
            data.remove(UNITS);
        }else{
            data.putString(KIND,kind);
            data.putInt(UNITS,units);
        }
    }

    private static int pending(Entity drop,String kind){
        var data=drop.getPersistentData();
        return kind.equals(data.getString(KIND))?data.getInt(UNITS):0;
    }

    public static void collect(Entity drop,ItemStack stack,Runnable nativePickup){
        DELIVERY.run(new Delivery(drop,stack,kind(stack)),nativePickup);
    }

    public static void inserted(Player player,ItemStack stack,int before){
        var delivery=DELIVERY.current();
        if(delivery!=null&&delivery.stack()==stack)
            settle(player,delivery.drop(),delivery.kind(),before,stack.getCount());
    }

    // A failed/partial animated pickup can reappear as a plain world drop.
    static void remainder(EntityJoinLevelEvent event){
        if(!(event.getEntity() instanceof ItemEntity item))return;
        var delivery=DELIVERY.current();
        if(delivery==null||delivery.stack()!=item.getItem()||delivery.kind().isEmpty())return;
        int units=Math.min(item.getItem().getCount(),pending(delivery.drop(),delivery.kind()));
        if(units>0){
            mark(delivery.drop(),delivery.kind(),0);
            mark(item,delivery.kind(),units);
        }
    }

    /** Ordinary ItemEntity merging may combine harvested and previously owned units. */
    public static void merged(ItemEntity target,ItemEntity source,ItemStack remainder){
        var combined=target.getItem();
        String kind=kind(combined);
        if(kind.isEmpty())return;
        int held=pending(source,kind);
        int moved=SoulHarvestPolicy.transferred(held,held,remainder.getCount());
        if(moved<=0)return;
        mark(source,kind,held-moved);
        mark(target,kind,Math.min(combined.getCount(),pending(target,kind)+moved));
    }

    static void pickup(ItemEntityPickupEvent.Post event){
        var original=event.getOriginalStack();
        String kind=kind(original);
        if(!kind.isEmpty())
            settle(event.getPlayer(),event.getItemEntity(),kind,original.getCount(),event.getCurrentStack().getCount());
    }

    private static void settle(Player player,Entity drop,String kind,int before,int remaining){
        if(kind.isEmpty()||!(player instanceof ServerPlayer p))return;
        int held=pending(drop,kind);
        int received=SoulHarvestPolicy.transferred(held,before,remaining);
        if(received<=0)return;
        mark(drop,kind,held-received);
        if(SoulHarvestRuntime.supported("malum","1.8.2")&&TrainingRewards.eligible(p,MonkTraining.PATH))
            ProgressionApi.recordFiltered(p,new Signal("external",kind,Set.of(),null,received),
                path->path.id().equals(MonkTraining.PATH));
    }
}
