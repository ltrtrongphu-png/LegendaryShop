package com.example.legendaryshop.gui;

import com.example.legendaryshop.LegendaryShop;
import com.example.legendaryshop.gui.ShopInventoryHolder;
import com.example.legendaryshop.util.ShopPagination;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ShardShopGUI {
    private final LegendaryShop plugin;

    public ShardShopGUI(LegendaryShop plugin) {
        this.plugin = plugin;
    }

    public static List<String> getSpawnerIds(LegendaryShop plugin) {
        List<String> ids = new ArrayList<>();
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("shard-shop.spawners");
        if (section != null) ids.addAll(section.getKeys(false));
        return ids;
    }

    public void open(Player player) {
        List<String> spawnerIds = getSpawnerIds(plugin);
        int pageCount = ShopPagination.pageCount(spawnerIds.size());
        int page = ShopPagination.clampPage(plugin.getShopManager().getShardPage(player), spawnerIds.size());
        plugin.getShopManager().setShardPage(player, page);

        int visible = ShopPagination.visibleCount(spawnerIds.size(), page);
        int rows = Math.max(1, (int) Math.ceil(visible / 9.0));
        int size = pageCount > 1 ? 54 : Math.min(54, (1 + rows + 1) * 9);

        String title = plugin.getConfig().getString("gui.shard-shop-title", "Shop - Shard");
        Inventory inventory = ShopInventoryHolder.create(ShopInventoryHolder.Type.SHARD, null, size,
                GuiUtil.colorize(title));
        ItemStack filler = GuiUtil.filler(Material.GRAY_STAINED_GLASS_PANE);
        for (int slot = 0; slot < size; slot++) inventory.setItem(slot, filler);

        int start = ShopPagination.startIndex(page);
        for (int index = 0; index < visible; index++) {
            String id = spawnerIds.get(start + index);
            ConfigurationSection section = plugin.getConfig().getConfigurationSection("shard-shop.spawners." + id);
            if (section == null) continue;

            String entityTypeName = section.getString("entity-type", "PIG");
            double price = section.getDouble("price", Double.NaN);
            String niceName = GuiUtil.properCase(entityTypeName) + " Spawner";
            String priceText = Double.isFinite(price) && price > 0.0
                    ? "&d" + formatPrice(price) + " Shards" : "&cUnavailable - invalid price";

            inventory.setItem(9 + index, GuiUtil.item(Material.SPAWNER,
                    "&b" + niceName, "&7Price: " + priceText,
                    "&7Delivered through SmartSpawner", "", "&eClick to purchase"));
        }

        inventory.setItem(size - 5,
                GuiUtil.item(Material.ARROW, "&cBack", "&7Return to the main shop"));
        if (pageCount > 1) {
            inventory.setItem(ShopPagination.PREVIOUS_SLOT,
                    GuiUtil.item(Material.ARROW, page > 0 ? "&ePrevious page" : "&8No previous page"));
            inventory.setItem(ShopPagination.PAGE_INFO_SLOT,
                    GuiUtil.item(Material.BOOK, "&fPage " + (page + 1) + "/" + pageCount,
                            "&7" + spawnerIds.size() + " spawners"));
            inventory.setItem(ShopPagination.NEXT_SLOT,
                    GuiUtil.item(Material.ARROW, page < pageCount - 1 ? "&eNext page" : "&8No next page"));
        }
        player.openInventory(inventory);
    }

    private String formatPrice(double price) {
        return price == Math.floor(price)
                ? String.format(Locale.ROOT, "%,.0f", price)
                : String.format(Locale.ROOT, "%,.2f", price);
    }
}
