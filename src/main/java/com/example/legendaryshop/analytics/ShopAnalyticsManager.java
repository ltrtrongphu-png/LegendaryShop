package com.example.legendaryshop.analytics;

import com.example.legendaryshop.LegendaryShop;
import com.example.legendaryshop.model.CurrencyType;
import com.example.legendaryshop.model.PurchaseContext;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public final class ShopAnalyticsManager {
    private final LegendaryShop plugin;
    private final Path file;
    private final YamlConfiguration data;
    private final Object lock = new Object();
    private final ExecutorService writer = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "AetherisShop-Analytics");
        thread.setDaemon(true);
        return thread;
    });
    private final AtomicBoolean saveQueued = new AtomicBoolean();
    private long revision;
    private long savedRevision;
    private volatile boolean closed;

    public ShopAnalyticsManager(LegendaryShop plugin) {
        this.plugin = plugin;
        this.file = plugin.getDataFolder().toPath().resolve("analytics.yml");
        this.data = YamlConfiguration.loadConfiguration(file.toFile());
    }

    public void recordPurchase(Player player, PurchaseContext context, int quantity, double total) {
        if (player == null || context == null || quantity < 1 || !Double.isFinite(total) || total < 0.0) return;
        String id = player.getUniqueId().toString();
        String name = player.getName();
        String currency = context.getCurrency() == CurrencyType.MONEY ? "money" : "shards";
        String itemKey = safeKey(context.getCategory() + "-" + context.getItemId());
        String categoryKey = safeKey(context.getCategory());
        synchronized (lock) {
            data.set("analytics.purchase-count", data.getLong("analytics.purchase-count", 0L) + 1L);
            data.set("analytics.gross." + currency, data.getDouble("analytics.gross." + currency, 0.0) + total);
            data.set("analytics.items." + itemKey, data.getLong("analytics.items." + itemKey, 0L) + quantity);
            data.set("analytics.categories." + categoryKey, data.getLong("analytics.categories." + categoryKey, 0L) + quantity);
            String path = "analytics.players." + id;
            data.set(path + ".name", name);
            data.set(path + ".purchase-count", data.getLong(path + ".purchase-count", 0L) + 1L);
            data.set(path + ".items-bought", data.getLong(path + ".items-bought", 0L) + quantity);
            data.set(path + "." + currency + "-spent", data.getDouble(path + "." + currency + "-spent", 0.0) + total);
            data.set("analytics.unique-buyers." + id, true);
            data.set("analytics.last-transaction", Instant.now().toString());
            revision++;
        }
        scheduleSave();
    }

    public void recordSale(Player player, String item, int quantity, double total) {
        if (player == null || quantity < 1 || !Double.isFinite(total) || total < 0.0) return;
        String id = player.getUniqueId().toString();
        String name = player.getName();
        String itemKey = safeKey(item);
        synchronized (lock) {
            data.set("analytics.sale-count", data.getLong("analytics.sale-count", 0L) + 1L);
            data.set("analytics.sell-payout", data.getDouble("analytics.sell-payout", 0.0) + total);
            String path = "analytics.players." + id;
            data.set(path + ".name", name);
            data.set(path + ".sale-count", data.getLong(path + ".sale-count", 0L) + 1L);
            data.set(path + ".items-sold", data.getLong(path + ".items-sold", 0L) + quantity);
            data.set(path + ".sell-payout", data.getDouble(path + ".sell-payout", 0.0) + total);
            data.set("analytics.sales.items." + itemKey, data.getLong("analytics.sales.items." + itemKey, 0L) + quantity);
            data.set("analytics.last-transaction", Instant.now().toString());
            revision++;
        }
        scheduleSave();
    }

    public void sendAnalytics(CommandSender sender) {
        synchronized (lock) {
            sender.sendMessage(ChatColor.GOLD + "════ AetherisShop Analytics ════");
            sender.sendMessage(ChatColor.YELLOW + "Purchases: " + data.getLong("analytics.purchase-count", 0L));
            sender.sendMessage(ChatColor.YELLOW + "Money spent: $" + format(data.getDouble("analytics.gross.money", 0.0)));
            sender.sendMessage(ChatColor.YELLOW + "Shards spent: " + format(data.getDouble("analytics.gross.shards", 0.0)));
            sender.sendMessage(ChatColor.YELLOW + "Sell transactions: " + data.getLong("analytics.sale-count", 0L));
            sender.sendMessage(ChatColor.YELLOW + "Sell payouts: $" + format(data.getDouble("analytics.sell-payout", 0.0)));
            ConfigurationSection buyers = data.getConfigurationSection("analytics.unique-buyers");
            sender.sendMessage(ChatColor.YELLOW + "Unique buyers: " + (buyers == null ? 0 : buyers.getKeys(false).size()));
            sender.sendMessage(ChatColor.GRAY + "Last transaction: " + data.getString("analytics.last-transaction", "None"));
            sendTopItems(sender);
            sendTopCustomers(sender);
            sendTopCategories(sender);
        }
    }

    public void sendPlayerAnalytics(CommandSender sender, String playerName) {
        synchronized (lock) {
            ConfigurationSection players = data.getConfigurationSection("analytics.players");
            if (players == null) {
                sender.sendMessage(ChatColor.RED + "No analytics have been recorded yet.");
                return;
            }
            String id = players.getKeys(false).stream()
                    .filter(key -> players.getString(key + ".name", "").equalsIgnoreCase(playerName))
                    .findFirst().orElse(null);
            if (id == null) {
                sender.sendMessage(ChatColor.RED + "No analytics found for " + playerName + ".");
                return;
            }
            String path = "analytics.players." + id;
            sender.sendMessage(ChatColor.GOLD + "AetherisShop report: " + players.getString(id + ".name", playerName));
            sender.sendMessage(ChatColor.YELLOW + "Purchases: " + data.getLong(path + ".purchase-count", 0L));
            sender.sendMessage(ChatColor.YELLOW + "Items bought: " + data.getLong(path + ".items-bought", 0L));
            sender.sendMessage(ChatColor.YELLOW + "Money spent: $" + format(data.getDouble(path + ".money-spent", 0.0)));
            sender.sendMessage(ChatColor.YELLOW + "Shards spent: " + format(data.getDouble(path + ".shards-spent", 0.0)));
            sender.sendMessage(ChatColor.YELLOW + "Sell transactions: " + data.getLong(path + ".sale-count", 0L));
            sender.sendMessage(ChatColor.YELLOW + "Items sold: " + data.getLong(path + ".items-sold", 0L));
            sender.sendMessage(ChatColor.YELLOW + "Sell payout: $" + format(data.getDouble(path + ".sell-payout", 0.0)));
        }
    }

    private void sendTopItems(CommandSender sender) {
        ConfigurationSection section = data.getConfigurationSection("analytics.items");
        if (section == null) return;
        section.getKeys(false).stream()
                .sorted(Comparator.comparingLong((String key) -> section.getLong(key)).reversed())
                .limit(5).forEach(key -> sender.sendMessage(ChatColor.GRAY + " • " + key.replace('-', ' ') + " x" + section.getLong(key)));
    }

    private void sendTopCustomers(CommandSender sender) {
        ConfigurationSection section = data.getConfigurationSection("analytics.players");
        if (section == null) return;
        section.getKeys(false).stream()
                .sorted(Comparator.comparingLong((String key) -> section.getLong(key + ".purchase-count")).reversed())
                .limit(5).forEach(key -> sender.sendMessage(ChatColor.GRAY + " • " + section.getString(key + ".name", key)
                        + " — " + section.getLong(key + ".purchase-count") + " purchases"));
    }

    private void sendTopCategories(CommandSender sender) {
        ConfigurationSection section = data.getConfigurationSection("analytics.categories");
        if (section == null) return;
        section.getKeys(false).stream()
                .sorted(Comparator.comparingLong((String key) -> section.getLong(key)).reversed())
                .limit(5).forEach(key -> sender.sendMessage(ChatColor.GRAY + " • " + key + " — " + section.getLong(key) + " items"));
    }

    private void scheduleSave() {
        if (closed || !saveQueued.compareAndSet(false, true)) return;
        try {
            writer.execute(this::saveLoop);
        } catch (RuntimeException exception) {
            saveQueued.set(false);
            plugin.getLogger().warning("Could not queue analytics persistence: " + exception.getMessage());
        }
    }

    private void saveLoop() {
        boolean failed = false;
        try {
            while (true) {
                long target;
                String snapshot;
                synchronized (lock) {
                    target = revision;
                    snapshot = data.saveToString();
                }
                Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
                Files.createDirectories(file.getParent());
                Files.writeString(temporary, snapshot, StandardCharsets.UTF_8);
                try {
                    Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (IOException unsupportedAtomicMove) {
                    Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
                }
                synchronized (lock) {
                    savedRevision = target;
                    if (revision == target) break;
                }
            }
        } catch (IOException exception) {
            failed = true;
            plugin.getLogger().severe("Analytics persistence failed: " + exception.getMessage());
        } finally {
            saveQueued.set(false);
            if (!failed && !closed) {
                synchronized (lock) {
                    if (revision > savedRevision) scheduleSave();
                }
            }
        }
    }

    private String safeKey(String value) {
        return value == null ? "unknown" : value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]", "_");
    }

    private String format(double value) {
        return String.format(Locale.ROOT, "%,.2f", value);
    }

    public void shutdown() {
        scheduleSave();
        closed = true;
        writer.shutdown();
        try {
            if (!writer.awaitTermination(3, TimeUnit.SECONDS)) writer.shutdownNow();
        } catch (InterruptedException exception) {
            writer.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
