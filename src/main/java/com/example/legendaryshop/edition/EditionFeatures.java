package com.example.legendaryshop.edition;

import com.example.legendaryshop.LegendaryShop;
import com.example.legendaryshop.model.CurrencyType;
import com.example.legendaryshop.model.PurchaseContext;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class EditionFeatures {
    protected final LegendaryShop plugin;

    public EditionFeatures(LegendaryShop plugin) {
        this.plugin = plugin;
    }

    public boolean isPremiumEdition() {
        return false;
    }

    public boolean isLicenseActive() {
        return true;
    }

    public boolean isLicenseRequired() {
        return false;
    }

    public String getLicenseStatus() {
        return "No license required.";
    }

    public String getServerFingerprint() {
        return "Not applicable.";
    }

    public double getUnitPrice(Player player, PurchaseContext context) {
        return context.getPrice();
    }

    public String validatePurchase(Player player, PurchaseContext context, int quantity, double total) {
        return null;
    }

    public void recordPurchase(Player player, PurchaseContext context, int quantity, double total) {
    }

    public void recordSale(Player player, String item, int quantity, double total) {
    }

    public void sendAnalytics(CommandSender sender) {
        sender.sendMessage("§cAnalytics nâng cao chỉ có trong LegendaryShop Premium.");
    }

    public void sendPlayerAnalytics(CommandSender sender, String playerName) {
        sendAnalytics(sender);
    }

    public void sendLicenseStatus(CommandSender sender) {
        sender.sendMessage("§7Bản Standard không cần license Premium.");
    }

    protected String currencyKey(CurrencyType currency) {
        return currency == CurrencyType.MONEY ? "money" : "shards";
    }
}
