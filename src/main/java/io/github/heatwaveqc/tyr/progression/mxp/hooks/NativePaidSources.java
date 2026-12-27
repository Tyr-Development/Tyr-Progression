package io.github.heatwaveqc.tyr.progression.mxp.hooks;

import io.github.heatwaveqc.tyr.progression.mxp.*;
import io.github.heatwaveqc.tyr.progression.mxp.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import io.github.heatwaveqc.tyr.progression.foundation.RootsResourceMath;
import io.github.heatwaveqc.tyr.progression.network.RootsResourceNetwork;
import java.util.UUID;

/** Independent receipt scopes; native operations remain authoritative. No resource transfers. */
public final class NativePaidSources {
    private NativePaidSources(){}
    public static boolean eligible(ServerPlayer p){return MxpMod.active()&&MxpPlayerPolicy.eligible(p);}
    public static void credit(ServerPlayer p,String source,double nominal,double pool,double actual){
        credit(p,source,nominal,pool,actual,null);
    }
    public static void credit(ServerPlayer p,String source,double nominal,double pool,double actual,io.github.heatwaveqc.tyr.progression.data.MagicActionIdentity identity){
        if(!eligible(p)||!PaymentReceiptPolicy.positive(nominal)||!PaymentReceiptPolicy.positive(pool)||!PaymentReceiptPolicy.positive(actual))return;
        try{MagicAffinityReceipts.resource(p,source,source+":"+UUID.randomUUID(),nominal,pool,actual,identity);}
        catch(RuntimeException e){MxpMod.LOGGER.warn("{} MXP receipt rejected: {}",source,e.toString());}
    }
    public static final class Hex {
        private static final ThreadLocal<Scope> CURRENT=new ThreadLocal<>();
        private static final class Scope {
            final ServerPlayer player; final Object environment; final long nominal;
            long price; double paid; boolean valid=true;
            Scope(ServerPlayer p,Object e,long nominal){this.player=p;environment=e;this.nominal=nominal;}
        }
        public static long cast(Object env,long cost,java.util.function.LongSupplier run){
            Object caster=MxpReflect.call(env,"getCaster");
            if(!(caster instanceof ServerPlayer p)||!eligible(p)||cost<=0||
                !isPersonal(env))return run.getAsLong();
            Scope outer=CURRENT.get();
            if(outer!=null){outer.valid=false;return run.getAsLong();}
            Scope s=new Scope(p,env,cost);CURRENT.set(s);
            try{
                long remaining=run.getAsLong();
                if(s.valid&&remaining<=0&&ObservedPayment.funded(s.paid,s.price))
                    credit(p,"hexcasting:media",s.nominal,MxpSourceConfig.HEX_MEDIA_POOL.get(),s.paid,
                    io.github.heatwaveqc.tyr.progression.data.MagicActionIdentity.of("hexcasting",io.github.heatwaveqc.tyr.progression.data.MagicActionIdentity.Evidence.PAID_CAST));
                return remaining;
            }finally{CURRENT.remove();}
        }
        private static boolean isPersonal(Object env){
            // Known native inventory/equipped carrier paths; no owner-associated circles or unknown addons.
            String name=env.getClass().getName();
            return name.equals("at.petrak.hexcasting.api.casting.eval.env.StaffCastEnv")
                ||name.equals("at.petrak.hexcasting.api.casting.eval.env.PackagedItemCastEnv");
        }
        public static long price(Object env,long price){
            Scope s=CURRENT.get();
            if(s==null||s.environment!=env||!s.valid||price<=0)return price;
            s.price=price;
            if(net.neoforged.fml.ModList.get().getModContainerById("hexcasting")
                    .filter(m->"0.11.1-19+neoforge.1.21.1".equals(m.getModInfo().getVersion().toString())).isEmpty())return price;
            long reduced=io.github.heatwaveqc.tyr.progression.foundation.MagicSkillMath.reduce(
                price,MagicCostPolicy.rate(s.player,"hexcasting:media"),.95);
            if(reduced<price && funded(s,reduced))s.price=reduced;
            return s.price;
        }
        // Quote only actual Media. A short inventory must enter native health overcasting at full price.
        private static boolean funded(Scope s,long required){
            if(s.environment.getClass().getName().endsWith(".PackagedItemCastEnv")){
                if(required>Integer.MAX_VALUE || !(MxpReflect.call(s.environment,"getCastingHand")
                        instanceof net.minecraft.world.InteractionHand hand))return false;
                Object api=MxpReflect.staticCall("at.petrak.hexcasting.api.HexAPI","instance");
                if(api==null)return false;
                Object holder=MxpReflect.call(api,"findMediaHolder",s.player.getItemInHand(hand));
                return holder!=null && MxpReflect.call(holder,"withdrawMedia",required,true) instanceof Long paid && paid>=required;
            }
            String helper="at.petrak.hexcasting.api.utils.MediaHelper";
            Object raw=MxpReflect.staticCall(helper,"scanPlayerForMediaStuff",s.player);
            if(!(raw instanceof java.util.List<?> list))return false;
            for(var holder:io.github.heatwaveqc.tyr.progression.runtime.HexPhial.withReserve(s.environment,list)){
                if(!(MxpReflect.staticCall(helper,"extractMedia",holder,required,false,true) instanceof Long paid))return false;
                if(paid>=required)return true;
                if(paid>0)required-=paid;
            }
            return false;
        }
        public static double before(Object holder){
            Scope s=CURRENT.get();if(s==null)return Double.NaN;
            return MxpReflect.number(MxpReflect.call(holder,"withdrawMedia",-1L,true));
        }
        public static void removed(Object holder,long request,long result,double before,boolean simulated){
            Scope s=CURRENT.get();if(s==null||simulated||request<=0)return;
            // An infinite or unobservable holder cannot establish a genuine finite debit.
            double after=MxpReflect.number(MxpReflect.call(holder,"withdrawMedia",-1L,true));
            if(!Double.isFinite(before)||!Double.isFinite(after)||before<0||after<0){s.valid=false;return;}
            if(result>0){
                double paid=ObservedPayment.proven(before,after,result,request);
                if(paid+1e-6<Math.min(result,request)){s.valid=false;return;}
                s.paid+=paid;
            }
        }
    }

    public static final class Roots {
        private static final ThreadLocal<Scope> CURRENT=new ThreadLocal<>();
        private static final class Scope{
            final ServerPlayer player;final double discount;
            double debit,nominal;boolean valid=true;
            Scope(ServerPlayer p){
                player=p;
                discount=RootsResourceSkills.supported()?MagicCostPolicy.rate(p,RootsResourceSkills.SOURCE):0;
            }
        }
        public static void release(net.minecraft.world.entity.LivingEntity caster,Runnable run){
            Scope outer=CURRENT.get();if(outer!=null){outer.valid=false;run.run();return;}
            if(!(caster instanceof ServerPlayer p)||!MxpPlayerPolicy.eligible(p)){run.run();return;}
            Scope s=new Scope(p);CURRENT.set(s);
            try{run.run();if(s.valid&&MxpMod.active())credit(p,RootsResourceSkills.SOURCE,s.nominal,MxpSourceConfig.ROOTS_TERRA_POOL.get(),s.debit,
                    io.github.heatwaveqc.tyr.progression.data.MagicActionIdentity.of("rootsclassic",io.github.heatwaveqc.tyr.progression.data.MagicActionIdentity.Evidence.PAID_EFFECT_RETURN));}
            finally{CURRENT.remove();}
        }
        public static float quote(float nominal){
            Scope s=CURRENT.get();
            return s!=null&&s.valid?RootsResourceMath.quote(nominal,s.discount):nominal;
        }
        public static double before(Object mana){return CURRENT.get()==null?Double.NaN:MxpReflect.number(MxpReflect.call(mana,"getMana"));}
        public static void removed(Object mana,float target,double before){
            Scope s=CURRENT.get();if(s==null||!s.valid)return;
            double after=MxpReflect.number(MxpReflect.call(mana,"getMana"));
            if(!Double.isFinite(before)||!Double.isFinite(target)||!Double.isFinite(after)||target<0||
                Math.abs(after-target)>Math.max(1e-5,Math.ulp(target)*2)||s.debit>0){s.valid=false;return;}
            s.debit=ObservedPayment.delta(before,after);
            // Client prediction uses the undiscounted quote. Reuse the existing owner-only snapshot.
            if(s.discount>0&&s.debit>0&&MxpReflect.call(mana,"getMaxMana") instanceof Float max)
                RootsResourceNetwork.send(s.player,(float)after,max);
        }
        public static void effect(Object component,net.minecraft.world.entity.Entity caster){
            Scope s=CURRENT.get();if(s==null||s.player!=caster||s.debit<=0)return;
            if(s.nominal>0){s.valid=false;return;}
            s.nominal=MxpReflect.number(MxpReflect.call(component,"getManaCost"));
            if(!PaymentReceiptPolicy.positive(s.nominal)||s.debit>s.nominal+1e-5)s.valid=false;
        }
    }

    public static final class Embers{
        private static final ThreadLocal<Scope> CURRENT=new ThreadLocal<>();
        private static final class Scope{
            final ServerPlayer player;final double nominal;double price,paid;boolean valid=true;
            Scope(ServerPlayer p,double nominal){player=p;this.nominal=nominal;}
        }
        private static final java.util.Set<String> CALLERS=java.util.Set.of(
            "item.CinderStaffItem","item.BlazingRayItem","item.DawnstoneToolUtil","item.ClockworkToolItem",
            "augment.CinderJetAugment","augment.FlameBarrierAugment","augment.SuperheaterAugment",
            "augment.IntelligentApparatusAugment","augment.BlastingCoreAugment","augment.ResonatingBellAugment",
            "util.SuperHeaterLootModifier","network.message.MessageCasterOrb");
        static boolean casting(String name){
            return name.equals("item.CinderStaffItem") || name.equals("item.BlazingRayItem")
                || name.equals("network.message.MessageCasterOrb");
        }
        private static String personalCaller(){
            String prefix="com.rekindled.embers.";
            for(StackTraceElement frame:Thread.currentThread().getStackTrace()){
                String name=frame.getClassName();
                if(!name.startsWith(prefix))continue;
                String caller=name.substring(prefix.length()).split("\\$")[0];
                if(CALLERS.contains(caller))return caller;
            }
            return "";
        }
        public static void spend(Player player,double nominal,java.util.function.DoubleConsumer run){
            if(player==null||!PaymentReceiptPolicy.positive(nominal)){run.accept(nominal);return;}
            Scope outer=CURRENT.get();
            if(outer!=null){outer.valid=false;run.accept(nominal);return;}
            String caller=personalCaller();
            double quote=casting(caller)
                ? io.github.heatwaveqc.tyr.progression.runtime.CarriedMagic.emberPrice(player,nominal) : nominal;
            // Give the native event the same price used for admission. Its own reductions
            // still determine the final debit. Disabling XP must not disable Thrift.
            if(caller.isEmpty()||!(player instanceof ServerPlayer p)||!eligible(p)||
                MxpSourceConfig.EMBERS_PORTABLE_POOL.get()<=0){run.accept(quote);return;}
            Scope s=new Scope(p,nominal);CURRENT.set(s);
            try{run.accept(quote);if(s.valid&&ObservedPayment.funded(s.paid,s.price))
                credit(p,"embers:personal",s.nominal,MxpSourceConfig.EMBERS_PORTABLE_POOL.get(),s.paid);}
            finally{CURRENT.remove();}
        }
        public static void price(double amount){Scope s=CURRENT.get();if(s!=null)s.price=amount;}
        public static double before(Object cap){return CURRENT.get()==null?Double.NaN:MxpReflect.number(MxpReflect.call(cap,"getEmber"));}
        public static void removed(Object cap,double request,boolean remove,double result,double before){
            Scope s=CURRENT.get();if(s==null||!remove||request<=0)return;
            double after=MxpReflect.number(MxpReflect.call(cap,"getEmber"));
            if(!Double.isFinite(before)||!Double.isFinite(after)||before<0||after<0||!Double.isFinite(result)){s.valid=false;return;}
            if(result>0){
                double paid=ObservedPayment.proven(before,after,result,request);
                if(paid+1e-6<Math.min(result,request)){s.valid=false;return;}
                s.paid+=paid;
            }
        }
    }

    public static final class Goety{
        private static final String SE="com.Polarice3.Goety.utils.SEHelper";
        private static final String TOTEM="com.Polarice3.Goety.utils.TotemFinder";
        private static final String ENERGY="com.Polarice3.Goety.api.items.magic.ITotem";
        private static final ThreadLocal<Scope> CURRENT=new ThreadLocal<>();
        private static final class Scope{
            final ServerPlayer player;double nominal,paid;int expected=-1;boolean valid=true,debitting,finished;Wallet paymentWallet;
            Scope(ServerPlayer p){player=p;}
        }
        private record Wallet(boolean arca,Object identity,double amount){}
        private static Wallet wallet(Player p){
            Object active=MxpReflect.staticCall(SE,"getSEActive",p);
            if(Boolean.TRUE.equals(active))return new Wallet(true,p,MxpReflect.number(MxpReflect.staticCall(SE,"getSESouls",p)));
            if(!Boolean.FALSE.equals(active))return null;
            Object totem=MxpReflect.staticCall(TOTEM,"FindTotem",p);
            if(!(totem instanceof ItemStack stack)||stack.isEmpty())return null;
            return new Wallet(false,stack,MxpReflect.number(MxpReflect.staticCall(ENERGY,"currentSouls",stack)));
        }
        public static void cast(net.minecraft.world.entity.LivingEntity caster,Object spell,ItemStack wand,Runnable run){
            if(!(caster instanceof ServerPlayer p)||!MxpPlayerPolicy.eligible(p)){run.run();return;}
            Scope outer=CURRENT.get();if(outer!=null){outer.valid=false;run.run();return;}
            Scope s=new Scope(p);CURRENT.set(s);
            try{
                run.run();
                if(s.valid&&s.finished&&ObservedPayment.funded(s.paid,s.expected)){
                    credit(p,"goety:soul_energy",s.nominal,MxpSourceConfig.GOETY_SOUL_POOL.get(),s.paid,NativeMagicIdentity.goety(spell,wand));
                    rebate(s);
                }
            }finally{CURRENT.remove();}
        }
        /** Record the pre-Tyr quote for paid MXP; actual wallet delta still proves settlement. */
        public static void nominalQuote(Player p,int nominal){
            Scope s=CURRENT.get();
            if(s!=null&&s.player==p&&s.nominal==0&&nominal>0)s.nominal=nominal;
        }
        public static Object before(Player p){
            Scope s=CURRENT.get();if(s==null||s.player!=p)return null;
            if(s.debitting||s.paymentWallet!=null){s.valid=false;return null;}
            s.debitting=true;return wallet(p);
        }
        public static void price(Player p,int price){
            Scope s=CURRENT.get();if(s==null||s.player!=p||!s.debitting)return;
            if(s.expected!=-1||price<0)s.valid=false;
            s.expected=price;
        }
        public static void effect(Runnable effect){
            Scope s=CURRENT.get();effect.run();if(s!=null)s.finished=true;
        }
        private static void rebate(Scope s){
            if(s.paymentWallet==null||s.paid<=1)return;
            var p=s.player;var current=wallet(p);
            if(current==null||current.arca!=s.paymentWallet.arca||current.identity!=s.paymentWallet.identity)return;
            int amount=io.github.heatwaveqc.tyr.progression.foundation.LichSkillMath.rebate((int)s.paid,
                io.github.heatwaveqc.tyr.progression.runtime.forms.LichEffects.rate(p,"lich_soul_treasury"));
            if(amount<=0)return;
            // Native capped refill, bypass the earned-gain event. Same wallet only.
            if(current.arca){
                MxpReflect.staticCall(SE,"increaseSESouls",p,amount);
                MxpReflect.staticCall(SE,"sendSEUpdatePacket",p);
            }else MxpReflect.staticCall(ENERGY,"increaseSouls",current.identity,amount);
        }
        public static void removed(Player p,int cost,Object raw){
            Scope s=CURRENT.get();if(s==null||s.player!=p)return;
            s.debitting=false;
            if(cost<=0||!(raw instanceof Wallet before)){s.valid=false;return;}
            Wallet after=wallet(p);
            if(after==null||before.arca!=after.arca||before.identity!=after.identity||s.paid>0){s.valid=false;return;}
            double paid=ObservedPayment.delta(before.amount,after.amount);
            if(paid>cost+1e-6){s.valid=false;return;}
            if(s.nominal==0)s.nominal=cost;
            s.paid=paid;s.paymentWallet=after;
        }
    }
}
