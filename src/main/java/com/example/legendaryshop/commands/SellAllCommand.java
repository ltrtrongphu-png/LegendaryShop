package com.example.legendaryshop.commands;

import com.example.legendaryshop.LegendaryShop;
import com.example.legendaryshop.managers.EconomyManager;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.Locale;

public final class SellAllCommand implements CommandExecutor {
    private final LegendaryShop plugin;

    public SellAllCommand(LegendaryShop plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command can only be used by a player.");
            return true;
        }
        if (!(player.hasPermission("aetherisshop.sell") || player.hasPermission("legendaryshop.sell"))) {
            player.sendMessage(ChatColor.RED + "You do not have permission to use this command.");
            return true;
        }
        if (!plugin.getSellManager().isEnabled()) {
            player.sendMessage(plugin.sellMsg("disabled"));
            return true;
        }

        EconomyManager economy = plugin.getEconomyManager();
        if (!economy.isAvailable()) {
            player.sendMessage(ChatColor.RED + "Selling is unavailable because Vault or an economy provider is not enabled.");
            return true;
        }

        PlayerInventory inventory = player.getInventory();
        ItemStack[] contents = inventory.getStorageContents();
        ItemStack[] updatedContents = contents.clone();
        double total = 0.0;
        int stacksSold = 0;
        int itemsSold = 0;

        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (item == null || item.getType() == Material.AIR
                    || !plugin.getSellManager().isSellable(item.getType())) continue;

            total += plugin.getSellManager().getUnitPrice(item.getType()) * item.getAmount();
            if (!Double.isFinite(total)) {
                player.sendMessage(ChatColor.RED + "Sale total is invalid. No items were removed.");
                return true;
            }
            stacksSold++;
            itemsSold += item.getAmount();
            updatedContents[slot] = null;
        }

        if (stacksSold == 0 || total <= 0.0) {
            player.sendMessage(plugin.sellMsg("nothing-to-sell"));
            return true;
        }
        if (!plugin.getProtectionManager().tryAcquire(player, "sell-all")) return true;
        if (!economy.deposit(player, total)) {
            player.sendMessage(ChatColor.RED + "Payment failed. Your items were not removed.");
            return true;
        }

        inventory.setStorageContents(updatedContents);
        plugin.getAnalyticsManager().recordSale(player, "sell-all", itemsSold, total);
        plugin.getAuditManager().record("SELL_ALL", player, "sell-all", itemsSold, "MONEY", total);
        player.sendMessage(plugin.sellMsg("sold-all")
                .replace("%count%", String.valueOf(stacksSold))
                .replace("%price%", formatNumber(total)));
        plugin.playSellSound(player);
        return true;
    }

    private String formatNumber(double value) {
        return value == Math.floor(value)
                ? String.format(Locale.ROOT, "%,d", (long) value)
                : String.format(Locale.ROOT, "%,.2f", value);
    }
}
