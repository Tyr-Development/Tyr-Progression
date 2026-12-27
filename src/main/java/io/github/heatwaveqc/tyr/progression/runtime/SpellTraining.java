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

/** Separate practice and Reaping Palm receipts. Neither turns a spell into a fist hit. */
public final class SpellTraining {
    private SpellTraining(){}
    private static final String ARS="tyr_progression:unarmed_caster";
    private static final String REAP="tyr_progression:reaping_caster";
    private static final InvocationScope<ServerPlayer> INNER_BOOK=new InvocationScope<>();
    private static final Map<Object,UUID> PSI=new WeakHashMap<>();
    private record Blast(ServerPlayer player, Entity focal) {}
    private static final InvocationScope<Blast> EXPLOSION=new InvocationScope<>();
    private static final NativeAttackScope SPELL_LOOT=new NativeAttackScope<>();
    private static final NativeAttackScope DAMAGE=new NativeAttackScope();

    // AbstractCaster supplies the real hand. SpellContext clones both tag and caster tool.
    public static void arsCast(Object context,LivingEntity actor,InteractionHand hand){
        if(!(actor instanceof ServerPlayer p)||!MxpPlayerPolicy.eligible(p)
                ||!(MxpReflect.field(context,"tag") instanceof CompoundTag tag))return;
        boolean empty=p.getItemInHand(hand).isEmpty()&&MxpReflect.call(context,"getCasterTool") instanceof ItemStack tool&&tool.isEmpty();
        if(empty)tag.putUUID(ARS,p.getUUID());
        tag.remove(REAP);
        if((empty||INNER_BOOK.current()==p)&&ready(p))tag.putUUID(REAP,p.getUUID());
    }

    static boolean intrinsicBook(ServerPlayer player,Supplier<Boolean> action){
        return INNER_BOOK.around(player,action);
    }

    private static boolean ready(ServerPlayer player){
        return MxpPlayerPolicy.eligible(player)&&!NewbieMode.isNewbie(player)
                &&player.getMainHandItem().isEmpty()&&ClothingApi.freeOffhand(player)&&ClothingApi.isUnarmored(player);
    }

    public static boolean ars(Object context,LivingEntity actor){
        return actor instanceof ServerPlayer p&&MxpReflect.field(context,"tag") instanceof CompoundTag tag
            &&tag.hasUUID(ARS)&&tag.getUUID(ARS).equals(p.getUUID())
            &&MxpReflect.field(context,"castingTile")==null&&MxpReflect.call(context,"getUnwrappedCaster")==p;
    }
    public static boolean arsDamage(Object context,LivingEntity actor,Entity target,DamageSource source,Supplier<Boolean> hurt){
        boolean paid=actor instanceof ServerPlayer p&&MxpReflect.field(context,"tag") instanceof CompoundTag tag
            &&tag.hasUUID(REAP)&&tag.getUUID(REAP).equals(p.getUUID())
            &&MxpReflect.field(context,"castingTile")==null&&MxpReflect.call(context,"getUnwrappedCaster")==p;
        return SPELL_LOOT.around(REAP,paid?actor:null,target,source,
                ()->DAMAGE.around(ARS,ars(context,actor)?actor:null,target,source,hurt));
    }

    // Iron's passes EMPTY even for a weapon selection. Only a real spellbook release
    // with a free main hand qualifies. A nested ineligible cast shadows its parent.
    private record Cast(UUID owner,Object spell,boolean reaping){}
    private static final InvocationScope<Cast> IRON=new InvocationScope<>();
    private static final Map<Entity,Cast> LAUNCHED=new WeakHashMap<>();
    private static final String HAMMER="io.redspace.ironsspellbooks.entity.spells.spectral_hammer.SpectralHammer";
    public static void ironCast(Object spell,LivingEntity actor,Object source,Object data,Runnable action){
        ServerPlayer caster=actor instanceof ServerPlayer p&&MxpPlayerPolicy.eligible(p)
            &&source instanceof Enum<?> kind&&kind.name().equals("SPELLBOOK")
            &&p.getMainHandItem().isEmpty()
            &&MxpReflect.call(data,"getPlayerCastingItem") instanceof ItemStack tool&&tool.isEmpty()
            ?p:null;
        IRON.run(new Cast(caster==null?null:caster.getUUID(),spell,caster!=null&&ready(caster)),action);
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
    // Only the context initialized by the paid intrinsic CAD. A physical CAD,
    // a trigger and an unrelated player explosion have no such receipt.
    static void psiCast(ServerPlayer player,Object context){
        if(ready(player))PSI.put(context,player.getUUID());
    }
    public static <T> T psiExplosion(Object context,Entity focal,Supplier<T> action){
        ServerPlayer caster=null;
        if(focal!=null&&focal.level() instanceof net.minecraft.server.level.ServerLevel level&&level.getServer().isSameThread()
                &&MxpReflect.field(context,"caster") instanceof ServerPlayer player
                &&player.getUUID().equals(PSI.get(context))&&MxpReflect.field(context,"focalPoint")==focal
                &&(focal==player||focal instanceof Projectile projectile&&projectile.getOwner()==player))
            caster=player;
        return EXPLOSION.around(new Blast(caster,focal),action);
    }

    static boolean reaping(ServerPlayer player,LivingEntity target,DamageSource source){
        if(source.getEntity()!=player||!ready(player))return false;
        if(SPELL_LOOT.owner(REAP,target,source)==player)return true;
        var blast=EXPLOSION.current();
        if(blast!=null&&blast.player()==player&&blast.focal()==source.getDirectEntity()
                &&source.is(net.minecraft.world.damagesource.DamageTypes.PLAYER_EXPLOSION))return true;
        return iron(player,source,true);
    }

    static boolean finish(ServerPlayer player,LivingEntity target,DamageSource source){
        if(source.getEntity()!=player)return false;
        if(DAMAGE.owner(ARS,target,source)==player)return true;
        return iron(player,source,false);
    }
    private static boolean iron(ServerPlayer player, DamageSource source, boolean loot){
        if(!source.getClass().getName().equals("io.redspace.ironsspellbooks.damage.SpellDamageSource"))return false;
        var direct=source.getDirectEntity();
        var cast=direct==player?IRON.current():LAUNCHED.get(direct);
        return cast!=null&&(!loot||cast.reaping())&&player.getUUID().equals(cast.owner())&&cast.spell()==MxpReflect.call(source,"spell");
    }
}
