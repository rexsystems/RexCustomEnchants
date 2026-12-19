package me.rexsystems.rexCustomEnchants.hook;

import me.rexsystems.rexCustomEnchants.RexCustomEnchants;
import me.rexsystems.rexCustomEnchants.config.Currency;
import org.bukkit.entity.Player;

/** Charges players in the configured currency: experience levels, experience points or Vault money. */
public final class Wallet {

    public enum Result { OK, TOO_POOR, NO_ECONOMY }

    private final RexCustomEnchants plugin;

    public Wallet(RexCustomEnchants plugin) {
        this.plugin = plugin;
    }

    public boolean has(Player player, double amount) {
        if (amount <= 0) {
            return true;
        }
        return switch (plugin.settings().currency) {
            case EXP_LEVELS -> player.getLevel() >= (int) Math.ceil(amount);
            case EXP_POINTS -> totalPoints(player) >= (int) Math.ceil(amount);
            case VAULT -> plugin.vault() != null && plugin.vault().has(player, amount);
        };
    }

    public Result charge(Player player, double amount) {
        if (amount <= 0) {
            return Result.OK;
        }
        Currency currency = plugin.settings().currency;
        if (currency == Currency.VAULT && (plugin.vault() == null || !plugin.vault().ready())) {
            return Result.NO_ECONOMY;
        }
        if (!has(player, amount)) {
            return Result.TOO_POOR;
        }
        int whole = (int) Math.ceil(amount);
        switch (currency) {
            case EXP_LEVELS -> player.setLevel(player.getLevel() - whole);
            case EXP_POINTS -> {
                int left = totalPoints(player) - whole;
                player.setLevel(0);
                player.setExp(0);
                player.setTotalExperience(0);
                player.giveExp(left);
            }
            case VAULT -> {
                if (!plugin.vault().withdraw(player, amount)) {
                    return Result.TOO_POOR;
                }
            }
        }
        return Result.OK;
    }

    /** Experience points the player has, worked out from level and bar (the server's total can drift). */
    static int totalPoints(Player player) {
        int level = player.getLevel();
        int points = pointsForLevel(level);
        points += Math.round(player.getExp() * pointsToNext(level));
        return points;
    }

    static int pointsForLevel(int level) {
        if (level <= 16) {
            return level * level + 6 * level;
        }
        if (level <= 31) {
            return (int) (2.5 * level * level - 40.5 * level + 360);
        }
        return (int) (4.5 * level * level - 162.5 * level + 2220);
    }

    static int pointsToNext(int level) {
        if (level <= 15) {
            return 2 * level + 7;
        }
        if (level <= 30) {
            return 5 * level - 38;
        }
        return 9 * level - 158;
    }
}
