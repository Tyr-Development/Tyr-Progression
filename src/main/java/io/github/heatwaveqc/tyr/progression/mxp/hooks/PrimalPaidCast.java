package io.github.heatwaveqc.tyr.progression.mxp.hooks;

import io.github.heatwaveqc.tyr.progression.mxp.MxpSourceConfig;
import io.github.heatwaveqc.tyr.progression.mxp.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import java.util.function.Supplier;

public final class PrimalPaidCast {
    private static final String MANA="com.verdantartifice.primalmagick.common.wands.ManaManager";
    private static final ThreadLocal<Scope> ACTIVE=new ThreadLocal<>();
    private PrimalPaidCast(){}
    private static final class Scope {
        final ServerPlayer player; final ItemStack wand;
        MultiSourcePayment payment;
        io.github.heatwaveqc.tyr.progression.data.MagicActionIdentity identity;
        boolean consuming,accepted,valid=true;
        final double discount;
        final boolean observe;
        Scope(ServerPlayer player,ItemStack wand,double discount,boolean observe){
            this.player=player;this.wand=wand;this.discount=discount;this.observe=observe;
        }
    }
    public static InteractionResultHolder<ItemStack> use(Player player,ItemStack wand,Supplier<InteractionResultHolder<ItemStack>> original){
        Scope outer=ACTIVE.get();
        if(outer!=null){outer.valid=false;return original.get();}
        if(!(player instanceof ServerPlayer p))return original.get();
        boolean observe=NativePaidSources.eligible(p)&&MxpSourceConfig.PRIMAL_CENTIMANA_POOL.get()>0;
        double discount=net.neoforged.fml.ModList.get().getModContainerById("primalmagick")
            .filter(m->"6.0.7".equals(m.getModInfo().getVersion().toString())).isPresent()
            ? MagicCostPolicy.rate(p,"primalmagick:wand") : 0;
        if(!observe && discount==0)return original.get();
        Scope s=new Scope(p,wand,discount,observe);ACTIVE.set(s);
        try{
            InteractionResultHolder<ItemStack> result=original.get();
            if(s.valid&&s.accepted&&s.payment!=null&&s.payment.complete()&&result.getResult().consumesAction())
                NativePaidSources.credit(p,"primalmagick:mana",s.payment.nominal(),MxpSourceConfig.PRIMAL_CENTIMANA_POOL.get(),s.payment.actual(),s.identity);
            return result;
        }finally{ACTIVE.remove();}
    }
    /** The exact package actually invoked by native wand.use, not the payment source list. */
    public static void castPackage(Object spellPackage,net.minecraft.world.level.Level level,net.minecraft.world.entity.LivingEntity player,ItemStack wand,Runnable original){
        Scope s=ACTIVE.get();
        boolean paidScope=s!=null&&s.player==player&&s.wand==wand&&s.accepted;
        // Independent evidence: no change to the accepted paid settlement identity.
        var paidIdentity=paidScope&&player instanceof ServerPlayer p&&MxpPlayerPolicy.eligible(p)
            ?NativeMagicIdentity.primal(spellPackage):null;
        var observed=PrimalDirectCast.capture(spellPackage,level,player);
        original.run(); // exceptions never publish an observation
        if(paidScope)s.identity=paidIdentity;
        PrimalDirectCast.completed(level,player,observed);
    }
    public static boolean consume(Player player,ItemStack wand,Object sources,java.util.function.BooleanSupplier original){
        Scope s=ACTIVE.get();
        if(s==null)return original.getAsBoolean();
        if(s.player!=player||s.wand!=wand||s.payment!=null||s.consuming){s.valid=false;return original.getAsBoolean();}
        if(!s.observe){
            s.consuming=true;
            try{return original.getAsBoolean();}finally{s.consuming=false;}
        }
        Object raw=MxpReflect.call(sources,"getSources");
        if(!(raw instanceof Iterable<?> entries)){s.valid=false;return original.getAsBoolean();}
        s.payment=new MultiSourcePayment();
        for(Object source:entries){
            Object nominal=MxpReflect.call(sources,"getAmount",source);
            if(!(nominal instanceof Integer cost)){s.valid=false;continue;}
            s.payment.expect(source,cost);
        }
        s.consuming=true;
        try{boolean ok=original.getAsBoolean();s.accepted=ok;return ok;}
        finally{s.consuming=false;}
    }
    /** Both per-source checks use the native wand's modified price. Rituals,
     * transfer and refill operations have no active wand-cast transaction. */
    public static int quote(Player player,ItemStack wand,int price){
        Scope s=ACTIVE.get();
        return s!=null && s.consuming && s.player==player && s.wand==wand && s.discount>0
            ? MagicCostPolicy.discounted(price,s.discount) : price;
    }
    private static double balance(Player player,Object source){
        return MxpReflect.number(MxpReflect.staticCall(MANA,"getMana",player,source));
    }
    public static int debit(Player player,ItemStack wand,Object source,int price,java.util.function.IntSupplier original){
        Scope s=ACTIVE.get();
        if(s==null||!s.consuming||s.payment==null)return original.getAsInt();
        if(s.player!=player||s.wand!=wand){s.valid=false;return original.getAsInt();}
        double before=balance(player,source);
        int leftover=original.getAsInt();
        double actual=ObservedPayment.delta(before,balance(player,source));
        s.payment.observe(source,price,leftover,actual);
        return leftover;
    }
}
