package com.example.legendaryshop.listeners;

import com.example.legendaryshop.LegendaryShop;
import com.example.legendaryshop.gui.BuyGUI;
import com.example.legendaryshop.gui.CategoryShopGUI;
import com.example.legendaryshop.gui.GuiUtil;
import com.example.legendaryshop.gui.MainShopGUI;
import com.example.legendaryshop.gui.ShardShopGUI;
import com.example.legendaryshop.managers.EconomyManager;
import com.example.legendaryshop.managers.ShardsManager;
import com.example.legendaryshop.model.CurrencyType;
import com.example.legendaryshop.model.PurchaseContext;
import com.example.legendaryshop.util.ShopPagination;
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
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Locale;

public class InventoryClickListener implements Listener {

    private final LegendaryShop plugin;
    private static final List<String> CATEGORIES = List.of("end", "nether", "gear", "food", "redstone", "seed");

    public InventoryClickListener(LegendaryShop plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        String title = event.getView().getTitle();
        if (!isShopTitle(title)) return;

        // Cancel bottom-inventory clicks too: otherwise shift-click can move items
        // into the shop view and interfere with the menu layout or slot mapping.
        event.setCancelled(true);
        Inventory top = event.getView().getTopInventory();
        if (event.getClickedInventory() != top) return;

        if (title.equals(mainTitle())) {
            handleMainShop(event, player);
            return;
        }
        for (String category : CATEGORIES) {
            if (title.equals(categoryTitle(category))) {
                handleCategoryShop(event, player, category);
                return;
            }
        }
        if (title.equals(shardTitle())) {
            handleShardShop(event, player);
            return;
        }
        if (ChatColor.stripColor(title).startsWith(ChatColor.stripColor(buyPrefix()))) {
            handleBuyGUI(event, player);
        }
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;

        Inventory top = event.getView().getTopInventory();
        if (top == player.getInventory()) return;

        String title = event.getView().getTitle();
        if (!isShopTitle(title)) return;

        int topSize = top.getSize();
        for (int rawSlot : event.getRawSlots()) {
            if (rawSlot < topSize) {
                event.setCancelled(true);
                return;
            }
        }
    }

    private boolean isShopTitle(String title) {
        if (title.equals(mainTitle())) return true;
        for (String category : CATEGORIES) {
            if (title.equals(categoryTitle(category))) return true;
        }
        if (title.equals(shardTitle())) return true;
        return ChatColor.stripColor(title).startsWith(ChatColor.stripColor(buyPrefix()));
    }

    // ---------------------------------------------------------------
    // MAIN SHOP
    // ---------------------------------------------------------------
    private void handleMainShop(InventoryClickEvent event, Player player) {
        playSound(player, "click");
        switch (event.getSlot()) {
            case 10 -> new CategoryShopGUI(plugin).open(player, "redstone");
            case 11 -> new CategoryShopGUI(plugin).open(player, "end");
            case 12 -> new CategoryShopGUI(plugin).open(player, "nether");
            case 13 -> new CategoryShopGUI(plugin).open(player, "gear");
            case 14 -> new CategoryShopGUI(plugin).open(player, "food");
            case 15 -> new ShardShopGUI(plugin).open(player);
            case 16 -> new CategoryShopGUI(plugin).open(player, "seed");
            default -> {
            }
        }
    }

    // ---------------------------------------------------------------
    // CATEGORY SHOP (money)
    // ---------------------------------------------------------------
    private void handleCategoryShop(InventoryClickEvent event, Player player, String category) {
        int slot = event.getSlot();
        List<String> itemIds = CategoryShopGUI.getItemIds(plugin, category);
        int pageCount = ShopPagination.pageCount(itemIds.size());
        int page = ShopPagination.clampPage(
                plugin.getShopManager().getCategoryPage(player, category), itemIds.size());

        if (slot == CategoryShopGUI.backButtonSlot(event.getInventory().getSize())) {
            playSound(player, "click");
            new MainShopGUI(plugin).open(player);
            return;
        }
        if (pageCount > 1 && slot == ShopPagination.PREVIOUS_SLOT) {
            playSound(player, "click");
            plugin.getShopManager().setCategoryPage(player, category, Math.max(0, page - 1));
            new CategoryShopGUI(plugin).open(player, category);
            return;
        }
        if (pageCount > 1 && slot == ShopPagination.NEXT_SLOT) {
            playSound(player, "click");
            plugin.getShopManager().setCategoryPage(player, category, Math.min(pageCount - 1, page + 1));
            new CategoryShopGUI(plugin).open(player, category);
            return;
        }

        int visible = ShopPagination.visibleCount(itemIds.size(), page);
        int localIndex = slot - 9;
        if (localIndex < 0 || localIndex >= visible) return;
        String itemId = itemIds.get(ShopPagination.startIndex(page) + localIndex);

        ConfigurationSection section = plugin.getConfig()
                .getConfigurationSection("categories." + category + ".items." + itemId);
        if (section == null) return;

        Material material = Material.matchMaterial(section.getString("material", "STONE"));
        if (material == null || material.isAir()) {
            player.sendMessage(ChatColor.RED + "This shop entry has an invalid material configuration.");
            return;
        }
        double price = section.getDouble("price", Double.NaN);
        if (!com.example.legendaryshop.util.PriceCalculator.isValidUnitPrice(price)) {
            player.sendMessage(ChatColor.RED + "This shop entry has an invalid price. Please contact an administrator.");
            return;
        }
        int defaultQty = section.getInt("default-quantity", 1);
        PurchaseContext context = new PurchaseContext(category, itemId, material, null, price,
                CurrencyType.MONEY, false, null, material);
        playSound(player, "click");
        new BuyGUI(plugin).open(player, context, defaultQty);
    }

    // ---------------------------------------------------------------
    // SHARD SHOP
    // ---------------------------------------------------------------
    private void handleShardShop(InventoryClickEvent event, Player player) {
        int slot = event.getSlot();
        List<String> spawnerIds = ShardShopGUI.getSpawnerIds(plugin);
        int pageCount = ShopPagination.pageCount(spawnerIds.size());
        int page = ShopPagination.clampPage(plugin.getShopManager().getShardPage(player), spawnerIds.size());

        if (slot == event.getInventory().getSize() - 5) {
            playSound(player, "click");
            new MainShopGUI(plugin).open(player);
            return;
        }
        if (pageCount > 1 && slot == ShopPagination.PREVIOUS_SLOT) {
            playSound(player, "click");
            plugin.getShopManager().setShardPage(player, Math.max(0, page - 1));
            new ShardShopGUI(plugin).open(player);
            return;
        }
        if (pageCount > 1 && slot == ShopPagination.NEXT_SLOT) {
            playSound(player, "click");
            plugin.getShopManager().setShardPage(player, Math.min(pageCount - 1, page + 1));
            new ShardShopGUI(plugin).open(player);
            return;
        }

        int localIndex = slot - 9;
        int visible = ShopPagination.visibleCount(spawnerIds.size(), page);
        if (localIndex < 0 || localIndex >= visible) return;
        playSound(player, "click");
        openSpawnerBuyGui(player, spawnerIds.get(ShopPagination.startIndex(page) + localIndex));
    }

    private void openSpawnerBuyGui(Player player, String spawnerId) {
        ConfigurationSection section = plugin.getConfig()
                .getConfigurationSection("shard-shop.spawners." + spawnerId);
        if (section == null) return;
        String entityTypeName = section.getString("entity-type", "PIG");
        EntityType entityType;
        try {
            entityType = EntityType.valueOf(entityTypeName.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            player.sendMessage(ChatColor.RED + "Invalid entity type in shop config: " + entityTypeName);
            return;
        }
        double price = section.getDouble("price", Double.NaN);
        if (!com.example.legendaryshop.util.PriceCalculator.isValidUnitPrice(price)) {
            player.sendMessage(ChatColor.RED + "This spawner has an invalid price. Please contact an administrator.");
            return;
        }
        String displayName = "&b" + GuiUtil.properCase(entityTypeName) + " Spawner";

        PurchaseContext context = new PurchaseContext("shard", spawnerId, Material.SPAWNER, displayName, price,
                CurrencyType.SHARDS, true, entityType, Material.SPAWNER);
        new BuyGUI(plugin).open(player, context, 1);
    }

    // ---------------------------------------------------------------
    // BUY GUI (quantity + confirm)
    // ---------------------------------------------------------------
    private void handleBuyGUI(InventoryClickEvent event, Player player) {
        PurchaseContext context = plugin.getShopManager().getPurchaseContext(player);
        if (context == null) return;

        int slot = event.getSlot();
        int currentQty = plugin.getShopManager().getQuantity(player);
        int maxStack = context.getDisplayMaterial().getMaxStackSize();
        if (maxStack <= 0) maxStack = 64;
        maxStack = Math.max(1, Math.min(maxStack,
                plugin.getConfig().getInt("security.max-quantity-per-purchase", 64)));

        if (slot >= 9 && slot <= 17 && slot != 13 && slot != 12 && slot != 14) {
            int newQty = currentQty;
            switch (slot) {
                case 9 -> newQty = 1;
                case 10 -> newQty = currentQty - 10;
                case 11 -> newQty = currentQty - 1;
                case 15 -> newQty = currentQty + 1;
                case 16 -> newQty = currentQty + 10;
                case 17 -> newQty = maxStack;
                default -> {
                }
            }
            if (newQty != currentQty) {
                newQty = Math.max(1, Math.min(newQty, maxStack));
                playSound(player, "click");
                new BuyGUI(plugin).updateQuantity(player, newQty);
            }
            return;
        }

        if (slot == 23) {
            if (!plugin.getProtectionManager().tryAcquire(player, "purchase")) return;
            handlePurchase(player, context, currentQty);
        } else if (slot == 21) {
            playSound(player, "click");
            plugin.getShopManager().clearPurchase(player);
            if ("shard".equals(context.getCategory())) {
                new ShardShopGUI(plugin).open(player);
            } else {
                new CategoryShopGUI(plugin).open(player, context.getCategory());
            }
        }
    }

    private void handlePurchase(Player player, PurchaseContext context, int quantity) {
        double unitPrice = plugin.getEditionFeatures().getUnitPrice(player, context);
        double totalPrice = com.example.legendaryshop.util.PriceCalculator.total(unitPrice, quantity);
        String niceName = context.getDisplayName() != null
                ? ChatColor.stripColor(GuiUtil.colorize(context.getDisplayName()))
                : GuiUtil.properCase(context.getItemId());

        if (!Double.isFinite(totalPrice)) {
            plugin.getLogger().warning("Blocked purchase with invalid price for item " + context.getItemId());
            player.sendMessage(ChatColor.RED + "This shop item has an invalid price. Contact an administrator.");
            playSound(player, "purchase-unsuccessful");
            return;
        }
        String policyDenial = plugin.getEditionFeatures().validatePurchase(player, context, quantity, totalPrice);
        if (policyDenial != null) {
            player.sendMessage(ChatColor.RED + policyDenial);
            playSound(player, "purchase-unsuccessful");
            return;
        }
        if (context.isSpawner() && !plugin.getSpawnerManager().isAvailable()) {
            player.sendMessage(plugin.msg("missing-dependency").replace("%plugin%", "SmartSpawner"));
            playSound(player, "purchase-unsuccessful");
            return;
        }

        ItemStack deliverable = null;
        if (!context.isSpawner()) {
            if (context.getCurrency() == CurrencyType.SHARDS && context.getDisplayName() != null) {
                deliverable = GuiUtil.item(context.getGiveMaterial(), context.getDisplayName());
            } else {
                deliverable = new ItemStack(context.getGiveMaterial());
            }
            deliverable.setAmount(quantity);
            if (!hasInventorySpace(player, deliverable)) {
                player.sendMessage(plugin.msg("inventory-full"));
                playSound(player, "purchase-unsuccessful");
                return;
            }
        }

        if (context.getCurrency() == CurrencyType.MONEY) {
            EconomyManager economy = plugin.getEconomyManager();
            if (!economy.isAvailable()) {
                player.sendMessage(plugin.msg("missing-dependency").replace("%plugin%", "Vault"));
                playSound(player, "purchase-unsuccessful");
                return;
            }
            if (!economy.has(player, totalPrice)) {
                player.sendMessage(plugin.msg("not-enough-money"));
                playSound(player, "purchase-unsuccessful");
                return;
            }
            if (!economy.withdraw(player, totalPrice)) {
                player.sendMessage(ChatColor.RED + "Payment failed. No item was delivered; please try again.");
                playSound(player, "purchase-unsuccessful");
                return;
            }
        } else {
            ShardsManager shards = plugin.getShardsManager();
            if (!shards.isAvailable()) {
                player.sendMessage(plugin.msg("missing-dependency").replace("%plugin%", "XShards"));
                playSound(player, "purchase-unsuccessful");
                return;
            }
            boolean checkBalance = plugin.getConfig()
                    .getBoolean("integrations.xshards.check-balance-before-purchase", true);
            if (checkBalance && shards.isBalanceCheckAvailable()) {
                double balance = shards.getBalance(player);
                if (balance < 0.0) {
                    player.sendMessage(ChatColor.RED + "Your Shards balance could not be verified. Purchase cancelled.");
                    playSound(player, "purchase-unsuccessful");
                    return;
                }
                if (balance + 0.000001 < totalPrice) {
                    player.sendMessage(plugin.msg("not-enough-shards")
                            .replace("%price%", formatNumber(totalPrice)));
                    playSound(player, "purchase-unsuccessful");
                    return;
                }
            }
            if (!shards.withdraw(player, totalPrice)) {
                player.sendMessage(ChatColor.RED + "Shards payment could not be verified. No item was delivered.");
                playSound(player, "purchase-unsuccessful");
                return;
            }
        }

        if (context.isSpawner()) {
            if (!plugin.getSpawnerManager().giveSpawner(player, context.getEntityType(), quantity)) {
                if (context.getCurrency() == CurrencyType.SHARDS
                        && !plugin.getShardsManager().give(player, totalPrice)) {
                    plugin.getLogger().severe("Could not refund " + player.getName()
                            + " after SmartSpawner delivery failed.");
                }
                player.sendMessage(ChatColor.RED + "Spawner delivery failed. The administrator has been notified.");
                playSound(player, "purchase-unsuccessful");
                return;
            }
        } else {
            java.util.Map<Integer, ItemStack> leftovers = player.getInventory().addItem(deliverable);
            for (ItemStack leftover : leftovers.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), leftover);
                player.sendMessage(ChatColor.YELLOW
                        + "Remaining items were dropped nearby because inventory space changed during delivery.");
            }
        }

        plugin.getEditionFeatures().recordPurchase(player, context, quantity, totalPrice);
        plugin.getAuditManager().record("PURCHASE", player, context.getCategory() + ":" + context.getItemId(),
                quantity, context.getCurrency().name(), totalPrice);

        String messagePath = context.getCurrency() == CurrencyType.MONEY
                ? "purchase-success-money" : "purchase-success-shards";
        player.sendMessage(plugin.msg(messagePath)
                .replace("%amount%", String.valueOf(quantity))
                .replace("%item%", niceName)
                .replace("%price%", formatNumber(totalPrice)));
        playSound(player, "purchase-successful");
        new BuyGUI(plugin).updateQuantity(player, quantity);
    }

    // ---------------------------------------------------------------
    // HELPERS
    // ---------------------------------------------------------------
    private boolean hasInventorySpace(Player player, ItemStack requested) {
        int maxStack = requested.getType().getMaxStackSize();
        if (maxStack <= 0) maxStack = 64;
        int remaining = requested.getAmount();
        for (ItemStack existing : player.getInventory().getStorageContents()) {
            if (existing == null || existing.getType() == Material.AIR) {
                remaining -= maxStack;
            } else if (existing.isSimilar(requested)) {
                remaining -= Math.max(0, maxStack - existing.getAmount());
            }
            if (remaining <= 0) return true;
        }
        return false;
    }

    private void playSound(Player player, String soundType) {
        String rawName = plugin.getConfig().getString("sounds." + soundType, "");
        float volume = (float) plugin.getConfig().getDouble("sounds." + soundType + "-volume", 0.5);
        GuiUtil.playSound(player, rawName, volume, 1.0f);
    }

    private String formatNumber(double value) {
        if (value == Math.floor(value)) {
            return String.format(Locale.ROOT, "%,d", (long) value);
        }
        return String.format(Locale.ROOT, "%,.2f", value);
    }

    private String mainTitle() {
        return GuiUtil.colorize(plugin.getConfig().getString("gui.main-shop-title", "Legendary Shop"));
    }

    private String categoryTitle(String category) {
        String prefix = plugin.getConfig().getString("gui.category-title-prefix", "Shop - ");
        String name = plugin.getConfig().getString("categories." + category + ".display-name", category);
        return GuiUtil.colorize(prefix + name);
    }

    private String shardTitle() {
        return GuiUtil.colorize(plugin.getConfig().getString("gui.shard-shop-title", "Shop - Shard"));
    }

    private String buyPrefix() {
        return GuiUtil.colorize(plugin.getConfig().getString("gui.buy-gui-title-prefix", "Mua - "));
    }
}
