package com.example.legendaryshop.listeners;

import com.example.legendaryshop.LegendaryShop;
import com.example.legendaryshop.gui.SellGui;
import com.example.legendaryshop.managers.EconomyManager;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.Locale;

public final class SellGuiListener implements Listener {
    private final LegendaryShop plugin;

    public SellGuiListener(LegendaryShop plugin) {
        this.plugin = plugin;
    }

    @EventHandler(ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!SellGui.isSellGui(event.getView().getTopInventory())) return;

        int size = event.getView().getTopInventory().getSize();
        int lastRowStart = SellGui.lastRowStart(size);
        int confirmSlot = SellGui.confirmButtonSlot(plugin, size);
        int cancelSlot = SellGui.cancelButtonSlot(plugin, size);
        int rawSlot = event.getRawSlot();

        if (rawSlot >= lastRowStart && rawSlot < size) {
            event.setCancelled(true);
            if (rawSlot == confirmSlot) {
                confirmSell(player, event.getView().getTopInventory(), lastRowStart);
            } else if (rawSlot == cancelSlot) {
                cancelSell(player, event.getView().getTopInventory(), lastRowStart);
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;
        if (!SellGui.isSellGui(event.getView().getTopInventory())) return;
        int size = event.getView().getTopInventory().getSize();
        int lastRowStart = SellGui.lastRowStart(size);
        for (int rawSlot : event.getRawSlots()) {
            if (rawSlot >= lastRowStart && rawSlot < size) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) return;
        if (!SellGui.isSellGui(event.getView().getTopInventory())) return;
        Inventory top = event.getView().getTopInventory();
        returnItems(player, top, SellGui.lastRowStart(top.getSize()));
    }

    private void confirmSell(Player player, Inventory top, int lastRowStart) {
        if (!(player.hasPermission("aetherisshop.sell") || player.hasPermission("legendaryshop.sell"))) {
            returnItems(player, top, lastRowStart);
            player.sendMessage(ChatColor.RED + "You no longer have permission to sell items. Your items were returned.");
            player.closeInventory();
            return;
        }
        if (!plugin.getSellManager().isEnabled()) {
            returnItems(player, top, lastRowStart);
            player.sendMessage(plugin.sellMsg("disabled"));
            player.closeInventory();
            return;
        }

        EconomyManager economy = plugin.getEconomyManager();
        if (!economy.isAvailable()) {
            player.sendMessage(ChatColor.RED
                    + "Selling is unavailable because Vault or an economy provider is not enabled. Your items are safe.");
            return;
        }

        double total = 0.0;
        int sellableStacks = 0;
        int totalItems = 0;
        for (int slot = 0; slot < lastRowStart; slot++) {
            ItemStack item = top.getItem(slot);
            if (item == null || item.getType() == Material.AIR
                    || !plugin.getSellManager().isSellable(item.getType())) continue;
            total += plugin.getSellManager().getUnitPrice(item.getType()) * item.getAmount();
            if (!Double.isFinite(total)) {
                player.sendMessage(ChatColor.RED + "Sale total is invalid. Your items are safe.");
                return;
            }
            sellableStacks++;
            totalItems += item.getAmount();
        }

        if (sellableStacks == 0 || total <= 0.0) {
            player.sendMessage(plugin.sellMsg("nothing-to-sell"));
            return;
        }
        if (!plugin.getProtectionManager().tryAcquire(player, "sell-gui")) return;
        if (!economy.deposit(player, total)) {
            player.sendMessage(ChatColor.RED
                    + "Payment failed. Your items are still in the sell menu.");
            return;
        }

        // Only mutate the GUI after Vault confirms the deposit.
        for (int slot = 0; slot < lastRowStart; slot++) {
            ItemStack item = top.getItem(slot);
            if (item == null || item.getType() == Material.AIR) continue;
            top.setItem(slot, null);
            if (!plugin.getSellManager().isSellable(item.getType())) {
                giveOrDrop(player, item);
            }
        }

        plugin.getAnalyticsManager().recordSale(player, "sell-gui", totalItems, total);
        plugin.getAuditManager().record("SELL_GUI", player, "sell-gui", totalItems, "MONEY", total);
        player.sendMessage(plugin.sellMsg("gui-sold").replace("%price%", formatNumber(total)));
        plugin.playSellSound(player);
        player.closeInventory();
    }

    private void cancelSell(Player player, Inventory top, int lastRowStart) {
        returnItems(player, top, lastRowStart);
        player.sendMessage(plugin.sellMsg("gui-cancelled"));
        player.closeInventory();
    }

    private void returnItems(Player player, Inventory top, int lastRowStart) {
        for (int slot = 0; slot < lastRowStart; slot++) {
            ItemStack item = top.getItem(slot);
            if (item == null || item.getType() == Material.AIR) continue;
            top.setItem(slot, null);
            giveOrDrop(player, item);
        }
    }

    private void giveOrDrop(Player player, ItemStack item) {
        for (ItemStack extra : player.getInventory().addItem(item).values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), extra);
        }
    }

    private String formatNumber(double value) {
        return value == Math.floor(value)
                ? String.format(Locale.ROOT, "%,d", (long) value)
                : String.format(Locale.ROOT, "%,.2f", value);
    }
}
