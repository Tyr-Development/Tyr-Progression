package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.library.scope.InvocationScope;
import io.github.heatwaveqc.tyr.progression.foundation.NativeAttackScope;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpPlayerPolicy;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** Cast provenance for ordinary Monk practice only. Never authorizes physical attacks or loot. */
public final class SpellTraining {
    private SpellTraining(){}
    private static final String ARS="tyr_progression:unarmed_caster";
    private static final NativeAttackScope DAMAGE=new NativeAttackScope();

    // AbstractCaster supplies the real hand. SpellContext clones both tag and caster tool.
    public static void arsCast(Object context,LivingEntity actor,InteractionHand hand){
        if(actor instanceof ServerPlayer p&&MxpPlayerPolicy.eligible(p)&&p.getItemInHand(hand).isEmpty()
            &&MxpReflect.call(context,"getCasterTool") instanceof ItemStack tool&&tool.isEmpty()
            &&MxpReflect.field(context,"tag") instanceof CompoundTag tag)tag.putUUID(ARS,p.getUUID());
    }
    public static boolean ars(Object context,LivingEntity actor){
        return actor instanceof ServerPlayer p&&MxpReflect.field(context,"tag") instanceof CompoundTag tag
            &&tag.hasUUID(ARS)&&tag.getUUID(ARS).equals(p.getUUID())
            &&MxpReflect.field(context,"castingTile")==null&&MxpReflect.call(context,"getUnwrappedCaster")==p;
    }
    public static boolean arsDamage(Object context,LivingEntity actor,Entity target,DamageSource source,Supplier<Boolean> hurt){
        return DAMAGE.around(ARS,ars(context,actor)?actor:null,target,source,hurt);
    }

    // Iron's passes EMPTY even for a weapon selection. Only a real spellbook release
    // with a free main hand qualifies. A nested ineligible cast shadows its parent.
    private record Cast(UUID owner,Object spell){}
    private static final InvocationScope<Cast> IRON=new InvocationScope<>();
    private static final Map<Entity,Cast> LAUNCHED=new WeakHashMap<>();
    private static final String HAMMER="io.redspace.ironsspellbooks.entity.spells.spectral_hammer.SpectralHammer";
    public static void ironCast(Object spell,LivingEntity actor,Object source,Object data,Runnable action){
        UUID owner=actor instanceof ServerPlayer p&&MxpPlayerPolicy.eligible(p)
            &&source instanceof Enum<?> kind&&kind.name().equals("SPELLBOOK")
            &&p.getMainHandItem().isEmpty()
            &&MxpReflect.call(data,"getPlayerCastingItem") instanceof ItemStack tool&&tool.isEmpty()
            ?p.getUUID():null;
        IRON.run(new Cast(owner,spell),action);
    }
    static void launched(EntityJoinLevelEvent event){
        var cast=IRON.current();
        if(cast==null||cast.owner()==null||event.loadedFromDisk())return;
        var entity=event.getEntity();
        if((entity instanceof Projectile projectile&&projectile.getOwner() instanceof ServerPlayer player
                &&cast.owner().equals(player.getUUID()))||entity.getClass().getName().equals(HAMMER))
            LAUNCHED.put(entity,cast);
    }
    public static boolean hammer(Entity hammer,Entity owner){
        if(!(owner instanceof ServerPlayer))return false;
        var cast=LAUNCHED.get(hammer);
        return cast!=null&&cast.owner().equals(owner.getUUID());
    }
    static boolean finish(ServerPlayer player,LivingEntity target,DamageSource source){
        if(source.getEntity()!=player)return false;
        if(DAMAGE.owner(ARS,target,source)==player)return true;
        if(!source.getClass().getName().equals("io.redspace.ironsspellbooks.damage.SpellDamageSource"))return false;
        var direct=source.getDirectEntity();
        var cast=direct==player?IRON.current():LAUNCHED.get(direct);
        return cast!=null&&player.getUUID().equals(cast.owner())&&cast.spell()==MxpReflect.call(source,"spell");
    }
}
