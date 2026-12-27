package io.github.heatwaveqc.tyr.progression.runtime;

import static com.mojang.brigadier.arguments.IntegerArgumentType.getInteger;
import static com.mojang.brigadier.arguments.IntegerArgumentType.integer;
import static io.github.heatwaveqc.tyr.progression.foundation.RootsEngravings.NONE;

import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.foundation.RootsEngravings;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.RootsResourceSkills;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

public final class EngravedFist {
    private EngravedFist() {}
    public static final String OFFER = "tyr_progression:learn/engraved_fist";
    private static final String SKILL = IntrinsicFocus.ROOT+"bark_engraving";
    private static final String FIRST = IntrinsicFocus.ROOT+"engraved_foundation_1";

    public static boolean matches(String path,String skill) {
        return SKILL.equals(skill) && IntrinsicFocus.MONK.equals(path) && RootsResourceSkills.supported();
    }
    private static int level(ItemStack stack,String name) {
        var type=BuiltInRegistries.DATA_COMPONENT_TYPE.get(ResourceLocation.fromNamespaceAndPath("rootsclassic",name));
        if(type==null)return -1;
        return stack.get(type) instanceof Integer rank ? rank : 0;
    }
    private static RootsEngravings offered(ServerPlayer p) {
        var hand=p.getMainHandItem();
        if(hand.getCount()!=1 || !Selectors.item("rootsclassic:engraved_blade",hand))return NONE;
        var row=new RootsEngravings(level(hand,"spikes"),level(hand,"holy"),level(hand,"aquatic"),level(hand,"shadowstep"));
        return row.fits(level(hand,"forceful")) ? row : NONE;
    }

    private record State(RootsEngravings learned,RootsEngravings selected) {
        boolean save(ServerPlayer p) {
            return learned.permits(selected) && ProgressionApi.setMode(p,SKILL,learned.encode()+selected.encode());
        }
    }
    private static State state(ServerPlayer p) {
        String mode=ProgressionApi.mode(p,SKILL,"");
        if(mode.length()!=8)return new State(NONE,NONE);
        var learned=RootsEngravings.read(mode.substring(0,4));
        var selected=RootsEngravings.read(mode.substring(4));
        return new State(learned,learned.permits(selected) ? selected : NONE);
    }
    public static boolean improves(ServerPlayer p) {
        var learned=state(p).learned();
        return !learned.equals(learned.learn(offered(p)));
    }
    public static boolean remember(ServerPlayer p,String deed) {
        if(!FIRST.equals(deed) && !OFFER.equals(deed))return true;
        var blade=offered(p);
        var learned=state(p).learned();
        var next=learned.learn(blade);
        return next.equals(learned) ? FIRST.equals(deed) : new State(next,blade).save(p);
    }
    public static String status(ServerPlayer p) {
        var state=state(p);
        return "Spikes / Holy / Aquatic / Shadowstep • learned "+state.learned.encode()+" • active "+state.selected.encode();
    }

    static void commands(RegisterCommandsEvent event) {
        if(!RootsResourceSkills.supported())return;
        event.getDispatcher().register(Commands.literal("engraving")
            .executes(c->configure(c.getSource().getPlayerOrException(),null))
            .then(Commands.argument("spikes",integer(0,4))
                .then(Commands.argument("holy",integer(0,4))
                    .then(Commands.argument("aquatic",integer(0,4))
                        .then(Commands.argument("shadowstep",integer(0,4))
                            .executes(c->configure(c.getSource().getPlayerOrException(),new RootsEngravings(
                                getInteger(c,"spikes"),getInteger(c,"holy"),getInteger(c,"aquatic"),getInteger(c,"shadowstep")))))))));
    }
    private static int configure(ServerPlayer p,RootsEngravings chosen) {
        if(!SkillActivation.owned(p,IntrinsicFocus.MONK,SKILL)) {
            p.sendSystemMessage(Component.literal("Offer an Engraved Blade to Engraved Fist first."));
            return 0;
        }
        boolean ok=chosen==null || new State(state(p).learned,chosen).save(p);
        if(!ok)p.sendSystemMessage(Component.literal("Choose at most four levels from the engravings you have learned."));
        p.sendSystemMessage(Component.literal(status(p)));
        return ok ? 1 : 0;
    }
    private static RootsEngravings active(ServerPlayer p) {
        return PathPowers.rank(p,"monk/bark_engraving")>0 ? state(p).selected : NONE;
    }
    static void strike(ServerPlayer p,LivingIncomingDamageEvent event) {
        if(event.isCanceled() || !Selectors.directFist(p,event.getSource()))return;
        var engravings=active(p);
        if(engravings.equals(NONE))return;
        var victim=event.getEntity();
        if(engravings.drown()>0)victim.hurt(victim.damageSources().drown(),engravings.drown());
        event.setAmount(event.getAmount()+(float)engravings.attack(victim.getType().is(EntityTypeTags.UNDEAD)));
    }
    static double dodge(ServerPlayer p,LivingIncomingDamageEvent event) {
        return event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) ? 0 : active(p).dodge();
    }
}
