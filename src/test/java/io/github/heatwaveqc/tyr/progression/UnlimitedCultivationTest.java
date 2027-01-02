package io.github.heatwaveqc.tyr.progression;

import com.google.gson.*;
import io.github.heatwaveqc.tyr.progression.core.ChannelEngine;
import io.github.heatwaveqc.tyr.progression.core.ExperienceEconomy;
import io.github.heatwaveqc.tyr.progression.data.*;
import io.github.heatwaveqc.tyr.progression.model.XpChannel;
import io.github.heatwaveqc.tyr.progression.state.Ledger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** Exercise the fully assembled graph, including the same harvest, achievement and payment projections as reload. */
class UnlimitedCultivationTest {
    static final String MONK="tyr_progression:monk", ROOT="tyr_progression:unlimited/";
    @TempDir Path directory;

    @Test void uphillTrialsRetainClassicAndRequireActualNewTerrain() throws Exception {
        var raw=read("paths/monk.json");
        var config=JsonParser.parseString(Files.readString(TestFiles.processed(
                "config/tyr_progression/cultivation/realms.json"))).getAsJsonObject();
        raw.getAsJsonArray("harvest_generation").addAll(config.getAsJsonArray("harvest_generation"));
        var survey=new HashMap<>(ClassicMonkCandidateTest.vanillaSurvey());
        String netherite="minecraft:netherite_pickaxe",dark="projecte:dm_pick",red="projecte:rm_pick";
        String darkBlock="projecte:dark_matter_block",redBlock="projecte:red_matter_block";
        survey.put(netherite,Set.of("minecraft:obsidian","test:ore","test:machine","test:unbreakable"));
        survey.put("test:other",Set.of("test:machine","test:unbreakable"));
        java.util.function.Supplier<HarvestGeneration.Result> compile=()->HarvestGeneration.expand(MONK,raw,
            (i,b)->i.startsWith("#tyr_progression:")?ClassicMonkCandidateTest.vanillaSurvey():switch(b){
                case "#projecte:needs_dark_matter_tool" -> Map.of(dark,Set.of(darkBlock));
                case "#projecte:needs_red_matter_tool" -> Map.of(red,Set.of(redBlock));
                default -> survey;
            },b->!b.equals("test:machine")&&!b.equals("test:unbreakable"));
        var absent=compile.get();
        assertEquals(5,absent.trials().size());
        assertEquals(Set.of("test:ore"),absent.trials().get(netherite));
        survey.put(dark,Set.of("test:ore",darkBlock));
        assertEquals(absent.trials(),compile.get().trials());
        survey.put(red,Set.of("test:ore",darkBlock,redBlock));
        var trials=compile.get();
        assertEquals(7,trials.trials().size());
        assertEquals(Set.of(darkBlock),trials.trials().get(dark));
        assertEquals(Set.of(redBlock),trials.trials().get(red));
        String family="tyr_progression:unlimited_pickaxes";
        var milestone=trials.path().getAsJsonArray("milestones").asList().stream().map(JsonElement::getAsJsonObject)
                .filter(m->HarvestGeneration.receipt(MONK,family,netherite).equals(m.get("id").getAsString()))
                .findFirst().orElseThrow();
        assertTrue(milestone.getAsJsonArray("after").contains(new JsonPrimitive("tyr_progression:classic/unlimited_unlocked")));
        assertEquals(5,milestone.getAsJsonArray("criteria").get(0).getAsJsonObject().get("count").getAsInt());
    }


    private static JsonObject read(String file) throws Exception {
        return JsonParser.parseString(Files.readString(TestFiles.processed("data/tyr_progression/tyr_progression/"+file))).getAsJsonObject();
    }

    private JsonObject assembled(Function<String,String> mods) throws Exception {
        return assembled(mods,id->0);
    }

    private JsonObject assembled(Function<String,String> mods,java.util.function.ToIntFunction<String> caps) throws Exception {
        var raw=read("paths/monk.json");
        var modules=new JsonArray();
        try (var input = Files.newBufferedReader(TestFiles.processed("config/tyr_progression/paths/monk.toml"))) {
            var config = new com.electronwill.nightconfig.toml.TomlParser().parse(input);
            config.<List<String>>get("cultivation").forEach(modules::add);
        }
        Cultivation.assemble(raw,modules,directory,mods,caps,MonkAssimilationTest::wearables);
        return HarvestGeneration.expand(MONK,raw,(i,b)->ClassicMonkCandidateTest.vanillaSurvey()).path();
    }

    static String installed(String mod){
        return switch(mod){
            case "theurgy" -> "1.79.0";
            case "aquamirae" -> "7.2.13";
            case "apotheosis" -> "8.9.0";
            case "apothic_enchanting" -> "1.6.4";
            case "rootsclassic" -> "1.21.1-1.5.10";
            case "witchery" -> "0.5.42";
            case "forbidden_arcanus" -> "2.6.1";
            case "eidolon_repraised" -> "0.5.0.8";
            case "botania" -> "3.0.1";
            case "extrabotany" -> "1.0.4";
            case "astralsorcery" -> "2.0.3";
            case "neovitae" -> "1.1.55";
            case "ars_nouveau" -> "5.14.0";
            case "psi" -> "1.21.1-110";
            case "psitweaks" -> "1.21.1-0.10.10-hotfix";
            case "hexcasting" -> "0.11.1-19+neoforge.1.21.1";
            case "occultism" -> "1.227.0";
            case "thaumaturge" -> "1.1.1";
            case "malum","lodestone" -> "1.8.2";
            case "gaze" -> "1.1.7.1";
            case "evilcraft" -> "1.2.103";
            case "embers" -> "1.21.1-1.5.9";
            case "pastel" -> "1.1.5.5";
            case "mahoutsukai" -> "1.21.1-v1.36.31";
            default -> "1";
        };
    }

    @Test void soulLootingIsThreeIndependentBookLevelsAndDirectUnarmoredFists() throws Exception {
        var path=TestPaths.read(MONK,assembled(UnlimitedCultivationTest::installed));
        var skill=path.skill(ROOT+"soul_looting");
        assertEquals(3,skill.maxRank());
        var fx=skill.effects().getFirst();
        assertTrue(fx.emptyHand()&&fx.unarmored());
        assertEquals("soul_looting",fx.type());
        for(int i=1;i<=3;i++){
            String id=skill.id()+"_"+i;
            var deed=path.milestones().stream().filter(d->d.id().equals(id)).findFirst().orElseThrow();
            assertEquals(new io.github.heatwaveqc.tyr.progression.model.Definition.Criterion(
                "offer_book","forbidden_arcanus:soul_looting",i),deed.criteria().getFirst());
        }
    }

    @Test void allTenRodsUseTheSharedGuardedSenseAndNativeAcquisition() throws Exception {
        var raw=assembled(UnlimitedCultivationTest::installed);
        var path=TestPaths.read(MONK,raw);
        var rods=new HashSet<String>();
        for(var skill:path.skills())for(var fx:skill.effects()){
            if(!fx.params().containsKey("rod"))continue;
            String rod=fx.params().get("rod");
            assertTrue(rods.add(rod));
            assertEquals("ore_sense",fx.type());
            assertTrue(fx.emptyHand()&&fx.unarmored());
            assertEquals(12,fx.amountPerRank());
            assertTrue(io.github.heatwaveqc.tyr.progression.foundation.DivinationPolicy.valid(rod));
            var deed=path.milestones().stream().filter(d->d.id().equals(skill.id()+"_1")).findFirst().orElseThrow();
            assertEquals("offer_item",deed.criteria().getFirst().event());
            assertEquals(rod,deed.criteria().getFirst().selector());
        }
        assertEquals(10,rods.size());
        for(String id:List.of("tag:iron","minecraft:budding_amethyst","#c:ores/iron")){
            var stored=io.github.heatwaveqc.tyr.progression.foundation.DivinationPolicy.encode(id);
            assertEquals(id,io.github.heatwaveqc.tyr.progression.foundation.DivinationPolicy.decode(stored));
        }
    }

    @Test void witchArmorFollowsCompleteKinshipAndOnlyEnhancesNativeMagic() throws Exception {
        var path=TestPaths.read(MONK,assembled(UnlimitedCultivationTest::installed));
        var first=path.milestones().stream().filter(d->d.id().equals(ROOT+"witch_armor_1")).findFirst().orElseThrow();
        assertEquals(List.of(ROOT+"witch_kinship_3"),first.after());
        var skill=path.skill(ROOT+"witch_armor");
        assertEquals(5,skill.maxRank());
        for(var fx:skill.effects()){
            assertEquals("minecraft:magic",fx.damageTag());
            assertTrue(fx.unarmored());
        }
        assertEquals(.4,skill.effects().get(0).amountPerRank()*5,1e-8);
        assertEquals(.2,skill.effects().get(1).amountPerRank()*5,1e-8);
        var healing=io.github.heatwaveqc.tyr.progression.foundation.ReactivePolicy.Heal.decode(skill.effects().get(2),false);
        assertEquals(12,healing.healing(5,80,100),1e-8);
        assertThrows(IllegalArgumentException.class,()->io.github.heatwaveqc.tyr.progression.foundation.ReactivePolicy.Heal.decode(skill.effects().get(2),true));
    }

    @Test void fiveAdditionalTechniquesUseLoadedCapsAndIndependentSwitches() throws Exception {
        var levels=Map.of("natures_blessing",3,"tempting",1,"growth_serum",1,"icy_thorns",3,"rebounding",3);
        String prefix="apothic_enchanting:";
        java.util.function.ToIntFunction<String> caps=id -> levels.getOrDefault(id.substring(id.indexOf(':')+1),0);
        var raw=assembled(UnlimitedCultivationTest::installed,caps);
        var path=TestPaths.read(MONK,raw);
        var unsupported=TestPaths.read(MONK,assembled(mod->mod.equals("apothic_enchanting")?"other":installed(mod),caps));
        var switches=Set.of("tempting","icy_thorns","rebounding");
        for (var entry : levels.entrySet()) {
            String name=entry.getKey(),id=ROOT+name;
            var skill=path.skill(id);
            assertEquals(entry.getValue().intValue(),skill.maxRank());
            assertEquals(0,skill.baseCost());
            assertNull(unsupported.skill(id));
            assertEquals(prefix+name,skill.effects().getFirst().selector());
            assertTrue(skill.effects().getFirst().unarmored() && skill.effects().getFirst().emptyHand());
            var node=raw.getAsJsonArray("skills").asList().stream().map(e->e.getAsJsonObject())
                    .filter(e->e.get("id").getAsString().equals(id)).findFirst().orElseThrow();
            assertEquals(switches.contains(name),node.has("activation"));
            if (switches.contains(name)) {
                var activation=ActivationSpec.read(node);
                assertEquals("toggle",activation.mode());
                assertFalse(activation.defaultOn());
            }
            for (int rank=1;rank<=skill.maxRank();rank++) {
                String receipt=id+"_"+rank;
                var deed=path.milestones().stream().filter(d->d.id().equals(receipt)).findFirst().orElseThrow();
                var offer=deed.criteria().getFirst();
                assertEquals("offer_book",offer.event());
                assertEquals(prefix+name,offer.selector());
                assertEquals(rank,offer.count());
            }
        }
        for(String excluded:List.of("chromatic_aberration","worker_exploitation","berserkers_fury"))
            assertNull(path.skill(ROOT+excluded));
    }

    @Test void lootTechniquesUseTheirOwnProvidersAndEffectiveNativeBooks() throws Exception {
        var versions=Map.of("apothic_spawners","1.4.0","reliquary","2.0.87.1606");
        for (String provider : versions.keySet()) {
            boolean capture=provider.equals("apothic_spawners");
            String name=capture ? "capturing" : "severing";
            String target=provider+":"+name;
            Function<String,String> mods=mod->switch(mod){
                case "apothic_enchanting" -> null;
                case "apothic_spawners","reliquary" -> mod.equals(provider)?versions.get(mod):"unsupported";
                default -> installed(mod);
            };
            for(int cap : new int[]{0,1,capture?3:5}){
                var raw=assembled(mods,id->id.equals(target)?cap:0);
                var tree=TestPaths.read(MONK,raw);
                assertNull(tree.skill(ROOT+(capture?"severing":"capturing")));
                assertNull(tree.skill(ROOT+"scavenger"));
                var skill=tree.skill(ROOT+name);
                if (cap==0) { assertNull(skill); continue; }
                assertEquals(cap,skill.maxRank());
                assertEquals(0,skill.baseCost());
                var effect=skill.effects().getFirst();
                assertEquals(target,effect.selector());
                assertTrue(effect.emptyHand() && effect.unarmored());
                String previous="tyr_progression:classic/unlimited_unlocked";
                for(int level=1;level<=cap;level++){
                    String key=ROOT+name+"_"+level;
                    var deed=tree.milestones().stream().filter(d->d.id().equals(key)).findFirst().orElseThrow();
                    assertTrue(deed.strictOrder());
                    assertEquals(List.of(previous),deed.after());
                    var offer=deed.criteria().getFirst();
                    assertEquals("offer_book",offer.event());
                    assertEquals(target,offer.selector());
                    assertEquals(level,offer.count());
                    previous=key;
                }
            }
        }
    }

    @Test void depthsRequiresNativeProviderSeparateDeedsAndFlowingWater() throws Exception {
        var tree=assembled(UnlimitedCultivationTest::installed);
        var path=TestPaths.read(MONK,tree);
        var disabled=TestPaths.read(MONK,assembled(mod->mod.equals("aquamirae")?"7.2.7":installed(mod)));
        int[] water={1,5,10,15,20};
        for(String name:List.of("depths_fury","depths_resilience")){
            assertNull(disabled.skill(ROOT+name));
            var skill=path.skill(ROOT+name);
            assertEquals(5,skill.maxRank());
            assertEquals(0,skill.baseCost());
            assertEquals(List.of(ROOT+"flowing_water"),skill.requiresSkills());
            var effect=skill.effects().getFirst();
            assertEquals("aquamirae:"+name,effect.attribute());
            assertEquals("add_multiplied_base",effect.operation());
            assertEquals(.5,effect.amountPerRank()*skill.maxRank(),1e-8);
            var raw=tree.getAsJsonArray("skills").asList().stream().map(JsonElement::getAsJsonObject)
                .filter(s->s.get("id").getAsString().equals(skill.id())).findFirst().orElseThrow();
            var toggle=ActivationSpec.read(raw);
            assertEquals("toggle",toggle.mode());
            assertFalse(toggle.defaultOn());
            for(int rank=1;rank<=5;rank++){
                String id=ROOT+name+"_"+rank;
                var deed=path.milestones().stream().filter(d->d.id().equals(id)).findFirst().orElseThrow();
                assertTrue(deed.strictOrder());
                assertEquals(List.of(rank==1?"tyr_progression:classic/unlimited_unlocked":ROOT+name+"_"+(rank-1),
                    ROOT+"practice/flowing_water/"+water[rank-1]),deed.after());
                var criterion=deed.criteria().getFirst();
                assertEquals(name.endsWith("fury")?"unarmed_kill":"external",criterion.event());
                assertEquals(name.endsWith("fury")?"#aquamirae:affected_by_depths_fury":"tyr_progression:practice/depths_survival",criterion.selector());
            }
        }
    }

    @Test void reapingPalmsApplyToLivestockWithoutAwardingHostilePractice() throws Exception {
        var path=TestPaths.read(MONK,assembled(UnlimitedCultivationTest::installed));
        var classic=path.skill("tyr_progression:classic/reaping_palm").effects().getFirst();
        var greater=path.skill(ROOT+"greater_reaping_palm").effects().getFirst();
        for(var fx:List.of(classic,greater)){
            assertEquals("virtual_looting",fx.type());
            assertTrue(fx.emptyHand() && fx.unarmored());
            assertEquals("minecraft:player_attack",fx.damageTag());
            assertEquals("true",fx.params().get("direct_melee"));
            assertEquals("true",fx.params().get("unarmed_spell"));
            assertEquals("*",fx.selector());
        }
        assertEquals("3",classic.params().get("max_total"));
        assertEquals("10",greater.params().get("max_total"));
        var training=path.milestones().stream().filter(m->m.id().startsWith(ROOT+"practice/greater_reaping_palm/")
            ||m.id().startsWith("tyr_progression:classic/reap_")).toList();
        assertEquals(10,training.size());
        for(String id:List.of("minecraft:cow","minecraft:zombie","unknown:monster")){
            var kill=new io.github.heatwaveqc.tyr.progression.core.Signal("unarmed_kill",id,
                id.equals("minecraft:zombie")?Set.of("tyr_progression:monk_training_hostiles"):Set.of());
            assertEquals(id.equals("minecraft:zombie"),training.stream().flatMap(m->m.criteria().stream())
                .anyMatch(c->kill.matchesCriterion(MONK,c.event(),c.selector())));
            for(var ranks:List.of(new int[]{0,0,0},new int[]{1,0,1},new int[]{3,0,3},new int[]{3,7,10})){
                double levels=(kill.matches("unarmed_kill",classic.selector())?classic.amountPerRank()*ranks[0]:0)
                    +(kill.matches("unarmed_kill",greater.selector())?greater.amountPerRank()*ranks[1]:0);
                assertEquals(ranks[2],io.github.heatwaveqc.tyr.progression.foundation.UtilityMath.virtualLevel(
                    levels,Integer.parseInt((ranks[1]>0?greater:classic).params().get("max_total"))),id);
            }
        }
    }

    @Test void assembledDiscountsUseThePersonalQuoteOnceAndPreserveRankUnits() throws Exception {
        var full=TestPaths.read(MONK,assembled(UnlimitedCultivationTest::installed));
        var classic=full.skill("tyr_progression:classic/inner_thrift");
        for(String target:List.of("ars_nouveau:spell","irons_spellbooks:spell","psi:cad_cast","botania:tool","rootsclassic:terra","hexcasting:media","mahoutsukai:scroll","embers:personal","pastel:ink","evilcraft:carried_blood","mahoutsukai:staff","primalmagick:wand","thaumaturge:focus","forbidden_arcanus:magic_wand")){
            var grants=classic.effects().stream().filter(e->e.selector().equals(target)).toList();
            assertEquals(1,grants.size(),target);
            var effect=grants.getFirst();
            assertTrue(effect.unarmored());
            for(int rank=1;rank<=5;rank++)assertEquals(.06*rank,effect.atRank(rank).amountPerRank()*rank,1e-9);
            double total=0;
            for(var skill:full.skills())if(skill.id().startsWith(ROOT))for(var fx:skill.effects())
                if(fx.type().equals("magic_cost_discount") && target.equals(fx.selector())){
                    assertTrue(fx.unarmored());
                    total+=fx.amountPerRank()*skill.maxRank();
                }
            assertEquals(target.equals("botania:tool")?.32:.48,total,1e-9,target);
        }
        var staff=full.skill(ROOT+"arcane_charges");
        for (var entry:Map.of("magic_cast_time_reduction",.18,"magic_potency",1.6).entrySet()) {
            var trained=staff.effects().stream().filter(fx->entry.getKey().equals(fx.type()) &&
                "malum:staff".equals(fx.selector())).toList();
            assertEquals(1,trained.size());
            assertEquals(entry.getValue(),trained.getFirst().amountPerRank()*staff.maxRank(),1e-9);
        }
        var psi=full.skill(ROOT+"psi_recovery");
        var power=psi.effects().stream().filter(e->"psitweaks:spell_damage_factor".equals(e.attribute())).toList();
        assertEquals(1,power.size());
        assertEquals(1.6,power.getFirst().amountPerRank()*psi.maxRank(),1e-9);
        var bare=TestPaths.read(MONK,assembled(mod->mod.equals("psitweaks")?null:installed(mod)));
        assertTrue(bare.skill(ROOT+"psi_recovery").effects().stream().noneMatch(e->e.attribute().startsWith("psitweaks:")));
    }

    @Test void prismsUseSharedMiningAndProtectedItemOnlyPickup() throws Exception {
        var path=TestPaths.read(MONK,assembled(UnlimitedCultivationTest::installed));
        var plane=path.skill(ROOT+"terrastomp_prism").effects().getFirst();
        assertEquals("radial_mining",plane.type());
        assertEquals("true",plane.params().get("same_block_only"));
        assertTrue(plane.emptyHand() && plane.unarmored());
        var pickup=io.github.heatwaveqc.tyr.progression.foundation.AreaPolicy.Magnet.decode(
            path.skill(ROOT+"ferrognetic_mixture").effects().getFirst());
        assertEquals(2.5,pickup.radius(1));
        assertEquals(1.5,pickup.verticalPadding());
        assertTrue(pickup.directPickup());
        assertFalse(pickup.moveXp());
        var stale=assembled(id->id.equals("forbidden_arcanus")?"2.6.0":installed(id));
        for(var row:stale.getAsJsonArray("skills"))
            assertFalse(Set.of(ROOT+"smelter_prism",ROOT+"terrastomp_prism",ROOT+"sea_prism",ROOT+"ferrognetic_mixture")
                .contains(row.getAsJsonObject().get("id").getAsString()));
    }

    @Test void eidolonToolsAreIndependentDirectFistPowers() throws Exception {
        var path=TestPaths.read(MONK,assembled(UnlimitedCultivationTest::installed));
        for (String id:List.of("athame","cleaving_axe","deathbringer")) {
            var fx=path.skill(ROOT+"eidolon_"+id).effects().getFirst();
            assertTrue(fx.emptyHand() && fx.unarmored());
            assertEquals("monk/eidolon_"+id,fx.params().get("power"));
        }
    }

    @Test void eidolonConsumesOneExactSlotPerAccessoryAndSharesTheThreeTargetingModes() throws Exception {
        var raw=assembled(UnlimitedCultivationTest::installed);
        var slots=new HashMap<String,String>();
        for(var row:raw.getAsJsonArray("milestones")){
            var criterion=row.getAsJsonObject().getAsJsonArray("criteria").get(0).getAsJsonObject();
            if (criterion.has("sacrifice_purchased_slot") && criterion.get("target").getAsString().startsWith("eidolon_repraised:"))
                assertNull(slots.put(criterion.get("target").getAsString(),criterion.get("sacrifice_purchased_slot").getAsString()));
        }
        assertEquals(11,slots.size());
        assertEquals("charm",slots.get("eidolon_repraised:prestigious_palm"));
        assertEquals("necklace",slots.get("eidolon_repraised:sanguine_amulet"));
        assertEquals("ring",slots.get("eidolon_repraised:angels_sight"));
        int modes=0;
        for(var row:raw.getAsJsonArray("skills")){
            var skill=row.getAsJsonObject();
            if(!skill.get("id").getAsString().startsWith(ROOT+"eidolon_curio_angels_sight"))continue;
            assertEquals(ROOT+"eidolon_curio_angels_sight_1",skill.getAsJsonArray("auto_achievements").get(0).getAsString());
            assertEquals("tyr_progression:angels_sight",skill.getAsJsonObject("activation").get("exclusive_group").getAsString());
            modes++;
        }
        assertEquals(3,modes);
        var absent=assembled(id -> id.equals("curios") ? null : installed(id));
        for(var row:absent.getAsJsonArray("skills"))
            assertFalse(row.getAsJsonObject().get("id").getAsString().startsWith(ROOT+"eidolon_curio_"));
    }

    @Test void witcheryDevicesRequireFiveSeparateSlotSacrificesAndExactProvider() throws Exception {
        var full=assembled(UnlimitedCultivationTest::installed);
        var receipts=new HashMap<String,String>();
        for (var entry:full.getAsJsonArray("milestones")) {
            var deed=entry.getAsJsonObject();
            String id=deed.get("id").getAsString();
            if (!id.startsWith(ROOT+"witchery_")) continue;
            var price=deed.getAsJsonArray("criteria").get(0).getAsJsonObject();
            receipts.put(id,price.get("target").getAsString()+"/"+price.get("sacrifice_purchased_slot").getAsString());
        }
        assertEquals(Map.of(ROOT+"witchery_bark_1","witchery:bark_belt/belt",
            ROOT+"witchery_gulg_1","witchery:gulgs_gurdle/belt",
            ROOT+"witchery_hag_miner_1","witchery:hags_ring/ring",
            ROOT+"witchery_hag_lumber_1","witchery:hags_ring/ring",
            ROOT+"witchery_hag_reach_1","witchery:hags_ring/ring"),receipts);
        for (String missing:List.of("curios","witchery")) {
            var absent=assembled(mod->mod.equals(missing)?null:installed(mod));
            for (var row:absent.getAsJsonArray("skills"))
                assertFalse(row.getAsJsonObject().get("id").getAsString().startsWith(ROOT+"witchery_"));
        }
    }

    @Test void witcheryFocusOffersRequireIndependentNativeTools() throws Exception {
        var full=assembled(UnlimitedCultivationTest::installed);
        var absent=assembled(mod->mod.equals("witchery")?"0.5.41":installed(mod));
        for(String id:List.of("witches_hand","mystic_branch")){
            var skill=full.getAsJsonArray("skills").asList().stream().map(JsonElement::getAsJsonObject)
                .filter(row->row.get("id").getAsString().equals(ROOT+id)).findFirst().orElseThrow();
            assertEquals(ROOT+id+"_1",skill.getAsJsonArray("auto_achievements").get(0).getAsString());
            assertEquals("tyr_progression:intrinsic_focus",skill.getAsJsonObject("activation").get("exclusive_group").getAsString());
            for (var row:absent.getAsJsonArray("skills"))
                assertNotEquals(ROOT+id,row.getAsJsonObject().get("id").getAsString());
        }
    }

    @Test void rootsFocusSharesTheFirstStaffAndRequiresThePinnedProvider() throws Exception {
        var raw=assembled(UnlimitedCultivationTest::installed);
        var skill=java.util.stream.StreamSupport.stream(raw.getAsJsonArray("skills").spliterator(),false)
            .map(row->row.getAsJsonObject()).filter(row->row.get("id").getAsString().equals(ROOT+"roots_focus"))
            .findFirst().orElseThrow();
        assertEquals(ROOT+"terra_reservoir_1",skill.getAsJsonArray("auto_achievements").get(0).getAsString());
        assertEquals("tyr_progression:intrinsic_focus",skill.getAsJsonObject("activation").get("exclusive_group").getAsString());
        var unsupported=assembled(id -> id.equals("rootsclassic") ? "1.21.1-1.5.9" : installed(id));
        for (var row:unsupported.getAsJsonArray("skills"))
            assertNotEquals(ROOT+"roots_focus",row.getAsJsonObject().get("id").getAsString());
    }

    @Test void psiFocusSharesTheCadAndGatesBothSetsOnTheirFourthPiece() throws Exception {
        var raw=assembled(UnlimitedCultivationTest::installed);
        var skills=new HashMap<String,JsonObject>();
        raw.getAsJsonArray("skills").forEach(entry -> {
            var row=entry.getAsJsonObject();
            skills.put(row.get("id").getAsString(),row);
        });
        var focus=skills.get(ROOT+"psi_focus");
        assertEquals(ROOT+"psi_reservoir_1",focus.getAsJsonArray("auto_achievements").get(0).getAsString());
        assertEquals("tyr_progression:intrinsic_focus",focus.getAsJsonObject("activation").get("exclusive_group").getAsString());
        for (String id:List.of("psi_exosuit","psi_moval")) {
            var grants=skills.get(ROOT+id).getAsJsonArray("auto_achievements");
            assertEquals(1,grants.size());
            assertEquals(ROOT+id+"_4",grants.get(0).getAsString());
        }
        var unsupported=assembled(id -> id.equals("psi") ? "1.21.1-109" : installed(id));
        for (var row:unsupported.getAsJsonArray("skills")) {
            String id=row.getAsJsonObject().get("id").getAsString();
            assertFalse(Set.of(ROOT+"psi_focus",ROOT+"psi_exosuit",ROOT+"psi_moval",ROOT+"psi_augmentation").contains(id));
        }
    }

    @Test void psiToolsUseOneDeedAndDevicesConsumeOnePurchasedSlotEach() throws Exception {
        var raw=assembled(UnlimitedCultivationTest::installed);
        var deeds=new HashMap<String,JsonObject>();
        var skills=new HashMap<String,JsonObject>();
        for (var entry:raw.getAsJsonArray("milestones")) {
            var deed=entry.getAsJsonObject();
            deeds.put(deed.get("id").getAsString(),deed);
        }
        for (var entry:raw.getAsJsonArray("skills")) {
            var skill=entry.getAsJsonObject();
            skills.put(skill.get("id").getAsString(),skill);
        }
        for (String tool:List.of("sword","pickaxe","axe","shovel")) {
            var skill=skills.get(ROOT+"psi_tool_"+tool);
            assertEquals(1,skill.getAsJsonArray("auto_achievements").size());
            var deed=deeds.get(skill.getAsJsonArray("auto_achievements").get(0).getAsString());
            var price=deed.getAsJsonArray("criteria").get(0).getAsJsonObject();
            assertEquals("psi:psimetal_"+tool,price.get("target").getAsString());
            assertFalse(price.has("sacrifice_purchased_slot"));
        }
        var devices=List.of("auto_caster_tick","auto_caster_custom_tick","third_eye_device",
            "interference_range_extender","sorcery_booster");
        for (String device:devices) {
            var skill=skills.get(ROOT+"psi_"+device);
            assertEquals(1,skill.getAsJsonArray("auto_achievements").size());
            var deed=deeds.get(skill.getAsJsonArray("auto_achievements").get(0).getAsString());
            var price=deed.getAsJsonArray("criteria").get(0).getAsJsonObject();
            assertEquals("psitweaks:"+device,price.get("target").getAsString());
            assertEquals("curio",price.get("sacrifice_purchased_slot").getAsString());
            var exclusion=skill.getAsJsonArray("effects").get(1).getAsJsonObject();
            assertEquals("equipment_exclusion",exclusion.get("type").getAsString());
            assertEquals(price.get("target"),exclusion.get("target"));
        }
        for (String missing:List.of("psi","curios","psitweaks")) {
            var reduced=assembled(id -> id.equals(missing) ? null : installed(id));
            for (var entry:reduced.getAsJsonArray("skills")) {
                String id=entry.getAsJsonObject().get("id").getAsString();
                assertFalse(devices.stream().anyMatch(device -> id.equals(ROOT+"psi_"+device)));
            }
        }
    }

    @Test void botanicalsSharePaidArmorMilestonesAndRequireSupportedBase() throws Exception {
        var raw=assembled(UnlimitedCultivationTest::installed);
        var modes=new HashMap<String,JsonObject>();
        for (var entry:raw.getAsJsonArray("skills")) {
            var row=entry.getAsJsonObject();
            String id=row.get("id").getAsString();
            if (!id.startsWith(ROOT+"botanical_") || !row.has("activation")) continue;
            if(id.equals(ROOT+"botanical_fruit")){
                assertEquals("toggle",ActivationSpec.read(row).mode());
                assertTrue(ActivationSpec.read(row).exclusiveGroup().isEmpty());
                continue;
            }
            assertEquals("tyr_progression:botanical_armor",row.getAsJsonObject("activation").get("exclusive_group").getAsString());
            modes.put(id,row);
        }
        assertEquals(11,modes.size());
        assertEquals(ROOT+"terrasteel_weave_4",modes.get(ROOT+"botanical_terrasteel").getAsJsonArray("auto_achievements").get(0).getAsString());
        assertEquals(ROOT+"manaweave_4",modes.get(ROOT+"botanical_manaweave").getAsJsonArray("auto_achievements").get(0).getAsString());
        var unsupported=assembled(id -> id.equals("botania") ? "3.0.0" : installed(id));
        for (var row:unsupported.getAsJsonArray("skills"))
            assertFalse(row.getAsJsonObject().get("id").getAsString().startsWith(ROOT+"botanical_"));
    }

    @Test void astralKeepsSightAndSeparatesTheFiveBindingsFromSingleSacrifices() throws Exception {
        var raw=assembled(UnlimitedCultivationTest::installed);
        var ranks=new HashMap<String,Integer>();
        for (var entry:raw.getAsJsonArray("skills")) {
            var row=entry.getAsJsonObject();
            if (row.has("lane") && "Astral Sorcery".equals(row.get("lane").getAsString()))
                ranks.put(row.get("id").getAsString(),row.get("max_rank").getAsInt());
        }
        assertEquals(Map.of(ROOT+"iridescent_sight",1, ROOT+"lumen_capacity",5,
            ROOT+"celestial_strike",1, ROOT+"resplendent_prism",1),ranks);
    }

    @Test void sentientTrainingWaitsForSetAndLeavesOrbRankIdsAlone() throws Exception {
        var raw=assembled(UnlimitedCultivationTest::installed);
        var nodes=new HashMap<String,JsonObject>();
        for (var entry:raw.getAsJsonArray("skills")) {
            var row=entry.getAsJsonObject();
            if (row.get("id").getAsString().startsWith(ROOT+"vitae_"))
                nodes.put(row.get("id").getAsString(),row);
        }
        assertEquals(6,nodes.get(ROOT+"vitae_thrift").getAsJsonArray("auto_achievements").size());
        assertEquals(ROOT+"vitae_vessel_4",nodes.get(ROOT+"vitae_vessel").getAsJsonArray("auto_achievements").get(0).getAsString());
        for (var tome:io.github.heatwaveqc.tyr.progression.foundation.SentientLoadout.TOMES) {
            var node=nodes.get(ROOT+"vitae_"+tome);
            assertEquals("toggle",node.getAsJsonObject("activation").get("mode").getAsString());
        }
        var unsupported=assembled(id -> id.equals("neovitae") ? "1.1.54" : installed(id));
        for (var entry:unsupported.getAsJsonArray("skills")) {
            var id=entry.getAsJsonObject().get("id").getAsString();
            if (id.startsWith(ROOT+"vitae_")) assertEquals(ROOT+"vitae_thrift",id);
        }
    }

    @Test void allChallengesAreBoundAndReachableWithoutSpending() throws Exception {
        var raw=assembled(UnlimitedCultivationTest::installed);
        var systems=ChannelConfig.definitions(Map.of(),1.02);
        var path=PathJson.read(MONK,ChannelConfig.treeInput(raw,systems));
        ChallengeHudSpec.parse(raw,path);
        ObservedTrialSpec.parse(raw,path);
        PresentationSpec.parse(raw);
        AdvancementCriterionGrant.read(raw);
        Eligibility.parse(raw.getAsJsonObject("mastery_completion").get("when"));
        for (var milestone : raw.getAsJsonArray("milestones"))
            Eligibility.parse(milestone.getAsJsonObject().get("eligibility"));
        for(var skill:raw.getAsJsonArray("skills")){
            Eligibility.parse(skill.getAsJsonObject().get("eligibility"));
            if (skill.getAsJsonObject().has("effects"))
                for (var effect : skill.getAsJsonObject().getAsJsonArray("effects"))
                    Eligibility.parse(effect.getAsJsonObject().get("when"));
            PresentationSpec.parse(skill.getAsJsonObject());
            ActivationSpec.read(skill.getAsJsonObject());
        }
        var config=ChannelConfig.bind(systems,Map.of(MONK,path),Map.of(MONK,raw));
        var economy=ExperienceEconomyConfig.read(read("economy.json"));
        var start=ChannelEngine.join(Ledger.empty(),path,systems.get(XpChannel.MXP),economy);
        var all=start.get(MONK);
        for(var deed:path.milestones())all=all.complete(deed.id());
        // Dragon ascension requires all Classic ranks. No Unlimited deed should increase that count.
        assertEquals(0,ChannelEngine.investedRanks(start,MONK,config));
        assertEquals(125,ChannelEngine.investedRanks(start.with(MONK,all),MONK,config));
        var full=ChannelEngine.view(start.with(MONK,all),path,config,economy);
        var empty=ChannelEngine.view(start,path,config,economy);
        int skills=0,levels=0;
        for(var skill:path.skills()){
            if(!skill.id().startsWith(ROOT))continue;
            skills++;
            levels+=skill.maxRank();
            assertEquals(0,skill.baseCost(),skill.id());
            assertEquals(0,empty.skillRank(skill.id()),skill.id());
            assertEquals(skill.maxRank(),full.skillRank(skill.id()),skill.id());
            assertTrue(config.achievements().containsKey(new ChannelConfig.SkillKey(MONK,skill.id())));
            assertSame(start,ChannelEngine.buy(start,path,config,skill.id(),economy));
            assertSame(start,ChannelEngine.buy(start,path,config,skill.id(),XpChannel.MXP,economy));
        }
        assertTrue(skills>100 && levels>710);
        assertEquals(5,full.skillRank(ROOT+"boon_of_the_earth"));
        assertEquals(1,full.skillRank(ROOT+"stable_footing"));
        assertEquals(3,full.skillRank(ROOT+"knowledge_of_the_ages"));
        assertEquals(3,full.skillRank(ROOT+"scavenger"));
        assertTrue(start.economy().paidRanks().isEmpty());
        var old=new ExperienceEconomy.PaidRank(MONK,ROOT+"adamantine_palm",XpChannel.MXP,1);
        var state=new ExperienceEconomy.Ledger(Map.of(),List.of(old,old),Set.of(),Set.of(),Set.of());
        var legacy=start.withEconomy(state,economy);
        var view=ChannelEngine.view(legacy,path,config,economy);
        assertEquals(2,view.skillRank(old.skill()));
        assertTrue(view.completed(ROOT+"practice/adamantine_palm/2"));
        assertFalse(view.completed(ROOT+"practice/adamantine_palm/3"));
        var saved=ChannelEngine.ownership(legacy,path,view,config);
        assertEquals(start.get(MONK).milestones(),saved.get(MONK).milestones());
        assertEquals(state.paidRanks(),saved.economy().paidRanks());
        assertEquals(2,ChannelEngine.view(saved,path,config,economy).skillRank(old.skill()));
    }

    @Test void absentProvidersCannotLeaveOrphanedSkillsOrAdvancedChallenges() throws Exception {
        var solo=assembled(mod->null);
        var classic=TestPaths.read(MONK,solo);
        assertNull(classic.skill(ROOT+"adamantine_palm"));
        assertFalse(solo.has("mastery_completion"));
        assertTrue(classic.milestones().stream().noneMatch(m->m.id().startsWith(ROOT)));
        ChallengeHudSpec.parse(solo,classic);
        ObservedTrialSpec.parse(solo,classic);
        var minimal=TestPaths.read(MONK,assembled(mod->mod.equals("apotheosis")?"8.9.0":null));
        assertNotNull(minimal.skill(ROOT+"adamantine_palm"));
        assertNull(minimal.skill(ROOT+"boon_of_the_earth"));
        assertNull(minimal.skill(ROOT+"ars_reservoir"));
    }

    @Test void masteryCountsOnlyWholeDisciplinesAndHasASmallRosterFallback(){
        var small=new Cultivation.Mastery(List.of(List.of("A","B")));
        assertFalse(small.meets(List.of("A"),true));
        assertFalse(small.meets(List.of("A","B"),false));
        assertTrue(small.meets(List.of("A","B"),true));
        var many=new Cultivation.Mastery(List.of(List.of("A","B"),List.of("C"),List.of("D"),List.of("E"),List.of("F")));
        assertFalse(many.meets(List.of("A","C","D","E"),true));
        assertTrue(many.meets(List.of("C","D","E","F"),false));
    }

    @Test void allRunesConsumeTheirOwnItemAndPurchasedSlot() throws Exception {
        var path=TestPaths.read(MONK,assembled(UnlimitedCultivationTest::installed));
        var ids=new java.util.HashSet<String>();
        for (var skill:path.skills()) for (var fx:skill.effects()) {
            if (!"malum_accessory".equals(fx.params().get("power"))) continue;
            String item=fx.params().get("item");
            if (!item.contains(":rune_of_")) continue;
            assertTrue(ids.add(item));
            assertTrue(fx.unarmored());
            var deed=path.milestones().stream().filter(d->d.id().equals(skill.id()+"_1")).findFirst().orElseThrow();
            assertEquals(new io.github.heatwaveqc.tyr.progression.model.Definition.Criterion(
                "offer_item",item,1,"curio"),deed.criteria().getFirst());
        }
        assertEquals(24,ids.stream().filter(id->id.startsWith("malum:")).count());
        assertEquals(8,ids.stream().filter(id->id.startsWith("gaze:")).count());
        var missing=TestPaths.read(MONK,assembled(mod->mod.equals("lodestone")?null:installed(mod)));
        assertNull(missing.skill(ROOT+"malum/rune_of_culling"));
        assertNull(missing.skill(ROOT+"gaze/rune_of_ymir"));
    }

    @Test void personalToolChallengesRequireTheirOwnAuditedProvider() throws Exception {
        var full=TestPaths.read(MONK,assembled(UnlimitedCultivationTest::installed));
        var disabled=TestPaths.read(MONK,assembled(mod->switch(mod){
            case "embers","pastel","evilcraft" -> "unreviewed";
            default -> installed(mod);
        }));
        for (var entry:Map.of("ember_thrift","embers:cinder_staff","ember_mastery","embers:caster_orb",
            "ember_potency","embers:blazing_ray","ink_thrift","pastel:radiance_staff",
            "blood_thrift","evilcraft:necromancer_staff").entrySet()){
            String skill=ROOT+entry.getKey();
            assertNotNull(full.skill(skill));
            assertNull(disabled.skill(skill));
            var deed=full.milestones().stream().filter(row->row.id().equals(skill+"_1")).findFirst().orElseThrow();
            assertEquals(entry.getValue(),deed.criteria().getFirst().selector());
        }
    }

    @Test void mysticCodeSharesTheEarnedChallengeAndRespectsVersionAndFocus() throws Exception {
        String id=ROOT+"mahou/mystic_code";
        var full=assembled(UnlimitedCultivationTest::installed);
        var skill=full.getAsJsonArray("skills").asList().stream().map(JsonElement::getAsJsonObject)
            .filter(row->row.get("id").getAsString().equals(id)).findFirst().orElseThrow();
        assertEquals(ROOT+"mahou/scroll_mystic_eyes_1",skill.getAsJsonArray("auto_achievements").get(0).getAsString());
        assertEquals("tyr_progression:intrinsic_focus",skill.getAsJsonObject("activation").get("exclusive_group").getAsString());
        var effect=TestPaths.read(MONK,full).skill(id).effects().getFirst();
        assertEquals("monk/mahou/mystic_code",effect.params().get("power"));
        assertTrue(effect.emptyHand() && effect.unarmored());
        var wrong=assembled(mod->mod.equals("mahoutsukai")?"other":installed(mod));
        assertNull(TestPaths.read(MONK,wrong).skill(id));
    }

    @Test void mahouFocusConsumesExactlyTheScrollItCasts() throws Exception {
        var path=TestPaths.read(MONK,assembled(UnlimitedCultivationTest::installed));
        var scrolls=path.skills().stream().filter(s->s.id().startsWith(ROOT+"mahou/scroll_")).toList();
        assertEquals(12,scrolls.size());
        for (var skill:scrolls) {
            var deed=path.milestones().stream().filter(d->d.id().equals(skill.id()+"_1")).findFirst().orElseThrow();
            assertEquals("mahoutsukai:"+skill.id().substring((ROOT+"mahou/").length()),deed.criteria().getFirst().selector());
            var effect=skill.effects().getFirst();
            assertTrue(effect.emptyHand() && effect.unarmored());
            assertEquals("monk/"+skill.id().substring(ROOT.length()),effect.params().get("power"));
        }
    }

    /** Exercise all versions at once. An isolated provider test cannot catch
     * conflicting receipt keys, or menu size when every family is enabled. */
    @Test void installedProviderMatrixAndFullTreeTransport() throws Exception {
        var raw=assembled(mod->switch(mod) {
            case "irons_spellbooks" -> "1.21.1-3.16.4";
            case "goety" -> "3.2.3";
            case "primalmagick" -> "6.0.7";
            case "ars_conflux" -> "0.1.56";
            case "ars_elemental" -> "0.7.11.3";
            case "ars_elemancy" -> "1.18.3";
            case "ars_additions" -> "1.21.1-21.3.0";
            case "relics" -> "0.12.9";
            case "artifacts" -> "13.2.5";
            case "reliquified_artifacts" -> "1.0.9";
            case "reliquified_ars_nouveau" -> "0.8.2";
            default -> installed(mod);
        });
        // Reload validates the complete provider roster before any menu can be opened.
        var presentation=PresentationSpec.parse(raw);
        var pages=new DisciplinePages();
        var members=new LinkedHashMap<String,String>();
        for(var row:raw.getAsJsonArray("skills")){
            var skill=row.getAsJsonObject();
            var spec=PresentationSpec.parse(skill);
            var item=new JsonObject();
            item.addProperty("maximum",skill.has("max_rank")?skill.get("max_rank").getAsInt():1);
            item.addProperty("owned",0);
            pages.include(spec,item);
            members.put(skill.get("id").getAsString(),spec.page());
        }
        assertEquals("ars_nouveau",members.get(ROOT+"ars_gear/ars_elemental/fire_bangle"));
        assertEquals("ars_nouveau",members.get(ROOT+"ars_reservoir"));
        assertEquals("relics",members.get(ROOT+"gathering_aura"));
        assertEquals("",members.get(ROOT+"grand_master_of_flowers"));
        assertEquals("",members.get(ROOT+"flowing_water"));
        assertEquals("aquamirae",members.get(ROOT+"depths_fury"));
        var rules=Cultivation.Mastery.read(raw.getAsJsonArray("discipline_mastery"));
        var links=pages.project(rules,Set.of(),true);
        var destinations=new HashSet<String>();
        for(var entry:links){
            var link=entry.getAsJsonObject();
            String destination=link.get("destination").getAsString();
            assertTrue(destinations.add(destination));
            assertTrue(members.containsValue(destination));
            if(destination.equals("irons_spellbooks"))assertEquals(12,link.get("maximum").getAsInt());
            if(destination.equals("relics"))assertEquals(10,link.get("maximum").getAsInt());
        }
        members.values().removeIf(String::isEmpty);
        assertEquals(new HashSet<>(members.values()),destinations);
        assertTrue(presentation.laneOrder().containsAll(List.of("Ars Elemental","Goety Vestments","Artifacts & Relics")));
        var path=TestPaths.read(MONK,raw);
        var powers=path.skills().stream().filter(s->s.id().startsWith(RelicDiscipline.ROOT)).toList();
        assertEquals(74,powers.size());
        var receipts=powers.stream().map(s->s.id()+"_1").toList();
        var mastery=new Cultivation.Mastery(List.of(receipts));
        assertFalse(mastery.meets(receipts.subList(0,9),true));
        assertFalse(mastery.meets(Collections.nCopies(10,receipts.getFirst()),true));
        assertTrue(mastery.meets(receipts.subList(0,10),true));
        String json=raw.toString();
        byte[] encoded=io.github.heatwaveqc.tyr.progression.foundation.TreeSnapshot.encode(json);
        assertEquals(json,io.github.heatwaveqc.tyr.progression.foundation.TreeSnapshot.decode(encoded));

        var paired=Map.of(
            "reservoir_1","inner_reservoir", "wellspring_1","inner_wellspring",
            "thrift_1","inner_thrift", "potency_1","inner_potency", "quickening","arcane_attunement");
        var core=new TreeSet<String>();
        var checked=new HashSet<String>();
        for(var row:read("paths/core.json").getAsJsonArray("skills")){
            var skill=row.getAsJsonObject();
            String prefix="tyr_progression:tmm_magic_";
            String id=skill.get("id").getAsString();
            if(!id.startsWith(prefix))continue;
            String stat=id.substring(prefix.length());
            assertTrue(paired.containsKey(stat) && checked.add(stat),id);
            var expected=bindings(skill);
            for(String key:expected)assertTrue(core.add(key),key);
            var classic=path.skill("tyr_progression:classic/"+paired.get(stat));
            assertNotNull(classic,id);
            var actual=new TreeSet<String>();
            for(var fx:classic.effects()){
                String key=fx.type()+"/"+(fx.type().equals("attribute")?fx.attribute():fx.selector());
                assertTrue(fx.unarmored(),key);
                assertTrue(actual.add(key),key);
            }
            assertEquals(expected,actual,id);
            if(stat.equals("potency_1")){
                var scholar=read("skill_catalog/scholar.json").getAsJsonObject("abilities")
                    .getAsJsonObject("tyr_progression:scholar/comparative_magic");
                assertEquals(expected,bindings(scholar),"Comparative Magic");
            }
        }
        assertEquals(paired.keySet(),checked);
        var personalTools=Set.of("magic_cost_discount/embers:personal","magic_cost_discount/pastel:ink",
            "magic_cost_discount/evilcraft:carried_blood","magic_cost_discount/mahoutsukai:staff",
            "magic_cost_discount/primalmagick:wand","magic_potency/embers:personal",
            "magic_cast_time_reduction/embers:personal","magic_cooldown_reduction/embers:personal",
            "magic_potency/malum:staff","magic_cast_time_reduction/malum:staff");
        assertTrue(core.containsAll(personalTools));
        var unlimited=new TreeSet<String>();
        for(var skill:path.skills()) if(skill.id().startsWith(ROOT)) for(var fx:skill.effects()){
            String target=fx.type().equals("attribute")?fx.attribute():fx.selector();
            unlimited.add(fx.type()+"/"+target);
        }
        assertTrue(unlimited.containsAll(personalTools));
        // These general abilities do not have a separate Unlimited improvement.
        core.removeIf(id->id.contains("/dragonsurvival:") || id.contains("/scriptor:") || id.contains("/voidscape:")
            || id.contains("/witchery:") || Set.of("magic_potency/eidolon_repraised:frost","magic_potency/eidolon_repraised:heal",
                "magic_cost_discount/eidolon_repraised:chant","magic_cast_time_reduction/eidolon_repraised:chant").contains(id));
        assertTrue(unlimited.containsAll(core),()->{
            var missing=new TreeSet<>(core);missing.removeAll(unlimited);
            return "Missing Unlimited provider grants "+missing;
        });
    }
    private static Set<String> bindings(JsonObject skill){
        var keys=new TreeSet<String>();
        for(var element:skill.getAsJsonArray("effects")){
            var fx=element.getAsJsonObject();
            String target=fx.get(fx.has("attribute")?"attribute":"target").getAsString();
            String key=fx.get("type").getAsString()+"/"+target;
            assertTrue(keys.add(key),key);
        }
        return keys;
    }
}
