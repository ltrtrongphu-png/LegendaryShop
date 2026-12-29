package com.example.legendaryshop.managers;

import com.example.legendaryshop.LegendaryShop;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;

public final class EconomyManager {
    private final LegendaryShop plugin;
    private volatile Economy economy;

    public EconomyManager(LegendaryShop plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        economy = null;
        if (!plugin.getServer().getPluginManager().isPluginEnabled("Vault")) {
            plugin.getLogger().warning("Vault is not enabled; money transactions are unavailable.");
            return;
        }
        RegisteredServiceProvider<Economy> registration =
                plugin.getServer().getServicesManager().getRegistration(Economy.class);
        if (registration == null || registration.getProvider() == null) {
            plugin.getLogger().warning("No economy provider is registered with Vault.");
            return;
        }
        economy = registration.getProvider();
    }

    public boolean isAvailable() {
        return economy != null;
    }

    public double getBalance(Player player) {
        if (!isAvailable()) return 0.0;
        try {
            return economy.getBalance((OfflinePlayer) player);
        } catch (RuntimeException exception) {
            plugin.getLogger().warning("Could not read balance for " + player.getName() + ": " + exception.getMessage());
            return 0.0;
        }
    }

    public boolean has(Player player, double amount) {
        if (!isAvailable() || !Double.isFinite(amount) || amount < 0.0) return false;
        try {
            return economy.has((OfflinePlayer) player, amount);
        } catch (RuntimeException exception) {
            plugin.getLogger().warning("Could not check balance for " + player.getName() + ": " + exception.getMessage());
            return false;
        }
    }

    public boolean withdraw(Player player, double amount) {
        if (!isValidTransaction(amount) || !isAvailable()) return false;
        try {
            EconomyResponse response = economy.withdrawPlayer((OfflinePlayer) player, amount);
            return response != null && response.transactionSuccess();
        } catch (RuntimeException exception) {
            plugin.getLogger().severe("Vault withdrawal failed for " + player.getName() + ": " + exception.getMessage());
            return false;
        }
    }

    public boolean deposit(Player player, double amount) {
        if (!isValidTransaction(amount) || !isAvailable()) return false;
        try {
            EconomyResponse response = economy.depositPlayer((OfflinePlayer) player, amount);
            return response != null && response.transactionSuccess();
        } catch (RuntimeException exception) {
            plugin.getLogger().severe("Vault deposit failed for " + player.getName() + ": " + exception.getMessage());
            return false;
        }
    }

    private boolean isValidTransaction(double amount) {
        return Double.isFinite(amount) && amount > 0.0;
    }
}
