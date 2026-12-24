package com.example.legendaryshop.commands;

import com.example.legendaryshop.LegendaryShop;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.List;
import java.util.Locale;

public final class ShopAdminCommand implements CommandExecutor, TabCompleter {
    private final LegendaryShop plugin;

    public ShopAdminCommand(LegendaryShop plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("legendaryshop.admin")) {
            sender.sendMessage(ChatColor.RED + "You do not have permission to use this command.");
            return true;
        }
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            sender.sendMessage(ChatColor.GOLD + "LegendaryShop commands:");
            sender.sendMessage(ChatColor.YELLOW + "/lsadmin reload " + ChatColor.GRAY + "- reload configuration and providers");
            sender.sendMessage(ChatColor.YELLOW + "/lsadmin status " + ChatColor.GRAY + "- integration diagnostics");
            return true;
        }
        if (args[0].equalsIgnoreCase("reload")) {
            plugin.reloadPluginConfiguration();
            sender.sendMessage(ChatColor.GREEN + "LegendaryShop configuration and integrations reloaded.");
            return true;
        }
        if (args[0].equalsIgnoreCase("status")) {
            sender.sendMessage(ChatColor.GOLD + "LegendaryShop " + plugin.getDescription().getVersion());
            sendStatus(sender, "Vault economy", plugin.getEconomyManager().isAvailable());
            sendStatus(sender, "XShards", plugin.getShardsManager().isAvailable());
            sendStatus(sender, "PlaceholderAPI balance check", plugin.getShardsManager().isBalanceCheckAvailable());
            sendStatus(sender, "SmartSpawner", plugin.getSpawnerManager().isAvailable());
            sender.sendMessage(ChatColor.GRAY + "Sellable materials loaded: "
                    + plugin.getSellManager().getConfiguredMaterialCount());
            return true;
        }
        sender.sendMessage(ChatColor.RED + "Unknown subcommand. Use /lsadmin help.");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("legendaryshop.admin") || args.length != 1) return List.of();
        String prefix = args[0].toLowerCase(Locale.ROOT);
        return List.of("help", "reload", "status").stream()
                .filter(value -> value.startsWith(prefix))
                .toList();
    }

    private void sendStatus(CommandSender sender, String name, boolean available) {
        sender.sendMessage((available ? ChatColor.GREEN + "✔ " : ChatColor.RED + "✘ ")
                + ChatColor.WHITE + name + ChatColor.GRAY
                + (available ? " enabled" : " unavailable"));
    }
}
