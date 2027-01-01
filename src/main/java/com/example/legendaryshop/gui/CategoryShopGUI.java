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

public final class CategoryShopGUI {
    private final LegendaryShop plugin;

    public CategoryShopGUI(LegendaryShop plugin) {
        this.plugin = plugin;
    }

    public static List<String> getItemIds(LegendaryShop plugin, String category) {
        List<String> ids = new ArrayList<>();
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("categories." + category + ".items");
        if (section != null) ids.addAll(section.getKeys(false));
        return ids;
    }

    public static int computeSize(int itemCount) {
        int rowsForItems = Math.max(1, (int) Math.ceil(itemCount / 9.0));
        return Math.min((rowsForItems + 2) * 9, 54);
    }

    public static int backButtonSlot(int size) {
        return size - 5;
    }

    public void open(Player player, String category) {
        List<String> itemIds = getItemIds(plugin, category);
        int pageCount = ShopPagination.pageCount(itemIds.size());
        int page = ShopPagination.clampPage(
                plugin.getShopManager().getCategoryPage(player, category), itemIds.size());
        plugin.getShopManager().setCategoryPage(player, category, page);

        int size = pageCount > 1 ? 54 : computeSize(itemIds.size());
        String prefix = plugin.getConfig().getString("gui.category-title-prefix", "Shop - ");
        String categoryName = plugin.getConfig().getString("categories." + category + ".display-name", category);
        Inventory inventory = ShopInventoryHolder.create(ShopInventoryHolder.Type.CATEGORY, category, size,
                GuiUtil.colorize(prefix + categoryName));

        ItemStack filler = GuiUtil.filler(Material.GRAY_STAINED_GLASS_PANE);
        for (int slot = 0; slot < size; slot++) inventory.setItem(slot, filler);

        int start = ShopPagination.startIndex(page);
        int visible = ShopPagination.visibleCount(itemIds.size(), page);
        for (int index = 0; index < visible; index++) {
            String id = itemIds.get(start + index);
            ConfigurationSection itemSection = plugin.getConfig()
                    .getConfigurationSection("categories." + category + ".items." + id);
            if (itemSection == null) continue;

            Material material = Material.matchMaterial(itemSection.getString("material", "STONE"));
            if (material == null) {
                plugin.getLogger().warning("Invalid material for categories." + category + ".items." + id);
                material = Material.BARRIER;
            }
            if (material.isAir()) continue;

            double price = itemSection.getDouble("price", Double.NaN);
            String priceText = Double.isFinite(price) && price > 0.0
                    ? "&a$" + formatPrice(price) : "&cUnavailable - invalid price";
            inventory.setItem(9 + index, GuiUtil.item(material,
                    "&f" + GuiUtil.properCase(id),
                    "&7Price: " + priceText,
                    "",
                    "&eClick to purchase"));
        }

        inventory.setItem(backButtonSlot(size),
                GuiUtil.item(Material.ARROW, "&cBack", "&7Return to the main shop"));

        if (pageCount > 1) {
            inventory.setItem(ShopPagination.PREVIOUS_SLOT,
                    GuiUtil.item(Material.ARROW, page > 0 ? "&ePrevious page" : "&8No previous page"));
            inventory.setItem(ShopPagination.PAGE_INFO_SLOT,
                    GuiUtil.item(Material.BOOK, "&fPage " + (page + 1) + "/" + pageCount,
                            "&7" + itemIds.size() + " entries"));
            inventory.setItem(ShopPagination.NEXT_SLOT,
                    GuiUtil.item(Material.ARROW, page < pageCount - 1 ? "&eNext page" : "&8No next page"));
        }

        player.openInventory(inventory);
    }

    private String formatPrice(double price) {
        return price == Math.floor(price)
                ? String.format(java.util.Locale.ROOT, "%,.0f", price)
                : String.format(java.util.Locale.ROOT, "%,.2f", price);
    }
}
