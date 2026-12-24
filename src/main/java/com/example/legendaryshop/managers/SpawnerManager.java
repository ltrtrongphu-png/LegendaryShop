package com.example.legendaryshop.managers;

import com.example.legendaryshop.LegendaryShop;
import org.bukkit.Bukkit;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;

import java.util.Locale;

public final class SpawnerManager {
    private final LegendaryShop plugin;

    public SpawnerManager(LegendaryShop plugin) {
        this.plugin = plugin;
    }

    public boolean isAvailable() {
        return plugin.getServer().getPluginManager().isPluginEnabled("SmartSpawner");
    }

    public boolean giveSpawner(Player player, EntityType entityType, int amount) {
        if (!isAvailable() || entityType == null || amount < 1) return false;
        String template = plugin.getConfig().getString(
                "integrations.smartspawner.give-command",
                "ss give %player% %entitytype% %amount%");
        if (template == null || template.isBlank()
                || !template.contains("%player%")
                || !template.contains("%entitytype%")
                || !template.contains("%amount%")) {
            plugin.getLogger().severe("Invalid integrations.smartspawner.give-command configuration.");
            return false;
        }
        String command = template.replace("%player%", player.getName())
                .replace("%entitytype%", entityType.name().toLowerCase(Locale.ROOT))
                .replace("%amount%", Integer.toString(amount));
        return Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command);
    }
}
