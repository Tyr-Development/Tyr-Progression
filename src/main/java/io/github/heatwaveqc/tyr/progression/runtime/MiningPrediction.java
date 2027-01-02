package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.core.MiningPredictionRules;
import io.github.heatwaveqc.tyr.progression.data.PathRegistry;
import io.github.heatwaveqc.tyr.progression.core.MiningPredictionRules.Rule;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Client prediction only. Server break, loot and XP authorization remain unchanged. */
public final class MiningPrediction {
    private MiningPrediction(){}
    public static String encode(ServerPlayer player){
        if(!player.isAlive()||player.isCreative()||player.isSpectator()||NewbieMode.isNewbie(player))return "";
        var rules=new ArrayList<Rule>();
        try{
            for(var a:ActiveEffects.route(player,PathRegistry.snapshot(),MiningPredictionRules.ROUTE)){
                var fx=a.effect();
                switch(fx.type()){
                    case "vein_mining","radial_mining" -> {
                        if(fx.emptyHand())rules.add(new Rule("palm",fx.selector(),"",0,true,fx.unarmored()));
                    }
                    case "break_speed" -> {
                        // Provider-specific form predicates are not represented by this projection.
                        // Scoped representative-tool speed needs a dedicated client rule; never project it as unconditional.
                        if(fx.params().containsKey("representative_tool"))
                            rules.add(new Rule("held_speed",fx.selector(),fx.weapon()+","+fx.params().get("representative_tool"),fx.amountPerRank()*a.rank(),false,fx.unarmored()));
                        else if(!fx.params().containsKey("native_mining"))
                            rules.add(new Rule("speed",fx.selector(),"",fx.amountPerRank()*a.rank(),fx.emptyHand(),fx.unarmored()));
                    }
                    case "break_speed_flat" -> {
                        String mode=fx.params().getOrDefault("native_mining","");
                        if(mode.isEmpty()||mode.equals("dragon_claw"))
                            rules.add(new Rule("flat",fx.selector(),mode,fx.amountPerRank()*a.rank(),fx.emptyHand(),fx.unarmored()));
                    }
                    case "tool_form" -> {
                        if("shears".equals(fx.params().get("form"))&&ToolForms.usable(player)
                            &&Selectors.block(fx.selector(),net.minecraft.world.level.block.Blocks.COBWEB.defaultBlockState()))
                            rules.add(ToolForms.WEB_SHEARS);
                    }
                    case "native_harvest" -> {
                        if(ToolForms.usable(player))rules.add(new Rule("native",fx.selector(),fx.params().get("tool"),0,true,fx.unarmored(),fx.params().getOrDefault("exclude_selectors","")));
                    }
                    case "native_speed_floor" -> {
                        if(ToolForms.usable(player))rules.add(speedRule(player,fx));
                    }
                    case "held_harvest_tier" -> {
                        String tool=switch(fx.weapon()){
                            case "minecraft:golden_pickaxe"->"minecraft:diamond_pickaxe";
                            case "minecraft:golden_axe"->"minecraft:diamond_axe";
                            case "minecraft:golden_shovel"->"minecraft:diamond_shovel";
                            case "minecraft:golden_hoe"->"minecraft:diamond_hoe";
                            default->"";
                        };
                        if(!tool.isEmpty())rules.add(new Rule("held_tier",fx.selector(),fx.weapon()+","+tool,fx.tier(),false,fx.unarmored()));
                    }
                    case "harvest_tier" -> rules.add(new Rule("tier",fx.selector(),"",Math.min(fx.tier(),a.rank()),fx.emptyHand(),fx.unarmored()));
                }
            }
            for (String key : List.of("black_sand", "root_splitter")) {
                int rank = io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers.rank(player, "dragon/" + key);
                if (rank > 0) rules.add(new Rule("claw_speed", "*", key, Math.min(5, rank), false, false));
            }
            return MiningPredictionRules.encode(rules);
        }catch(IllegalArgumentException invalid){
            // Fail closed only for the prediction; the authoritative effects still work.
            return "";
        }
    }
    private static Rule speedRule(ServerPlayer player,io.github.heatwaveqc.tyr.progression.model.Definition.Effect fx){
        var tool=fx.params().get("tool");
        int gift=MartialItems.miningGift(player,tool);
        if(gift>0)return new Rule("gift_speed",fx.selector(),tool,gift,true,true);
        return new Rule("native_speed",fx.selector(),fx.params().get("tool"),
            Double.parseDouble(fx.params().get("floor")),true,true);
    }
    /** Same native-tool check and bounded floor on both logical sides; no permission or item action. */
    private static void applyFloor(PlayerEvent.BreakSpeed event,List<Rule> rules){
        Player player=event.getEntity();
        if(event.isCanceled()||!player.getAbilities().mayBuild||player.isCreative()||player.isSpectator()||event.getNewSpeed()<=0)return;
        for(var rule:rules){
            if(rule.kind().equals("gift_speed")&&Selectors.block(rule.selector(),event.getState())){
                float speed=MartialItems.giftedSpeed(NativeHarvest.representative(rule.tool()).copy(),event.getState(),(int)rule.amount());
                event.setNewSpeed(Math.max(event.getNewSpeed(),speed));
                continue;
            }
            if(!rule.kind().equals("native_speed")||!Selectors.block(rule.selector(),event.getState()))continue;
            var tool=NativeHarvest.representative(rule.tool());
            if(!tool.isEmpty()&&tool.isCorrectToolForDrops(event.getState())
                &&tool.getDestroySpeed(event.getState())>=rule.amount())
                event.setNewSpeed((float)Math.max(event.getNewSpeed(),rule.amount()));
        }
    }
    static void serverFloor(ServerPlayer player,PlayerEvent.BreakSpeed event){
        if(!ToolForms.usable(player))return;
        var rules=ActiveEffects.type(player,"native_speed_floor").stream()
            .map(a->speedRule(player,a.effect())).toList();
        // ActiveEffects already enforces the unarmored, empty-hand floor requirements.
        applyFloor(event,rules);
    }
    private static boolean heldMatches(Player player,BlockState state,Rule rule){
        if(!player.getAbilities().mayBuild||player.isCreative()||player.isSpectator()||!player.isAlive())return false;
        String[] tools=rule.tool().split(",",-1);
        if(tools.length!=2||!Selectors.item(tools[0],player.getMainHandItem()))return false;
        var representative=NativeHarvest.representative(tools[1]);
        return !representative.isEmpty()&&representative.isCorrectToolForDrops(state);
    }
    public static void breakSpeed(PlayerEvent.BreakSpeed event){
        Player player=event.getEntity();
        if(!player.level().isClientSide())return;
        List<Rule> rules=ClientPowerSnapshot.mining(player);
        if(rules.isEmpty())return;
        boolean empty=player.getMainHandItem().isEmpty(),bare=ClothingApi.isUnarmored(player);
        double scale=MiningPredictionRules.scale(rules,s->Selectors.block(s,event.getState()),empty,bare);
        double flat=0;
        int sand=0, roots=0;
        for(var rule:rules){
            if(!rule.eligible(empty,bare))continue;
            if(rule.kind().equals("claw_speed")) {
                if(rule.tool().equals("black_sand"))sand=(int)rule.amount();
                else roots=(int)rule.amount();
            }
            if(rule.kind().equals("held_speed")&&!event.isCanceled()&&event.getNewSpeed()>0
                &&Selectors.block(rule.selector(),event.getState())&&heldMatches(player,event.getState(),rule))scale+=rule.amount();
            if(!rule.kind().equals("flat")||!Selectors.block(rule.selector(),event.getState()))continue;
            if(rule.tool().isEmpty()||io.github.heatwaveqc.tyr.progression.runtime.forms.DragonAttackContext.legalClawMining(player,event.getState()))
                flat+=rule.amount();
        }
        if(scale!=1||flat>0){
            double speed=Math.min(100000,Math.max(0,event.getNewSpeed()*scale));
            if(flat>0&&speed>0)speed=io.github.heatwaveqc.tyr.progression.foundation.NativeSpecialtyMath.speed(speed,1,flat);
            event.setNewSpeed((float)speed);
        }
        if(empty&&bare)applyFloor(event,rules);
        clawSpeed(event,sand,roots);
    }

    /** Apply after native speed and Talons on both sides. This never raises a harvest tier. */
    public static void clawSpeed(PlayerEvent.BreakSpeed event,int sand,int roots) {
        var player=event.getEntity();
        if((sand==0&&roots==0)||event.isCanceled()||event.getNewSpeed()<=0||player.isSpectator()
                ||player.isCreative()||!player.getAbilities().mayBuild) return;
        int bonus=player.isUnderWater()?sand:0;
        if(roots>0 && event.getPosition().isPresent()
                && (event.getState().is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD)
                || event.getState().is(net.minecraft.tags.BlockTags.BASE_STONE_NETHER))) {
            var above=player.level().getBlockState(event.getPosition().get().above());
            if(above.is(net.minecraft.tags.BlockTags.DIRT)||above.is(net.minecraft.tags.BlockTags.LOGS))bonus+=roots;
        }
        if(bonus>0&&io.github.heatwaveqc.tyr.progression.runtime.forms.DragonAttackContext.legalClawMining(player,event.getState()))
            event.setNewSpeed(Math.min(100000f,event.getNewSpeed()*(1+.4f*bonus)));
    }
    public static boolean correctTool(Player player,BlockState state){
        if(!player.level().isClientSide())return false;
        var rules=ClientPowerSnapshot.mining(player);
        if(rules.isEmpty())return false;
        boolean empty=player.getMainHandItem().isEmpty(),bare=ClothingApi.isUnarmored(player);
        for(var rule:rules){
            if(!rule.eligible(empty,bare)||!Selectors.block(rule.selector(),state))continue;
            if(rule.kind().equals("native")&&player.getAbilities().mayBuild&&NativeHarvest.correct(rule.tool(),state,rule.exclusions()))return true;
            if(rule.kind().equals("tier")&&rule.amount()>=EffectRuntime.requiredTier(state))return true;
            if(rule.kind().equals("held_tier")&&rule.amount()>=EffectRuntime.requiredTier(state)&&heldMatches(player,state,rule))return true;
        }
        return false;
    }
    public static void harvest(PlayerEvent.HarvestCheck event){
        if(correctTool(event.getEntity(),event.getTargetBlock()))event.setCanHarvest(true);
    }
}
