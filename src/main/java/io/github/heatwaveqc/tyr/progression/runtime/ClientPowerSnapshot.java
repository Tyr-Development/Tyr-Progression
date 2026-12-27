package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.core.PassivePowerGrants;
import io.github.heatwaveqc.tyr.progression.core.PassivePowerLease;
import io.github.heatwaveqc.tyr.progression.foundation.DragonRates;
import java.lang.ref.WeakReference;
import java.util.Set;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import io.github.heatwaveqc.tyr.progression.core.MutationPowerPolicy;
import net.minecraft.world.entity.LivingEntity;

/**
 * Client-side local-entity mirror with no reference to Minecraft.client classes.
 *
 * Stored in common code so the server-loaded VirtualElytra flight predicate
 * never needs to link client-only Minecraft/LocalPlayer bytecode.
 * Permanent powers and buffs remain until revoked; only prediction rules expire.
 * Only PassivePowerNetwork's playToClient handler calls accept.
 */
public final class ClientPowerSnapshot {
    private ClientPowerSnapshot() {}
    private static WeakReference<LivingEntity> owner = new WeakReference<>(null);
    private static Set<String> active = Set.of();
    private static Map<String,Integer> mutations=Map.of();
    private static java.util.List<io.github.heatwaveqc.tyr.progression.core.MiningPredictionRules.Rule> mining=java.util.List.of();
    private static Map<ResourceLocation,Double> attackPreviews=Map.of();
    private static Map<ResourceLocation,Integer> affinities=Map.of();
    private static CarriedMagic tools=CarriedMagic.NONE;
    public static CarriedMagic carried(LivingEntity player){
        return valid(player) && PassivePowerLease.valid(receivedAt,player.tickCount) ? tools : CarriedMagic.NONE;
    }
    private static int wandTicks=30;
    public static int aurealTicks(LivingEntity player){
        return valid(player) && PassivePowerLease.valid(receivedAt,player.tickCount) ? wandTicks : 30;
    }
    private static DragonRates dragon=DragonRates.NONE;
    public static DragonRates dragonRates(LivingEntity player){
        return valid(player) && PassivePowerLease.valid(receivedAt,player.tickCount) ? dragon : DragonRates.NONE;
    }
    private static int receivedAt = -1;
    private static String dimension = "";

    public static void accept(LivingEntity player, String incomingDimension, String encoded,String mutationData,String miningData,
                              Map<ResourceLocation,Double> previews, Map<ResourceLocation,Integer> bonuses, DragonRates rates, int ticks, CarriedMagic carried) {
        if (player == null || !player.level().isClientSide()
                || !player.level().dimension().location().toString().equals(incomingDimension)) {
            clear(); return;
        }
        Set<String> parsed;
        try { parsed = PassivePowerGrants.decodeActive(encoded); mutations=MutationPowerPolicy.decode(mutationData); mining=io.github.heatwaveqc.tyr.progression.core.MiningPredictionRules.decode(miningData); }
        catch (IllegalArgumentException invalid) { clear(); return; }
        owner = new WeakReference<>(player);
        dimension = incomingDimension;
        active = parsed;
        attackPreviews = previews;
        affinities = Map.copyOf(bonuses);
        dragon = rates;
        tools = carried;
        wandTicks = Math.clamp(ticks,1,30);
        receivedAt = player.tickCount;
    }

    public static boolean leased(LivingEntity player,String id){return active(player,id)&&PassivePowerLease.valid(receivedAt,player.tickCount);}
    public static boolean active(LivingEntity player, String id) {return valid(player)&&active.contains(id);}
    public static int mutation(LivingEntity player,String id){return valid(player)?mutations.getOrDefault(id,-1):-1;}
    public static java.util.List<io.github.heatwaveqc.tyr.progression.core.MiningPredictionRules.Rule> mining(LivingEntity player){return valid(player)&&PassivePowerLease.valid(receivedAt, player.tickCount)?mining:java.util.List.of();}
    public static int affinity(LivingEntity player, ResourceLocation spell) {
        return valid(player) && PassivePowerLease.valid(receivedAt,player.tickCount) ? affinities.getOrDefault(spell,0) : 0;
    }
    public static double attackBonus(LivingEntity player, ResourceLocation item){
        return valid(player) ? attackPreviews.getOrDefault(item,0.0) : 0;
    }
    private static boolean valid(LivingEntity player){
        return player != null && player.level().isClientSide()
                && owner.get() == player
                && player.level().dimension().location().toString().equals(dimension)
                && player.isAlive() && !player.isSpectator()
                && (!(player instanceof net.minecraft.world.entity.player.Player actor) || !actor.isCreative());
    }

    public static void clear() {
        owner = new WeakReference<>(null);
        active = Set.of();
        mutations=Map.of();
        attackPreviews=Map.of();
        affinities=Map.of();
        dragon=DragonRates.NONE;
        wandTicks=30;
        tools=CarriedMagic.NONE;
        mining=java.util.List.of();
        dimension = "";
        receivedAt = -1;
    }
}
