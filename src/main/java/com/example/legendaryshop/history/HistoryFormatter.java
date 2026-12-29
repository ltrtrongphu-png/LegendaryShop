package com.example.legendaryshop.history;

import com.example.legendaryshop.security.TransactionAuditManager;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class HistoryFormatter {
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM HH:mm", Locale.ROOT).withZone(ZoneId.systemDefault());

    private HistoryFormatter() { }

    public static void send(CommandSender sender, TransactionAuditManager.HistoryPage page) {
        String filterLabel = page.filter().equals("BUY") ? "PURCHASES"
                : page.filter().equals("SELL") ? "SALES" : "BUY / SELL";
        sender.sendMessage(ChatColor.GOLD + "════ AetherisShop History: " + filterLabel + " ════");
        if (page.totalEntries() == 0) {
            sender.sendMessage(ChatColor.GRAY + "No transaction history was found.");
            sender.sendMessage(ChatColor.GRAY + "History is saved from successful purchases and sales only.");
            return;
        }
        sender.sendMessage(ChatColor.GRAY + "Player: " + page.playerName()
                + "  |  Entries: " + page.totalEntries()
                + "  |  Page: " + page.page() + "/" + page.pages());

        for (TransactionAuditManager.HistoryEntry entry : page.entries()) {
            boolean purchase = entry.event().equalsIgnoreCase("PURCHASE");
            String type = purchase ? ChatColor.GREEN + "BUY" : ChatColor.GOLD + "SELL";
            String item = entry.item().replace('_', ' ').replace('-', ' ');
            String currency = entry.currency().equalsIgnoreCase("MONEY") ? "$" : " Shards";
            String total = entry.currency().equalsIgnoreCase("MONEY")
                    ? "$" + formatNumber(entry.total())
                    : formatNumber(entry.total()) + " Shards";
            sender.sendMessage(ChatColor.DARK_GRAY + DATE_FORMAT.format(entry.timestamp()) + " "
                    + type + ChatColor.GRAY + "  " + entry.quantity() + "x " + item
                    + ChatColor.GRAY + "  •  " + ChatColor.YELLOW + total);
        }

        sender.sendMessage(ChatColor.GRAY + "Page " + page.page() + "/" + page.pages()
                + " — use /history " + (page.filter().equals("ALL") ? "" : page.filter().toLowerCase(Locale.ROOT) + " ")
                + (page.page() < page.pages() ? page.page() + 1 : 1) + " for navigation.");
    }

    private static String formatNumber(double value) {
        return String.format(Locale.ROOT, "%,.2f", value);
    }
}
