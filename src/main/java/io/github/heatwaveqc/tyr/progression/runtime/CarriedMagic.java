package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.foundation.MagicSkillMath;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.MagicCostPolicy;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import io.github.heatwaveqc.tyr.library.compat.NeoForgeProviderVersions;
import io.github.heatwaveqc.tyr.library.compat.ProviderVersions;

/** Owner-only predictions for paid personal tools. Server use always resolves live skills.
 * Storage capacity, transfers, passive augments and machine work are outside these quotes. */
public record CarriedMagic(double ember, double charge, double cooldown, double blood, double ink, double malum) {
    public static final CarriedMagic NONE = new CarriedMagic(0,0,0,0,0,0);
    private static final String EMBER = "embers:personal";
    private static final String BLOOD = "evilcraft:carried_blood";
    private static final String INK = "pastel:ink";

    private static final String STAFF = "malum:staff";
    private static final class Providers {
        private static final ProviderVersions VERSIONS = ProviderVersions.from(NeoForgeProviderVersions.runtime());
        static final boolean EMBERS = VERSIONS.exact("embers", "1.21.1-1.5.9");
        static final boolean EVIL = VERSIONS.exact("evilcraft", "1.2.103");
        static final boolean PASTEL = VERSIONS.exact("pastel", "1.1.5.5");
        static final boolean MALUM = VERSIONS.exact("malum","1.8.2") && VERSIONS.exact("lodestone","1.8.2");
    }
    public static CarriedMagic preview(ServerPlayer p) {
        return new CarriedMagic(
            Providers.EMBERS ? MagicCostPolicy.rate(p, EMBER) : 0,
            Providers.EMBERS ? MagicSkillRuntime.contribution(p,"magic_cast_time_reduction",EMBER,.95) : 0,
            Providers.EMBERS ? MagicSkillRuntime.contribution(p,"magic_cooldown_reduction",EMBER,.95) : 0,
            Providers.EVIL ? MagicCostPolicy.rate(p, BLOOD) : 0,
            Providers.PASTEL ? MagicCostPolicy.rate(p, INK) : 0,
            Providers.MALUM ? MagicSkillRuntime.contribution(p,"magic_cast_time_reduction",STAFF,.95) : 0);
    }

    public static double emberPrice(LivingEntity actor, double amount) {
        if (!Providers.EMBERS || !(amount > 0) || !Double.isFinite(amount)) return amount;
        double rate = actor instanceof ServerPlayer p ? MagicCostPolicy.rate(p, EMBER)
            : ClientPowerSnapshot.carried(actor).ember();
        return price(amount, rate);
    }
    static double price(double amount, double rate) {
        double result = amount * (1 - MagicSkillMath.cap(rate,.95));
        return result > 0 ? result : amount;
    }
    public static int ticks(LivingEntity actor, int amount, boolean charge) {
        if (!Providers.EMBERS || amount <= 0) return amount;
        if (actor instanceof ServerPlayer p)
            return (int)(charge ? MagicSkillRuntime.castingTime(p,EMBER,amount,.95)
                : MagicSkillRuntime.cooldown(p,EMBER,amount,.95));
        var rates = ClientPowerSnapshot.carried(actor);
        return (int)MagicSkillMath.reduce(amount,charge ? rates.charge() : rates.cooldown(),.95);
    }
    public static float damage(LivingEntity actor, float amount) {
        return Providers.EMBERS && actor instanceof ServerPlayer p
            ? (float)Math.min(Float.MAX_VALUE,MagicSkillRuntime.potency(p,EMBER,amount,4)) : amount;
    }
    public static double staffSeconds(LivingEntity actor,double seconds){
        if(!Providers.MALUM || !(seconds>0) || !Double.isFinite(seconds))return seconds;
        double rate=actor instanceof ServerPlayer p
            ? MagicSkillRuntime.contribution(p,"magic_cast_time_reduction",STAFF,.95)
            : ClientPowerSnapshot.carried(actor).malum();
        return duration(seconds,rate);
    }
    static double duration(double seconds,double rate){
        // Malum computes a charge fraction, then rounds the sound/auto-fire tick up.
        return Math.min(seconds,Math.max(.05,price(seconds,rate)));
    }
    public static double boltDamage(LivingEntity actor,double amount){
        return Providers.MALUM && actor instanceof ServerPlayer p
            ? Math.min(Float.MAX_VALUE,MagicSkillRuntime.potency(p,STAFF,amount,4)) : amount;
    }
    public static int bloodPrice(LivingEntity actor, int amount) {
        if (!Providers.EVIL || amount <= 0) return amount;
        return MagicCostPolicy.discounted(amount,actor instanceof ServerPlayer p
            ? MagicCostPolicy.rate(p,BLOOD) : ClientPowerSnapshot.carried(actor).blood());
    }
    public static long inkPrice(LivingEntity actor, long amount) {
        if (!Providers.PASTEL || amount <= 0) return amount;
        double rate = actor instanceof ServerPlayer p ? MagicCostPolicy.rate(p,INK)
            : ClientPowerSnapshot.carried(actor).ink();
        return MagicSkillMath.reduce(amount,rate,.95);
    }
}
