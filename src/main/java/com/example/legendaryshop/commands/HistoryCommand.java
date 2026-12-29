package com.example.legendaryshop.commands;

import com.example.legendaryshop.LegendaryShop;
import com.example.legendaryshop.history.HistoryFormatter;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.List;
import java.util.Locale;
import org.bukkit.entity.Player;

public final class HistoryCommand implements CommandExecutor, TabCompleter {
    private final LegendaryShop plugin;

    public HistoryCommand(LegendaryShop plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatColor.RED + "Players use /history. Admins can use /ashopadmin history.");
            return true;
        }
        if (!player.hasPermission("aetherisshop.history")
                && !player.hasPermission("legendaryshop.use")) {
            player.sendMessage(ChatColor.RED + "You do not have permission to view shop history.");
            return true;
        }

        String filter = label.equalsIgnoreCase("buyhistory") ? "BUY"
                : label.equalsIgnoreCase("sellhistory") ? "SELL" : "ALL";
        int page = 1;
        if (args.length > 0) {
            if (isFilter(args[0])) {
                filter = args[0].toUpperCase(Locale.ROOT);
                if (args.length > 1) page = parsePage(args[1]);
            } else {
                page = parsePage(args[0]);
            }
        }

        final String selectedFilter = filter;
        final int selectedPage = page;
        plugin.getAuditManager().queryHistory(player.getUniqueId(), player.getName(), selectedFilter, selectedPage,
                result -> plugin.getSchedulerBridge().runForPlayer(player,
                        () -> HistoryFormatter.send(player, result), () -> { }));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return List.of("all", "buy", "sell").stream()
                    .filter(value -> value.startsWith(prefix)).toList();
        }
        if (args.length == 2 && isFilter(args[0])) return List.of("1", "2", "3", "4", "5");
        return List.of();
    }

    private boolean isFilter(String value) {
        return value.equalsIgnoreCase("all") || value.equalsIgnoreCase("buy") || value.equalsIgnoreCase("sell");
    }

    private int parsePage(String raw) {
        try {
            return Math.max(1, Integer.parseInt(raw));
        } catch (NumberFormatException ignored) {
            return 1;
        }
    }
}
