package com.example.legendaryshop;

import com.example.legendaryshop.commands.SellAllCommand;
import com.example.legendaryshop.commands.SellCommand;
import com.example.legendaryshop.commands.SellGuiCommand;
import com.example.legendaryshop.commands.ShopAdminCommand;
import com.example.legendaryshop.commands.ShopCommand;
import com.example.legendaryshop.edition.EditionFeatures;
import com.example.legendaryshop.gui.GuiUtil;
import com.example.legendaryshop.listeners.InventoryClickListener;
import com.example.legendaryshop.listeners.SellGuiListener;
import com.example.legendaryshop.listeners.ShopSessionListener;
import com.example.legendaryshop.managers.EconomyManager;
import com.example.legendaryshop.managers.SellManager;
import com.example.legendaryshop.managers.ShardsManager;
import com.example.legendaryshop.managers.ShopManager;
import com.example.legendaryshop.managers.SpawnerManager;
import com.example.legendaryshop.security.ActionProtectionManager;
import com.example.legendaryshop.security.TransactionAuditManager;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.InputStream;
import java.util.Properties;

public final class LegendaryShop extends JavaPlugin {
    private static LegendaryShop instance;

    private EconomyManager economyManager;
    private ShardsManager shardsManager;
    private SpawnerManager spawnerManager;
    private ShopManager shopManager;
    private SellManager sellManager;
    private ActionProtectionManager protectionManager;
    private TransactionAuditManager auditManager;
    private EditionFeatures editionFeatures;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();

        protectionManager = new ActionProtectionManager(this);
        auditManager = new TransactionAuditManager(this);
        editionFeatures = loadEditionFeatures();
        if (editionFeatures == null) {
            getLogger().severe("The selected edition module could not be loaded. LegendaryShop will be disabled.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        if (editionFeatures.isPremiumEdition() && !editionFeatures.isLicenseActive()) {
            getLogger().severe("Premium license validation failed: " + editionFeatures.getLicenseStatus());
            getLogger().severe("Premium is disabled. Configure a valid signed token before deployment.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        economyManager = new EconomyManager(this);
        shardsManager = new ShardsManager(this);
        spawnerManager = new SpawnerManager(this);
        shopManager = new ShopManager();
        sellManager = new SellManager(this);

        getCommand("shop").setExecutor(new ShopCommand(this));
        ShopAdminCommand adminCommand = new ShopAdminCommand(this);
        getCommand("legendaryshopadmin").setExecutor(adminCommand);
        getCommand("legendaryshopadmin").setTabCompleter(adminCommand);
        getCommand("sell").setExecutor(new SellCommand(this));
        getCommand("sellall").setExecutor(new SellAllCommand(this));
        getCommand("sellgui").setExecutor(new SellGuiCommand(this));

        getServer().getPluginManager().registerEvents(new InventoryClickListener(this), this);
        getServer().getPluginManager().registerEvents(new SellGuiListener(this), this);
        getServer().getPluginManager().registerEvents(new ShopSessionListener(this), this);

        getLogger().info("LegendaryShop " + getDescription().getVersion()
                + " (" + (editionFeatures.isPremiumEdition() ? "Premium" : "Standard") + ") enabled.");
        if (!economyManager.isAvailable()) {
            getLogger().warning("Vault/economy provider unavailable; money purchases and selling are disabled.");
        }
        if (!shardsManager.isAvailable()) {
            getLogger().warning("XShards is not enabled; the Shards shop is unavailable.");
        }
        if (shardsManager.isAvailable() && !shardsManager.isBalanceCheckAvailable()
                && !getConfig().getBoolean("security.allow-unverified-shard-withdrawal", false)) {
            getLogger().warning("Shards purchases are fail-closed until PlaceholderAPI balance verification is available.");
        }
        if (!spawnerManager.isAvailable()) {
            getLogger().warning("SmartSpawner is not enabled; spawner delivery is unavailable.");
        }
        validateIntegrationConfig();
    }

    private EditionFeatures loadEditionFeatures() {
        Properties properties = new Properties();
        try (InputStream input = getResource("edition.properties")) {
            if (input != null) properties.load(input);
        } catch (Exception exception) {
            getLogger().warning("Could not read edition metadata: " + exception.getMessage());
        }

        String edition = properties.getProperty("edition", "STANDARD").trim();
        if ("PREMIUM".equalsIgnoreCase(edition)) {
            try {
                Class<?> type = Class.forName("com.example.legendaryshop.premium.PremiumEditionFeatures");
                return (EditionFeatures) type.getConstructor(LegendaryShop.class).newInstance(this);
            } catch (ReflectiveOperationException exception) {
                getLogger().severe("Premium feature module is missing or cannot be loaded: " + exception.getMessage());
                return null;
            }
        }
        return new EditionFeatures(this);
    }

    private void validateIntegrationConfig() {
        String[][] requiredKeys = {
                {"integrations.xshards.remove-command", "XShards withdrawal command"},
                {"integrations.xshards.give-command", "XShards refund command"},
                {"integrations.xshards.balance-placeholder", "PlaceholderAPI balance placeholder"},
                {"integrations.smartspawner.give-command", "SmartSpawner delivery command"}
        };
        for (String[] entry : requiredKeys) {
            if (getConfig().getString(entry[0]) == null) {
                getLogger().severe("Missing config key '" + entry[0] + "' (" + entry[1] + ").");
            }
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
        EditionFeatures refreshed = loadEditionFeatures();
        if (refreshed == null || (refreshed.isPremiumEdition() && !refreshed.isLicenseActive())) {
            getLogger().severe("The active Premium license is no longer valid. Disabling LegendaryShop.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        editionFeatures = refreshed;
        validateIntegrationConfig();
    }

    @Override
    public void onDisable() {
        if (shopManager != null) shopManager.clearAll();
        if (protectionManager != null) protectionManager.clearAll();
        if (auditManager != null) auditManager.shutdown();
        instance = null;
        getLogger().info("LegendaryShop has been disabled.");
    }

    public static LegendaryShop getInstance() { return instance; }
    public EconomyManager getEconomyManager() { return economyManager; }
    public ShardsManager getShardsManager() { return shardsManager; }
    public SpawnerManager getSpawnerManager() { return spawnerManager; }
    public ShopManager getShopManager() { return shopManager; }
    public SellManager getSellManager() { return sellManager; }
    public ActionProtectionManager getProtectionManager() { return protectionManager; }
    public TransactionAuditManager getAuditManager() { return auditManager; }
    public EditionFeatures getEditionFeatures() { return editionFeatures; }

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
