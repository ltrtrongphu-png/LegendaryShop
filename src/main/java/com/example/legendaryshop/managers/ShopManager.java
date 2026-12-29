package com.example.legendaryshop.managers;

import com.example.legendaryshop.model.PurchaseContext;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public final class ShopManager {
    private final ConcurrentMap<UUID, Integer> quantities = new ConcurrentHashMap<>();
    private final ConcurrentMap<UUID, PurchaseContext> purchaseContexts = new ConcurrentHashMap<>();
    private final ConcurrentMap<UUID, ConcurrentMap<String, Integer>> categoryPages = new ConcurrentHashMap<>();
    private final ConcurrentMap<UUID, Integer> shardPages = new ConcurrentHashMap<>();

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
        Map<String, Integer> pages = categoryPages.get(player.getUniqueId());
        return pages == null ? 0 : pages.getOrDefault(category, 0);
    }

    public void setCategoryPage(Player player, String category, int page) {
        categoryPages.computeIfAbsent(player.getUniqueId(), ignored -> new ConcurrentHashMap<>())
                .put(category, Math.max(0, page));
    }

    public int getShardPage(Player player) {
        return shardPages.getOrDefault(player.getUniqueId(), 0);
    }

    public void setShardPage(Player player, int page) {
        shardPages.put(player.getUniqueId(), Math.max(0, page));
    }

    public void clearPurchase(Player player) {
        UUID id = player.getUniqueId();
        quantities.remove(id);
        purchaseContexts.remove(id);
    }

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
