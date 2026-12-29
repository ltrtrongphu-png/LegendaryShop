package com.example.legendaryshop.listeners;

import com.example.legendaryshop.gui.HistoryGUI;
import com.example.legendaryshop.security.TransactionAuditManager;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;

public final class HistoryGUIListener implements Listener {
    private final HistoryGUI historyGUI;

    public HistoryGUIListener(HistoryGUI historyGUI) {
        this.historyGUI = historyGUI;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        String title = event.getView().getTitle();
        boolean listView = HistoryGUI.LIST_TITLE.equals(title);
        boolean detailsView = HistoryGUI.DETAILS_TITLE.equals(title);
        if (!listView && !detailsView) return;

        event.setCancelled(true);
        if (event.getClickedInventory() != event.getView().getTopInventory()) return;
        int slot = event.getSlot();

        if (detailsView) {
            if (slot == 22) {
                historyGUI.playClick(player);
                historyGUI.back(player);
            } else if (slot == 26) {
                player.closeInventory();
            }
            return;
        }

        TransactionAuditManager.HistoryPage page = historyGUI.getCurrentPage(player);
        if (page == null) return;

        if (slot == 3) {
            historyGUI.playClick(player);
            historyGUI.open(player, "BUY", 1);
        } else if (slot == 4) {
            historyGUI.playClick(player);
            historyGUI.open(player, "ALL", 1);
        } else if (slot == 5) {
            historyGUI.playClick(player);
            historyGUI.open(player, "SELL", 1);
        } else if (slot == 45 && page.page() > 1) {
            historyGUI.playClick(player);
            historyGUI.open(player, page.filter(), page.page() - 1);
        } else if (slot == 53 && page.page() < page.pages()) {
            historyGUI.playClick(player);
            historyGUI.open(player, page.filter(), page.page() + 1);
        } else if (slot == 51) {
            player.closeInventory();
        } else {
            int index = historyGUI.entryIndexForSlot(slot);
            if (index >= 0 && index < page.entries().size()) {
                historyGUI.playClick(player);
                historyGUI.openDetails(player, page.entries().get(index));
            }
        }
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        String title = event.getView().getTitle();
        if (HistoryGUI.LIST_TITLE.equals(title) || HistoryGUI.DETAILS_TITLE.equals(title)) {
            event.setCancelled(true);
        }
    }
}
