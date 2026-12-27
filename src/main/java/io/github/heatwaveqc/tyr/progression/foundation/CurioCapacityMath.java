package io.github.heatwaveqc.tyr.progression.foundation;

/** Pure slot capacity and stable native spell selection identifiers. */
public final class CurioCapacityMath {
    private CurioCapacityMath() {}
    public static int spellbookCapacity(boolean acquired, int paid) {
        return acquired ? 1 + Math.clamp(paid, 0, 2) : 0;
    }
    public static String bookId(int index) {
        if(index<0)throw new IllegalArgumentException("Negative book slot");
        return index==0?"spellbook":"spellbook_"+index;
    }
    public static int bookSlot(String id) {
        if("spellbook".equals(id))return 0;
        if(id==null||!id.startsWith("spellbook_"))return -1;
        try{
            int index=Integer.parseInt(id.substring("spellbook_".length()));
            return index>0&&id.equals(bookId(index))?index:-1;
        }catch(NumberFormatException invalid){return -1;}
    }
    /** An empty primary must not put the first real book behind a generic casting implement. */
    public static void visitSecondary(int slots,boolean primaryPresent,boolean before,java.util.function.IntConsumer visit){
        if(before==primaryPresent)return;
        for(int index=1;index<slots;index++)visit.accept(index);
    }
}
