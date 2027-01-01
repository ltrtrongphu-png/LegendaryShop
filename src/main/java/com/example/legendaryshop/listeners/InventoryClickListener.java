package com.example.legendaryshop.listeners;

import com.example.legendaryshop.LegendaryShop;
import com.example.legendaryshop.gui.BuyGUI;
import com.example.legendaryshop.gui.CategoryShopGUI;
import com.example.legendaryshop.gui.GuiUtil;
import com.example.legendaryshop.gui.MainShopGUI;
import com.example.legendaryshop.gui.ShardShopGUI;
import com.example.legendaryshop.gui.ShopInventoryHolder;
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

    @EventHandler(ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder() instanceof ShopInventoryHolder holder)) return;

        // Cancel bottom-inventory clicks too: otherwise shift-click can move items
        // into the shop view and interfere with the menu layout or slot mapping.
        event.setCancelled(true);
        if (event.getClickedInventory() != top) return;
        if (!(player.hasPermission("aetherisshop.use") || player.hasPermission("legendaryshop.use"))) {
            plugin.getShopManager().clearPurchase(player);
            player.sendMessage(ChatColor.RED + "You no longer have permission to use the shop.");
            player.closeInventory();
            return;
        }

        switch (holder.getType()) {
            case MAIN -> handleMainShop(event, player);
            case CATEGORY -> handleCategoryShop(event, player, holder.getKey());
            case SHARD -> handleShardShop(event, player);
            case BUY -> handleBuyGUI(event, player);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;

        Inventory top = event.getView().getTopInventory();
        if (top == player.getInventory()) return;

        if (!(top.getHolder() instanceof ShopInventoryHolder)) return;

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
        if (!com.example.legendaryshop.util.PriceCalculator.isValidWholeNumberUnitPrice(price)) {
            player.sendMessage(ChatColor.RED + "This Shards price must be a positive whole number. Please contact an administrator.");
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
        int maxStack = Math.max(1, Math.min(2304,
                plugin.getConfig().getInt("security.max-quantity-per-purchase", 2304)));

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
        int configuredLimit = Math.max(1, Math.min(2304,
                plugin.getConfig().getInt("security.max-quantity-per-purchase", 2304)));
        if (quantity < 1 || quantity > configuredLimit) {
            purchaseFailure(player, "The purchase quantity exceeds the current shop limit. Reopen the item and try again.", false);
            return;
        }

        PurchaseContext currentContext = resolveCurrentPurchaseContext(context);
        if (currentContext == null) {
            purchaseFailure(player, "This shop item changed or is no longer available. Reopen the shop and try again.", false);
            return;
        }
        context = currentContext;
        double totalPrice = com.example.legendaryshop.util.PriceCalculator.total(context.getPrice(), quantity);
        String niceName = context.getDisplayName() != null
                ? ChatColor.stripColor(GuiUtil.colorize(context.getDisplayName()))
                : GuiUtil.properCase(context.getItemId());

        if (!Double.isFinite(totalPrice) || totalPrice <= 0.0
                || (context.getCurrency() == CurrencyType.SHARDS
                    && !com.example.legendaryshop.util.PriceCalculator.isValidWholeNumberUnitPrice(totalPrice))) {
            purchaseFailure(player, "This shop item's total price is invalid or exceeds the supported currency range.", false);
            return;
        }
        if (context.isSpawner() && !plugin.getSpawnerManager().isAvailable()) {
            purchaseFailure(player, plugin.msg("missing-dependency").replace("%plugin%", "SmartSpawner"), false);
            return;
        }

        ItemStack deliverable = null;
        if (!context.isSpawner()) {
            deliverable = context.getCurrency() == CurrencyType.SHARDS && context.getDisplayName() != null
                    ? GuiUtil.item(context.getGiveMaterial(), context.getDisplayName())
                    : new ItemStack(context.getGiveMaterial());
            deliverable.setAmount(quantity);
            if (!hasInventorySpace(player, deliverable)) {
                purchaseFailure(player, plugin.msg("inventory-full"), false);
                return;
            }
        }

        final ItemStack itemToDeliver = deliverable;
        boolean asynchronous = context.getCurrency() == CurrencyType.SHARDS || context.isSpawner();
        if (asynchronous && !plugin.getProtectionManager().beginTransaction(player)) {
            player.sendMessage(ChatColor.RED + "A shop transaction is already being processed.");
            return;
        }

        if (context.getCurrency() == CurrencyType.MONEY) {
            EconomyManager economy = plugin.getEconomyManager();
            if (!economy.isAvailable()) {
                purchaseFailure(player, plugin.msg("missing-dependency").replace("%plugin%", "Vault"), asynchronous);
                return;
            }
            if (!economy.has(player, totalPrice)) {
                purchaseFailure(player, plugin.msg("not-enough-money"), asynchronous);
                return;
            }
            if (!economy.withdraw(player, totalPrice)) {
                purchaseFailure(player, "Payment failed. No item was delivered; please try again.", asynchronous);
                return;
            }

            if (context.isSpawner()) {
                plugin.getSpawnerManager().giveSpawnerAsync(player, context.getEntityType(), quantity, delivered -> {
                    if (!delivered) {
                        boolean refunded = economy.deposit(player, totalPrice);
                        if (!refunded) plugin.getLogger().severe("Could not refund " + player.getName()
                                + " after SmartSpawner delivery failed.");
                        purchaseFailure(player, "Spawner delivery failed. "
                                + (refunded ? "Your payment was refunded." : "Contact an administrator about the refund."),
                                true);
                        return;
                    }
                    finishSuccessfulPurchase(player, context, quantity, totalPrice, niceName, true);
                }, () -> plugin.getProtectionManager().endTransaction(player.getUniqueId()));
            } else {
                deliverItems(player, itemToDeliver);
                finishSuccessfulPurchase(player, context, quantity, totalPrice, niceName, false);
            }
            return;
        }

        ShardsManager shards = plugin.getShardsManager();
        if (!shards.isAvailable()) {
            purchaseFailure(player, plugin.msg("missing-dependency").replace("%plugin%", "XShards"), true);
            return;
        }
        shards.withdrawAsync(player, totalPrice, paid -> {
            if (!paid) {
                purchaseFailure(player, "Shards payment could not be verified. No item was delivered.", true);
                return;
            }
            if (context.isSpawner()) {
                plugin.getSpawnerManager().giveSpawnerAsync(player, context.getEntityType(), quantity, delivered -> {
                    if (delivered) {
                        finishSuccessfulPurchase(player, context, quantity, totalPrice, niceName, true);
                        return;
                    }
                    shards.giveAsync(player, totalPrice, refunded -> {
                        if (!refunded) plugin.getLogger().severe("Could not refund Shards to " + player.getName()
                                + " after SmartSpawner delivery failed.");
                        purchaseFailure(player, "Spawner delivery failed. "
                                + (refunded ? "Your Shards were refunded." : "Contact an administrator about the refund."),
                                true);
                    }, () -> plugin.getProtectionManager().endTransaction(player.getUniqueId()));
                }, () -> plugin.getProtectionManager().endTransaction(player.getUniqueId()));
            } else {
                deliverItems(player, itemToDeliver);
                finishSuccessfulPurchase(player, context, quantity, totalPrice, niceName, true);
            }
        }, () -> plugin.getProtectionManager().endTransaction(player.getUniqueId()));
    }

    private PurchaseContext resolveCurrentPurchaseContext(PurchaseContext requested) {
        if (requested == null) return null;

        if (requested.getCurrency() == CurrencyType.SHARDS
                || "shard".equalsIgnoreCase(requested.getCategory())) {
            ConfigurationSection section = plugin.getConfig().getConfigurationSection(
                    "shard-shop.spawners." + requested.getItemId());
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
            return new PurchaseContext("shard", requested.getItemId(), Material.SPAWNER, displayName,
                    price, CurrencyType.SHARDS, true, entityType, Material.SPAWNER);
        }

        ConfigurationSection section = plugin.getConfig().getConfigurationSection(
                "categories." + requested.getCategory() + ".items." + requested.getItemId());
        if (section == null) return null;

        Material material = Material.matchMaterial(section.getString("material", ""));
        double price = section.getDouble("price", Double.NaN);
        if (material == null || material.isAir()
                || !com.example.legendaryshop.util.PriceCalculator.isValidUnitPrice(price)) return null;

        return new PurchaseContext(requested.getCategory(), requested.getItemId(), material,
                requested.getDisplayName(), price, CurrencyType.MONEY, false, null, material);
    }

    private void deliverItems(Player player, ItemStack deliverable) {
        java.util.Map<Integer, ItemStack> leftovers = player.getInventory().addItem(deliverable);
        for (ItemStack leftover : leftovers.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), leftover);
            player.sendMessage(ChatColor.YELLOW
                    + "Remaining items were dropped nearby because inventory space changed during delivery.");
        }
    }

    private void finishSuccessfulPurchase(Player player, PurchaseContext context, int quantity,
                                          double totalPrice, String niceName, boolean asynchronous) {
        plugin.getAnalyticsManager().recordPurchase(player, context, quantity, totalPrice);
        plugin.getAuditManager().record("PURCHASE", player, context.getCategory() + ":" + context.getItemId(),
                quantity, context.getCurrency().name(), totalPrice);
        String messagePath = context.getCurrency() == CurrencyType.MONEY
                ? "purchase-success-money" : "purchase-success-shards";
        player.sendMessage(plugin.msg(messagePath)
                .replace("%amount%", String.valueOf(quantity))
                .replace("%item%", niceName)
                .replace("%price%", formatNumber(totalPrice)));
        playSound(player, "purchase-successful");
        PurchaseContext openContext = plugin.getShopManager().getPurchaseContext(player);
        if (player.isOnline()
                && player.getOpenInventory().getTopInventory().getHolder() instanceof ShopInventoryHolder holder
                && holder.getType() == ShopInventoryHolder.Type.BUY
                && openContext != null
                && openContext.getCategory().equals(context.getCategory())
                && openContext.getItemId().equals(context.getItemId())) {
            new BuyGUI(plugin).updateQuantity(player, quantity);
        }
        if (asynchronous) plugin.getProtectionManager().endTransaction(player.getUniqueId());
    }

    private void purchaseFailure(Player player, String message, boolean asynchronous) {
        player.sendMessage(ChatColor.RED + message);
        playSound(player, "purchase-unsuccessful");
        if (asynchronous) plugin.getProtectionManager().endTransaction(player.getUniqueId());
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
