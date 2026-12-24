package com.example.legendaryshop.premium;

import com.example.legendaryshop.LegendaryShop;
import com.example.legendaryshop.edition.EditionFeatures;
import com.example.legendaryshop.model.PurchaseContext;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class PremiumEditionFeatures extends EditionFeatures {
    private final File dataFile;
    private final YamlConfiguration data;
    private final boolean licenseRequired;
    private final boolean licenseActive;
    private final String licenseStatus;
    private final String serverFingerprint;

    public PremiumEditionFeatures(LegendaryShop plugin) {
        super(plugin);
        this.dataFile = new File(plugin.getDataFolder(), "premium-data.yml");
        this.data = YamlConfiguration.loadConfiguration(dataFile);
        this.licenseRequired = true;
        this.serverFingerprint = PremiumLicenseVerifier.createServerFingerprint(plugin);
        plugin.getLogger().info("LegendaryShop Premium server fingerprint: " + serverFingerprint);

        PremiumLicenseVerifier.Verification verification = PremiumLicenseVerifier.verify(
                plugin.getConfig().getString("license.public-key", ""),
                plugin.getConfig().getString("license.token", ""),
                serverFingerprint);
        if (verification.valid()) {
            this.licenseActive = true;
            this.licenseStatus = "Valid for " + verification.licensee()
                    + " (expires: " + verification.expiry() + ").";
        } else {
            this.licenseActive = false;
            this.licenseStatus = verification.reason();
        }
    }

    @Override
    public boolean isPremiumEdition() {
        return true;
    }

    @Override
    public boolean isLicenseActive() {
        return licenseActive;
    }

    @Override
    public boolean isLicenseRequired() {
        return licenseRequired;
    }

    @Override
    public String getLicenseStatus() {
        return licenseStatus;
    }

    @Override
    public String getServerFingerprint() {
        return serverFingerprint;
    }

    @Override
    public void recordPurchase(Player player, PurchaseContext context, int quantity, double total) {
        if (!licenseActive || player == null || context == null || quantity < 1 || !Double.isFinite(total)) return;

        String currency = currencyKey(context.getCurrency());
        data.set("analytics.purchase-count", data.getLong("analytics.purchase-count", 0L) + 1L);
        data.set("analytics.gross." + currency,
                data.getDouble("analytics.gross." + currency, 0.0) + total);

        String itemKey = safeKey(context.getCategory() + "-" + context.getItemId());
        data.set("analytics.items." + itemKey,
                data.getLong("analytics.items." + itemKey, 0L) + quantity);
        String categoryKey = safeKey(context.getCategory());
        data.set("analytics.categories." + categoryKey,
                data.getLong("analytics.categories." + categoryKey, 0L) + quantity);

        String playerPath = "analytics.players." + player.getUniqueId();
        data.set(playerPath + ".name", player.getName());
        data.set(playerPath + ".purchase-count", data.getLong(playerPath + ".purchase-count", 0L) + 1L);
        data.set(playerPath + ".items-bought", data.getLong(playerPath + ".items-bought", 0L) + quantity);
        data.set(playerPath + "." + currency + "-spent",
                data.getDouble(playerPath + "." + currency + "-spent", 0.0) + total);
        data.set("analytics.unique-buyers." + player.getUniqueId(), true);
        data.set("analytics.last-transaction", Instant.now().toString());
        saveData();
    }

    @Override
    public void recordSale(Player player, String item, int quantity, double total) {
        if (!licenseActive || player == null || quantity < 1 || !Double.isFinite(total)) return;

        data.set("analytics.sale-count", data.getLong("analytics.sale-count", 0L) + 1L);
        data.set("analytics.sell-payout", data.getDouble("analytics.sell-payout", 0.0) + total);

        String playerPath = "analytics.players." + player.getUniqueId();
        data.set(playerPath + ".name", player.getName());
        data.set(playerPath + ".sale-count", data.getLong(playerPath + ".sale-count", 0L) + 1L);
        data.set(playerPath + ".items-sold", data.getLong(playerPath + ".items-sold", 0L) + quantity);
        data.set(playerPath + ".sell-payout",
                data.getDouble(playerPath + ".sell-payout", 0.0) + total);

        String itemKey = safeKey(item);
        data.set("analytics.sales.items." + itemKey,
                data.getLong("analytics.sales.items." + itemKey, 0L) + quantity);
        data.set("analytics.last-transaction", Instant.now().toString());
        saveData();
    }

    @Override
    public void sendAnalytics(CommandSender sender) {
        if (!licenseActive) {
            sender.sendMessage(ChatColor.RED + "Premium features are locked: " + licenseStatus);
            return;
        }

        sender.sendMessage(ChatColor.GOLD + "════ LegendaryShop Premium Analytics ════");
        sender.sendMessage(ChatColor.YELLOW + "Successful purchases: "
                + data.getLong("analytics.purchase-count", 0L));
        sender.sendMessage(ChatColor.YELLOW + "Money spent: $"
                + formatNumber(data.getDouble("analytics.gross.money", 0.0)));
        sender.sendMessage(ChatColor.YELLOW + "Shards spent: "
                + formatNumber(data.getDouble("analytics.gross.shards", 0.0)));
        sender.sendMessage(ChatColor.YELLOW + "Sell transactions: "
                + data.getLong("analytics.sale-count", 0L));
        sender.sendMessage(ChatColor.YELLOW + "Total sell payouts: $"
                + formatNumber(data.getDouble("analytics.sell-payout", 0.0)));

        ConfigurationSection buyers = data.getConfigurationSection("analytics.unique-buyers");
        sender.sendMessage(ChatColor.YELLOW + "Unique buyers: "
                + (buyers == null ? 0 : buyers.getKeys(false).size()));
        sender.sendMessage(ChatColor.GRAY + "Last transaction: "
                + data.getString("analytics.last-transaction", "No transactions recorded"));

        sendTopItems(sender);
        sendTopCustomers(sender);
        sendTopCategories(sender);
    }

    @Override
    public void sendPlayerAnalytics(CommandSender sender, String playerName) {
        if (!licenseActive) {
            sender.sendMessage(ChatColor.RED + "Premium features are locked: " + licenseStatus);
            return;
        }
        ConfigurationSection players = data.getConfigurationSection("analytics.players");
        if (players == null) {
            sender.sendMessage(ChatColor.RED + "No player analytics have been recorded.");
            return;
        }

        String matchedId = null;
        for (String id : players.getKeys(false)) {
            String storedName = players.getString(id + ".name", "");
            if (storedName.equalsIgnoreCase(playerName)) {
                matchedId = id;
                break;
            }
        }
        if (matchedId == null) {
            Player online = Bukkit.getPlayerExact(playerName);
            if (online != null && players.isConfigurationSection(online.getUniqueId().toString())) {
                matchedId = online.getUniqueId().toString();
            }
        }
        if (matchedId == null) {
            sender.sendMessage(ChatColor.RED + "No Premium analytics found for player " + playerName + ".");
            return;
        }

        String path = "analytics.players." + matchedId;
        sender.sendMessage(ChatColor.GOLD + "Premium report: " + players.getString(matchedId + ".name", playerName));
        sender.sendMessage(ChatColor.YELLOW + "Purchases: " + data.getLong(path + ".purchase-count", 0L));
        sender.sendMessage(ChatColor.YELLOW + "Items bought: " + data.getLong(path + ".items-bought", 0L));
        sender.sendMessage(ChatColor.YELLOW + "Money spent: $" + formatNumber(data.getDouble(path + ".money-spent", 0.0)));
        sender.sendMessage(ChatColor.YELLOW + "Shards spent: " + formatNumber(data.getDouble(path + ".shards-spent", 0.0)));
        sender.sendMessage(ChatColor.YELLOW + "Sell transactions: " + data.getLong(path + ".sale-count", 0L));
        sender.sendMessage(ChatColor.YELLOW + "Items sold: " + data.getLong(path + ".items-sold", 0L));
        sender.sendMessage(ChatColor.YELLOW + "Sell payout: $" + formatNumber(data.getDouble(path + ".sell-payout", 0.0)));
    }

    @Override
    public void sendLicenseStatus(CommandSender sender) {
        sender.sendMessage(ChatColor.GOLD + "LegendaryShop Premium license");
        sender.sendMessage((licenseActive ? ChatColor.GREEN : ChatColor.RED) + licenseStatus);
        sender.sendMessage(ChatColor.GRAY + "Enforcement: " + (licenseRequired ? "required" : "developer mode"));
        sender.sendMessage(ChatColor.GRAY + "Server fingerprint: " + serverFingerprint);
    }

    private void sendTopItems(CommandSender sender) {
        ConfigurationSection items = data.getConfigurationSection("analytics.items");
        if (items == null || items.getKeys(false).isEmpty()) return;
        List<String> top = items.getKeys(false).stream()
                .sorted(Comparator.comparingLong((String key) -> items.getLong(key)).reversed())
                .limit(5).toList();
        sender.sendMessage(ChatColor.GOLD + "Top purchased items:");
        for (String key : top) {
            sender.sendMessage(ChatColor.GRAY + " • " + key.replace('-', ' ') + " x" + items.getLong(key));
        }
    }

    private void sendTopCustomers(CommandSender sender) {
        ConfigurationSection players = data.getConfigurationSection("analytics.players");
        if (players == null || players.getKeys(false).isEmpty()) return;
        List<String> top = players.getKeys(false).stream()
                .sorted(Comparator.comparingLong((String id) -> players.getLong(id + ".purchase-count")).reversed())
                .limit(5).toList();
        sender.sendMessage(ChatColor.GOLD + "Most active customers:");
        for (String id : top) {
            sender.sendMessage(ChatColor.GRAY + " • " + players.getString(id + ".name", id)
                    + " — " + players.getLong(id + ".purchase-count") + " purchases");
        }
    }

    private void sendTopCategories(CommandSender sender) {
        ConfigurationSection categories = data.getConfigurationSection("analytics.categories");
        if (categories == null || categories.getKeys(false).isEmpty()) return;
        List<String> top = categories.getKeys(false).stream()
                .sorted(Comparator.comparingLong((String key) -> categories.getLong(key)).reversed())
                .limit(5).toList();
        sender.sendMessage(ChatColor.GOLD + "Top categories:");
        for (String key : top) {
            sender.sendMessage(ChatColor.GRAY + " • " + key + " — " + categories.getLong(key) + " items");
        }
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
