package com.example.legendaryshop.commands;

import com.example.legendaryshop.LegendaryShop;
import com.example.legendaryshop.history.HistoryFormatter;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class HistoryCommand implements CommandExecutor {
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

        String filter = "ALL";
        int page = 1;
        if (args.length > 0) {
            if (isFilter(args[0])) {
                filter = args[0].toUpperCase(java.util.Locale.ROOT);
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
