package io.github.heatwaveqc.tyr.progression.network;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.heatwaveqc.tyr.progression.ProgressionMod;
import io.github.heatwaveqc.tyr.progression.client.ProgressionScreen;
import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.core.SkillChallenges;
import io.github.heatwaveqc.tyr.progression.data.ChannelConfig;
import io.github.heatwaveqc.tyr.progression.data.Cultivation;
import io.github.heatwaveqc.tyr.progression.data.DisciplinePages;
import io.github.heatwaveqc.tyr.progression.runtime.PowerConsolidation;
import io.github.heatwaveqc.tyr.progression.core.DedicatedHuman;
import io.github.heatwaveqc.tyr.progression.core.BaselinePaths;
import io.github.heatwaveqc.tyr.progression.core.ProgressionMath;
import io.github.heatwaveqc.tyr.progression.data.PathRegistry;
import io.github.heatwaveqc.tyr.progression.foundation.SkillPresentation;
import io.github.heatwaveqc.tyr.progression.model.Definition;
import io.github.heatwaveqc.tyr.progression.foundation.TreeSnapshot;
import io.github.heatwaveqc.tyr.progression.runtime.ModeRuntime;
import io.github.heatwaveqc.tyr.progression.runtime.HexPhial;
import io.github.heatwaveqc.tyr.progression.runtime.IronAssimilation;
import io.github.heatwaveqc.tyr.progression.runtime.EngravedFist;
import io.github.heatwaveqc.tyr.progression.runtime.RootsFocus;
import io.github.heatwaveqc.tyr.progression.runtime.Divination;
import io.github.heatwaveqc.tyr.progression.state.ProgressionAttachments;
import io.github.heatwaveqc.tyr.progression.state.Track;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Server-authoritative graphical progression screen. The client receives a
 * read-only, bounded projection of the REAL loaded server path + player ledger;
 * it may only request validated actions such as purchases and challenge offerings.
 * Neither XP, skill ownership, costs nor ranks arrive from the client.
 */
public final class ProgressionMenuNetwork {
    private ProgressionMenuNetwork() {}

    // Only deliberate professions and recovery of a completed, previously blocked oath.
    // The active-tree carousel remains restricted to enrolled Paths.
    private static final java.util.List<String> PROFESSIONS=java.util.List.of(
        "tyr_progression:beastfriend","tyr_progression:bare_zerker","tyr_progression:hearthkeeper",
        "tyr_progression:scholar","tyr_progression:smith","tyr_progression:ronin");

    private static JsonArray enrollmentOptions(ServerPlayer player) {
        var choices=new JsonArray();
        for (String id:PROFESSIONS) {
            if (!"manual".equals(PathRegistry.enrollment(id)) || ProgressionApi.track(player,id).joined()) continue;
            if (id.equals("tyr_progression:ronin") && !PathRegistry.entryAllowed(player,id)) continue;
            String reason=ProgressionApi.joinBlocker(player,id);
            if (id.equals("tyr_progression:smith")) {
                String missing=io.github.heatwaveqc.tyr.progression.runtime.paths.forge.Smithing.missing(player);
                if (!missing.isEmpty()) reason=missing;
            }
            var option=new JsonObject();
            var spec=PathRegistry.presentation(id,"");
            option.addProperty("id",id);
            option.addProperty("title",spec.title());
            option.addProperty("description",spec.description());
            option.addProperty("blocker",reason);
            choices.add(option);
        }
        return choices;
    }

    private static boolean enroll(ServerPlayer player,String path) {
        if (!PROFESSIONS.contains(path) || !"manual".equals(PathRegistry.enrollment(path))
                || !io.github.heatwaveqc.tyr.progression.runtime.NewbieMode.mayInitiate(player)
                || ProgressionApi.track(player,path).joined()) return false;
        return ProgressionApi.join(player,path);
    }

    public record Request(String path) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(ProgressionMod.MOD_ID, "menu_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC =
                StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Request::path, Request::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Mutate(String path, String action, String skill, String currency) implements CustomPacketPayload {
        public static final Type<Mutate> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(ProgressionMod.MOD_ID, "menu_mutate"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Mutate> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.STRING_UTF8, Mutate::path,
                        ByteBufCodecs.STRING_UTF8, Mutate::action,
                        ByteBufCodecs.STRING_UTF8, Mutate::skill,
                        ByteBufCodecs.STRING_UTF8, Mutate::currency,
                        Mutate::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Snapshot(byte[] bytes) implements CustomPacketPayload {
        Snapshot(String json) { this(TreeSnapshot.encode(json)); }
        String json() { return TreeSnapshot.decode(bytes); }
        public static final Type<Snapshot> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(ProgressionMod.MOD_ID, "menu_snapshot"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Snapshot> CODEC =
                StreamCodec.of((buf,data)->buf.writeByteArray(data.bytes()),
                    buf->new Snapshot(buf.readByteArray(TreeSnapshot.WIRE_LIMIT)));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    // Admin refreshes only target players who have opened a menu this session.
    private static final Map<UUID,String> LAST_VIEW = new HashMap<>();
    private static final Map<UUID, Long> LAST_MUTATION = new HashMap<>();

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("2")
                .playToServer(Request.TYPE, Request.CODEC, (payload, context) -> {
                    if (!(context.player() instanceof ServerPlayer player)) return;
                    context.enqueueWork(() -> send(player, payload.path(), true));
                })
                .playToServer(Mutate.TYPE, Mutate.CODEC, (payload, context) -> {
                    if (!(context.player() instanceof ServerPlayer player)) return;
                    context.enqueueWork(() -> {
                        if (player.isSpectator() || !validId(payload.path())
                                || payload.skill().length() > 128
                                || payload.currency().length() > 128) return;
                        // Page selection is a hint only. Do not throttle or resend the tree for navigation.
                        if ("view_page".equals(payload.action())) {
                            if (payload.path().equals(LAST_VIEW.get(player.getUUID()))
                                    && PathRegistry.masteryCompletions().containsKey(payload.path())
                                    && payload.skill().matches("[a-z0-9_.-]{1,64}"))
                                player.setData(ProgressionAttachments.LAST_MONK_PAGE.get(),payload.skill());
                            return;
                        }
                        long tick = player.serverLevel().getGameTime();
                        Long old = LAST_MUTATION.get(player.getUUID());
                        if (old != null && tick >= old && tick - old < 2) return;
                        LAST_MUTATION.put(player.getUUID(), tick);
                        boolean changed = switch (payload.action()) {
                            case "enroll" -> BaselinePaths.isCore(payload.path()) && enroll(player,payload.skill());
                            case "buy" -> validId(payload.skill()) && validId(payload.currency())
                                    && ProgressionApi.buy(player, payload.path(), payload.skill(),payload.currency());
                            case "offer" -> validId(payload.skill()) && validId(payload.currency())
                                    && ProgressionApi.offer(player, payload.path(), payload.skill(), payload.currency());
                            case "choose" -> validId(payload.skill()) && validId(payload.currency())
                                    && choose(player,payload.path(),payload.skill(),payload.currency());
                            case "external_buy" -> "tyr_progression:core".equals(payload.path())
                                    && validId(payload.skill())
                                    && io.github.heatwaveqc.tyr.progression.runtime.external.ExternalRewardService.purchase(player,payload.skill());
                            case "human_on", "human_off" -> BaselinePaths.isCore(payload.path())
                                    && DedicatedHuman.select(player, payload.action().equals("human_on"));
                            case "respec" -> ProgressionApi.respec(player, payload.path());
                            case "activate","activate_key" -> validId(payload.skill()) && io.github.heatwaveqc.tyr.progression.runtime.SkillActivation.request(player,payload.path(),payload.skill());
                            default -> false;
                        };
                        if (changed && ("enroll".equals(payload.action()) || payload.action().startsWith("human_") || "offer".equals(payload.action()) || "buy".equals(payload.action()) || "choose".equals(payload.action()) || "respec".equals(payload.action()))) {
                            io.github.heatwaveqc.tyr.progression.runtime.EffectRuntime.reconcile(player);
                            io.github.heatwaveqc.tyr.progression.runtime.VirtualElytra.reconcile(player,true);
                        }
                        if("activate_key".equals(payload.action())){
                            if(changed)player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                                PathRegistry.presentation(payload.path(),payload.skill()).title()+": "+
                                (io.github.heatwaveqc.tyr.progression.runtime.SkillActivation.active(player,payload.path(),payload.skill())?"on":"off")),true);
                            return; // hotkey does not reopen or request a large menu snapshot
                        }
                        if ("enroll".equals(payload.action())) {
                            player.sendSystemMessage(net.minecraft.network.chat.Component.literal(changed
                                ? "Joined "+PathRegistry.presentation(payload.skill(),"").title()+"."
                                : "Could not join. Check the current requirements in Core."));
                        }
                        // A rejected mutation also receives a fresh projection
                        // to explain the real server-side prerequisite.
                        send(player, payload.path(), false);
                    });
                })
                .playToClient(Snapshot.TYPE, Snapshot.CODEC, (payload, context) ->
                        context.enqueueWork(() -> ProgressionScreen.receive(payload.json())));
    }

    /** Modal confirmation is first-rank-only; repeated packets cannot buy extra ranks. */
    private static boolean choose(ServerPlayer player,String pathId,String skillId,String currency){
        var path=PathRegistry.get(pathId);
        if(path==null||ProgressionApi.track(player,pathId).skillRank(skillId)!=0)return false;
        if(path.skills().stream().noneMatch(s->s.id().equals(skillId)&&!s.choiceGroup().isEmpty()))return false;
        return ProgressionApi.buy(player,pathId,skillId,currency);
    }

    private static boolean validId(String value) {
        return value != null && value.length() <= 128 &&
                value.matches("[a-z0-9_.-]+:[a-z0-9_./-]+");
    }

    private static JsonArray strings(Iterable<String> values) {
        JsonArray array = new JsonArray();
        for (String value : values) array.add(value);
        return array;
    }

    private static void projectOrdeal(ServerPlayer player,Track state,Definition.Effect effect,JsonObject menu){
        String trial=effect.params().get("trial_milestone");
        if(trial==null||state.completed(trial)||player.isSpectator()||player.isCreative()
                ||!ModeRuntime.unlocked(player,"ordeal"))return;
        String mode=ModeRuntime.value(player,"ordeal");
        if(ModeRuntime.spec("ordeal").terminal(mode))return;
        menu.addProperty("ordeal_trial",trial);
        menu.addProperty("ordeal_active",mode.equals("active"));
    }

    private static boolean reached(ServerPlayer player, String advancement) {
        var holder = player.getServer().getAdvancements().get(ResourceLocation.parse(advancement));
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    private static void send(ServerPlayer player, String pathId, boolean browsing) {
        var activePaths=BaselinePaths.visibleSkillTrees(PathRegistry.all().keySet(),
            id->ProgressionApi.track(player,id).joined(),id->true);
        var preference=ProgressionAttachments.LAST_SKILL_TREE.get();
        pathId=SkillPresentation.activePath(activePaths,pathId,player.getData(preference));
        if(pathId.isEmpty()){
            LAST_VIEW.put(player.getUUID(),"");
            var empty=new JsonObject();
            empty.addProperty("path","");
            empty.add("paths",strings(activePaths));
            empty.add("skills",new JsonArray());
            PacketDistributor.sendToPlayer(player,new Snapshot(empty.toString()));
            return;
        }
        if (!validId(pathId)) return;
        Definition.Path path = PathRegistry.get(pathId);
        if (path == null) return;
        Track state = ProgressionApi.track(player, pathId);
        JsonObject json = new JsonObject();
        json.addProperty("path", pathId);
        json.addProperty("title",PathRegistry.presentation(pathId,"").title());
        json.add("lane_order",strings(PathRegistry.presentation(pathId,"").laneOrder()));
        var channel=PathRegistry.channel(pathId);
        json.addProperty("xp_channel",channel==null?"":channel.id());
        json.add("paths",strings(activePaths));
        json.addProperty("joined", state.joined());
        json.addProperty("eligible",PathRegistry.eligible(player,pathId));
        if (BaselinePaths.isCore(pathId)) {
            json.add("enrollment_options",enrollmentOptions(player));
            json.addProperty("dedicated_human", DedicatedHuman.chosen(player));
            json.addProperty("human_blocker", DedicatedHuman.choiceBlocker(player));
        }
        if (DedicatedHuman.suspended(player,pathId))
            json.addProperty("suspension", DedicatedHuman.chosen(player)
                ? "Profession suspended. Return to human form."
                : "Profession suspended. Enable Dedicated Human in Core.");
        else if(state.joined()&&!PathRegistry.eligible(player,pathId)) {
            String restore=io.github.heatwaveqc.tyr.progression.core.IdentityRules.missingPrerequisite(player,pathId);
            json.addProperty("suspension",restore.isEmpty()?switch(pathId) {
                case "tyr_progression:vampire" -> "Restore native vampirism to resume this tree.";
                case "tyr_progression:werewolf" -> "Restore native lycanthropy to resume this tree.";
                case "tyr_progression:dragon" -> "Restore your Dragon form to resume this tree.";
                case "tyr_progression:lich" -> "Restore lichdom to resume this tree.";
                default -> "Restore this Path’s eligibility to resume your saved skills.";
            }:restore);
        }
        var ledger=player.getData(ProgressionAttachments.LEDGER.get());
        var catalog=PathRegistry.economyCatalog();
        var spec=channel==null?null:catalog.systems().get(channel.id());
        long level=spec==null?state.rank():
            io.github.heatwaveqc.tyr.progression.core.ExperienceEconomy.level(ledger.economy(),spec);
        json.addProperty("rank",level);
        if(PathRegistry.config().masteryStages().containsKey(pathId))
            json.addProperty("mastery_stage",state.rank());
        json.addProperty("max_rank",spec==null?channel.maxRank():spec.maxLevel());
        if(PathRegistry.config().masteryStages().containsKey(pathId))
            json.addProperty("max_mastery_stage",
                PathRegistry.config().masteryStages().get(pathId).maxStage());
        json.addProperty("xp",spec==null?java.math.BigDecimal.valueOf(state.xp()):
                ledger.economy().currentXp().getOrDefault(spec.id(),java.math.BigDecimal.ZERO));
        json.addProperty("points",spec==null?state.points():
                io.github.heatwaveqc.tyr.progression.core.ExperienceEconomy.available(ledger.economy(),spec));
        json.addProperty("debt",spec==null?0L:io.github.heatwaveqc.tyr.progression.core.ExperienceEconomy.debt(ledger.economy(),spec));
        long threshold;
        long currentStart;
        if(spec==null){
            var curve=channel.source().rankXp();
            threshold=state.rank()<curve.size()?curve.get(state.rank()):curve.getLast();
            currentStart=state.rank()>0?curve.get(Math.min(state.rank()-1,curve.size()-1)):0;
        } else {
            // Level is a display projection of current XP, not persisted rank.
            var start=spec.xpPerPoint().multiply(java.math.BigDecimal.valueOf(level));
            var next=spec.xpPerPoint().multiply(java.math.BigDecimal.valueOf(level+1L));
            var max=java.math.BigDecimal.valueOf(Long.MAX_VALUE);
            currentStart=start.compareTo(max)>=0?Long.MAX_VALUE:start.longValue();
            threshold=next.compareTo(max)>=0?Long.MAX_VALUE:next.longValue();
            json.addProperty("magic_channel",true);
        }
        json.addProperty("next_xp",threshold);
        json.addProperty("rank_start_xp",currentStart);
        JsonArray wallets=new JsonArray();
        for(var entry:catalog.systems().entrySet().stream().sorted(Map.Entry.comparingByKey()).toList()){
            String id=entry.getKey();
            var systemSpec=entry.getValue();
            var w=ledger.wallet(id);
            JsonObject row=new JsonObject();
            row.addProperty("id",id);
            var channelName=PathRegistry.economy(id);
            row.addProperty("name",channelName==null?id:channelName.name());
            row.addProperty("point_name",channelName==null?"Points":channelName.pointName());
            row.addProperty("level",io.github.heatwaveqc.tyr.progression.core.ExperienceEconomy
                .level(ledger.economy(),systemSpec));
            row.addProperty("debt",io.github.heatwaveqc.tyr.progression.core.ExperienceEconomy.debt(ledger.economy(),systemSpec));
            row.addProperty("points",io.github.heatwaveqc.tyr.progression.core.ExperienceEconomy
                .available(ledger.economy(),systemSpec));
            row.addProperty("xp",ledger.economy().currentXp()
                .getOrDefault(id,java.math.BigDecimal.ZERO));wallets.add(row);
        }
        json.add("wallets",wallets);
        var completion=PathRegistry.masteryCompletions().get(pathId);
        var pages = new DisciplinePages();
        var mastery = completion == null ? null : completion.disciplines();
        var receipts = new java.util.HashSet<>(state.milestones());
        if(completion!=null){
            json.addProperty("remembered_page",player.getData(ProgressionAttachments.LAST_MONK_PAGE.get()));
            json.addProperty("phase_gate",completion.milestone());
            json.addProperty("phase_unlocked",state.completed(completion.milestone()));
            json.addProperty("classic_label","Classic");
            json.addProperty("unlimited_label","Unlimited");
            var graduation=path.milestones().stream().filter(m->m.id().equals(completion.milestone())).findFirst().orElse(null);
            json.addProperty("graduation_title",graduation==null||graduation.title().isBlank()?"Classic Mastery":graduation.title());
            json.addProperty("graduation_ready",state.completed(completion.milestone())
                || (PathRegistry.milestoneEligible(player,pathId,completion.milestone()) && completion.condition().test(player)));
        }
        var lanes=PathRegistry.challengeHuds().getOrDefault(pathId,java.util.List.of());
        json.add("challenge_lanes",io.github.heatwaveqc.tyr.progression.data.ChallengeMenuProjection.project(path,state,lanes));
        var instructions=new java.util.HashMap<String,String>();
        for(var lane:lanes)for(var row:lane.objectives())
            if(row.criteria().size()==1)instructions.put(row.milestone(),row.criteria().getFirst().text());
        var upcoming=state.joined()
            ? io.github.heatwaveqc.tyr.progression.core.MilestoneFeedback.next(path,state) : null;
        if(upcoming!=null){
            JsonObject challenge=new JsonObject();
            challenge.addProperty("id",upcoming.milestoneId());
            challenge.addProperty("title",upcoming.title());
            challenge.addProperty("progress",upcoming.current());
            challenge.addProperty("goal",upcoming.total());
            String key=ProgressionMath.counterKey(upcoming.milestoneId(),upcoming.criterionIndex());
            int thirds=state.criterionCount(key+"/thirds");
            if(thirds>0)challenge.addProperty("fraction",SkillChallenges.progressText(upcoming.current(),thirds,upcoming.total()));
            json.add("next_challenge",challenge);
        }
        long invested=io.github.heatwaveqc.tyr.progression.core.ChannelEngine.investedRanks(ledger,pathId,PathRegistry.config());
        // Send the next objective and links used by the HUD, never hundreds of historical deed IDs.
        var displayed = new java.util.HashSet<String>();
        if (upcoming != null) displayed.add(upcoming.milestoneId());
        for (var lane : json.getAsJsonArray("challenge_lanes"))
            for (var row : lane.getAsJsonObject().getAsJsonArray("entries"))
                displayed.add(row.getAsJsonObject().get("id").getAsString());
        var challenges = new SkillChallenges(path, state, ledger.economy().achievements(), PathRegistry.config().achievements().values());
        JsonArray skills = new JsonArray();
        for (Definition.Skill skill : path.skills()) {
            JsonObject item = new JsonObject();
            int owned = state.skillRank(skill.id());
            item.addProperty("id", skill.id());
            var present=PathRegistry.presentation(pathId,skill.id());
            item.addProperty("title",present.title());item.addProperty("description",present.description());item.addProperty("lane",present.lane());
            item.addProperty("phase",present.phase());
            item.addProperty("presentation_role",present.role());
            var key = new ChannelConfig.SkillKey(pathId, skill.id());
            var achievements = PathRegistry.config().achievements().getOrDefault(key, java.util.List.of());
            boolean automatic = !skill.autoRanks().isEmpty() || !achievements.isEmpty();
            item.add("auto_achievements", strings(achievements.stream().filter(displayed::contains).toList()));
            boolean eligible = PathRegistry.skillEligible(player, pathId, skill.id());
            var training=PathRegistry.config().skills().get(key);
            boolean practice = training != null && training.masteryRank();
            var deed = !practice && owned < skill.maxRank() ? challenges.next(achievements) : null;
            boolean started = automatic && (owned > 0 || challenges.started(achievements,deed));
            if (deed != null) {
                var cost=deed.criteria().getFirst();
                boolean growth=cost.event().equals("offer_consolidation");
                if (growth) started |= PowerConsolidation.started(state);
                item.addProperty("objective", growth
                    ? io.github.heatwaveqc.tyr.progression.runtime.PowerConsolidation.objective(player,state)
                    : challenges.describe(deed));
                if (io.github.heatwaveqc.tyr.progression.runtime.JawrFocus.BRANCH.equals(skill.id()))
                    item.addProperty("objective","Offer a Mystic Branch (an Ent Twig anointed with Mystic Ungent).");
                boolean open = eligible && challenges.prerequisitesMet(deed)
                        && ProgressionMath.meetsPrerequisites(path, state, skill)
                        && PathRegistry.milestoneEligible(player, pathId, deed.id());
                if (!open) item.addProperty("challenge_locked",true);
                if (open && challenges.payable(deed)
                        && io.github.heatwaveqc.tyr.progression.runtime.JawrFocus.accepts(skill.id(),player.getMainHandItem())
                        && (!growth || PowerConsolidation.canAdvance(player,state)))
                    item.addProperty("offer", deed.id());
            }
            if (owned > 0 && eligible && state.joined() && IronAssimilation.affinity(pathId,skill.id())
                    && PathRegistry.milestoneEligible(player,pathId,skill.id() + "_1")) {
                item.addProperty("objective","Offer another tuned Ring of Affinity and permanently sacrifice one purchased ring slot.");
                item.addProperty("offer",IronAssimilation.repeat(player));
            }
            if (owned > 0 && eligible && state.joined() && HexPhial.matches(pathId, skill.id())) {
                boolean replacing = HexPhial.canBind(player);
                item.addProperty("objective", HexPhial.status(player)
                    + (replacing ? " — Offer the larger Phial to replace both charge and capacity." : ""));
                if (replacing) item.addProperty("offer", HexPhial.REPLACE);
            }
            if(owned>0&&eligible&&state.joined()){
                if (EngravedFist.matches(pathId,skill.id())) {
                    boolean learn = EngravedFist.improves(player);
                    item.addProperty("objective",EngravedFist.status(player) + (learn ? " Offer this blade to learn and select its engravings." : ""));
                    if (learn) item.addProperty("offer",EngravedFist.OFFER);
                }
                if (RootsFocus.matches(pathId,skill.id())) {
                    boolean replace = RootsFocus.canReplace(player);
                    item.addProperty("objective",RootsFocus.status(player) + (replace ? " Offer this staff to replace all four slots." : ""));
                    if (replace) item.addProperty("offer",RootsFocus.REPLACE);
                }
                String rod=Divination.rod(skill);
                if(!rod.isEmpty()){
                    boolean replace=Divination.canReplace(player,rod);
                    item.addProperty("objective",Divination.status(player,rod)+(replace?" — Offer this rod to replace the current link.":""));
                    if(replace)item.addProperty("offer",Divination.REPLACE);
                }
            }
            if(practice && owned<skill.maxRank())
                item.add("practice",strings(challenges.practice(achievements,instructions)));
            if(training!=null&&owned<skill.autoRanks().size())
                item.addProperty("objective","Reach "+training.levelSystem().name()+" level "+skill.autoRanks().get(owned));
            if (mastery != null && mastery.receipt().equals(skill.id()) && owned == 0) {
                int count = mastery.completed(receipts);
                boolean needsPinnacle = mastery.groups().size() < 4;
                boolean pinnacle = needsPinnacle && reached(player,"apotheosis:progression/pinnacle");
                started |= count > 0 || pinnacle;
                item.addProperty("objective","Major disciplines " + count + "/" + mastery.required()
                        + (needsPinnacle ? pinnacle ? " · Pinnacle reached" : " · Reach Pinnacle" : ""));
            }
            if (automatic) item.addProperty("started", started);
            if (completion!=null && practice && started && present.phase().equals("classic"))
                json.addProperty("graduation_started",true);
            item.addProperty("owned", owned);
            item.addProperty("maximum", skill.maxRank());
            item.addProperty("required_rank", skill.nextRequiredRank(owned));
            if(owned<skill.maxRank()&&skill.nextInvestedRequirement(owned)>0){
                item.addProperty("required_invested_ranks",skill.nextInvestedRequirement(owned));
                item.addProperty("invested_ranks",invested);
            }
            if(!automatic&&owned<skill.maxRank()){
                var rankGate=PathRegistry.nextRankPurchaseGate(player,pathId,skill.id());
                if(rankGate!=null){
                    item.addProperty("rank_purchase_requirement",rankGate.label());
                    item.addProperty("rank_purchase_requirement_met",rankGate.condition().test(player));
                }
            }
            item.addProperty("eligible", eligible);
            item.addProperty("auto", automatic);
            var binding=PathRegistry.config().skills().get(key);
            if (!automatic) {
                item.addProperty("currency",binding.currency().id());
                item.addProperty("permanent",binding.permanent());
                item.addProperty("point_name",binding.currency().pointName());
                item.addProperty("level_system",binding.levelSystem().name());
            }
            item.addProperty("price", automatic?0:binding.currency().magic()?1:skill.price(owned));
            var activation=PathRegistry.activation(pathId,skill.id());
            if(activation!=null){
                item.addProperty("activation_mode",activation.mode());
                item.addProperty("activation_active",io.github.heatwaveqc.tyr.progression.runtime.SkillActivation.active(player,pathId,skill.id()));
                item.addProperty("activation_ready",io.github.heatwaveqc.tyr.progression.runtime.SkillActivation.canRequest(player,pathId,skill.id()));
                item.addProperty("activation_remaining",io.github.heatwaveqc.tyr.progression.runtime.SkillActivation.remaining(player,pathId,skill.id()));
            }
            item.addProperty("choice_group", skill.choiceGroup());
            boolean buyable = !automatic && ProgressionApi.canBuy(player,pathId,skill.id());
            item.addProperty("buyable", buyable);
            JsonArray purchaseSources=new JsonArray();
            var rule=catalog.skills().get(
                new io.github.heatwaveqc.tyr.progression.data.ExperienceEconomyConfig.SkillKey(pathId,skill.id()));
            if(!automatic&&rule!=null){
                for(var source:rule.sources()){
                    JsonObject choice=new JsonObject();
                    choice.addProperty("system",source.system());
                    choice.addProperty("max_ranks",source.maxRanks());
                    choice.addProperty("owned",
                        io.github.heatwaveqc.tyr.progression.core.ExperienceEconomy.contributedRanks(
                            ledger.economy(),pathId,skill.id(),source.system()));
                    choice.addProperty("price",source.pointsPerRank());
                    choice.addProperty("buyable",ProgressionApi.canBuy(
                        player,pathId,skill.id(),source.system()));
                    purchaseSources.add(choice);
                }
            } else if (!automatic) {
                JsonObject choice=new JsonObject();
                choice.addProperty("system",binding.currency().id());
                choice.addProperty("max_ranks",skill.maxRank());
                choice.addProperty("owned",owned);
                choice.addProperty("price",binding.currency().magic()?1:skill.price(owned));
                choice.addProperty("buyable",buyable);
                purchaseSources.add(choice);
            }
            item.add("purchase_sources",purchaseSources);
            item.add("requires", strings(skill.requiresSkills()));
            item.add("requires_any", strings(skill.requiresAnySkills()));
            item.add("milestones", strings(skill.requiresMilestones()));
            JsonArray effects = new JsonArray();
            for (Definition.Effect fx : skill.effects()) {
                effects.add(fx.type());
                if(fx.type().equals("blindness_ordeal"))projectOrdeal(player,state,fx,json);
            }
            item.add("effects", effects);
            item.add("effect_preview",io.github.heatwaveqc.tyr.progression.data.SkillEffectPreview.project(skill,owned));
            if (completion != null) pages.include(present, item);
            skills.add(item);
        }
        // External native rewards are ordinary graph nodes in Core's server
        // projection, not extra Path ranks or an alternate payment ledger.
        if ("tyr_progression:core".equals(pathId)) {
            for (var reward : io.github.heatwaveqc.tyr.progression.runtime.external.ExternalRewardConfig.current().values()) {
                if (path.skills().stream().anyMatch(skill -> skill.id().equals(reward.id()))
                        || !io.github.heatwaveqc.tyr.progression.runtime.external.ExternalRewardService.visible(player,reward.id()))
                    continue;
                int owned=io.github.heatwaveqc.tyr.progression.runtime.external.ExternalRewardService.owned(player,reward.id());
                int price=io.github.heatwaveqc.tyr.progression.runtime.external.ExternalRewardService.nextPrice(player,reward.id());
                boolean buyable=io.github.heatwaveqc.tyr.progression.runtime.external.ExternalRewardService.canBuy(player,reward.id());
                skills.add(io.github.heatwaveqc.tyr.progression.runtime.external.ExternalRewardNode.project(reward,owned,price,buyable));
            }
        }
        if (completion != null) {
            boolean unlocked = state.completed(completion.milestone()) && reached(player,Cultivation.FRONTIER);
            json.add("disciplines",pages.project(mastery,receipts,unlocked));
        }
        json.add("skills", skills);
        try {
            PacketDistributor.sendToPlayer(player,new Snapshot(json.toString()));
        } catch (IllegalArgumentException tooLarge) {
            ProgressionMod.LOGGER.warn("Cannot send skill tree {}",pathId,tooLarge);
            player.displayClientMessage(net.minecraft.network.chat.Component.literal("Unable to open this tree. Check the server log."),true);
            return;
        }
        LAST_VIEW.put(player.getUUID(),pathId);
        if(browsing)player.setData(preference,pathId);
    }

    public static void refresh(ServerPlayer player) {
        var path=LAST_VIEW.get(player.getUUID());
        if(path!=null)send(player,path,false);
    }

    public static void forget(ServerPlayer player) {
        LAST_VIEW.remove(player.getUUID());
        LAST_MUTATION.remove(player.getUUID());
    }
}
