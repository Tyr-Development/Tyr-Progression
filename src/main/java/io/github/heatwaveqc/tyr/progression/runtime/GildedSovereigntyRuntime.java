package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.runtime.clothing.ClothingItems;
import io.github.heatwaveqc.tyr.progression.foundation.GildedSovereigntyPolicy;
import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** Native gold regalia capstone and Nether specializations; no permanent tame/ownership state. */
public final class GildedSovereigntyRuntime {
    private GildedSovereigntyRuntime(){}
    private static final String CROSSBOW_ROCKET_OWNER="tyr_progression:crossbow_rocket_owner";
    public static void register(){
        NeoForge.EVENT_BUS.addListener(GildedSovereigntyRuntime::heal);
        NeoForge.EVENT_BUS.addListener(GildedSovereigntyRuntime::defend);
    }
    private static boolean usable(ServerPlayer p){
        return p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&!NewbieMode.isNewbie(p);
    }
    private static boolean regalia(ItemStack worn,Item goldArmor){
        return worn.is(goldArmor)||worn.is(ClothingItems.BARBELL_PIERCING.get());
    }
    private static boolean fullRegalia(ServerPlayer p){
        return usable(p)&&regalia(p.getItemBySlot(EquipmentSlot.HEAD),Items.GOLDEN_HELMET)&&
            regalia(p.getItemBySlot(EquipmentSlot.CHEST),Items.GOLDEN_CHESTPLATE)&&
            regalia(p.getItemBySlot(EquipmentSlot.LEGS),Items.GOLDEN_LEGGINGS)&&
            regalia(p.getItemBySlot(EquipmentSlot.FEET),Items.GOLDEN_BOOTS);
    }
    private static double rate(ServerPlayer p,String type){
        if(!usable(p))return 0;
        return ActiveEffects.type(p,type).stream().mapToDouble(a->a.effect().amountPerRank()*a.rank()).sum();
    }
    public static double melee(ServerPlayer p,LivingIncomingDamageEvent event){
        var source=event.getSource();
        return !event.isCanceled()&&fullRegalia(p)&&source.getDirectEntity()==p&&source.is(DamageTypes.PLAYER_ATTACK)?
            GildedSovereigntyPolicy.bonus(event.getAmount(),rate(p,"gilded_sovereign_damage")):0;
    }
    public static double crossbow(ServerPlayer p,LivingIncomingDamageEvent event,ItemStack weapon){
        var source=event.getSource();
        return !event.isCanceled()&&fullRegalia(p)&&weapon!=null&&weapon.is(Items.CROSSBOW)&&
            source.getDirectEntity() instanceof AbstractArrow&&source.is(DamageTypes.ARROW)?
            GildedSovereigntyPolicy.bonus(event.getAmount(),rate(p,"gilded_sovereign_damage")):0;
    }
    /** Called only from native crossbow projectile creation; mark the entity, never ammunition. */
    public static void markCrossbowRocket(ServerPlayer shooter,FireworkRocketEntity rocket){
        if(!rocket.level().isClientSide()&&rocket.level()==shooter.level()&&
            rocket.getOwner()==shooter&&rocket.isShotAtAngle())
            rocket.getPersistentData().putUUID(CROSSBOW_ROCKET_OWNER,shooter.getUUID());
    }
    /** Native firework damage only, with launch provenance and live capstone eligibility at impact. */
    public static double crossbowRocket(ServerPlayer p,LivingIncomingDamageEvent event){
        var source=event.getSource();
        if(event.isCanceled()||!fullRegalia(p)||!source.is(DamageTypes.FIREWORKS)||
           !(source.getDirectEntity() instanceof FireworkRocketEntity rocket)||rocket.getOwner()!=p||
           rocket.level()!=p.level()||!rocket.isShotAtAngle())return 0;
        var data=rocket.getPersistentData();
        if(!data.hasUUID(CROSSBOW_ROCKET_OWNER))return 0;
        return GildedSovereigntyPolicy.crossbowRocketBonus(event.getAmount(),
            rate(p,"gilded_sovereign_damage"),data.getUUID(CROSSBOW_ROCKET_OWNER),p.getUUID());
    }
    /** Change only the native effective armor input; preserve toughness, native penetration and stored attributes. */
    public static float armor(net.minecraft.world.damagesource.DamageSource source,LivingEntity target,float original){
        if(!(source.getEntity() instanceof ServerPlayer p)||source.getDirectEntity()!=p||
           !source.is(DamageTypes.PLAYER_ATTACK)||!(target instanceof Enemy)||!fullRegalia(p)||
           p.level().dimension()!=Level.NETHER||
           !(p.getMainHandItem().is(Items.GOLDEN_SWORD)||p.getMainHandItem().is(Items.GOLDEN_AXE)))return original;
        return (float)(original*GildedSovereigntyPolicy.factor(rate(p,"golden_penetration")));
    }
    public static double resistance(ServerPlayer p,LivingIncomingDamageEvent event){
        var source=event.getSource();
        if(source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))return 1;
        double result=fullRegalia(p)?GildedSovereigntyPolicy.factor(rate(p,"gilded_sovereign_resistance")):1;
        if(source.is(DamageTypes.FALL)&&p.level().dimension()==Level.NETHER&&
            Selectors.block("#tyr_progression:gilded_basalt_footing",p.level().getBlockState(p.getOnPos())))
            result*=GildedSovereigntyPolicy.factor(rate(p,"nether_landing_resistance"));
        return result;
    }
    public static double projectileEvasion(ServerPlayer p,LivingIncomingDamageEvent event){
        var source=event.getSource();
        return p.level().dimension()==Level.NETHER&&source.getDirectEntity() instanceof Projectile&&
            source.getEntity()!=p&&!source.is(DamageTypeTags.IS_FIRE)&&!source.is(DamageTypeTags.IS_EXPLOSION)&&
            !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)?rate(p,"nether_projectile_evasion"):0;
    }
    private static void heal(LivingHealEvent event){
        if(event.isCanceled()||!(event.getEntity() instanceof ServerPlayer p)||
           p.level().dimension()!=Level.NETHER||p.getHealth()>=p.getMaxHealth()*.5f||event.getAmount()<=0)return;
        double rate=rate(p,"ashen_healing");
        if(rate>0)event.setAmount(GildedSovereigntyPolicy.healing(event.getAmount(),rate));
    }
    /** All joined Gilded are exempt from royal recruitment, independent of armor or capstone ownership. */
    private static boolean royalTarget(ServerPlayer sovereign,LivingEntity attacker){
        if(attacker==sovereign||!attacker.isAlive()||attacker.level()!=sovereign.level())return false;
        if(attacker instanceof ServerPlayer other){
            boolean gilded=ProgressionApi.track(other,"tyr_progression:gilded").joined();
            return GildedSovereigntyPolicy.royalTarget(true,gilded,
                !other.isCreative()&&!other.isSpectator()&&sovereign.canHarmPlayer(other),false);
        }
        return GildedSovereigntyPolicy.royalTarget(false,false,false,
            attacker instanceof Mob&&attacker instanceof Enemy&&!(attacker instanceof AbstractPiglin)&&!sovereign.isAlliedTo(attacker));
    }
    /** Real damaging player or hostile mob attacks trigger defense; preserve native anger and retaliation. */
    private static void defend(LivingDamageEvent.Post event){
        if(event.getNewDamage()<=0||!(event.getEntity() instanceof ServerPlayer p)||!fullRegalia(p)||
           rate(p,"royal_authority")<=0||!GildedMechanics.piglinKin(p,false)||
           !(event.getSource().getEntity() instanceof LivingEntity attacker)||!royalTarget(p,attacker))return;
        for(var ally:p.serverLevel().getEntitiesOfClass(AbstractPiglin.class,p.getBoundingBox().inflate(16),a->
            a.isAlive()&&!a.isBaby()&&(a.getType()==EntityType.PIGLIN||a.getType()==EntityType.PIGLIN_BRUTE)&&
            a.distanceToSqr(p)<=256&&a.distanceToSqr(attacker)<=256&&a.getTarget()==null&&
            !a.getBrain().hasMemoryValue(MemoryModuleType.ANGRY_AT)&&!a.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET)&&
            !a.getBrain().hasMemoryValue(MemoryModuleType.AVOID_TARGET)&&!ClassAbilities.isRecentRetaliation(a,p)&&
            !a.isAlliedTo(attacker)&&a.canAttack(attacker)&&a.hasLineOfSight(attacker))){
            ally.getBrain().setMemoryWithExpiry(MemoryModuleType.ANGRY_AT,attacker.getUUID(),600);
            ally.getBrain().setMemoryWithExpiry(MemoryModuleType.ATTACK_TARGET,attacker,600);
        }
    }
}
