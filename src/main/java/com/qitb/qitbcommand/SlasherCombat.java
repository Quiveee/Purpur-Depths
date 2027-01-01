package com.qitb.qitbcommand;

/** Abyssal Slasher tuning and damage rules. Plain numbers only, like SabreCombat. 20 ticks = 1 second. */
public final class SlasherCombat {
    public static final int CLEAVE_COOLDOWN_TICKS = 120; // 6s
    public static final int SURGE_COOLDOWN_TICKS = 200;  // 10s
    public static final int SEVER_COOLDOWN_TICKS = 360;  // 18s
    static final int SEVER_KILL_REFUND_TICKS = 140;      // 7s back, once per cast

    /** Hold right-click this long, then release, for Abyssal Execution. */
    public static final int SEVER_CHARGE_TICKS = 12;
    static final int SEVER_GRACE_TICKS = 2; // so lag does not rob a full bar

    static final int SEVER_IFRAME_TICKS = 16;
    static final int SLASH_DELAY_TICKS = 10; // cross-slash, after the blink
    static final int BURST_DELAY_TICKS = 18; // rift burst, after the blink

    static final double CLEAVE_RANGE = 10.0;
    static final double SURGE_RADIUS = 10.0;
    static final double SEVER_AIM_RANGE = 14.0;
    static final double SEVER_BLINK_RANGE = 9.0;
    static final double SEVER_BURST_RADIUS = 6.0;

    static final float CLEAVE_DAMAGE = 10.0F;
    static final float SURGE_DAMAGE = 12.0F;
    static final float BURST_DAMAGE = 10.0F;
    static final float SLASH_BASE = 16.0F;
    static final float SLASH_MISSING_HEALTH = 20.0F;
    static final float BOSS_HEALTH_SHARE = 0.04F;
    static final float BOSS_BONUS_CAP = 24.0F;
    static final float EXECUTE_THRESHOLD = 0.30F;
    static final float EXECUTE_MULTIPLIER = 1.75F;
    /** Anything this tough counts as a boss even without the c:bosses tag (Rift Shark, Kraken, Warden). */
    static final float BOSS_HEALTH = 100.0F;

    // CombatFxPayload fxType ids for this weapon. CombatFxClient reads these directly.
    public static final int FX_STATUS = 20;    // owner only: scale = cleave left, intensity = surge left, duration = sever left
    public static final int FX_CRESCENT = 21;  // cleave wave: yaw, intensity = pitch, scale = reach
    public static final int FX_SURGE = 22;     // scale = radius
    public static final int FX_SEVER_POSE = 23; // owner only
    public static final int FX_RIFT_MARK = 24; // closing seal on a victim
    public static final int FX_CROSS = 25;     // yaw, scale = size, intensity 1 = single hit cut
    public static final int FX_BURST = 26;     // scale = radius
    public static final int FX_BLINK = 27;     // yaw, intensity = pitch, scale = length

    static boolean executes(float health, float maxHealth) {
        return maxHealth > 0.0F && health / maxHealth <= EXECUTE_THRESHOLD;
    }

    static boolean bossSized(float maxHealth) {
        return maxHealth >= BOSS_HEALTH;
    }

    /** Cross-slash damage: grows with missing health, adds a capped slice of boss health, then executes. */
    static float slashDamage(float health, float maxHealth, boolean boss) {
        float fraction = maxHealth > 0.0F ? Math.clamp(health / maxHealth, 0.0F, 1.0F) : 1.0F;
        float damage = SLASH_BASE + SLASH_MISSING_HEALTH * (1.0F - fraction);
        if (boss) {
            damage += Math.min(BOSS_BONUS_CAP, BOSS_HEALTH_SHARE * maxHealth);
        }
        return executes(health, maxHealth) ? damage * EXECUTE_MULTIPLIER : damage;
    }

    static boolean fullyCharged(int heldTicks) {
        return heldTicks >= SEVER_CHARGE_TICKS - SEVER_GRACE_TICKS;
    }

    /** 0..1 of the way to an armed finisher. */
    public static float chargeProgress(float heldTicks) {
        return Math.clamp(heldTicks / SEVER_CHARGE_TICKS, 0.0F, 1.0F);
    }

    /** Ticks left on a timer; anything outside 0-max (stale data, changed world time) counts as ready. */
    static int remaining(long readyAt, long now, int max) {
        long left = readyAt - now;
        return left > 0 && left <= max ? (int) left : 0;
    }

    private SlasherCombat() {
    }
}
