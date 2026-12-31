package com.example.legendaryshop.commands;

import com.example.legendaryshop.LegendaryShop;
import com.example.legendaryshop.gui.MainShopGUI;
import com.example.legendaryshop.gui.ShopSearchGUI;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Arrays;

public class ShopCommand implements CommandExecutor {

    private final LegendaryShop plugin;
    private final ShopSearchGUI searchGUI;

    public ShopCommand(LegendaryShop plugin, ShopSearchGUI searchGUI) {
        this.plugin = plugin;
        this.searchGUI = searchGUI;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command can only be used by a player.");
            return true;
        }
        if (!(player.hasPermission("aetherisshop.use") || player.hasPermission("legendaryshop.use"))) {
            player.sendMessage(ChatColor.RED + "You do not have permission to use the shop.");
            return true;
        }

        if (args.length == 0) {
            new MainShopGUI(plugin).open(player);
            return true;
        }

        if (!args[0].equalsIgnoreCase("search") && !args[0].equalsIgnoreCase("find")) {
            player.sendMessage(ChatColor.RED + "Usage: /shop [search <keyword> [page]]");
            return true;
        }

        int end = args.length;
        int page = 1;
        if (end > 2 && args[end - 1].matches("\\d+")) {
            try {
                page = Integer.parseInt(args[end - 1]);
            } catch (NumberFormatException ignored) {
                player.sendMessage(ChatColor.RED + "Invalid page number.");
                return true;
            }
            end--;
        }

        if (end < 2) {
            player.sendMessage(ChatColor.YELLOW + "Usage: /shop search <keyword> [page]");
            return true;
        }

        String query = String.join(" ", Arrays.copyOfRange(args, 1, end)).trim();
        if (query.isBlank()) {
            player.sendMessage(ChatColor.YELLOW + "Enter an item name, material or category to search.");
            return true;
        }
        if (query.length() > 48) {
            player.sendMessage(ChatColor.RED + "Search text is too long (maximum 48 characters).");
            return true;
        }
        if (page < 1) {
            player.sendMessage(ChatColor.RED + "Page numbers start at 1.");
            return true;
        }

        searchGUI.open(player, query, page - 1);
        return true;
    }
}