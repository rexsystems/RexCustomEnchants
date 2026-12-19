package me.rexsystems.rexCustomEnchants.core;

import java.util.List;
import java.util.function.ToDoubleFunction;
import java.util.random.RandomGenerator;

/** Random rolls for books, dust, levels and weighted picks. */
public final class BookRoll {

    public enum Outcome { SUCCESS, FAIL, DESTROY }

    private BookRoll() {
    }

    /** A whole percent from min to max, both included. */
    public static int percent(int min, int max, RandomGenerator random) {
        int low = Rarity.clampPercent(Math.min(min, max));
        int high = Rarity.clampPercent(Math.max(min, max));
        return low + random.nextInt(high - low + 1);
    }

    /**
     * Rolls a book: success first, and only when that fails, the destroy chance.
     */
    public static Outcome outcome(int success, int destroy, RandomGenerator random) {
        if (random.nextInt(100) < Rarity.clampPercent(success)) {
            return Outcome.SUCCESS;
        }
        if (random.nextInt(100) < Rarity.clampPercent(destroy)) {
            return Outcome.DESTROY;
        }
        return Outcome.FAIL;
    }

    public static boolean chance(double percent, RandomGenerator random) {
        if (percent >= 100) {
            return true;
        }
        if (percent <= 0) {
            return false;
        }
        return random.nextDouble() * 100 < percent;
    }

    /**
     * A level from 1 to max. When {@code favorLow} is true, level 1 is the most
     * likely and the top level the least (weights max, max-1 ... 1).
     */
    public static int level(int max, boolean favorLow, RandomGenerator random) {
        if (max <= 1) {
            return 1;
        }
        if (!favorLow) {
            return 1 + random.nextInt(max);
        }
        int total = max * (max + 1) / 2;
        int roll = random.nextInt(total);
        for (int level = 1; level <= max; level++) {
            roll -= max - level + 1;
            if (roll < 0) {
                return level;
            }
        }
        return max;
    }

    public static <T> T pick(List<T> items, ToDoubleFunction<T> weight, RandomGenerator random) {
        double total = 0;
        for (T item : items) {
            total += Math.max(0, weight.applyAsDouble(item));
        }
        if (total <= 0) {
            return items.isEmpty() ? null : items.get(random.nextInt(items.size()));
        }
        double roll = random.nextDouble() * total;
        for (T item : items) {
            roll -= Math.max(0, weight.applyAsDouble(item));
            if (roll < 0) {
                return item;
            }
        }
        return items.get(items.size() - 1);
    }

    /** Adds dust to a book, never above 100. */
    public static int addDust(int success, int dust) {
        return Rarity.clampPercent(success + Math.max(0, dust));
    }
}
