package com.example.legendaryshop.premium;

import com.example.legendaryshop.LegendaryShop;
import com.example.legendaryshop.edition.EditionFeatures;
import com.example.legendaryshop.model.PurchaseContext;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class PremiumEditionFeatures extends EditionFeatures {
    private final File dataFile;
    private YamlConfiguration data;
    private final boolean licenseRequired;
    private final boolean licenseActive;
    private final String licenseStatus;

    public PremiumEditionFeatures(LegendaryShop plugin) {
        super(plugin);
        this.dataFile = new File(plugin.getDataFolder(), "premium-data.yml");
        this.data = YamlConfiguration.loadConfiguration(dataFile);
        this.licenseRequired = plugin.getConfig().getBoolean("license.required", false);

        PremiumLicenseVerifier.Verification verification = PremiumLicenseVerifier.verify(
                plugin.getConfig().getString("license.public-key", ""),
                plugin.getConfig().getString("license.token", ""));
        if (verification.valid()) {
            this.licenseActive = true;
            this.licenseStatus = "Valid for " + verification.licensee() + " (expires: " + verification.expiry() + ").";
        } else if (!licenseRequired) {
            this.licenseActive = true;
            this.licenseStatus = "Developer mode: license enforcement is disabled. " + verification.reason();
        } else {
            this.licenseActive = false;
            this.licenseStatus = verification.reason();
        }
    }

    @Override
    public boolean isPremiumEdition() {
        return true;
    }

    private boolean featuresEnabled() {
        return licenseActive;
    }

    @Override
    public double getUnitPrice(Player player, PurchaseContext context) {
        double base = context.getPrice();
        if (!featuresEnabled()) return base;

        ConfigurationSection discounts = plugin.getConfig().getConfigurationSection("premium.discounts");
        if (discounts == null) return base;
        double bestPercent = 0.0;
        for (String permission : discounts.getKeys(false)) {
            if (!player.hasPermission(permission)) continue;
            double percent = discounts.getDouble(permission, 0.0);
            if (Double.isFinite(percent)) bestPercent = Math.max(bestPercent, Math.min(75.0, Math.max(0.0, percent)));
        }
        return base * (1.0 - bestPercent / 100.0);
    }

    @Override
    public String validatePurchase(Player player, PurchaseContext context, int quantity, double total) {
        if (!featuresEnabled()) return null;

        int itemLimit = plugin.getConfig().getInt("premium.purchase.max-quantity-per-item", 0);
        if (itemLimit > 0 && quantity > itemLimit) {
            return "Premium policy: maximum quantity for one purchase is " + itemLimit + ".";
        }

        String currency = currencyKey(context.getCurrency());
        double dailyLimit = plugin.getConfig().getDouble("premium.purchase.daily-" + currency + "-limit", 0.0);
        if (!Double.isFinite(dailyLimit) || dailyLimit <= 0.0) return null;

        String key = dailyKey(player) + "." + currency;
        double spent = data.getDouble(key, 0.0);
        if (spent + total > dailyLimit + 0.000001) {
            return "Premium daily " + currency + " spending limit reached. Remaining: "
                    + formatNumber(Math.max(0.0, dailyLimit - spent)) + ".";
        }
        return null;
    }

    @Override
    public void recordPurchase(Player player, PurchaseContext context, int quantity, double total) {
        if (!featuresEnabled()) return;

        String currency = currencyKey(context.getCurrency());
        String daily = dailyKey(player) + "." + currency;
        data.set(daily, data.getDouble(daily, 0.0) + total);
        data.set("analytics.purchase-count", data.getLong("analytics.purchase-count", 0L) + 1L);
        data.set("analytics.gross." + currency,
                data.getDouble("analytics.gross." + currency, 0.0) + total);

        String itemKey = safeKey(context.getCategory() + "-" + context.getItemId());
        data.set("analytics.items." + itemKey,
                data.getLong("analytics.items." + itemKey, 0L) + quantity);
        saveData();
    }

    @Override
    public void recordSale(Player player, String item, int quantity, double total) {
        if (!featuresEnabled()) return;
        data.set("analytics.sale-count", data.getLong("analytics.sale-count", 0L) + 1L);
        data.set("analytics.sell-payout", data.getDouble("analytics.sell-payout", 0.0) + total);
        saveData();
    }

    @Override
    public void sendAnalytics(CommandSender sender) {
        if (!featuresEnabled()) {
            sender.sendMessage(ChatColor.RED + "Premium features are locked: " + licenseStatus);
            return;
        }
        sender.sendMessage(ChatColor.GOLD + "LegendaryShop Premium analytics");
        sender.sendMessage(ChatColor.YELLOW + "Successful purchases: " + data.getLong("analytics.purchase-count", 0L));
        sender.sendMessage(ChatColor.YELLOW + "Money spent: $" + formatNumber(data.getDouble("analytics.gross.money", 0.0)));
        sender.sendMessage(ChatColor.YELLOW + "Shards spent: " + formatNumber(data.getDouble("analytics.gross.shards", 0.0)));
        sender.sendMessage(ChatColor.YELLOW + "Sell transactions: " + data.getLong("analytics.sale-count", 0L));
        sender.sendMessage(ChatColor.YELLOW + "Total sell payouts: $" + formatNumber(data.getDouble("analytics.sell-payout", 0.0)));

        ConfigurationSection items = data.getConfigurationSection("analytics.items");
        if (items != null && !items.getKeys(false).isEmpty()) {
            List<String> top = items.getKeys(false).stream()
                    .sorted(Comparator.comparingLong((String key) -> items.getLong(key)).reversed())
                    .limit(5).toList();
            sender.sendMessage(ChatColor.GOLD + "Top purchased items:");
            for (String key : top) {
                sender.sendMessage(ChatColor.GRAY + " • " + key.replace('-', ' ') + " x" + items.getLong(key));
            }
        }
    }

    @Override
    public void sendLicenseStatus(CommandSender sender) {
        sender.sendMessage(ChatColor.GOLD + "LegendaryShop Premium license");
        sender.sendMessage((licenseActive ? ChatColor.GREEN : ChatColor.RED) + licenseStatus);
        sender.sendMessage(ChatColor.GRAY + "Enforcement: " + (licenseRequired ? "required" : "developer mode"));
    }

    private String dailyKey(Player player) {
        return "daily." + player.getUniqueId() + "." + LocalDate.now(ZoneOffset.UTC);
    }

    private String safeKey(String raw) {
        return raw.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]", "_");
    }

    private void saveData() {
        File temporary = new File(dataFile.getParentFile(), dataFile.getName() + ".tmp");
        try {
            dataFile.getParentFile().mkdirs();
            data.save(temporary);
            try {
                Files.move(temporary.toPath(), dataFile.toPath(),
                        StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException unsupportedAtomicMove) {
                Files.move(temporary.toPath(), dataFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException exception) {
            plugin.getLogger().severe("Could not save Premium analytics data: " + exception.getMessage());
        }
    }

    private String formatNumber(double value) {
        return String.format(Locale.ROOT, "%,.2f", value);
    }
}
