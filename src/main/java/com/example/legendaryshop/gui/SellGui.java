package com.example.legendaryshop.gui;

import com.example.legendaryshop.LegendaryShop;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

public final class SellGui {
    private final LegendaryShop plugin;

    public SellGui(LegendaryShop plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {
        int rows = Math.max(2, Math.min(6, plugin.getConfig().getInt("sell.gui-rows", 6)));
        int size = rows * 9;
        String title = plugin.getConfig().getString("sell.gui-title", "Bán Vật Phẩm");
        Inventory inventory = Bukkit.createInventory(null, size, GuiUtil.colorize(title));

        int lastRowStart = lastRowStart(size);
        int confirmSlot = confirmButtonSlot(plugin, size);
        int cancelSlot = cancelButtonSlot(plugin, size);

        for (int slot = lastRowStart; slot < size; slot++) {
            inventory.setItem(slot, GuiUtil.filler(Material.GRAY_STAINED_GLASS_PANE));
        }
        inventory.setItem(confirmSlot, GuiUtil.item(Material.EMERALD_BLOCK, "&aXác Nhận Bán",
                "&7Bán tất cả vật phẩm hợp lệ", "&7đang đặt trong các ô phía trên"));
        inventory.setItem(cancelSlot, GuiUtil.item(Material.BARRIER, "&cHủy",
                "&7Trả lại toàn bộ vật phẩm"));
        player.openInventory(inventory);
    }

    public static int lastRowStart(int size) {
        return size - 9;
    }

    public static int cancelButtonSlot(LegendaryShop plugin, int size) {
        int start = lastRowStart(size);
        int configured = plugin.getConfig().getInt("sell.cancel-slot", start);
        if (configured < start || configured >= size) configured = start;

        int configuredConfirm = plugin.getConfig().getInt("sell.confirm-slot", start + 4);
        if (configuredConfirm >= start && configuredConfirm < size && configuredConfirm == configured) {
            configured = start;
        }
        return configured;
    }

    public static int confirmButtonSlot(LegendaryShop plugin, int size) {
        int start = lastRowStart(size);
        int configured = plugin.getConfig().getInt("sell.confirm-slot", start + 4);
        int cancel = cancelButtonSlot(plugin, size);
        if (configured < start || configured >= size || configured == cancel) {
            configured = start + 4;
            if (configured == cancel) configured = start + 5;
        }
        return configured;
    }

    public static boolean isSellGuiTitle(LegendaryShop plugin, String title) {
        String expected = GuiUtil.colorize(plugin.getConfig().getString("sell.gui-title", "Bán Vật Phẩm"));
        return title.equals(expected);
    }
}
