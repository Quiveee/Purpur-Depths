package com.qitb.qitbcommand;

/** Charge meter, combo and i-frame rules for the Void-Trench Sabre. Plain numbers only, so it is easy to tune. */
public final class SabreCombat {
    public static final int MAX_CHARGE = 100;
    public static final int EXECUTE_COST = 100; // 0 makes every marked foe executable again
    static final int MELEE_CHARGE = 10;
    static final int RIFT_CHARGE = 8;    // per foe per rift hit
    static final int DASH_CHARGE = 10;   // per foe cut
    static final int DECAY_GRACE_TICKS = 200;
    static final int DECAY_TICKS_PER_POINT = 4;

    public static final int COMBO_STEPS = 3;
    static final int COMBO_MIN_GAP_TICKS = 8;
    public static final int COMBO_WINDOW_TICKS = 30;
    static final int TOO_SOON = -1;

    // Crescent slash ribbon VFX (client-only renderer in CombatFxClient)
    public static final int CRESCENT_FX = 15;
    public static final int CRESCENT_COLOR_CYAN = 0x6EF5EB;
    public static final int CRESCENT_COLOR_PURPLE = 0xC45CFF;
    public static final float CRESCENT_MELEE_SCALE = 3.2F;
    public static final float CRESCENT_FINISHER_SCALE = 4.8F;
    public static final float CRESCENT_DASH_SCALE = 4.2F;
    public static final int CRESCENT_MELEE_TICKS = 7;
    public static final int CRESCENT_FINISHER_TICKS = 9;

    static final int DASH_IFRAME_TICKS = 10;

    static int gain(int current, int amount) {
        return Math.max(0, Math.min(MAX_CHARGE, current + amount));
    }

    /** Only near-full swings charge the meter, so spam clicking is not a shortcut. */
    static int meleeCharge(float attackStrength) {
        return attackStrength >= 0.9F ? MELEE_CHARGE : 0;
    }

    /** What is left of the stored charge after this long without gaining any. */
    static int decayed(int stored, long idleTicks) {
        long lost = Math.max(0L, idleTicks - DECAY_GRACE_TICKS) / DECAY_TICKS_PER_POINT;
        return (int) Math.max(0L, Math.min(MAX_CHARGE, stored) - lost);
    }

    static boolean comboOpen(int stepsCast, long ticksSince) {
        return stepsCast > 0 && stepsCast < COMBO_STEPS && ticksSince >= 0 && ticksSince <= COMBO_WINDOW_TICKS;
    }

    /** The rift step (0-2) a cast would perform now, or TOO_SOON while the last one is still flying. */
    static int nextStep(int stepsCast, long ticksSince) {
        if (!comboOpen(stepsCast, ticksSince)) {
            return 0;
        }
        return ticksSince < COMBO_MIN_GAP_TICKS ? TOO_SOON : stepsCast;
    }

    static boolean invulnerable(long until, long now) {
        long left = until - now;
        return left > 0 && left <= DASH_IFRAME_TICKS;
    }

    private SabreCombat() {
    }
}
