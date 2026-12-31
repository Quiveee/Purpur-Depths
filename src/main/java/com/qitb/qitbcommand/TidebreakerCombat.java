package com.qitb.qitbcommand;

/** Tidebreaker charge and surge tuning. Plain numbers only, so it is easy to tune. 20 ticks = 1 second. */
public final class TidebreakerCombat {
    public static final int FULL_CHARGE_TICKS = 24;
    /** The server accepts a release this much short of full, so lag does not rob a full bar. */
    static final int RELEASE_GRACE_TICKS = 2;
    static final int MARK_COOLDOWN_TICKS = 140;

    /** knockback and lift are blocks per tick; slowLevel 0 is Slowness I. */
    record Hit(float damage, double knockback, double lift, int slowTicks, int slowLevel) {
    }

    /** Advancing wall (water, rain, ocean biomes). Columns are 0.7 blocks apart; keep the count odd. */
    record Wave(int columns, int lifeTicks, double speed, float height, Hit hit) {
    }

    /** 360° pressure burst (dry land). */
    record Burst(float radius, Hit hit) {
    }

    /** Hydro-jet (submerged): boost is the player's launch speed. */
    record Jet(double boost, double radius, Hit hit) {
    }

    record Surge(int cooldownTicks, int durability, Wave wave, Burst burst, Jet jet) {
    }

    static final Surge QUICK = new Surge(50, 1,
            new Wave(5, 16, 0.7, 0.75F, new Hit(5.0F, 0.9, 0.35, 40, 0)),
            new Burst(4.0F, new Hit(4.0F, 1.0, 0.35, 40, 0)),
            new Jet(0.9, 3.5, new Hit(3.0F, 0.8, 0.15, 30, 0)));

    static final Surge FULL = new Surge(100, 3,
            new Wave(13, 26, 0.85, 1.2F, new Hit(11.0F, 2.0, 0.6, 80, 2)),
            new Burst(6.5F, new Hit(9.0F, 1.8, 0.55, 80, 2)),
            new Jet(1.6, 5.0, new Hit(6.0F, 1.4, 0.25, 60, 1)));

    /** 0..1 of the way to a full charge. */
    public static float chargeProgress(float chargedTicks) {
        return Math.max(0.0F, Math.min(1.0F, chargedTicks / FULL_CHARGE_TICKS));
    }

    private TidebreakerCombat() {
    }
}
