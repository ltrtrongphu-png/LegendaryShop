package com.example.legendaryshop.gui;

import com.example.legendaryshop.LegendaryShop;
import com.example.legendaryshop.model.CurrencyType;
import com.example.legendaryshop.model.PurchaseContext;
import com.example.legendaryshop.util.ShopPagination;
import com.example.legendaryshop.util.ShopSearchMatcher;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class ShopSearchGUI implements Listener {
    private final LegendaryShop plugin;

    public ShopSearchGUI(LegendaryShop plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, String rawQuery, int requestedPage) {
        String query = rawQuery == null ? "" : rawQuery.trim();
        List<SearchResult> results = collectResults(query);
        int pages = ShopPagination.pageCount(results.size());
        int page = Math.max(0, Math.min(requestedPage, pages - 1));

        SearchHolder holder = new SearchHolder(query, results, page);
        String shortQuery = query.length() > 22 ? query.substring(0, 22) : query;
        Inventory inventory = Bukkit.createInventory(holder, 54,
                GuiUtil.colorize("&8Aetheris Search: &b" + shortQuery));
        holder.inventory = inventory;

        ItemStack filler = GuiUtil.filler(Material.GRAY_STAINED_GLASS_PANE);
        for (int slot = 36; slot < 54; slot++) inventory.setItem(slot, filler);

        int start = ShopPagination.startIndex(page);
        int visible = ShopPagination.visibleCount(results.size(), page);
        for (int index = 0; index < visible; index++) {
            SearchResult result = results.get(start + index);
            String categoryName = result.category().equals("shard")
                    ? "Shards" : GuiUtil.properCase(result.category());
            String cost = result.currency() == CurrencyType.MONEY
                    ? "$" + formatPrice(result.price())
                    : formatPrice(result.price()) + " Shards";
            String displayName = result.displayName() == null || result.displayName().isBlank()
                    ? GuiUtil.properCase(result.itemId()) : result.displayName();

            inventory.setItem(index, GuiUtil.item(result.material(), "&f" + displayName,
                    "&7Category: &f" + categoryName,
                    "&7Buy price: &a" + cost,
                    "",
                    "&eClick to view purchase options"));
        }

        inventory.setItem(45, GuiUtil.item(Material.BARRIER, "&cBack to shop"));
        inventory.setItem(47, GuiUtil.item(Material.ARROW,
                page > 0 ? "&ePrevious page" : "&8Previous page unavailable"));
        inventory.setItem(49, GuiUtil.item(Material.BOOK, "&fPage " + (page + 1) + "/" + pages,
                "&7Results: " + results.size(),
                "&7Search: " + query));
        inventory.setItem(51, GuiUtil.item(Material.ARROW,
                page < pages - 1 ? "&eNext page" : "&8Next page unavailable"));
        inventory.setItem(53, GuiUtil.item(Material.OAK_SIGN, "&bSearch help",
                "&7Use &f/shop search <keyword>",
                "&7You can search by item, material",
                "&7or category."));

        if (results.isEmpty()) {
            inventory.setItem(22, GuiUtil.item(Material.BARRIER, "&cNo results found",
                    "&7Try another item name, material or category."));
        }

        player.openInventory(inventory);
    }

    private List<SearchResult> collectResults(String query) {
        List<SearchResult> results = new ArrayList<>();
        ConfigurationSection categories = plugin.getConfig().getConfigurationSection("categories");
        if (categories != null) {
            for (String category : categories.getKeys(false)) {
                ConfigurationSection categorySection = categories.getConfigurationSection(category);
                if (categorySection == null) continue;
                String categoryName = categorySection.getString("display-name", category);
                ConfigurationSection items = categorySection.getConfigurationSection("items");
                if (items == null) continue;

                for (String itemId : items.getKeys(false)) {
                    ConfigurationSection item = items.getConfigurationSection(itemId);
                    if (item == null) continue;
                    Material material = Material.matchMaterial(item.getString("material", ""));
                    double price = item.getDouble("price", Double.NaN);
                    if (material == null || material.isAir()
                            || !com.example.legendaryshop.util.PriceCalculator.isValidUnitPrice(price)) continue;

                    if (!ShopSearchMatcher.matches(query, itemId, material.name(), category,
                            ChatColor.stripColor(GuiUtil.colorize(categoryName)))) continue;
                    results.add(new SearchResult(category, itemId, material,
                            GuiUtil.properCase(itemId), price, CurrencyType.MONEY, false, null));
                }
            }
        }

        ConfigurationSection spawners = plugin.getConfig().getConfigurationSection("shard-shop.spawners");
        if (spawners != null) {
            for (String spawnerId : spawners.getKeys(false)) {
                ConfigurationSection spawner = spawners.getConfigurationSection(spawnerId);
                if (spawner == null) continue;
                String displayName = spawner.getString("display-name", GuiUtil.properCase(spawnerId));
                String typeName = spawner.getString("entity-type", "PIG");
                EntityType entityType;
                try {
                    entityType = EntityType.valueOf(typeName.toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException exception) {
                    continue;
                }
                double price = spawner.getDouble("price", Double.NaN);
                if (!com.example.legendaryshop.util.PriceCalculator.isValidWholeNumberUnitPrice(price)) continue;
                if (!ShopSearchMatcher.matches(query, spawnerId, typeName, "shard", "spawner",
                        ChatColor.stripColor(GuiUtil.colorize(displayName)))) continue;
                results.add(new SearchResult("shard", spawnerId, Material.SPAWNER,
                        displayName, price, CurrencyType.SHARDS, true, entityType));
            }
        }

        results.sort(Comparator.comparing((SearchResult result) -> result.displayName().toLowerCase(Locale.ROOT))
                .thenComparing(SearchResult::category)
                .thenComparing(SearchResult::itemId));
        return List.copyOf(results);
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder() instanceof SearchHolder holder)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || event.getClickedInventory() != top) return;
        if (!(player.hasPermission("aetherisshop.use") || player.hasPermission("legendaryshop.use"))) {
            player.sendMessage(ChatColor.RED + "You no longer have permission to use the shop.");
            player.closeInventory();
            return;
        }

        int slot = event.getSlot();
        if (slot == 45) {
            new MainShopGUI(plugin).open(player);
            return;
        }
        if (slot == 47 && holder.page > 0) {
            open(player, holder.query, holder.page - 1);
            return;
        }
        int pages = ShopPagination.pageCount(holder.results.size());
        if (slot == 51 && holder.page < pages - 1) {
            open(player, holder.query, holder.page + 1);
            return;
        }
        if (slot == 53) {
            player.closeInventory();
            return;
        }
        if (slot < 0 || slot >= 36) return;

        int resultIndex = ShopPagination.startIndex(holder.page) + slot;
        if (resultIndex >= holder.results.size()) return;
        SearchResult result = holder.results.get(resultIndex);
        PurchaseContext context = resolveCurrentPurchaseContext(result);
        if (context == null) {
            player.sendMessage(ChatColor.RED + "This shop item changed or is no longer available. Search again.");
            open(player, holder.query, holder.page);
            return;
        }
        new BuyGUI(plugin).open(player, context, 1);
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof SearchHolder) {
            event.setCancelled(true);
        }
    }

    private PurchaseContext resolveCurrentPurchaseContext(SearchResult result) {
        if (result == null) return null;
        if (result.currency() == CurrencyType.SHARDS) {
            ConfigurationSection section = plugin.getConfig().getConfigurationSection(
                    "shard-shop.spawners." + result.itemId());
            if (section == null) return null;

            EntityType entityType;
            try {
                entityType = EntityType.valueOf(section.getString("entity-type", "PIG").toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException exception) {
                return null;
            }
            double price = section.getDouble("price", Double.NaN);
            if (!com.example.legendaryshop.util.PriceCalculator.isValidWholeNumberUnitPrice(price)) return null;
            String displayName = "&b" + GuiUtil.properCase(entityType.name()) + " Spawner";
            return new PurchaseContext("shard", result.itemId(), Material.SPAWNER, displayName,
                    price, CurrencyType.SHARDS, true, entityType, Material.SPAWNER);
        }

        ConfigurationSection section = plugin.getConfig().getConfigurationSection(
                "categories." + result.category() + ".items." + result.itemId());
        if (section == null) return null;
        Material material = Material.matchMaterial(section.getString("material", ""));
        double price = section.getDouble("price", Double.NaN);
        if (material == null || material.isAir()
                || !com.example.legendaryshop.util.PriceCalculator.isValidUnitPrice(price)) return null;
        return new PurchaseContext(result.category(), result.itemId(), material,
                result.displayName(), price, CurrencyType.MONEY, false, null, material);
    }

    private String formatPrice(double price) {
        return price == Math.floor(price)
                ? String.format(Locale.ROOT, "%,.0f", price)
                : String.format(Locale.ROOT, "%,.2f", price);
    }

    private record SearchResult(String category, String itemId, Material material, String displayName,
                                double price, CurrencyType currency, boolean spawner, EntityType entityType) { }

    private static final class SearchHolder implements InventoryHolder {
        private final String query;
        private final List<SearchResult> results;
        private final int page;
        private Inventory inventory;

        private SearchHolder(String query, List<SearchResult> results, int page) {
            this.query = query;
            this.results = results;
            this.page = page;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}