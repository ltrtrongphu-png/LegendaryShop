package com.example.legendaryshop.gui;

import com.example.legendaryshop.LegendaryShop;
import com.example.legendaryshop.security.TransactionAuditManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public final class HistoryGUI {
    public static final String LIST_TITLE = ChatColor.DARK_GRAY + "Aetheris History";
    public static final String DETAILS_TITLE = ChatColor.DARK_GRAY + "History Details";
    private static final int PAGE_SIZE = 28;
    private static final int[] ENTRY_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43
    };
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss", Locale.ROOT).withZone(ZoneId.systemDefault());

    private final LegendaryShop plugin;
    private final Map<UUID, TransactionAuditManager.HistoryPage> currentPages = new ConcurrentHashMap<>();
    private final Map<UUID, Long> requestIds = new ConcurrentHashMap<>();
    private final AtomicLong requestSequence = new AtomicLong();

    public HistoryGUI(LegendaryShop plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, String filter, int page) {
        if (player == null || !player.hasPermission("aetherisshop.history")) return;
        String safeFilter = normalizeFilter(filter);
        int safePage = Math.max(1, page);
        UUID playerId = player.getUniqueId();
        long requestId = requestSequence.incrementAndGet();
        requestIds.put(playerId, requestId);

        Inventory loading = createInventory(View.LOADING, requestId, 54, LIST_TITLE);
        ItemStack filler = GuiUtil.filler(Material.GRAY_STAINED_GLASS_PANE);
        for (int slot = 0; slot < loading.getSize(); slot++) loading.setItem(slot, filler);
        loading.setItem(22, GuiUtil.item(Material.CLOCK, "&eLoading transaction history...",
                "&7Reading your saved purchases and sales."));
        player.openInventory(loading);

        plugin.getAuditManager().queryHistory(playerId, player.getName(),
                safeFilter, safePage, PAGE_SIZE, result ->
                        plugin.getSchedulerBridge().runForPlayer(player,
                                () -> renderList(player, result, requestId),
                                () -> requestIds.remove(playerId, requestId)));
    }

    public void openDetails(Player player, TransactionAuditManager.HistoryEntry entry) {
        if (player == null || entry == null || !player.hasPermission("aetherisshop.history")) return;
        Inventory inventory = createInventory(View.DETAILS, -1L, 27, DETAILS_TITLE);
        ItemStack filler = GuiUtil.filler(Material.BLACK_STAINED_GLASS_PANE);
        for (int slot = 0; slot < inventory.getSize(); slot++) inventory.setItem(slot, filler);

        String itemName = formatItemName(entry.item());
        boolean purchase = isPurchase(entry);
        Material material = resolveMaterial(entry.item());
        ItemStack item = GuiUtil.item(material,
                (purchase ? "&a&lBUY &f" : "&6&lSELL &f") + itemName,
                "&7Quantity: &f" + entry.quantity() + "x",
                "&7Currency: &f" + currencyName(entry.currency()),
                "&7Total: &e" + formatTotal(entry.total(), entry.currency()));
        item.setAmount(Math.max(1, Math.min(64, entry.quantity())));
        inventory.setItem(11, item);

        inventory.setItem(15, GuiUtil.item(Material.WRITABLE_BOOK, "&e&lTransaction Details",
                "&7Player: &f" + entry.playerName(),
                "&7Action: " + (purchase ? "&aPurchase" : "&6Sale"),
                "&7Item: &f" + itemName,
                "&7Quantity: &f" + entry.quantity(),
                "&7Currency: &f" + currencyName(entry.currency()),
                "&7Total: &e" + formatTotal(entry.total(), entry.currency()),
                "&7Time: &f" + DATE_FORMAT.format(entry.timestamp())));
        inventory.setItem(22, GuiUtil.item(Material.ARROW, "&a&lBack to History", "&7Return to your transaction list."));
        inventory.setItem(26, GuiUtil.item(Material.BARRIER, "&cClose", "&7Close this menu."));
        player.openInventory(inventory);
    }

    public void back(Player player) {
        TransactionAuditManager.HistoryPage page = currentPages.get(player.getUniqueId());
        if (page == null) {
            open(player, "ALL", 1);
        } else {
            open(player, page.filter(), page.page());
        }
    }

    public TransactionAuditManager.HistoryPage getCurrentPage(Player player) {
        return currentPages.get(player.getUniqueId());
    }

    public void clear(Player player) {
        if (player == null) return;
        UUID playerId = player.getUniqueId();
        currentPages.remove(playerId);
        requestIds.remove(playerId);
    }

    public boolean isListInventory(Inventory inventory) {
        return inventory != null && inventory.getHolder() instanceof HistoryHolder holder
                && holder.view == View.LIST;
    }

    public boolean isDetailsInventory(Inventory inventory) {
        return inventory != null && inventory.getHolder() instanceof HistoryHolder holder
                && holder.view == View.DETAILS;
    }

    public boolean isLoadingInventory(Inventory inventory) {
        return inventory != null && inventory.getHolder() instanceof HistoryHolder holder
                && holder.view == View.LOADING;
    }

    private Inventory createInventory(View view, long requestId, int size, String title) {
        HistoryHolder holder = new HistoryHolder(view, requestId);
        Inventory inventory = Bukkit.createInventory(holder, size, title);
        holder.inventory = inventory;
        return inventory;
    }

    private void renderList(Player player, TransactionAuditManager.HistoryPage page, long requestId) {
        if (player == null) return;
        UUID playerId = player.getUniqueId();
        if (!player.isOnline() || !player.hasPermission("aetherisshop.history")) {
            requestIds.remove(playerId, requestId);
            return;
        }
        if (!Long.valueOf(requestId).equals(requestIds.get(playerId))) return;
        Inventory currentlyOpen = player.getOpenInventory().getTopInventory();
        if (!(currentlyOpen.getHolder() instanceof HistoryHolder holder)
                || holder.view != View.LOADING || holder.requestId != requestId) {
            requestIds.remove(playerId, requestId);
            return;
        }

        currentPages.put(playerId, page);
        Inventory inventory = createInventory(View.LIST, requestId, 54, LIST_TITLE);
        ItemStack filler = GuiUtil.filler(Material.GRAY_STAINED_GLASS_PANE);
        for (int slot = 0; slot < inventory.getSize(); slot++) inventory.setItem(slot, filler);

        inventory.setItem(3, GuiUtil.item(Material.GOLD_INGOT,
                page.filter().equals("BUY") ? "&a&lBUY HISTORY" : "&e&lBUY HISTORY",
                "&7Show successful purchases.", page.filter().equals("BUY") ? "&aSelected" : "&8Click to filter"));
        inventory.setItem(4, GuiUtil.item(Material.BOOK,
                page.filter().equals("ALL") ? "&a&lALL TRANSACTIONS" : "&f&lALL TRANSACTIONS",
                "&7Show purchases and sales.", page.filter().equals("ALL") ? "&aSelected" : "&8Click to filter"));
        inventory.setItem(5, GuiUtil.item(Material.EMERALD,
                page.filter().equals("SELL") ? "&a&lSELL HISTORY" : "&6&lSELL HISTORY",
                "&7Show successful sales.", page.filter().equals("SELL") ? "&aSelected" : "&8Click to filter"));

        List<TransactionAuditManager.HistoryEntry> entries = page.entries();
        for (int index = 0; index < entries.size() && index < ENTRY_SLOTS.length; index++) {
            TransactionAuditManager.HistoryEntry entry = entries.get(index);
            boolean purchase = isPurchase(entry);
            String itemName = formatItemName(entry.item());
            ItemStack display = GuiUtil.item(resolveMaterial(entry.item()),
                    (purchase ? "&a&lBUY &f" : "&6&lSELL &f") + itemName,
                    "&7Quantity: &f" + entry.quantity() + "x",
                    "&7Total: &e" + formatTotal(entry.total(), entry.currency()),
                    "&7Time: &f" + DATE_FORMAT.format(entry.timestamp()),
                    "&8Click for transaction details.");
            display.setAmount(Math.max(1, Math.min(64, entry.quantity())));
            inventory.setItem(ENTRY_SLOTS[index], display);
        }

        if (entries.isEmpty()) {
            inventory.setItem(31, GuiUtil.item(Material.BARRIER, "&cNo Transactions Found",
                    "&7There are no records for this filter yet."));
        }

        inventory.setItem(45, GuiUtil.item(Material.ARROW, "&fPrevious Page",
                page.page() > 1 ? "&7Go to page " + (page.page() - 1) : "&8You are on the first page."));
        inventory.setItem(49, GuiUtil.item(Material.NAME_TAG, "&e&lPage " + page.page() + "/" + page.pages(),
                "&7Transactions: &f" + page.totalEntries(),
                "&7Showing: &f" + entries.size() + " &7records",
                "&7Player: &f" + safePlayerName(page.playerName())));
        inventory.setItem(53, GuiUtil.item(Material.ARROW, "&fNext Page",
                page.page() < page.pages() ? "&7Go to page " + (page.page() + 1) : "&8You are on the last page."));
        inventory.setItem(51, GuiUtil.item(Material.BARRIER, "&cClose", "&7Close this menu."));
        player.openInventory(inventory);
    }

    public int entryIndexForSlot(int slot) {
        for (int index = 0; index < ENTRY_SLOTS.length; index++) {
            if (ENTRY_SLOTS[index] == slot) return index;
        }
        return -1;
    }

    public void playClick(Player player) {
        GuiUtil.playSound(player, "UI_BUTTON_CLICK", 0.5f, 1.0f);
    }

    private Material resolveMaterial(String rawItem) {
        String materialName = rawItem == null ? "" : rawItem.trim();
        int separator = materialName.lastIndexOf(':');
        if (separator >= 0 && separator + 1 < materialName.length()) {
            materialName = materialName.substring(separator + 1);
        }
        materialName = materialName.replace(' ', '_').toUpperCase(Locale.ROOT);
        Material material = Material.matchMaterial(materialName);
        return material == null || material.isAir() ? Material.PAPER : material;
    }

    private String formatItemName(String rawItem) {
        String value = rawItem == null ? "Unknown item" : rawItem.trim();
        int separator = value.lastIndexOf(':');
        if (separator >= 0 && separator + 1 < value.length()) value = value.substring(separator + 1);
        return GuiUtil.properCase(value);
    }

    private boolean isPurchase(TransactionAuditManager.HistoryEntry entry) {
        return "PURCHASE".equalsIgnoreCase(entry.event());
    }

    private String normalizeFilter(String filter) {
        if (filter == null) return "ALL";
        String value = filter.toUpperCase(Locale.ROOT);
        return value.equals("BUY") || value.equals("SELL") ? value : "ALL";
    }

    private String currencyName(String currency) {
        return "SHARDS".equalsIgnoreCase(currency) ? "Shards" : "Money";
    }

    private String formatTotal(double total, String currency) {
        String value = String.format(Locale.ROOT, "%,.2f", total);
        return "SHARDS".equalsIgnoreCase(currency) ? value + " Shards" : "$" + value;
    }

    private String safePlayerName(String name) {
        return name == null || name.isBlank() ? "Unknown" : name;
    }

    private enum View {
        LOADING,
        LIST,
        DETAILS
    }

    private static final class HistoryHolder implements InventoryHolder {
        private final View view;
        private final long requestId;
        private Inventory inventory;

        private HistoryHolder(View view, long requestId) {
            this.view = view;
            this.requestId = requestId;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}
