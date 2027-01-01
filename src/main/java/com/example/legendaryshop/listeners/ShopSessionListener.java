package com.example.legendaryshop.listeners;

import com.example.legendaryshop.LegendaryShop;
import com.example.legendaryshop.gui.HistoryGUI;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

public final class ShopSessionListener implements Listener {
    private final LegendaryShop plugin;
    private final HistoryGUI historyGUI;

    public ShopSessionListener(LegendaryShop plugin, HistoryGUI historyGUI) {
        this.plugin = plugin;
        this.historyGUI = historyGUI;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.getShopManager().clear(event.getPlayer());
        plugin.getProtectionManager().clear(event.getPlayer().getUniqueId());
        historyGUI.clear(event.getPlayer());
    }
}
