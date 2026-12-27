package io.github.heatwaveqc.tyr.progression.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.List;

/** Expand Monk offerings into ordinary challenge receipts and native equipment alternatives. */
public final class RealmOfferings {
    private static final List<String> REALMS = List.of("frontier", "ascent", "summit", "pinnacle", "mythic");
    private static final String PREFIX = "apotheosis:progression/";
    private static final String CRITERION = "tyr_progression_monk_mastery";
    private static final String GRADUATION = "tyr_progression:classic/unlimited_unlocked";

    private RealmOfferings() {}

    public static void apply(JsonObject path) {
        if (!path.has("realm_offerings")) return;
        var offerings = path.remove("realm_offerings").getAsJsonArray();
        var grants = path.has("advancement_criterion_grants")
            ? path.getAsJsonArray("advancement_criterion_grants") : new JsonArray();
        // Replace the old paid-rank alternatives, preserving unrelated grants.
        grants.asList().removeIf(row -> CRITERION.equals(row.getAsJsonObject().get("criterion").getAsString())
            && row.getAsJsonObject().get("advancement").getAsString().startsWith(PREFIX));
        path.add("advancement_criterion_grants", grants);
        var lanes = path.getAsJsonArray("lane_order");
        if (lanes != null && !lanes.contains(new JsonPrimitive("Apotheosis"))) lanes.add("Apotheosis");

        for (var row : offerings) {
            var offer = row.getAsJsonObject();
            String realm = offer.get("realm").getAsString();
            int tier = REALMS.indexOf(realm);
            if (tier < 0) throw new IllegalArgumentException("Unknown Apotheosis offering " + realm);
            String id = "tyr_progression:unlimited/offer_" + realm;
            var gates = new JsonArray();
            if (tier > 0) gates.add(condition("advancement", PREFIX + REALMS.get(tier - 1)));
            // Mythic is an earned capability within Pinnacle, never a fifth world tier.
            if (!realm.equals("mythic")) {
                String advancement = PREFIX + realm;
                var conditions = gates.deepCopy();
                conditions.add(condition("milestone", GRADUATION));
                conditions.add(condition("milestone", id));
                var grant = new JsonObject();
                grant.addProperty("advancement", advancement);
                grant.addProperty("criterion", CRITERION);
                grant.add("when", all(conditions));
                grants.add(grant);

                var missing = condition("missing_criterion", advancement);
                missing.addProperty("criterion", CRITERION);
                gates.add(missing);
            }
            var requirement = new JsonObject();
            requirement.addProperty("event", "offer_item");
            requirement.add("target", offer.get("item"));
            requirement.addProperty("count", offer.get("count").getAsBigDecimal().intValueExact());
            var criteria = new JsonArray();
            criteria.add(requirement);
            var milestone = new JsonObject();
            milestone.addProperty("id", id);
            milestone.add("title", offer.get("name"));
            milestone.addProperty("strict_order", true);
            milestone.add("after", single(GRADUATION));
            milestone.add("eligibility", all(gates));
            milestone.add("criteria", criteria);
            path.getAsJsonArray("milestones").add(milestone);

            var skill = new JsonObject();
            skill.addProperty("id", id);
            skill.add("title", offer.get("name"));
            skill.add("description", offer.get("description"));
            skill.addProperty("lane", "Apotheosis");
            skill.addProperty("phase", "unlimited");
            skill.addProperty("presentation_role", "realm");
            skill.addProperty("max_rank", 1);
            skill.addProperty("base_cost", 0);
            skill.add("auto_achievements", single(id));
            skill.add("effects", new JsonArray());
            path.getAsJsonArray("skills").add(skill);
        }
    }

    private static JsonArray single(String id) {
        var result = new JsonArray();
        result.add(id);
        return result;
    }

    private static JsonObject condition(String type, String id) {
        var result = new JsonObject();
        result.addProperty("type", type);
        result.addProperty("id", id);
        if (type.equals("milestone")) result.addProperty("path", "tyr_progression:monk");
        return result;
    }

    private static JsonObject all(JsonArray conditions) {
        var result = new JsonObject();
        result.addProperty("type", "and");
        result.add("conditions", conditions);
        return result;
    }
}
