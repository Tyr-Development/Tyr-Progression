package io.github.heatwaveqc.tyr.progression.foundation;

/** Highest paid level of each bark is permanent. At most four levels are active together. */
public record RootsEngravings(int spikes,int holy,int aquatic,int shadowstep) {
    public static final RootsEngravings NONE = new RootsEngravings(0,0,0,0);

    public boolean valid() {
        return spikes>=0 && spikes<=4 && holy>=0 && holy<=4 && aquatic>=0 && aquatic<=4
            && shadowstep>=0 && shadowstep<=4;
    }
    public boolean fits(int unused) {
        return valid() && unused>=0 && unused<=4 && spikes+holy+aquatic+shadowstep+unused<=4;
    }
    public RootsEngravings learn(RootsEngravings paid) {
        if (!paid.fits(0)) return this;
        return new RootsEngravings(Math.max(spikes,paid.spikes),Math.max(holy,paid.holy),
            Math.max(aquatic,paid.aquatic),Math.max(shadowstep,paid.shadowstep));
    }
    public boolean permits(RootsEngravings selected) { return selected.fits(0) && learn(selected).equals(this); }
    public double attack(boolean undead) { return spikes*.8 + (undead ? holy*1.2 : 0); }
    public float drown() { return aquatic*.4f; }
    public double dodge() { return shadowstep*.1; }
    public String encode() { return ""+spikes+holy+aquatic+shadowstep; }
    public static RootsEngravings read(String encoded) {
        if (encoded == null || encoded.length()!=4) return NONE;
        var row = new RootsEngravings(encoded.charAt(0)-'0',encoded.charAt(1)-'0',encoded.charAt(2)-'0',encoded.charAt(3)-'0');
        return row.valid() ? row : NONE;
    }
}
