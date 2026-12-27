package io.github.heatwaveqc.tyr.progression.runtime.paths.martial;

import io.github.heatwaveqc.tyr.progression.data.PathRegistry;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

/** Server entity tags supply faction evidence. Hostility alone is not an allegiance. */
public final class RoninFactions {
    private RoninFactions() {}

    private static TagKey<EntityType<?>> tag(String relation,String identity) {
        return TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(
            "tyr_progression","ronin_"+relation+(identity.equals("ronin")?"":"/"+identity)));
    }

    public static boolean conflict(Set<String> held, String addition) {
        if (!held.contains("ronin") && !addition.equals("ronin")) return false;
        var identities=new HashSet<>(held);
        if (!addition.isEmpty()) identities.add(addition);
        var allies=new HashSet<EntityType<?>>();
        for (String id:identities)
            for (var member:BuiltInRegistries.ENTITY_TYPE.getTagOrEmpty(tag("allies",id))) allies.add(member.value());
        if (allies.isEmpty()) return false;
        for (String id:identities)
            for (var member:BuiltInRegistries.ENTITY_TYPE.getTagOrEmpty(tag("enemies",id)))
                if (allies.contains(member.value())) return true;
        return false;
    }

    static boolean matches(ServerPlayer p,LivingEntity target,String relation) {
        if (!io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers.active(p, MartialPaths.RONIN)) return false;
        var type=target.getType();
        if (type.is(tag(relation,"ronin"))) return true;
        // Avoid provider reads for creatures with no identity-specific faction evidence.
        var rules=PathRegistry.snapshot().access().identities();
        for(var key : type.builtInRegistryHolder().tags().toList()) {
            var id=key.location();
            String prefix="ronin_"+relation+"/";
            if (id.getNamespace().equals("tyr_progression") && id.getPath().startsWith(prefix)
                    && rules.current(p).contains(id.getPath().substring(prefix.length()))) return true;
        }
        return false;
    }
}
