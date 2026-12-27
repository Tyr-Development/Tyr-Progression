package io.github.heatwaveqc.tyr.progression.foundation;

import java.util.Set;
import java.util.UUID;

/** Distinguish a finished personal brew from accepting ingredients or filling an ordinary bottle. */
public final class BrewingPractice {
    private BrewingPractice() {}
    private static final Set<String> GOETY = Set.of("goety:brew","goety:splash_brew","goety:lingering_brew","goety:gas_brew");
    public static boolean goety(String result,int bottlesBefore,int bottlesAfter) {
        return bottlesBefore>0 && bottlesAfter==bottlesBefore-1 && GOETY.contains(result);
    }
    public static boolean filled(int requested,int inserted,boolean execute) {
        return requested>0 && inserted==requested && execute;
    }

    public static final class Batch {
        private final UUID player;
        private final Object recipe;
        private boolean paid;
        private boolean finished;

        public Batch(UUID player,Object recipe) { this.player=player; this.recipe=recipe; }

        public void debit(int before,int amount,int after) {
            paid=!finished && amount>0 && before>=amount && after==before-amount;
        }
        public UUID finish(Object observed,String output,boolean spawned) {
            if(finished)return null;
            finished=true;
            return paid && spawned && recipe!=null && recipe==observed &&
                ("botania:brew_vial".equals(output)||"botania:brew_flask".equals(output)) ? player : null;
        }
    }
}
