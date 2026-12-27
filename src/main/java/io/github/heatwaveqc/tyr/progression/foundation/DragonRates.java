package io.github.heatwaveqc.tyr.progression.foundation;

/** Owner prediction for Dragon Survival's float mana quotes and integral cooldown. */
public record DragonRates(double discount, double quickening) {
    public static final DragonRates NONE = new DragonRates(0, 0);
    public float price(float raw) {
        if (!(raw > 0) || !Float.isFinite(raw)) return raw;
        return Math.max(Float.MIN_VALUE, (float)(raw * (1 - MagicSkillMath.cap(discount, .95))));
    }
    public int cooldown(int ticks) {
        return NativeTimingMath.cooldown(ticks,quickening);
    }
}
