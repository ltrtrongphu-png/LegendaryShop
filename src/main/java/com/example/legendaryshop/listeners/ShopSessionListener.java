package com.example.legendaryshop.listeners;

import com.example.legendaryshop.LegendaryShop;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

public final class ShopSessionListener implements Listener {
    private final LegendaryShop plugin;

    public ShopSessionListener(LegendaryShop plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.getShopManager().clear(event.getPlayer());
        plugin.getProtectionManager().clear(event.getPlayer().getUniqueId());
    }
}
