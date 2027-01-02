package io.github.heatwaveqc.tyr.progression.data;

import net.minecraft.core.registries.Registries;
import net.minecraft.core.RegistryAccess;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import io.github.heatwaveqc.tyr.progression.ProgressionMod;
import io.github.heatwaveqc.tyr.progression.compat.physiology.NativeCompatibilityDeclarations;
import io.github.heatwaveqc.tyr.progression.compat.physiology.NativePhysiologyGateway;
import io.github.heatwaveqc.tyr.progression.compat.physiology.NativePhysiologyPolicy;
import io.github.heatwaveqc.tyr.progression.compat.physiology.NativePhysiologyPolicy.Form;
import io.github.heatwaveqc.tyr.progression.core.DedicatedHuman;
import io.github.heatwaveqc.tyr.progression.core.IdentityRules;
import io.github.heatwaveqc.tyr.progression.model.Definition;
import io.github.heatwaveqc.tyr.progression.foundation.CapabilityRegistry;
import io.github.heatwaveqc.tyr.progression.foundation.EffectIndex;
import io.github.heatwaveqc.tyr.progression.core.MiningPredictionRules;
import io.github.heatwaveqc.tyr.progression.runtime.EffectHandlers;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import java.nio.file.Files;
import net.neoforged.fml.loading.FMLPaths;
import java.util.HashMap;
import java.util.Map;
import io.github.heatwaveqc.tyr.progression.runtime.external.ExternalRewardPolicy;
import io.github.heatwaveqc.tyr.progression.runtime.resources.ResourceCatalog;
import java.util.List;
import java.util.Set;
import java.util.Objects;
import com.google.gson.JsonObject;
import io.github.heatwaveqc.tyr.progression.model.XpChannel;
import io.github.heatwaveqc.tyr.progression.foundation.Condition;
import net.minecraft.server.level.ServerPlayer;

/** data/<namespace>/tyr_progression/paths/<name>.json -> <namespace>:<name>. */
public final class PathRegistry extends SimpleJsonResourceReloadListener {
    /** Immutable path admission, ownership gates and activation metadata. */
    public record Access(IdentityRules identities,PathCompatibility.Rules compatibility,NativePhysiologyPolicy.Rules nativeCompatibility,
        Map<String,String> enrollmentModes,Map<String,PotionEnrollmentTrigger> potionTriggers,
        Map<GateKey,Condition<ServerPlayer>> gates,Map<GateKey,ActivationSpec> activations,
        Map<GateKey,Condition<ServerPlayer>> purchaseGates,Map<GateKey,RankPurchaseGate> rankPurchaseGates,
        Map<GateKey,List<Condition<ServerPlayer>>> liveRankGates,List<EffectIndex.PathEffects> attackPreviews){
        public Access{
            Objects.requireNonNull(compatibility);Objects.requireNonNull(nativeCompatibility);
            enrollmentModes=Map.copyOf(enrollmentModes);potionTriggers=Map.copyOf(potionTriggers);
            gates=Map.copyOf(gates);activations=Map.copyOf(activations);
            purchaseGates=Map.copyOf(purchaseGates);rankPurchaseGates=Map.copyOf(rankPurchaseGates);
            liveRankGates=freezeLists(liveRankGates);
            attackPreviews=List.copyOf(attackPreviews);
        }
        static Access empty(){return new Access(IdentityRules.EMPTY,new PathCompatibility.Rules(Map.of(),Map.of()),
            NativePhysiologyGateway.withApprovedPairData(Map.of()),Map.of(),Map.of(),Map.of(),Map.of(),Map.of(),Map.of(),Map.of(),List.of());}
        private boolean test(ServerPlayer player,GateKey key){
            var condition=gates.get(key);return condition!=null&&condition.test(player);
        }
        public boolean eligible(ServerPlayer player,String path){
            return !DedicatedHuman.suspended(player,path)
                && IdentityRules.missingPrerequisite(player,path).isEmpty()
                && test(player,new GateKey(path,"",-1));
        }
        /** Milestone keys occupy a separate negative index from skill and effect gates. */
        public boolean milestoneEligible(ServerPlayer player,String path,String milestone){
            return eligible(player,path)&&test(player,new GateKey(path,milestone,-2))
                && (!DedicatedHuman.UNLIMITED.equals(milestone) || IdentityRules.canUnlockUnlimited(player));
        }
        public boolean skillEligible(ServerPlayer player,String path,String skill){
            return eligible(player,path)&&test(player,new GateKey(path,skill,-1));
        }
        public boolean effectEligible(ServerPlayer player,String path,String skill,int index){
            return skillEligible(player,path,skill)&&test(player,new GateKey(path,skill,index));
        }
        public ActivationSpec activation(String path,String skill){return activations.get(new GateKey(path,skill,-1));}
        public int effectiveRank(ServerPlayer p,String path,String skill,int owned){
            var schedule=liveRankGates.get(new GateKey(path,skill,-1));
            return schedule==null?owned:io.github.heatwaveqc.tyr.progression.foundation.LiveRankGate.prefix(schedule,p,owned);
        }
        public boolean liveRankPurchaseEligible(ServerPlayer p,String path,String skill,int owned){
            var schedule=liveRankGates.get(new GateKey(path,skill,-1));
            return schedule==null||io.github.heatwaveqc.tyr.progression.foundation.LiveRankGate.canPurchase(schedule,p,owned);
        }
    }
    /** Independent channel/ledger configuration and its validated source gates. */
    public record Economy(ChannelConfig channels,ExperienceEconomyConfig.Catalog catalog,
        Map<String,TrainingXpSpec> training,Map<String,HunterXpPolicy> hunterXp,
        Map<String,Condition<ServerPlayer>> economyGates,Map<SourceKey,Condition<ServerPlayer>> sourceGates){
        public Economy{
            Objects.requireNonNull(channels);Objects.requireNonNull(catalog);
            training=Map.copyOf(training);hunterXp=Map.copyOf(hunterXp);
            economyGates=Map.copyOf(economyGates);sourceGates=Map.copyOf(sourceGates);
        }
        static Economy empty(){return new Economy(ChannelConfig.empty(),ExperienceEconomyConfig.tmmDefault(),Map.of(),Map.of(),Map.of(),Map.of());}
    }
    /** Path-owned declarations used by enrollment, progression receipts and presentation. */
    public record Content(Map<String,HunterMutationPolicy> mutations,Map<String,TimedEnrollment> timed,
        Map<String,FoodRite> foodRites,Map<String,EntityOfferingSpec> entityOfferings,Map<String,MasteryCompletion> masteryCompletions,
        Map<String,List<AdvancementCriterionGrant>> criterionGrants,Map<GateKey,PresentationSpec> presentations,
        Map<String,Map<String,Set<String>>> generatedTrials,Map<String,List<ChallengeHudSpec.Lane>> challengeHuds,
        Map<String,List<HeightFallTrialSpec>> heightFallTrials,Map<String,List<ObservedTrialSpec>> observedTrials,
        Set<String> expirationTargets,Map<String,List<String>> rankFeedback){
        public Content{
            mutations=Map.copyOf(mutations);timed=Map.copyOf(timed);foodRites=Map.copyOf(foodRites);entityOfferings=Map.copyOf(entityOfferings);
            masteryCompletions=Map.copyOf(masteryCompletions);criterionGrants=freezeLists(criterionGrants);
            presentations=Map.copyOf(presentations);
            var generated=new HashMap<String,Map<String,Set<String>>>();
            generatedTrials.forEach((path,tools)->{
                var copied=new HashMap<String,Set<String>>();
                tools.forEach((tool,blocks)->copied.put(tool,Set.copyOf(blocks)));
                generated.put(path,Map.copyOf(copied));
            });
            generatedTrials=Map.copyOf(generated);
            challengeHuds=ChallengeHudSpec.catalog(challengeHuds);heightFallTrials=freezeLists(heightFallTrials);observedTrials=freezeLists(observedTrials);
            expirationTargets=Set.copyOf(expirationTargets);rankFeedback=freezeLists(rankFeedback);
        }
        static Content empty(){return new Content(Map.of(),Map.of(),Map.of(),Map.of(),Map.of(),Map.of(),Map.of(),Map.of(),Map.of(),Map.of(),Map.of(),Set.of(),Map.of());}
    }
    private static <K,V> Map<K,List<V>> freezeLists(Map<K,List<V>> input){
        var copy=new HashMap<K,List<V>>();input.forEach((key,value)->copy.put(key,List.copyOf(value)));return Map.copyOf(copy);
    }
    public record Catalogs(Map<String,ExternalRewardPolicy.Offer> externalOffers,Map<String,ResourceCatalog.Spec> resources){
        public Catalogs{externalOffers=Map.copyOf(externalOffers);resources=Map.copyOf(resources);}
        static Catalogs empty(){return new Catalogs(Map.of(),Map.of());}
    }
    /** One accepted generation: the structural index and every dependent path catalog. */
    public record Snapshot(Map<String,Definition.Path> paths,CapabilityRegistry.Compiled<EffectHandlers.Handler> capabilities,
                           EffectIndex effectIndex,Access access,Economy economy,Content content,Catalogs catalogs){
        public Snapshot(Map<String,Definition.Path> paths,CapabilityRegistry.Compiled<EffectHandlers.Handler> capabilities){
            this(paths,capabilities,null,Access.empty(),Economy.empty(),Content.empty(),Catalogs.empty());
        }
        public Snapshot{
            paths=Map.copyOf(paths);Objects.requireNonNull(capabilities);
            Objects.requireNonNull(access);Objects.requireNonNull(economy);Objects.requireNonNull(content);Objects.requireNonNull(catalogs);
            effectIndex=EffectIndex.buildMulti(paths,type->
                MiningPredictionRules.indexRoutes(type,capabilities.routesOfType(type)));
        }
        static Snapshot empty(){return new Snapshot(Map.of(),CapabilityRegistry.Compiled.empty());}
    }
    private static final Snapshot EMPTY=Snapshot.empty();
    public static Snapshot snapshot(){
        var snapshot=ConfigurationRuntime.snapshot();return snapshot==null?EMPTY:snapshot;
    }
    private record SourceKey(String system,int index) {}
    private record GateKey(String path,String skill,int index) {
        static GateKey entry(String path){return new GateKey(path,"",-3);}
    }
    public record FoodRite(FoodRiteSpec spec,Condition<ServerPlayer> conditions){}
    public record MasteryCompletion(String milestone,String event,Condition<ServerPlayer> condition,
                                    Cultivation.Mastery disciplines, TimedEnrollment.Summit summit){}
    public static NativePhysiologyPolicy.Rules nativeCompatibilityRules(){return snapshot().access().nativeCompatibility();}
    public static boolean canCoexist(String first,String second){
        var s=snapshot();return s.access().compatibility().canCoexist(s.paths(),first,second);
    }
    public static Map<String,HunterXpPolicy> computedXp(){return snapshot().economy().hunterXp();}
    public static HunterXpPolicy hunterXp(String path){
        var s=snapshot();var c=s.economy().channels().paths().get(path);return c==null?null:s.economy().hunterXp().get(c.id());
    }
    public static HunterMutationPolicy hunterMutationPolicy(String path){return snapshot().content().mutations().get(path);}
    public static Map<String,HunterMutationPolicy> mutationPolicies(){return snapshot().content().mutations();}
    public static Map<String,PotionEnrollmentTrigger> potionTriggers(){return snapshot().access().potionTriggers();}
    public static String enrollment(String path){return snapshot().access().enrollmentModes().getOrDefault(path,"admin");}
    public static XpChannel channel(String path){return config().paths().get(path);}
    public static XpChannel economy(String id){return config().channels().get(id);}
    public static ChannelConfig config(){return snapshot().economy().channels();}
    public static ExperienceEconomyConfig.Catalog economyCatalog(){return ExperienceEconomyRuntime.current();}
    public static Map<String,XpChannel> economies(){return config().channels();}
    public static Map<String,TrainingXpSpec> trainingXp(){return snapshot().economy().training();}
    public static boolean economyEligible(ServerPlayer player,String id){
        var economy=snapshot().economy();
        if(economy.catalog().systems().containsKey(id)||XpChannel.MXP.equals(id))
            return economy.channels().channels().containsKey(id);
        var condition=economy.economyGates().get(id);return condition!=null&&condition.test(player);
    }
    public static boolean sourceEligible(ServerPlayer player,String id,int index){
        var condition=snapshot().economy().sourceGates().get(new SourceKey(id,index));return condition!=null&&condition.test(player);
    }
    public static Map<String,List<AdvancementCriterionGrant>> criterionGrants(){return snapshot().content().criterionGrants();}
    public static RankPurchaseGate nextRankPurchaseGate(ServerPlayer p,String path,String skill){
        var s=snapshot();int owned=io.github.heatwaveqc.tyr.progression.core.ProgressionApi.track(p,path,s).skillRank(skill);
        return s.access().rankPurchaseGates().get(new GateKey(path,skill,owned));
    }
    public static boolean purchaseEligible(ServerPlayer p,String path,String skill){
        var s=snapshot();var gate=s.access().purchaseGates().get(new GateKey(path,skill,-1));
        if(!s.access().skillEligible(p,path,skill)||gate==null||!gate.test(p))return false;
        int owned=io.github.heatwaveqc.tyr.progression.core.ProgressionApi.track(p,path,s).skillRank(skill);
        var rankGate=s.access().rankPurchaseGates().get(new GateKey(path,skill,owned));
        return (rankGate==null||rankGate.condition().test(p))&&s.access().liveRankPurchaseEligible(p,path,skill,owned);
    }
    public static PresentationSpec presentation(String path,String skill){
        return snapshot().content().presentations().getOrDefault(new GateKey(path,skill,-1),PresentationSpec.empty());
    }
    public static ActivationSpec activation(String path,String skill){return snapshot().access().activation(path,skill);}
    public static boolean eligible(ServerPlayer p,String path){return snapshot().access().eligible(p,path);}
    /** Entry requirements apply to new joins only. Ongoing eligibility remains independent. */
    public static boolean entryAllowed(ServerPlayer player,String path){
        var gate=snapshot().access().gates().get(GateKey.entry(path));
        return gate==null||gate.test(player);
    }
    public static boolean milestoneEligible(ServerPlayer p,String path,String milestone){
        return snapshot().access().milestoneEligible(p,path,milestone);
    }
    public static boolean skillEligible(ServerPlayer p,String path,String skill){return snapshot().access().skillEligible(p,path,skill);}
    public static boolean effectEligible(ServerPlayer p,String path,String skill,int index){return snapshot().access().effectEligible(p,path,skill,index);}
    public static Map<String,MasteryCompletion> masteryCompletions(){return snapshot().content().masteryCompletions();}
    public static Map<String,EntityOfferingSpec> entityOfferings(){return snapshot().content().entityOfferings();}
    public static Map<String,FoodRite> foodRites(){return snapshot().content().foodRites();}
    public static Map<String,TimedEnrollment> timedEnrollments(){return snapshot().content().timed();}
    public PathRegistry(){super(new Gson(),"tyr_progression/paths");}
    public static Definition.Path get(String id){return snapshot().paths().get(id);}
    public static Map<String,Definition.Path> all(){return snapshot().paths();}
    private record Pending(Map<ResourceLocation,JsonElement> data,ResourceManager manager){}
    private static volatile Pending pending;
    public static Map<String,List<ObservedTrialSpec>> observedTrials(){return snapshot().content().observedTrials();}
    public static Map<String,List<HeightFallTrialSpec>> heightFallTrials(){return snapshot().content().heightFallTrials();}
    public static Map<String,List<ChallengeHudSpec.Lane>> challengeHuds(){return snapshot().content().challengeHuds();}
    /** Null means an explicitly authored material criterion, not a generated one. */
    public static Set<String> generatedTrainingBlocks(String path,String tool){
        return snapshot().content().generatedTrials().getOrDefault(path,Map.of()).get(tool);
    }

    @Override
    protected void apply(Map<ResourceLocation,JsonElement> data, ResourceManager manager, ProfilerFiller profiler) {
        pending=null;
        // Minecraft binds registry tags after ordinary resource listeners.
        // Opt-in paths must use the NEW tags, not the previous world's tags.
        if(data.values().stream().anyMatch(e->e.isJsonObject()&&
            (e.getAsJsonObject().has("harvest_generation")||e.getAsJsonObject().has("hunter_mutations")))){
            var copied=new HashMap<ResourceLocation,JsonElement>();
            data.forEach((k,v)->copied.put(k,v.deepCopy()));
            pending=new Pending(Map.copyOf(copied),manager);
            return;
        }
        install(data,manager,null);
    }

    public static void tagsUpdated(net.neoforged.neoforge.event.TagsUpdatedEvent event){
        if(event.getUpdateCause()!=net.neoforged.neoforge.event.TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD)return;
        var ready=pending;pending=null;
        if(ready!=null)install(ready.data(),ready.manager(),event.getRegistryAccess());
    }
    public static void serverStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event){
        pending=null;
        ConfigurationRuntime.clear();
    }

    private static void install(Map<ResourceLocation,JsonElement> data, ResourceManager manager, RegistryAccess registries){
        var next=ConfigurationRuntime.reload(()->prepare(data,manager,registries));
        ProgressionMod.LOGGER.info("Loaded {} progression path definitions",next.paths().size());
    }

    // Only route expirations used by a challenge or an XP channel in this reload.
    static Set<String> expirationTargets(Map<String,Definition.Path> paths, Map<String,XpChannel> systems) {
        var targets = new java.util.HashSet<String>();
        for (var path : paths.values()) for (var milestone : path.milestones())
            for (var criterion : milestone.criteria())
                if ("effect_expired".equals(criterion.event())) targets.add(criterion.selector());
        for (var system : systems.values()) for (var source : system.sources())
            if ("effect_expired".equals(source.event())) targets.add(source.selector());
        return targets;
    }

    // Reliquary declares 2.0.87 for multiple builds. Resolve the reviewed patch from its archive.
    private static String providerVersion(String mod) {
        var container=net.neoforged.fml.ModList.get().getModContainerById(mod);
        if (container.isEmpty()) return null;
        var info=container.get().getModInfo();
        String declared=info.getVersion().toString();
        if (!mod.equals("reliquary") || !declared.equals("2.0.87")) return declared;
        var file=info.getOwningFile().getFile().findResource("META-INF","MANIFEST.MF");
        try (var input=java.nio.file.Files.newInputStream(file)) {
            var manifest=new java.util.jar.Manifest(input);
            String build=manifest.getMainAttributes().getValue("Implementation-Version");
            return "1.21.1-2.0.87.1606".equals(build) ? "2.0.87.1606" : null;
        } catch (java.io.IOException missing) {
            return null;
        }
    }

    // TOML contributes ordinary source rows to the same pending reload. Never modify
    // the resource listener's input or let an operator file replace a datapack Path.
    private static Map<ResourceLocation,JsonElement> withConfiguredPaths(
            Map<ResourceLocation,JsonElement> data, ResourceManager manager,RegistryAccess registries) {
        var directory = FMLPaths.CONFIGDIR.get().resolve("tyr_progression/paths");
        var catalog = ResourceLocation.parse("tyr_progression:tyr_progression/skill_catalog.json");
        var merged = new HashMap<>(data);
        try (var reader = manager.getResourceOrThrow(catalog).openAsReader()) {
            var definitions = com.google.gson.JsonParser.parseReader(reader).getAsJsonObject();
            for(var resource:manager.listResources("tyr_progression/skill_catalog",id->id.getPath().endsWith(".json")).entrySet()){
                try(var input=resource.getValue().openAsReader()){
                    PathAssembly.include(definitions,com.google.gson.JsonParser.parseReader(input).getAsJsonObject());
                } catch(RuntimeException ex){throw new IllegalArgumentException("Invalid catalog "+resource.getKey(),ex);}
            }
            PathAssembly.configured(directory, definitions).forEach((id, row) -> {
                var key=ResourceLocation.parse(id);
                if(row.has("extends_existing")){
                    if(!merged.containsKey(key))throw new IllegalArgumentException("Missing base Path "+id);
                    var base=merged.get(key).getAsJsonObject().deepCopy();
                    if(row.has("include_skills")) {
                        var existing=new HashMap<String,JsonElement>();
                        for(var skill:base.getAsJsonArray("skills")){
                            String name=skill.getAsJsonObject().get("id").getAsString();
                            if(existing.put(name,skill)!=null)throw new IllegalArgumentException("Duplicate skill "+name);
                        }
                        var selection=new com.google.gson.JsonArray();
                        for(var name:row.getAsJsonArray("include_skills")){
                            var selected=existing.remove(name.getAsString());
                            if(selected==null)throw new IllegalArgumentException("Missing or repeated skill "+name);
                            selection.add(selected);
                        }
                        base.add("skills",selection);
                    }
                    if(row.has("native_compatible_forms"))base.add("native_compatible_forms",row.get("native_compatible_forms"));
                    // Apply lineage rite conditions before the pair and ascension grants.
                    if(id.equals("tyr_progression:dragon"))
                        io.github.heatwaveqc.tyr.progression.runtime.paths.ascension.AscensionPaths.extend(base);
                    for(String field:List.of("skills","milestones","unified_mxp_sources","harvest_generation")){
                        if(!row.has(field))continue;
                        if(!base.has(field))base.add(field,new com.google.gson.JsonArray());
                        base.getAsJsonArray(field).addAll(row.getAsJsonArray(field));
                    }
                    if(row.has("cultivation")){
                        try {
                            Cultivation.assemble(base, row.getAsJsonArray("cultivation"), directory.resolveSibling("cultivation"),
                                    PathRegistry::providerVersion, enchantmentId -> registries==null ? 0 : registries
                                        .registryOrThrow(Registries.ENCHANTMENT)
                                        .getHolder(ResourceLocation.parse(enchantmentId)).map(h -> h.value().getMaxLevel()).orElse(0),
                                    () -> io.github.heatwaveqc.tyr.progression.runtime.relics.RelicAssimilation.catalogue(PathRegistry::providerVersion));
                        } catch(java.io.IOException ex) {
                            throw new IllegalArgumentException("Cannot read cultivation data",ex);
                        }
                    }
                    if (io.github.heatwaveqc.tyr.progression.core.BaselinePaths.isCore(id))
                        WizardCasting.selectProviders(base, PathRegistry::providerVersion);
                    if(id.equals("tyr_progression:core") && !net.neoforged.fml.ModList.get()
                            .getModContainerById("psitweaks").map(m->m.getModInfo().getVersion().toString())
                            .filter(io.github.heatwaveqc.tyr.progression.runtime.Ideaspace.VERSION::equals).isPresent()){
                        base.getAsJsonArray("skills").asList().removeIf(e->
                            e.getAsJsonObject().get("id").getAsString().equals("tyr_progression:ideaspace"));
                        base.getAsJsonArray("milestones").asList().removeIf(e->
                            e.getAsJsonObject().get("id").getAsString().startsWith("tyr_progression:ideaspace/"));
                    }
                    merged.put(key,base);
                } else if (merged.putIfAbsent(key, row) != null)
                    throw new IllegalArgumentException("Duplicate configured and datapack Path " + id);
            });
        } catch (java.io.IOException ex) {
            throw new IllegalArgumentException("Cannot read " + catalog, ex);
        }
        return merged;
    }

    /** No writes to live configuration or player state during candidate preparation. */
    private static Snapshot prepare(Map<ResourceLocation,JsonElement> data,ResourceManager manager,RegistryAccess registries){
        var compilation=EffectHandlers.registry().beginCompilation();
        Map<String,Map<String,java.util.Set<String>>> nextGenerated=new HashMap<>();
        Map<String,java.util.List<ChallengeHudSpec.Lane>> nextHuds=new HashMap<>();
        Map<String,java.util.List<HeightFallTrialSpec>> nextFalls=new HashMap<>();
        Map<String,java.util.List<ObservedTrialSpec>> nextObserved=new HashMap<>();
        Map<String,Definition.Path> next = new HashMap<>();
        Map<String,String> modes = new HashMap<>();
        Map<String,PotionEnrollmentTrigger> triggers = new HashMap<>();
        Map<String,HunterXpPolicy> xpPolicies = new HashMap<>();
        Map<String,HunterMutationPolicy> mutations = new HashMap<>();
        // Resolve pack exclusions once, after the new tags bind. All readers use the same snapshot.
        var packDenials=new java.util.HashSet<String>();
        if(registries!=null){
            var tag=net.minecraft.tags.TagKey.create(Registries.MOB_EFFECT,
                ResourceLocation.parse("tyr_progression:hunter_mutation_blacklist"));
            for(var effect:registries.registryOrThrow(Registries.MOB_EFFECT).getTagOrEmpty(tag))
                effect.unwrapKey().ifPresent(key->packDenials.add(key.location().toString()));
        }
        Map<String,JsonObject> rawPaths=new HashMap<>();
        Map<String,java.util.Set<Form>> nativePairs=new HashMap<>();
        Map<String,TrainingXpSpec> newTraining=new HashMap<>();
        Map<String,TimedEnrollment> timed=new HashMap<>();
        Map<String,FoodRite> rites=new HashMap<>();
        Map<String,EntityOfferingSpec> offerings=new HashMap<>();
        Map<String,MasteryCompletion> completions=new HashMap<>();
        var attackPreviews=new java.util.ArrayList<EffectIndex.PathEffects>();
        Map<GateKey,Condition<ServerPlayer>> nextGates=new HashMap<>();
        Map<GateKey,ActivationSpec> nextActivations=new HashMap<>();
        Map<GateKey,Condition<ServerPlayer>> nextPurchase=new HashMap<>();
        Map<GateKey,RankPurchaseGate> nextRankPurchase=new HashMap<>();
        Map<GateKey,List<Condition<ServerPlayer>>> nextLiveRanks=new HashMap<>();
        Map<String,java.util.List<AdvancementCriterionGrant>> nextCriterionGrants=new HashMap<>();
        Map<GateKey,PresentationSpec> nextPresentation=new HashMap<>();
        Map<String,JsonObject> experience=new HashMap<>();
        String prefix="tyr_progression/experience_systems/";
        for(var resource:manager.listResources("tyr_progression/experience_systems",id->id.getPath().endsWith(".json")).entrySet()){
            var key=resource.getKey();String id=key.getNamespace()+":"+key.getPath().substring(prefix.length(),key.getPath().length()-5);
            try(var reader=resource.getValue().openAsReader()){
                experience.put(id,com.google.gson.JsonParser.parseReader(reader).getAsJsonObject());
            }catch(java.io.IOException bad){throw new IllegalArgumentException("Cannot read XP system "+id,bad);}
        }
        var economyResource=manager.getResource(ResourceLocation.parse("tyr_progression:tyr_progression/economy.json"))
                .orElseThrow(()->new IllegalArgumentException("Missing bundled progression economy.json"));
        ExperienceEconomyConfig.Catalog economy;
        try(var reader=economyResource.openAsReader()){
            economy=ExperienceEconomyConfig.read(
                com.google.gson.JsonParser.parseReader(reader).getAsJsonObject());
        }catch(java.io.IOException error){
            throw new IllegalArgumentException("Cannot load Progression economy configuration",error);
        }
        // Parse once with this same datapack reload; installation is atomic
        // with the validated Path and XP catalogs below.
        var externalOffers=io.github.heatwaveqc.tyr.progression.runtime.external.ExternalRewardConfig.parse(manager);
        for(var offer:externalOffers.values())if(!economy.systems().containsKey(offer.currency()))
            throw new IllegalArgumentException("Unknown external reward currency "+offer.currency());
        var registeredSystems=new HashMap<>(ChannelConfig.definitions(experience,1.02));
        // Any XP ledger may be bound by a tree, even without a legacy
        // experience_systems native curve or a hard-coded MXP channel.
        for(var entry:economy.systems().entrySet())
            registeredSystems.putIfAbsent(entry.getKey(),
                XpChannel.generic(entry.getKey(),economy.growth(entry.getKey()),
                    entry.getKey(),"Points"));
        var systems=Map.copyOf(registeredSystems);
        Map<String,Condition<ServerPlayer>> newEconomyGates=new HashMap<>();
        Map<SourceKey,Condition<ServerPlayer>> newSourceGates=new HashMap<>();
        experience.forEach((id,raw)->{
            newEconomyGates.put(id,Eligibility.parse(raw.get("eligibility")));
            var sources=raw.has("sources")?raw.getAsJsonArray("sources"):(raw.has("activities")?raw.getAsJsonArray("activities"):new com.google.gson.JsonArray());
            int i=0;for(var source:sources)newSourceGates.put(new SourceKey(id,i++),Eligibility.parse(source.getAsJsonObject().get("when")));
            var policy=HunterXpPolicy.parse(raw);
            if(policy!=null)xpPolicies.put(id,policy);
        });
        var magicResource=manager.getResource(ResourceLocation.parse("tyr_progression:tyr_progression/magic_stats.json"))
            .orElseThrow(()->new IllegalArgumentException("Missing bundled magic stat catalog"));
        Map<String,MagicCatalog.Binding> magicStats;
        try(var reader=magicResource.openAsReader()){
            magicStats=MagicCatalog.read(com.google.gson.JsonParser.parseReader(reader).getAsJsonObject());
        }catch(java.io.IOException e){throw new IllegalArgumentException("Cannot load magic stat catalog",e);}
        var sourcesByPath = withConfiguredPaths(data, manager,registries);
        sourcesByPath.forEach((key,element) -> {
            try {
                var generated=HarvestGeneration.expand(key.toString(),element.getAsJsonObject(),
                    io.github.heatwaveqc.tyr.progression.runtime.NativeHarvest::fingerprints,
                    io.github.heatwaveqc.tyr.progression.runtime.NativeHarvest::trainable);
                var raw=generated.path();
                Definition.Path path = PathJson.read(key.toString(), ChannelConfig.treeInput(MagicCatalog.expand(raw,magicStats),systems),compilation);
                nextGenerated.put(path.id(),generated.trials());
                var hud=ChallengeHudSpec.parse(raw,path);
                if(!hud.isEmpty())nextHuds.put(path.id(),hud);
                var falls=HeightFallTrialSpec.parse(raw,path);
                if(!falls.isEmpty())nextFalls.put(path.id(),falls);
                var observed=ObservedTrialSpec.parse(raw,path);
                if(!observed.isEmpty())nextObserved.put(path.id(),observed);
                PotionEnrollmentTrigger trigger = PotionEnrollmentTrigger.parse(element.getAsJsonObject());
                if (trigger != null) triggers.put(path.id(),trigger);
                if(element.getAsJsonObject().has("hunter_xp")||element.getAsJsonObject().has("computed_xp"))
                    throw new IllegalArgumentException("Computed XP belongs in experience_systems");
                HunterMutationPolicy mutationPolicy = HunterMutationPolicy.parse(element.getAsJsonObject());
                if (mutationPolicy != null) mutations.put(path.id(),mutationPolicy.withAdditionalDenials(packDenials));
                nextPresentation.put(new GateKey(path.id(),"",-1),PresentationSpec.parse(raw));
                var rite=FoodRiteSpec.parse(raw);
                if(rite!=null)rites.put(path.id(),new FoodRite(rite,Eligibility.parse(rite.when())));
                var offering=EntityOfferingSpec.parse(raw);
                if(offering!=null)offerings.put(path.id(),offering);
                if(raw.has("mastery_completion")){
                    var completion=raw.getAsJsonObject("mastery_completion");
                    if(!completion.keySet().equals(java.util.Set.of("milestone","event","when"))
                            && !completion.keySet().equals(java.util.Set.of("milestone","event","when","summit")))
                        throw new IllegalArgumentException("Invalid mastery_completion fields");
                    String milestone=ResourceLocation.parse(completion.get("milestone").getAsString()).toString();
                    String event=ResourceLocation.parse(completion.get("event").getAsString()).toString();
                    if(path.milestones().stream().noneMatch(m->m.id().equals(milestone)&&m.criteria().size()==1
                        &&m.criteria().getFirst().event().equals("external")&&m.criteria().getFirst().selector().equals(event)
                        &&m.criteria().getFirst().count()==1&&m.xp()==0&&m.points()==0&&m.fixedRewardXp()==0))
                        throw new IllegalArgumentException("Mastery completion must match a zero-reward external milestone");
                    completions.put(path.id(),new MasteryCompletion(milestone,event,Eligibility.parse(completion.get("when")),
                            raw.has("discipline_mastery") ? Cultivation.Mastery.read(raw.getAsJsonArray("discipline_mastery")) : null,
                            completion.has("summit") ? TimedEnrollment.Summit.read(completion.getAsJsonObject("summit"),TimedEnrollment.parse(raw)) : null));
                }
                var timer=TimedEnrollment.parse(raw);
                if(timer!=null)timed.put(path.id(),timer);
                var previews=new java.util.ArrayList<EffectIndex.Candidate>();
                Map<GateKey,Condition<ServerPlayer>> localGates=new HashMap<>();
                localGates.put(new GateKey(path.id(),"",-1),Eligibility.parse(raw.get("eligibility")));
                if(raw.has("entry_when"))localGates.put(GateKey.entry(path.id()),Eligibility.parse(raw.get("entry_when")));
                if(raw.has("milestones"))for(var milestoneElement:raw.getAsJsonArray("milestones")){
                    var milestone=milestoneElement.getAsJsonObject();
                    String milestoneId=milestone.get("id").getAsString();
                    localGates.put(new GateKey(path.id(),milestoneId,-2),Eligibility.parse(milestone.get("eligibility")));
                }
                if(raw.has("skills")) for(var skillElement:raw.getAsJsonArray("skills")) {
                    var skill=skillElement.getAsJsonObject();
                    String skillId=skill.get("id").getAsString();
                    nextPresentation.put(new GateKey(path.id(),skillId,-1),PresentationSpec.parse(skill));
                    nextPurchase.put(new GateKey(path.id(),skillId,-1),Eligibility.parse(skill.get("purchase_when")));
                    if(skill.has("live_rank_when")){
                        var schedule=new java.util.ArrayList<Condition<ServerPlayer>>();
                        for(var node:skill.getAsJsonArray("live_rank_when"))schedule.add(Eligibility.parse(node));
                        nextLiveRanks.put(new GateKey(path.id(),skillId,-1),List.copyOf(schedule));
                    }
                    var definition=path.skill(skillId);
                    var rankGates=RankPurchaseGate.read(skill,definition.maxRank());
                    for(int i=0;i<rankGates.size();i++)
                        nextRankPurchase.put(new GateKey(path.id(),skillId,i),rankGates.get(i));
                    var activation=ActivationSpec.read(skill);
                    if(activation!=null)nextActivations.put(new GateKey(path.id(),skillId,-1),activation);
                    localGates.put(new GateKey(path.id(),skillId,-1),Eligibility.parse(skill.get("eligibility")));
                    if(skill.has("effects")) {
                        int index=0;
                        for(var fx:skill.getAsJsonArray("effects")){
                            var when=fx.getAsJsonObject().get("when");
                            localGates.put(new GateKey(path.id(),skillId,index),Eligibility.parse(when));
                            var preview=PathJson.attackPreview(definition,index++,when);
                            if(preview!=null)previews.add(preview);
                        }
                    }
                }
                if(!previews.isEmpty())attackPreviews.add(new EffectIndex.PathEffects(path,previews));
                nextGates.putAll(localGates);
                var permittedForms = NativeCompatibilityDeclarations.read(raw);
                if (!permittedForms.isEmpty()) nativePairs.put(path.id(), permittedForms);
                var physical=TrainingXpSpec.parse(raw,systems);
                if(physical!=null)newTraining.put(path.id(),physical);
                var grants=AdvancementCriterionGrant.read(raw);
                if(!grants.isEmpty())nextCriterionGrants.put(path.id(),grants);
                String enrollment=element.getAsJsonObject().has("enrollment") ?
                    element.getAsJsonObject().get("enrollment").getAsString() : "admin";
                modes.put(path.id(),enrollment);
                rawPaths.put(path.id(),raw);
                next.put(path.id(),path);
            } catch (RuntimeException exception) {
                throw new IllegalArgumentException("Rejected path "+key+"; retaining previous configuration",exception);
            }
        });
        if(next.size()!=sourcesByPath.size()) throw new IllegalArgumentException("Rejected path; retaining previous configuration");
        ChannelConfig config=ChannelConfig.bind(systems,next,rawPaths);
        ExperienceEconomyConfig.validateReferences(economy,next,experience.keySet());
        if(!economy.systems().containsKey(XpChannel.MXP))
            throw new IllegalArgumentException("Current TMM live legacy adapters require configured MXP");
        var resourceCatalog=io.github.heatwaveqc.tyr.progression.runtime.resources.ResourceCatalog.parse(rawPaths,next);
        // Validate optional Charm/Taming costs against the same pending resource catalog.
        for(var path:next.values())for(var skill:path.skills())for(var effect:skill.effects()){
            if(!effect.type().equals("charm")&&!effect.type().equals("tame"))continue;
            String resource=effect.params().getOrDefault("resource","");
            if(!resource.isEmpty()&&!resourceCatalog.containsKey(resource))
                throw new IllegalArgumentException("Unknown creature interaction resource "+resource);
        }
        var nextCompatibility=PathCompatibility.parse(rawPaths,next);
        for(var policy:xpPolicies.values())if(!policy.specialtyPath().isEmpty()&&!next.containsKey(policy.specialtyPath()))
            throw new IllegalArgumentException("Unknown specialty path "+policy.specialtyPath());
        // All potentially rejecting work, including native pair construction and defensive copies,
        // completes before the one publication write.
        IdentityRules identities;
        var matrix=ResourceLocation.parse("tyr_progression:tyr_progression/combinations.json");
        var companions=ResourceLocation.parse("tyr_progression:tyr_progression/unlimited_companions.json");
        try(var input=manager.getResourceOrThrow(matrix).openAsReader();
                var whitelist=manager.getResourceOrThrow(companions).openAsReader()){
            identities=IdentityRules.read(com.google.gson.JsonParser.parseReader(input).getAsJsonObject(),
                com.google.gson.JsonParser.parseReader(whitelist).getAsJsonObject(),nextCompatibility.professions(),
                (first,second)->nextCompatibility.canCoexist(next,first,second));
        } catch(java.io.IOException ex){throw new IllegalArgumentException("Missing "+matrix+" or "+companions,ex);}
        var access=new Access(identities,nextCompatibility,NativePhysiologyGateway.withApprovedPairData(nativePairs),
            modes,triggers,nextGates,nextActivations,nextPurchase,nextRankPurchase,nextLiveRanks,attackPreviews);
        var economyConfig=new Economy(config,economy,newTraining,xpPolicies,newEconomyGates,newSourceGates);
        var content=new Content(mutations,timed,rites,offerings,completions,nextCriterionGrants,nextPresentation,
            nextGenerated,nextHuds,nextFalls,nextObserved,expirationTargets(next,systems),
            io.github.heatwaveqc.tyr.progression.core.RankFeedback.index(config));
        return new Snapshot(next,compilation.finish(),null,access,economyConfig,content,new Catalogs(externalOffers,resourceCatalog));
    }
}
