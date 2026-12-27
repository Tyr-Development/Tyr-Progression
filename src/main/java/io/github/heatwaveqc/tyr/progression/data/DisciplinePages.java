package io.github.heatwaveqc.tyr.progression.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.*;

/** Per-menu summaries of installed disciplines. Only real skills and receipts contribute. */
public final class DisciplinePages {
    private static final class Page {
        final String title;
        final Set<Integer> groups = new LinkedHashSet<>();
        int total, finished;
        boolean started;
        Page(String title) { this.title = title; }
    }

    private final Map<String,Page> pages = new LinkedHashMap<>();

    public void include(PresentationSpec spec, JsonObject node) {
        if (spec.page().isEmpty()) return;
        node.addProperty("page", spec.page());
        var page = pages.computeIfAbsent(spec.page(), id -> new Page(spec.lane()));
        page.total++;
        int rank = node.get("owned").getAsInt();
        if (node.has("relic_mastered") ? node.get("relic_mastered").getAsBoolean()
                : rank >= node.get("maximum").getAsInt()) page.finished++;
        page.started |= rank > 0 || node.has("started") && node.get("started").getAsBoolean();
        if (spec.masteryGroup() >= 0) {
            page.groups.add(spec.masteryGroup());
            node.addProperty("mastery_member", true);
        }
    }

    public JsonArray project(Cultivation.Mastery mastery, Set<String> receipts, boolean frontier) {
        var result = new JsonArray();
        pages.forEach((id, page) -> {
            var link = new JsonObject();
            int current = 0, goal = 0;
            if (mastery != null) for (int i : page.groups) {
                var progress = Cultivation.Mastery.progress(mastery.groups().get(i), receipts);
                current += progress.current();
                goal += progress.goal();
            }
            boolean major = goal > 0;
            if (!major) {
                current = page.finished;
                goal = page.total;
            }
            link.addProperty("destination", id);
            link.addProperty("title", page.title);
            link.addProperty("eligible", frontier);
            link.addProperty("owned", current);
            link.addProperty("maximum", goal);
            link.addProperty("started", page.started || current > 0);
            link.addProperty("major", major);
            String detail = major ? "Mastery for Grand Master of Flowers" : "Fully trained skills";
            link.addProperty("objective", (frontier ? "Open discipline" : "Requires the Frontier advancement")
                    + " · " + detail + " " + current + "/" + goal);
            result.add(link);
        });
        return result;
    }
}
