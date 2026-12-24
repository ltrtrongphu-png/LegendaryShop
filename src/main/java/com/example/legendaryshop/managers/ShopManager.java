package com.example.legendaryshop.managers;

import com.example.legendaryshop.model.PurchaseContext;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class ShopManager {
    private final Map<UUID, Integer> quantities = new HashMap<>();
    private final Map<UUID, PurchaseContext> purchaseContexts = new HashMap<>();
    private final Map<UUID, Map<String, Integer>> categoryPages = new HashMap<>();
    private final Map<UUID, Integer> shardPages = new HashMap<>();

    public int getQuantity(Player player) {
        return quantities.getOrDefault(player.getUniqueId(), 1);
    }

    public void setQuantity(Player player, int quantity) {
        quantities.put(player.getUniqueId(), Math.max(1, quantity));
    }

    public void setPurchaseContext(Player player, PurchaseContext context) {
        purchaseContexts.put(player.getUniqueId(), context);
    }

    public PurchaseContext getPurchaseContext(Player player) {
        return purchaseContexts.get(player.getUniqueId());
    }

    public int getCategoryPage(Player player, String category) {
        return categoryPages.getOrDefault(player.getUniqueId(), Map.of()).getOrDefault(category, 0);
    }

    public void setCategoryPage(Player player, String category, int page) {
        categoryPages.computeIfAbsent(player.getUniqueId(), ignored -> new HashMap<>())
                .put(category, Math.max(0, page));
    }

    public int getShardPage(Player player) {
        return shardPages.getOrDefault(player.getUniqueId(), 0);
    }

    public void setShardPage(Player player, int page) {
        shardPages.put(player.getUniqueId(), Math.max(0, page));
    }

    /** Clears a completed/cancelled purchase while preserving the user's menu page. */
    public void clearPurchase(Player player) {
        UUID id = player.getUniqueId();
        quantities.remove(id);
        purchaseContexts.remove(id);
    }

    /** Clears every bit of session state, for example when the player disconnects. */
    public void clear(Player player) {
        UUID id = player.getUniqueId();
        clearPurchase(player);
        categoryPages.remove(id);
        shardPages.remove(id);
    }

    public void clearAll() {
        quantities.clear();
        purchaseContexts.clear();
        categoryPages.clear();
        shardPages.clear();
    }
}
