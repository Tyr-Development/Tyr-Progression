package io.github.heatwaveqc.tyr.progression.runtime.forms;

import io.github.heatwaveqc.tyr.progression.runtime.ActiveEffects;
import io.github.heatwaveqc.tyr.progression.runtime.Selectors;
import io.github.heatwaveqc.tyr.progression.runtime.NewbieMode;
import io.github.heatwaveqc.tyr.progression.network.DietNetwork;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import java.util.*;

/** Permission is narrow and additive, never a replacement for a provider's diet restrictions. */
public final class DietPermissions {
    private DietPermissions(){}
    private static final Set<String> DRINKS=Set.of("recreational_drink","alcohol");
    private static final Map<UUID,String> LAST=new HashMap<>();
    private static boolean active(ServerPlayer player){
        return player.isAlive()&&!player.isCreative()&&!player.isSpectator()&&!NewbieMode.isNewbie(player);
    }
    public static boolean alcohol(ItemStack stack){
        return Selectors.item("#c:foods/alcohol",stack)||Selectors.item("#c:drinks/alcohol",stack);
    }
    public static boolean permitsDrink(ServerPlayer player,ItemStack stack){
        if(!active(player)||stack.isEmpty())return false;
        if(alcohol(stack))return true;
        for(var a:ActiveEffects.type(player,"diet_permission")){
            var fx=a.effect();
            if(DRINKS.contains(fx.params().get("category"))&&
                Selectors.item(fx.selector(),stack))return true;
        }
        return false;
    }
    public static boolean dragonDrink(ServerPlayer player,ItemStack stack){
        return ProviderFlags.nativeDragon(player)==io.github.heatwaveqc.tyr.progression.foundation.Condition.Result.PASS&&
            !stack.isEmpty()&&stack.getUseAnimation()==UseAnim.DRINK&&
            permitsDrink(player,stack);
    }
    private static String selectors(ServerPlayer player){
        if(!active(player)||ProviderFlags.nativeDragon(player)!=io.github.heatwaveqc.tyr.progression.foundation.Condition.Result.PASS)return "";
        var selectors=new TreeSet<String>(Set.of("#c:foods/alcohol","#c:drinks/alcohol"));
        for(var a:ActiveEffects.type(player,"diet_permission")){
            var fx=a.effect();if(fx.selector().length()<=128&&
                DRINKS.contains(fx.params().get("category")))selectors.add(fx.selector());
        }
        // Refuse oversize configuration for client preview rather than sending unbounded data.
        return selectors.size()>48?"":String.join("\n",selectors);
    }
    public static void sync(ServerPlayer player,boolean force){
        String next=selectors(player),prior=LAST.put(player.getUUID(),next);
        if(force||!Objects.equals(prior,next)||!next.isEmpty()&&player.tickCount%20==0)DietNetwork.send(player,next);
    }
    public static void forget(ServerPlayer player){LAST.remove(player.getUUID());}
}
