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
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.Sound;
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
        playSound(player, "click");
        int slot = event.getSlot();
        int size = event.getInventory().getSize();
        int backSlot = CategoryShopGUI.backButtonSlot(size);

        if (slot == backSlot) {
            new MainShopGUI(plugin).open(player);
            return;
        }

        List<String> itemIds = CategoryShopGUI.getItemIds(plugin, category);
        int index = slot - 9;
        if (index < 0 || index >= itemIds.size()) return;
        String itemId = itemIds.get(index);

        ConfigurationSection section = plugin.getConfig()
                .getConfigurationSection("categories." + category + ".items." + itemId);
        if (section == null) return;

        Material material = Material.matchMaterial(section.getString("material", "STONE"));
        if (material == null) material = Material.STONE;
        double price = section.getDouble("price");
        int defaultQty = section.getInt("default-quantity", 1);

        PurchaseContext context = new PurchaseContext(category, itemId, material, null, price,
                CurrencyType.MONEY, false, null, material);
        new BuyGUI(plugin).open(player, context, defaultQty);
    }

    // ---------------------------------------------------------------
    // SHARD SHOP
    // ---------------------------------------------------------------
    private void handleShardShop(InventoryClickEvent event, Player player) {
        playSound(player, "click");
        int slot = event.getSlot();
        int size = event.getInventory().getSize();
        int backSlot = size - 5;

        if (slot == backSlot) {
            new MainShopGUI(plugin).open(player);
            return;
        }

        List<String> spawnerIds = ShardShopGUI.getSpawnerIds(plugin);
        int spawnerStart = 9;

        int spawnerIndex = slot - spawnerStart;
        if (spawnerIndex >= 0 && spawnerIndex < spawnerIds.size()) {
            openSpawnerBuyGui(player, spawnerIds.get(spawnerIndex));
        }
    }

    private void openSpawnerBuyGui(Player player, String spawnerId) {
        ConfigurationSection section = plugin.getConfig()
                .getConfigurationSection("shard-shop.spawners." + spawnerId);
        if (section == null) return;
        String entityTypeName = section.getString("entity-type", "PIG");
        EntityType entityType;
        try {
            entityType = EntityType.valueOf(entityTypeName.toUpperCase());
        } catch (IllegalArgumentException e) {
            player.sendMessage(ChatColor.RED + "Loai mob khong hop le trong config: " + entityTypeName);
            return;
        }
        double price = section.getDouble("price");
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
        double totalPrice = com.example.legendaryshop.util.PriceCalculator.total(context.getPrice(), quantity);
        String niceName = context.getDisplayName() != null
                ? ChatColor.stripColor(GuiUtil.colorize(context.getDisplayName()))
                : GuiUtil.properCase(context.getItemId());

        if (!Double.isFinite(totalPrice)) {
            plugin.getLogger().warning("Blocked purchase with invalid price for item " + context.getItemId());
            player.sendMessage(ChatColor.RED + "This shop item has an invalid price. Contact an administrator.");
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

    // ===============================================================
    // FIX CHINH: Sound.valueOf() gay NullPointerException tren Paper 1.20.5+
    // vi key registry cua mot so sound (UI_BUTTON_CLICK, ...) la null.
    // => Dung API playSound(Location, String, ...) cua Paper, fallback ve
    //    enum Sound neu server cu, va bat Throwable de khong bao gio crash event.
    // ===============================================================
    private void playSound(Player player, String soundType) {
        String rawName = plugin.getConfig().getString("sounds." + soundType, "");
        if (rawName == null || rawName.isEmpty()) return;

        float volume = (float) plugin.getConfig().getDouble("sounds." + soundType + "-volume", 0.5);

        // Thu 1: Paper API nhan truc tiep ten sound dang String (namespace hien dai).
        try {
            player.playSound(player.getLocation(), rawName.toLowerCase(), volume, 1.0f);
            return;
        } catch (Throwable ignored) {
            // Server khong ho tro -> fallback.
        }

        // Thu 2: Fallback cho server cu, dung enum Sound.
        try {
            Sound sound = Sound.valueOf(rawName.toUpperCase());
            player.playSound(player.getLocation(), sound, volume, 1.0f);
        } catch (Throwable ignored) {
            // Sound khong hop le trong ca 2 cach -> bo qua, khong lam sap event.
        }
    }

    private String formatNumber(double value) {
        if (value == Math.floor(value)) {
            return String.format("%,d", (long) value);
        }
        return String.format("%,.2f", value);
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
