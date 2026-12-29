package com.example.legendaryshop.commands;

import com.example.legendaryshop.LegendaryShop;
import com.example.legendaryshop.gui.HistoryGUI;
import com.example.legendaryshop.history.HistoryFormatter;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;

public final class HistoryCommand implements CommandExecutor, TabCompleter {
    private final LegendaryShop plugin;
    private final HistoryGUI historyGUI;

    public HistoryCommand(LegendaryShop plugin, HistoryGUI historyGUI) {
        this.plugin = plugin;
        this.historyGUI = historyGUI;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatColor.RED + "Players use /history. Admins can use /ashopadmin history.");
            return true;
        }
        if (!player.hasPermission("aetherisshop.history")) {
            player.sendMessage(ChatColor.RED + "You do not have permission to view shop history.");
            return true;
        }

        String filter = label.equalsIgnoreCase("buyhistory") ? "BUY"
                : label.equalsIgnoreCase("sellhistory") ? "SELL" : "ALL";
        if (args.length > 0 && args[0].equalsIgnoreCase("gui")) {
            String guiFilter = args.length > 1 && isFilter(args[1])
                    ? args[1].toUpperCase(Locale.ROOT) : filter;
            int guiPage = args.length > 2 ? parsePage(args[2]) : 1;
            historyGUI.open(player, guiFilter, guiPage);
            return true;
        }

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
            return List.of("gui", "all", "buy", "sell").stream()
                    .filter(value -> value.startsWith(prefix)).toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("gui")) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            return List.of("all", "buy", "sell").stream()
                    .filter(value -> value.startsWith(prefix)).toList();
        }
        if (args.length == 2 && isFilter(args[0])) return List.of("1", "2", "3", "4", "5");
        if (args.length == 3 && args[0].equalsIgnoreCase("gui")) return List.of("1", "2", "3", "4", "5");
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
