package io.github.heatwaveqc.tyr.progression.runtime.forms;

import io.github.heatwaveqc.tyr.progression.foundation.ServantAreaPolicy;
import io.github.heatwaveqc.tyr.progression.data.FormEffectSpec;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import io.github.heatwaveqc.tyr.progression.foundation.NativeProviderVersions;
import net.neoforged.fml.ModList;

/** Native source classifier shared by early immunity and late damage reduction. */
final class ServantAreaDamage {
    private ServantAreaDamage(){}
    static ServantAreaPolicy.Kind kind(DamageSource source){
        boolean blast=source.is(DamageTypeTags.IS_EXPLOSION);
        var key=source.typeHolder().unwrapKey();
        boolean breath=ModList.get().getModContainerById("dragonsurvival")
            .filter(c->NativeProviderVersions.dragon(c.getModInfo().getVersion().toString())).isPresent()
            &&key.isPresent()&&FormEffectSpec.breathDamage(key.get().location().toString());
        var direct=source.getDirectEntity();
        boolean iron=direct!=null&&ModList.get().getModContainerById("irons_spellbooks")
            .filter(c->io.github.heatwaveqc.tyr.progression.foundation.NativeTimingMath.supportedIron(c.getModInfo().getVersion().toString())).isPresent();
        return ServantAreaPolicy.classify(blast,breath,iron,direct==null?null:direct.getClass().getName());
    }
}
