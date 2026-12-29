package com.example.legendaryshop.managers;

import com.example.legendaryshop.LegendaryShop;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.util.HashMap;
import java.util.Map;

public final class SellManager {
    private final LegendaryShop plugin;
    private volatile Map<Material, Double> prices = Map.of();

    public SellManager(LegendaryShop plugin) {
        this.plugin = plugin;
        load();
    }

    /** Build a complete immutable price snapshot and publish it atomically. */
    public void load() {
        Map<Material, Double> next = new HashMap<>();
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("sell.prices");
        if (section == null) {
            plugin.getLogger().warning("No sell.prices section was found; selling is disabled until configured.");
            prices = Map.of();
            return;
        }
        for (String key : section.getKeys(false)) {
            Material material = Material.matchMaterial(key);
            if (material == null) {
                plugin.getLogger().warning("Unknown material in sell.prices: " + key);
                continue;
            }
            double price = section.getDouble(key, Double.NaN);
            if (!Double.isFinite(price) || price <= 0.0) {
                plugin.getLogger().warning("Invalid sell price for " + key + "; expected a finite value greater than zero.");
                continue;
            }
            next.put(material, price);
        }
        prices = Map.copyOf(next);
        plugin.getLogger().info("Loaded " + prices.size() + " sell prices.");
    }

    public boolean isEnabled() {
        return plugin.getConfig().getBoolean("sell.enabled", true);
    }

    public boolean isSellable(Material material) {
        return material != null && prices.containsKey(material);
    }

    public double getUnitPrice(Material material) {
        return prices.getOrDefault(material, 0.0);
    }

    public int getConfiguredMaterialCount() {
        return prices.size();
    }
}
