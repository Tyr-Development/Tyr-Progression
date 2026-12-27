package io.github.heatwaveqc.tyr.progression.runtime;

import static io.github.heatwaveqc.tyr.progression.foundation.PsiHardware.*;
import static io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect.call;

import io.github.heatwaveqc.tyr.progression.foundation.PsiHardware;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;

/** Dispatch to retained native socketables only from committed server actions.
 * A cast may damage a player or harvest another block synchronously. */
final class PsiTriggers {
    private record Attack(UUID target,int tick) {}
    private static final Map<ServerPlayer,Attack> ATTACKS=new WeakHashMap<>();
    private static final Set<ServerPlayer> DISPATCHING=new HashSet<>();
    private PsiTriggers() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,PsiTriggers::attack);
        NeoForge.EVENT_BUS.addListener(PsiTriggers::after);
    }

    private static void attack(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        ATTACKS.remove(p);
        if (!event.isCanceled() && event.getTarget() instanceof LivingEntity target
                && !DISPATCHING.contains(p) && !PsiFocus.resolve(p).isEmpty() && PsiFocus.enabled(p,"sword"))
            ATTACKS.put(p,new Attack(target.getUUID(),p.tickCount));
    }

    private static void after(LivingDamageEvent.Post event) {
        var source=event.getSource();
        if (event.getNewDamage()<=0 || !source.is(DamageTypes.PLAYER_ATTACK)
                || !(source.getDirectEntity() instanceof ServerPlayer p) || source.getEntity()!=p) return;
        var attack=ATTACKS.get(p);
        if (attack==null || attack.tick()!=p.tickCount || !attack.target().equals(event.getEntity().getUUID())) return;
        ATTACKS.remove(p);
        if (PsiFocus.resolve(p).isEmpty() || !DISPATCHING.add(p)) return;
        try {
            var sword=PsiFocus.trigger(p,"sword");
            if (!sword.isEmpty()) sword.getItem().hurtEnemy(sword,event.getEntity(),p);
        } finally {
            DISPATCHING.remove(p);
        }
    }

    /** FluidHarvestEffects already validated removal, native harvest, drops and cancellation. */
    static void harvest(ServerPlayer p,BlockState state) {
        if (PsiFocus.resolve(p).isEmpty()) return;
        var part=PsiHardware.harvest(state.is(BlockTags.MINEABLE_WITH_PICKAXE),
            state.is(BlockTags.MINEABLE_WITH_AXE),state.is(BlockTags.MINEABLE_WITH_SHOVEL));
        if (part.isEmpty() || !DISPATCHING.add(p)) return;
        try {
            var tool=PsiFocus.trigger(p,part);
            if (!tool.isEmpty()) call(tool.getItem(),"castOnBlockBreak",tool,p);
        } finally {
            DISPATCHING.remove(p);
        }
    }

    static void armor(ServerPlayer p,Object event,boolean tweaks) {
        if (!DISPATCHING.add(p)) return;
        try {
            for (String part:ARMOR) onEvent(p,part,event);
            if (tweaks) for (String part:AUTO) onEvent(p,part,event);
        } finally {
            DISPATCHING.remove(p);
        }
    }

    private static void onEvent(ServerPlayer p,String part,Object event) {
        var piece=PsiFocus.trigger(p,part);
        if (!piece.isEmpty()) call(piece.getItem(),"onEvent",piece,event);
    }
}
