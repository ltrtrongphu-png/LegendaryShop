package com.example.legendaryshop.commands;

import com.example.legendaryshop.LegendaryShop;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Locale;

public final class WorthCommand implements CommandExecutor {
    private final LegendaryShop plugin;

    public WorthCommand(LegendaryShop plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command can only be used by a player.");
            return true;
        }
        if (!(player.hasPermission("aetherisshop.sell") || player.hasPermission("legendaryshop.sell"))) {
            player.sendMessage(ChatColor.RED + "You do not have permission to use inventory worth.");
            return true;
        }
        if (!plugin.getSellManager().isEnabled()) {
            player.sendMessage(ChatColor.RED + "The shop selling feature is currently disabled.");
            return true;
        }

        long itemCount = 0L;
        int stackCount = 0;
        double total = 0.0;
        for (ItemStack stack : player.getInventory().getStorageContents()) {
            if (stack == null || stack.getType() == Material.AIR || !plugin.getSellManager().isSellable(stack.getType())) {
                continue;
            }
            double contribution = plugin.getSellManager().getUnitPrice(stack.getType()) * stack.getAmount();
            if (!Double.isFinite(contribution) || contribution <= 0.0) continue;
            total += contribution;
            if (!Double.isFinite(total)) {
                player.sendMessage(ChatColor.RED + "Inventory sell value overflowed. No items were changed.");
                return true;
            }
            itemCount += stack.getAmount();
            stackCount++;
        }

        player.sendMessage(ChatColor.GOLD + "════ Inventory Sell Value ════");
        player.sendMessage(ChatColor.YELLOW + "Sellable items: " + ChatColor.WHITE + itemCount
                + ChatColor.GRAY + " across " + stackCount + " stacks");
        player.sendMessage(ChatColor.YELLOW + "Estimated sell value: " + ChatColor.GREEN + "$" + format(total));
        player.sendMessage(ChatColor.GRAY + "Estimate only. Nothing was sold or removed.");
        return true;
    }

    private String format(double value) {
        return String.format(Locale.ROOT, "%,.2f", value);
    }
}