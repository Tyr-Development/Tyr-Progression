package io.github.heatwaveqc.tyr.progression.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.List;

/** Compile repeatable practice into ordered, zero-cost deeds at each existing native tier. */
public final class PracticeRanks {
    private static final String ROOT = "tyr_progression:unlimited/";
    private static final String REALM = "apotheosis:progression/";

    private PracticeRanks() {}

    public static void apply(JsonObject path, JsonObject config, boolean artifacts) {
        var practices = config.getAsJsonObject("practice");
        for (var row : path.getAsJsonArray("skills")) {
            var skill = row.getAsJsonObject();
            String id = skill.get("id").getAsString();
            if (!id.startsWith(ROOT)) continue;
            String key = id.substring(ROOT.length());
            if (!practices.has(key)) continue;
            var plan = practices.getAsJsonObject(key);
            var schedule = skill.remove("rank_purchase_when").getAsJsonArray();
            int levels = skill.get("max_rank").getAsInt();
            if (schedule.size() != levels)
                throw new IllegalArgumentException("Expected one native realm per rank of " + id);
            skill.remove("rank_invested_requirements");
            skill.addProperty("base_cost", 0);
            skill.addProperty("step_cost", 0);
            if (plan.has("description")) skill.add("description", plan.get("description"));
            if (skill.has("choice_group"))
                skill.getAsJsonObject("activation").add("exclusive_group", skill.remove("choice_group"));
            boolean item = artifacts && plan.has("artifact");
            if (item) {
                skill.addProperty("lane", "Artifacts & Relics");
                skill.addProperty("page", "relics");
                if (plan.has("artifact_effects")) {
                    skill.getAsJsonArray("effects").addAll(plan.getAsJsonArray("artifact_effects").deepCopy());
                    skill.add("description", plan.get("artifact_description"));
                }
            }

            var earned = new JsonArray();
            var realms = new JsonArray();
            for (int rank = 1; rank <= levels; rank++) {
                var gate = schedule.get(rank - 1).getAsJsonObject().getAsJsonObject("when");
                // Retain the native advancement, dropping the old spending and paid-skill thresholds.
                var nativeTier = gate.getAsJsonArray("conditions").get(0).getAsJsonObject();
                if (!"advancement".equals(nativeTier.get("type").getAsString())
                        || !nativeTier.get("id").getAsString().startsWith(REALM))
                    throw new IllegalArgumentException("Missing native tier for " + id + " rank " + rank);
                String realm = nativeTier.get("id").getAsString().substring(REALM.length());
                // A native advancement's display parent is not a prerequisite in Minecraft.
                if (!realms.contains(nativeTier)) realms.add(nativeTier);
                String receipt = ROOT + "practice/" + key + "/" + rank;
                var deed = new JsonObject();
                deed.addProperty("id", receipt);
                deed.addProperty("strict_order", true);
                var after = skill.getAsJsonArray("requires_milestones").deepCopy();
                if (rank > 1) after.add(earned.get(rank - 2));
                deed.add("after", after);
                var criterion = new JsonObject();
                if (item && rank == 1) {
                    criterion.addProperty("event", "offer_item");
                    criterion.add("target", plan.get("artifact"));
                    criterion.addProperty("count", 1);
                } else {
                    for (String field : List.of("event", "target", "count")) criterion.add(field, plan.get(field));
                }
                var criteria = new JsonArray();
                criteria.add(criterion);
                deed.add("criteria", criteria);
                deed.addProperty("title", Character.toUpperCase(realm.charAt(0)) + realm.substring(1)
                    + " • " + (item && rank == 1 ? "Offer " + plan.get("artifact").getAsString() : plan.get("title").getAsString()));
                var conditions = realms.deepCopy();
                if (plan.has("when") && !(item && rank == 1)) conditions.add(plan.get("when"));
                if (conditions.size() > 1) {
                    var gateBoth = new JsonObject();
                    gateBoth.addProperty("type", "and");
                    gateBoth.add("conditions", conditions);
                    deed.add("eligibility", gateBoth);
                } else deed.add("eligibility", nativeTier);
                path.getAsJsonArray("milestones").add(deed);
                earned.add(receipt);
            }
            skill.add("auto_achievements", earned);
        }
    }
}
