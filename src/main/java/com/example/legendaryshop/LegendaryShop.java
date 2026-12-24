package com.example.legendaryshop;

import com.example.legendaryshop.commands.SellAllCommand;
import com.example.legendaryshop.commands.SellCommand;
import com.example.legendaryshop.commands.SellGuiCommand;
import com.example.legendaryshop.commands.ShopAdminCommand;
import com.example.legendaryshop.commands.ShopCommand;
import com.example.legendaryshop.listeners.InventoryClickListener;
import com.example.legendaryshop.listeners.SellGuiListener;
import com.example.legendaryshop.listeners.ShopSessionListener;
import com.example.legendaryshop.managers.EconomyManager;
import com.example.legendaryshop.managers.SellManager;
import com.example.legendaryshop.managers.ShardsManager;
import com.example.legendaryshop.managers.ShopManager;
import com.example.legendaryshop.managers.SpawnerManager;
import org.bukkit.ChatColor;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class LegendaryShop extends JavaPlugin {
    private static LegendaryShop instance;

    private EconomyManager economyManager;
    private ShardsManager shardsManager;
    private SpawnerManager spawnerManager;
    private ShopManager shopManager;
    private SellManager sellManager;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();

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

        getLogger().info("LegendaryShop Premium " + getDescription().getVersion() + " enabled.");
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
        validateIntegrationConfig();
    }

    @Override
    public void onDisable() {
        if (shopManager != null) shopManager.clearAll();
        instance = null;
        getLogger().info("LegendaryShop has been disabled.");
    }

    public static LegendaryShop getInstance() { return instance; }
    public EconomyManager getEconomyManager() { return economyManager; }
    public ShardsManager getShardsManager() { return shardsManager; }
    public SpawnerManager getSpawnerManager() { return spawnerManager; }
    public ShopManager getShopManager() { return shopManager; }
    public SellManager getSellManager() { return sellManager; }

    public String msg(String path) {
        return ChatColor.translateAlternateColorCodes('&', getConfig().getString("messages." + path, ""));
    }

    public String sellMsg(String path) {
        return ChatColor.translateAlternateColorCodes('&', getConfig().getString("sell.messages." + path, ""));
    }

    public void playSellSound(Player player) {
        String rawName = getConfig().getString("sounds.purchase-successful", "");
        if (rawName == null || rawName.isEmpty()) return;
        float volume = (float) getConfig().getDouble("sounds.purchase-successful-volume", 0.5);
        try {
            player.playSound(player.getLocation(), rawName.toLowerCase(), volume, 1.0f);
            return;
        } catch (Throwable ignored) {
            // Fall back to the enum API on servers that do not support string sounds.
        }
        try {
            player.playSound(player.getLocation(), Sound.valueOf(rawName.toUpperCase()), volume, 1.0f);
        } catch (Throwable ignored) {
            // Invalid optional sound names are ignored rather than crashing an event.
        }
    }

    public String colorize(String value) {
        return ChatColor.translateAlternateColorCodes('&', value);
    }
}
