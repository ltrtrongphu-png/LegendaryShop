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
    public ShopAdminCommand(LegendaryShop plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("aetherisshop.admin") && !sender.hasPermission("legendaryshop.admin")) {
            sender.sendMessage(ChatColor.RED + "You do not have permission to manage AetherisShop.");
            return true;
        }
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            sender.sendMessage(ChatColor.GOLD + "AetherisShop commands:");
            sender.sendMessage(ChatColor.YELLOW + "/ashopadmin reload " + ChatColor.GRAY + "- reload configuration and providers");
            sender.sendMessage(ChatColor.YELLOW + "/ashopadmin status " + ChatColor.GRAY + "- integration diagnostics");
            sender.sendMessage(ChatColor.YELLOW + "/ashopadmin analytics [player] " + ChatColor.GRAY + "- economy and player reports");
            sender.sendMessage(ChatColor.YELLOW + "/ashopadmin history [player] [page] " + ChatColor.GRAY + "- view buy/sell history");
            return true;
        }
        if (args[0].equalsIgnoreCase("reload")) {
            Runnable reload = () -> {
                plugin.reloadPluginConfiguration();
                Runnable reply = () -> sender.sendMessage(ChatColor.GREEN
                        + "AetherisShop configuration and integrations reloaded.");
                if (sender instanceof org.bukkit.entity.Player player) {
                    plugin.getSchedulerBridge().runForPlayer(player, reply, () -> { });
                } else {
                    reply.run();
                }
            };
            plugin.getSchedulerBridge().runGlobal(reload);
            return true;
        }
        if (args[0].equalsIgnoreCase("status")) {
            sender.sendMessage(ChatColor.GOLD + "AetherisShop " + plugin.getDescription().getVersion());
            sendStatus(sender, "Region scheduler support", plugin.getSchedulerBridge().hasRegionSchedulers());
            sendStatus(sender, "Vault economy", plugin.getEconomyManager().isAvailable());
            sendStatus(sender, "XShards", plugin.getShardsManager().isAvailable());
            sendStatus(sender, "PlaceholderAPI balance check", plugin.getShardsManager().isBalanceCheckAvailable());
            sendStatus(sender, "SmartSpawner", plugin.getSpawnerManager().isAvailable());
            sendStatus(sender, "Transaction audit", plugin.getConfig().getBoolean("security.audit-log-enabled", true));
            sender.sendMessage(ChatColor.GRAY + "Sellable materials loaded: " + plugin.getSellManager().getConfiguredMaterialCount());
            return true;
        }
        if (args[0].equalsIgnoreCase("analytics")) {
            if (args.length >= 2) plugin.getAnalyticsManager().sendPlayerAnalytics(sender, args[1]);
            else plugin.getAnalyticsManager().sendAnalytics(sender);
            return true;
        }
        if (args[0].equalsIgnoreCase("history")) {
            handleHistory(sender, args);
            return true;
        }
        sender.sendMessage(ChatColor.RED + "Unknown subcommand. Use /ashopadmin help.");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if ((!sender.hasPermission("aetherisshop.admin") && !sender.hasPermission("legendaryshop.admin")) || args.length != 1) {
            return List.of();
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        return List.of("help", "reload", "status", "analytics", "history").stream()
                .filter(value -> value.startsWith(prefix)).toList();
    }

    private void handleHistory(CommandSender sender, String[] args) {
        String playerName = null;
        String filter = "ALL";
        int page = 1;
        if (args.length >= 2) {
            if (isHistoryFilter(args[1])) {
                filter = args[1].toUpperCase(Locale.ROOT);
                if (args.length >= 3) page = parsePage(args[2]);
            } else {
                playerName = args[1];
                if (args.length >= 3 && isHistoryFilter(args[2])) {
                    filter = args[2].toUpperCase(Locale.ROOT);
                    if (args.length >= 4) page = parsePage(args[3]);
                } else if (args.length >= 3) {
                    page = parsePage(args[2]);
                }
            }
        }

        final String selectedPlayer = playerName;
        final String selectedFilter = filter;
        final int selectedPage = page;
        plugin.getAuditManager().queryHistory(null, selectedPlayer, selectedFilter, selectedPage, result -> {
            Runnable output = () -> com.example.legendaryshop.history.HistoryFormatter.send(sender, result);
            if (sender instanceof org.bukkit.entity.Player player) {
                plugin.getSchedulerBridge().runForPlayer(player, output, () -> { });
            } else {
                plugin.getSchedulerBridge().runGlobal(output);
            }
        });
    }

    private boolean isHistoryFilter(String value) {
        return value.equalsIgnoreCase("all") || value.equalsIgnoreCase("buy") || value.equalsIgnoreCase("sell");
    }

    private int parsePage(String raw) {
        try {
            return Math.max(1, Integer.parseInt(raw));
        } catch (NumberFormatException ignored) {
            return 1;
        }
    }

    private void sendStatus(CommandSender sender, String name, boolean available) {
        sender.sendMessage((available ? ChatColor.GREEN + "✔ " : ChatColor.RED + "✘ ")
                + ChatColor.WHITE + name + ChatColor.GRAY + (available ? " enabled" : " unavailable"));
    }
}
