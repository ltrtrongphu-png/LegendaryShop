package com.example.legendaryshop.managers;

import com.example.legendaryshop.LegendaryShop;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public final class ShardsManager {
    private final LegendaryShop plugin;

    public ShardsManager(LegendaryShop plugin) {
        this.plugin = plugin;
    }

    public void reload() {
        // Availability is checked dynamically so a reload can recover after integrations change.
    }

    public boolean isAvailable() {
        return plugin.getServer().getPluginManager().isPluginEnabled("XShards");
    }

    public boolean isBalanceCheckAvailable() {
        return isAvailable() && plugin.getServer().getPluginManager().isPluginEnabled("PlaceholderAPI");
    }

    /** Returns -1 when the configured balance placeholder cannot be parsed. */
    public double getBalance(Player player) {
        if (!isBalanceCheckAvailable()) return -1.0;
        String placeholder = plugin.getConfig().getString(
                "integrations.xshards.balance-placeholder", "%xshards_playershards%");
        try {
            String parsed = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(player, placeholder);
            if (parsed == null) return -1.0;
            String numeric = parsed.replaceAll("[^0-9.\\-]", "");
            if (numeric.isEmpty()) return -1.0;
            double balance = Double.parseDouble(numeric);
            return Double.isFinite(balance) && balance >= 0.0 ? balance : -1.0;
        } catch (RuntimeException exception) {
            plugin.getLogger().warning("Could not parse the XShards balance placeholder: " + exception.getMessage());
            return -1.0;
        }
    }

    /**
     * Removes an integer amount. When PlaceholderAPI is available, the balance must
     * decrease by the requested amount before the purchase is treated as paid.
     */
    public boolean withdraw(Player player, double amount) {
        if (!isAvailable() || !isPositiveInteger(amount)) return false;
        long roundedAmount = Math.round(amount);
        if (!isBalanceCheckAvailable()) {
            if (!plugin.getConfig().getBoolean("security.allow-unverified-shard-withdrawal", false)) {
                plugin.getLogger().warning("Blocked XShards purchase for " + player.getName()
                        + ": balance verification is unavailable. Install PlaceholderAPI or explicitly opt in "
                        + "to security.allow-unverified-shard-withdrawal.");
                return false;
            }
            plugin.getLogger().warning("Using unverified XShards withdrawal for " + player.getName()
                    + "; only command dispatch can be checked.");
            return runCommand("integrations.xshards.remove-command", player, roundedAmount);
        }

        double before = getBalance(player);
        if (before < 0.0 || before + 0.000001 < roundedAmount) return false;
        if (!runCommand("integrations.xshards.remove-command", player, roundedAmount)) return false;

        double after = getBalance(player);
        if (after < 0.0 || before - after + 0.000001 < roundedAmount) {
            plugin.getLogger().severe("XShards withdrawal could not be verified for " + player.getName()
                    + ". No item was delivered; inspect remove-command and balance-placeholder.");
            return false;
        }
        return true;
    }

    public boolean give(Player player, double amount) {
        if (!isAvailable() || !isPositiveInteger(amount)) return false;
        return runCommand("integrations.xshards.give-command", player, Math.round(amount));
    }

    private boolean runCommand(String path, Player player, long amount) {
        String template = plugin.getConfig().getString(path);
        if ((template == null || template.isBlank())
                && path.equals("integrations.xshards.remove-command")
                && plugin.getConfig().getString("integrations.xshards.take-command") != null) {
            plugin.getLogger().warning("Using legacy config key integrations.xshards.take-command; rename it to remove-command.");
            template = plugin.getConfig().getString("integrations.xshards.take-command");
        }
        if (template == null || template.isBlank()
                || !template.contains("%player%") || !template.contains("%amount%")) {
            plugin.getLogger().severe("Missing or invalid XShards command template: " + path);
            return false;
        }
        String command = template.replace("%player%", player.getName())
                .replace("%amount%", Long.toString(amount));
        return Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command);
    }

    private boolean isPositiveInteger(double amount) {
        return Double.isFinite(amount) && amount > 0.0
                && Math.abs(amount - Math.rint(amount)) < 0.000001;
    }
}
