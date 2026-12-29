package com.example.legendaryshop.managers;

import com.example.legendaryshop.LegendaryShop;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;

import java.util.Locale;
import java.util.function.Consumer;

public final class SpawnerManager {
    private final LegendaryShop plugin;

    public SpawnerManager(LegendaryShop plugin) {
        this.plugin = plugin;
    }

    public boolean isAvailable() {
        return plugin.getServer().getPluginManager().isPluginEnabled("SmartSpawner");
    }

    public void giveSpawnerAsync(Player player, EntityType entityType, int amount,
                                 Consumer<Boolean> callback, Runnable retired) {
        if (!isAvailable() || entityType == null || amount < 1) {
            callback.accept(false);
            return;
        }
        String template = plugin.getConfig().getString(
                "integrations.smartspawner.give-command",
                "ss give spawner %player% %entitytype% %amount%");
        if (template == null || template.isBlank()
                || !template.contains("%player%")
                || !template.contains("%entitytype%")
                || !template.contains("%amount%")) {
            plugin.getLogger().severe("Invalid integrations.smartspawner.give-command configuration.");
            callback.accept(false);
            return;
        }
        String command = template.replace("%player%", player.getName())
                .replace("%entitytype%", entityType.name().toLowerCase(Locale.ROOT))
                .replace("%amount%", Integer.toString(amount));
        plugin.getSchedulerBridge().dispatchConsole(player, command, callback, retired);
    }
}
