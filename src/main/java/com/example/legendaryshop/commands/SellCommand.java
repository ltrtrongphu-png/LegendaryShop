package com.example.legendaryshop.commands;

import com.example.legendaryshop.LegendaryShop;
import com.example.legendaryshop.gui.GuiUtil;
import com.example.legendaryshop.managers.EconomyManager;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Locale;

public final class SellCommand implements CommandExecutor {
    private final LegendaryShop plugin;

    public SellCommand(LegendaryShop plugin) {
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

        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand.getType() == Material.AIR) {
            player.sendMessage(plugin.sellMsg("nothing-in-hand"));
            return true;
        }
        Material material = hand.getType();
        if (!plugin.getSellManager().isSellable(material)) {
            player.sendMessage(plugin.sellMsg("not-sellable"));
            return true;
        }

        int amount = hand.getAmount();
        double total = plugin.getSellManager().getUnitPrice(material) * amount;
        if (!Double.isFinite(total) || total <= 0.0) {
            player.sendMessage(ChatColor.RED + "This item has an invalid sell price. Contact an administrator.");
            return true;
        }
        if (!plugin.getProtectionManager().tryAcquire(player, "sell")) return true;
        if (!economy.deposit(player, total)) {
            player.sendMessage(ChatColor.RED + "Payment failed. Your items were not removed.");
            return true;
        }

        player.getInventory().setItemInMainHand(new ItemStack(Material.AIR));
        plugin.getAnalyticsManager().recordSale(player, material.name(), amount, total);
        plugin.getAuditManager().record("SELL_HAND", player, material.name(), amount, "MONEY", total);
        player.sendMessage(plugin.sellMsg("sold-hand")
                .replace("%amount%", String.valueOf(amount))
                .replace("%item%", GuiUtil.properCase(material.name()))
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
