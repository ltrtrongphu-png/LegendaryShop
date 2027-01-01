package com.example.legendaryshop.managers;

import com.example.legendaryshop.LegendaryShop;
import org.bukkit.entity.Player;

import java.util.function.Consumer;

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

    public void withdrawAsync(Player player, double amount, Consumer<Boolean> callback, Runnable retired) {
        if (!isAvailable() || !isPositiveInteger(amount)) {
            callback.accept(false);
            return;
        }
        long rounded = Math.round(amount);
        boolean verifyBalance = isBalanceCheckAvailable();
        if (!verifyBalance
                && !plugin.getConfig().getBoolean("security.allow-unverified-shard-withdrawal", false)) {
            plugin.getLogger().warning("Blocked XShards purchase for " + player.getName()
                    + ": balance verification is unavailable.");
            callback.accept(false);
            return;
        }

        double before = verifyBalance ? getBalance(player) : -1.0;
        if (verifyBalance && (before < 0.0 || before + 0.000001 < rounded)) {
            callback.accept(false);
            return;
        }
        String command = buildCommand("integrations.xshards.remove-command", player, rounded);
        if (command == null) {
            callback.accept(false);
            return;
        }

        plugin.getSchedulerBridge().dispatchConsole(player, command, accepted -> {
            if (!accepted) {
                callback.accept(false);
                return;
            }
            if (!verifyBalance) {
                callback.accept(true);
                return;
            }
            double after = getBalance(player);
            boolean withdrawn = after >= 0.0 && before - after + 0.000001 >= rounded;
            if (!withdrawn) {
                plugin.getLogger().severe("XShards withdrawal could not be verified for " + player.getName()
                        + ". No item was delivered; inspect the command and balance placeholder.");
            }
            callback.accept(withdrawn);
        }, retired);
    }

    public void giveAsync(Player player, double amount, Consumer<Boolean> callback, Runnable retired) {
        if (!isAvailable() || !isPositiveInteger(amount)) {
            callback.accept(false);
            return;
        }
        String command = buildCommand("integrations.xshards.give-command", player, Math.round(amount));
        if (command == null) {
            callback.accept(false);
            return;
        }
        plugin.getSchedulerBridge().dispatchConsole(player, command, callback, retired);
    }

    private String buildCommand(String path, Player player, long amount) {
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
            return null;
        }
        return template.replace("%player%", player.getName()).replace("%amount%", Long.toString(amount));
    }

    private boolean isPositiveInteger(double amount) {
        return Double.isFinite(amount) && amount > 0.0
                && amount == Math.rint(amount) && amount <= 0x1.0p53;
    }
}
