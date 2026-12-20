package io.github.heatwaveqc.tyr.progression.foundation;

import io.github.heatwaveqc.tyr.progression.model.Definition;
import io.github.heatwaveqc.tyr.library.attribute.OwnedAttributeModifiers;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/** Configured occurrence is the identity, not attribute name or effect value. */
public final class AttributeProjectionPolicy {
    private AttributeProjectionPolicy(){}
    public record Config(String attribute,String operation,double perRank,Double positiveCap){
        public static Config decode(Definition.Effect e){
            if(e.attribute().isEmpty())throw new IllegalArgumentException("Attribute handler requires attribute");
            if(!Set.of("add_value","add_multiplied_base","add_multiplied_total").contains(e.operation()))
                throw new IllegalArgumentException("Bad attribute operation");
            var p=e.params();
            if(ParameterValues.bool(p,"foundation",false) &&
                    (!e.operation().equals("add_value") || !(e.amountPerRank()>0)))
                throw new IllegalArgumentException("A foundation is a positive flat improvement over the base equipment");
            Double cap=p.containsKey("max_contribution")?ParameterValues.number(p,"max_contribution",0,0,1000000):null;
            return new Config(e.attribute(),e.operation(),e.amountPerRank(),cap);
        }
        public Contribution contribution(String occurrence,int rank){
            double amount=perRank*rank;
            if(positiveCap!=null&&amount>0)amount=AttributeCap.suppressBonuses(amount,positiveCap);
            return new Contribution(occurrence,attribute,operation,amount);
        }
    }
    public record Contribution(String occurrence,String attribute,String operation,double amount){}
    /** Ordinary bonuses remain independent. Select one best active equipment delta per attribute
     * and use a stable modifier ID so switching to a stronger tier replaces the old amount. */
    public static final class Selection {
        private final Consumer<Contribution> project;
        private Map<String,Contribution> foundations;

        public Selection(Consumer<Contribution> project){this.project=project;}

        public void accept(Definition.Effect effect,Contribution contribution){
            if(contribution==null)return;
            if(!"true".equals(effect.params().get("foundation"))){
                project.accept(contribution);
                return;
            }
            if(foundations==null)foundations=new HashMap<>();
            foundations.merge(contribution.attribute(),contribution,(a,b)->a.amount()>=b.amount()?a:b);
        }

        public void finish(){
            if(foundations!=null)foundations.forEach((attribute,best)->project.accept(
                new Contribution("foundation/"+attribute.replace(':','/'),attribute,best.operation(),best.amount())));
        }
    }

    public static boolean changed(double oldAmount,Object oldOperation,double amount,Object operation){
        return OwnedAttributeModifiers.changed(oldAmount,oldOperation,amount,operation);
    }
    /** Remove only previous session-owned IDs no longer desired on their original attribute. */
    public static <K,V> Map<K,V> stale(Map<K,V> previous,Map<K,V> desired){
        return OwnedAttributeModifiers.stale(previous,desired);
    }
}
