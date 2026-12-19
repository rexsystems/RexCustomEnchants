package me.rexsystems.rexCustomEnchants.hook;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;

/** Talks to Vault. Only created when Vault is installed. Finds the economy lazily, since it may load after us. */
public final class VaultHook {

    private Economy economy;

    public boolean ready() {
        if (economy != null) {
            return true;
        }
        RegisteredServiceProvider<Economy> provider = Bukkit.getServicesManager().getRegistration(Economy.class);
        if (provider != null) {
            economy = provider.getProvider();
        }
        return economy != null;
    }

    public boolean has(OfflinePlayer player, double amount) {
        return ready() && economy.has(player, amount);
    }

    public boolean withdraw(OfflinePlayer player, double amount) {
        return ready() && economy.withdrawPlayer(player, amount).transactionSuccess();
    }

    public void deposit(OfflinePlayer player, double amount) {
        if (ready()) {
            economy.depositPlayer(player, amount);
        }
    }
}
