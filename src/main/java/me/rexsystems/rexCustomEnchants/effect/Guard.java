package me.rexsystems.rexCustomEnchants.effect;

/**
 * Marks damage and block breaks done by effects, so they don't set off more
 * triggers (an area hit hitting again, vein mining mining again). Per thread,
 * so it is safe on Folia.
 */
public final class Guard {

    private static final ThreadLocal<Integer> DEPTH = ThreadLocal.withInitial(() -> 0);

    private Guard() {
    }

    public static boolean active() {
        return DEPTH.get() > 0;
    }

    public static void run(Runnable action) {
        DEPTH.set(DEPTH.get() + 1);
        try {
            action.run();
        } finally {
            DEPTH.set(DEPTH.get() - 1);
        }
    }
}
