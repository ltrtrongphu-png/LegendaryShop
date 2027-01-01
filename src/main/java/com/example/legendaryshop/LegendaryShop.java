package com.example.legendaryshop;

import com.example.legendaryshop.analytics.ShopAnalyticsManager;
import com.example.legendaryshop.commands.SellAllCommand;
import com.example.legendaryshop.commands.SellCommand;
import com.example.legendaryshop.commands.SellGuiCommand;
import com.example.legendaryshop.commands.PriceCommand;
import com.example.legendaryshop.commands.WorthCommand;
import com.example.legendaryshop.commands.ShopAdminCommand;
import com.example.legendaryshop.commands.ShopCommand;
import com.example.legendaryshop.gui.GuiUtil;
import com.example.legendaryshop.gui.HistoryGUI;
import com.example.legendaryshop.gui.ShopSearchGUI;
import com.example.legendaryshop.listeners.InventoryClickListener;
import com.example.legendaryshop.listeners.HistoryGUIListener;
import com.example.legendaryshop.listeners.SellGuiListener;
import com.example.legendaryshop.listeners.ShopSessionListener;
import com.example.legendaryshop.managers.EconomyManager;
import com.example.legendaryshop.managers.SellManager;
import com.example.legendaryshop.managers.ShardsManager;
import com.example.legendaryshop.managers.ShopManager;
import com.example.legendaryshop.managers.SpawnerManager;
import com.example.legendaryshop.security.ActionProtectionManager;
import com.example.legendaryshop.security.TransactionAuditManager;
import com.example.legendaryshop.scheduler.FoliaSchedulerBridge;
import org.bukkit.ChatColor;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class LegendaryShop extends JavaPlugin {
    private static LegendaryShop instance;
    private EconomyManager economyManager;
    private ShardsManager shardsManager;
    private SpawnerManager spawnerManager;
    private ShopManager shopManager;
    private SellManager sellManager;
    private ActionProtectionManager protectionManager;
    private TransactionAuditManager auditManager;
    private ShopAnalyticsManager analyticsManager;
    private FoliaSchedulerBridge schedulerBridge;

    @Override
    public void onEnable() {
        instance = this;
        migrateLegacyDataFolder();
        saveDefaultConfig();
        removeLegacyActivationData();

        schedulerBridge = new FoliaSchedulerBridge(this);
        protectionManager = new ActionProtectionManager(this);
        auditManager = new TransactionAuditManager(this);
        analyticsManager = new ShopAnalyticsManager(this);
        economyManager = new EconomyManager(this);
        shardsManager = new ShardsManager(this);
        spawnerManager = new SpawnerManager(this);
        shopManager = new ShopManager();
        sellManager = new SellManager(this);

        ShopSearchGUI searchGUI = new ShopSearchGUI(this);
        getCommand("shop").setExecutor(new ShopCommand(this, searchGUI));
        getServer().getPluginManager().registerEvents(searchGUI, this);
        getCommand("shopprice").setExecutor(new PriceCommand(this));
        getCommand("worth").setExecutor(new WorthCommand(this));
        ShopAdminCommand adminCommand = new ShopAdminCommand(this);
        getCommand("aetherisshopadmin").setExecutor(adminCommand);
        getCommand("aetherisshopadmin").setTabCompleter(adminCommand);
        getCommand("sell").setExecutor(new SellCommand(this));
        getCommand("sellall").setExecutor(new SellAllCommand(this));
        getCommand("sellgui").setExecutor(new SellGuiCommand(this));
        HistoryGUI historyGUI = new HistoryGUI(this);
        com.example.legendaryshop.commands.HistoryCommand historyCommand =
                new com.example.legendaryshop.commands.HistoryCommand(this, historyGUI);
        getCommand("history").setExecutor(historyCommand);
        getCommand("history").setTabCompleter(historyCommand);

        getServer().getPluginManager().registerEvents(new InventoryClickListener(this), this);
        getServer().getPluginManager().registerEvents(new HistoryGUIListener(historyGUI), this);
        getServer().getPluginManager().registerEvents(new SellGuiListener(this), this);
        getServer().getPluginManager().registerEvents(new ShopSessionListener(this, historyGUI), this);

        getLogger().info("AetherisShop v" + getDescription().getVersion() + " enabled. No license or activation file is required.");
        if (!economyManager.isAvailable()) getLogger().warning("Vault/economy provider unavailable; money transactions are disabled.");
        if (!shardsManager.isAvailable()) getLogger().warning("XShards is not enabled; the Shards shop is unavailable.");
        if (shardsManager.isAvailable() && !shardsManager.isBalanceCheckAvailable()
                && !getConfig().getBoolean("security.allow-unverified-shard-withdrawal", false)) {
            getLogger().warning("Shards purchases are fail-closed until PlaceholderAPI balance verification is available.");
        }
        if (!spawnerManager.isAvailable()) getLogger().warning("SmartSpawner is not enabled; spawner delivery is unavailable.");
        validateIntegrationConfig();
    }

    private void removeLegacyActivationData() {
        boolean changed = false;
        if (getConfig().contains("license")) {
            getConfig().set("license", null);
            changed = true;
        }
        if (changed) {
            saveConfig();
            getLogger().info("Removed obsolete activation settings. No license or token is required.");
        }
        try {
            Files.deleteIfExists(getDataFolder().toPath().resolve("installation.id"));
        } catch (IOException exception) {
            getLogger().warning("Could not remove the obsolete installation ID: " + exception.getMessage());
        }
    }

    private void migrateLegacyDataFolder() {
        Path pluginFolder = getDataFolder().toPath().getParent();
        Path oldFolder = pluginFolder.resolve("LegendaryShop");
        Path newFolder = getDataFolder().toPath();
        if (!Files.isDirectory(oldFolder) || oldFolder.equals(newFolder)) return;
        try {
            Files.createDirectories(newFolder);
            Path oldConfig = oldFolder.resolve("config.yml");
            Path newConfig = newFolder.resolve("config.yml");
            boolean copiedLegacyConfig = Files.notExists(newConfig) && Files.exists(oldConfig);
            copyIfMissing(oldConfig, newConfig);
            if (copiedLegacyConfig) {
                YamlConfiguration migrated = YamlConfiguration.loadConfiguration(newConfig.toFile());
                migrated.set("gui.main-shop-title", "&x&0&0&d&d&f&fAetherisShop");
                if (migrated.getInt("security.max-quantity-per-purchase", 64) == 64) {
                    migrated.set("security.max-quantity-per-purchase", 2304);
                }
                migrated.save(newConfig.toFile());
            }
            copyIfMissing(oldFolder.resolve("premium-data.yml"), newFolder.resolve("analytics.yml"));
            Path oldLog = oldFolder.resolve("logs").resolve("transactions.csv");
            Path newLog = newFolder.resolve("logs").resolve("transactions.csv");
            if (Files.exists(oldLog) && Files.notExists(newLog)) {
                Files.createDirectories(newLog.getParent());
                Files.copy(oldLog, newLog, StandardCopyOption.COPY_ATTRIBUTES);
            }
            getLogger().info("Migrated existing shop settings and analytics where no AetherisShop file existed.");
        } catch (IOException exception) {
            getLogger().warning("Legacy data migration was incomplete: " + exception.getMessage());
        }
    }

    private void copyIfMissing(Path source, Path destination) throws IOException {
        if (Files.exists(source) && Files.notExists(destination)) {
            Files.copy(source, destination, StandardCopyOption.COPY_ATTRIBUTES);
        }
    }

    private void validateIntegrationConfig() {
        String[][] requiredKeys = {
                {"integrations.xshards.remove-command", "XShards withdrawal command"},
                {"integrations.xshards.give-command", "XShards refund command"},
                {"integrations.xshards.balance-placeholder", "PlaceholderAPI balance placeholder"},
                {"integrations.smartspawner.give-command", "SmartSpawner delivery command"}
        };
        for (String[] entry : requiredKeys) {
            if (getConfig().getString(entry[0]) == null) getLogger().severe("Missing config key '" + entry[0] + "' (" + entry[1] + ").");
        }
        if (!getConfig().isConfigurationSection("shard-shop.spawners")) {
            getLogger().severe("Missing shard-shop.spawners section; no spawners will be listed.");
        }
    }

    public void reloadPluginConfiguration() {
        reloadConfig();
        if (economyManager != null) economyManager.reload();
        if (shardsManager != null) shardsManager.reload();
        if (sellManager != null) sellManager.load();
        validateIntegrationConfig();
    }

    @Override
    public void onDisable() {
        if (shopManager != null) shopManager.clearAll();
        if (protectionManager != null) protectionManager.clearAll();
        if (analyticsManager != null) analyticsManager.shutdown();
        if (auditManager != null) auditManager.shutdown();
        instance = null;
        getLogger().info("AetherisShop has been disabled.");
    }

    public static LegendaryShop getInstance() { return instance; }
    public EconomyManager getEconomyManager() { return economyManager; }
    public ShardsManager getShardsManager() { return shardsManager; }
    public SpawnerManager getSpawnerManager() { return spawnerManager; }
    public ShopManager getShopManager() { return shopManager; }
    public SellManager getSellManager() { return sellManager; }
    public ActionProtectionManager getProtectionManager() { return protectionManager; }
    public TransactionAuditManager getAuditManager() { return auditManager; }
    public ShopAnalyticsManager getAnalyticsManager() { return analyticsManager; }
    public FoliaSchedulerBridge getSchedulerBridge() { return schedulerBridge; }

    public String msg(String path) {
        return ChatColor.translateAlternateColorCodes('&', getConfig().getString("messages." + path, ""));
    }

    public String sellMsg(String path) {
        return ChatColor.translateAlternateColorCodes('&', getConfig().getString("sell.messages." + path, ""));
    }

    public void playSellSound(Player player) {
        String rawName = getConfig().getString("sounds.purchase-successful", "");
        float volume = (float) getConfig().getDouble("sounds.purchase-successful-volume", 0.5);
        GuiUtil.playSound(player, rawName, volume, 1.0f);
    }

    public String colorize(String value) {
        return ChatColor.translateAlternateColorCodes('&', value);
    }
}
