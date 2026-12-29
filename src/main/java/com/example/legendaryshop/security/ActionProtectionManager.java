package com.example.legendaryshop.security;

import com.example.legendaryshop.LegendaryShop;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;

import java.util.ArrayDeque;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public final class ActionProtectionManager {
    private static final long WINDOW_NANOS = 60_000_000_000L;
    private final LegendaryShop plugin;
    private final ConcurrentMap<UUID, Long> lastAction = new ConcurrentHashMap<>();
    private final ConcurrentMap<UUID, ArrayDeque<Long>> recentActions = new ConcurrentHashMap<>();
    private final Set<UUID> inFlightTransactions = ConcurrentHashMap.newKeySet();

    public ActionProtectionManager(LegendaryShop plugin) {
        this.plugin = plugin;
    }

    public boolean tryAcquire(Player player, String action) {
        if (!plugin.getConfig().getBoolean("security.rate-limit-enabled", true)) return true;
        UUID id = player.getUniqueId();
        long now = System.nanoTime();
        long cooldownMs = Math.max(0L, plugin.getConfig().getLong("security.action-cooldown-ms", 500L));
        Long previous = lastAction.get(id);
        if (previous != null && now - previous < cooldownMs * 1_000_000L) {
            player.sendMessage(ChatColor.RED + "Thao tác quá nhanh. Vui lòng thử lại sau.");
            return false;
        }

        ArrayDeque<Long> timestamps = recentActions.computeIfAbsent(id, ignored -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && now - timestamps.peekFirst() > WINDOW_NANOS) timestamps.removeFirst();
            int maxPerMinute = Math.max(1, plugin.getConfig().getInt("security.max-actions-per-minute", 30));
            if (timestamps.size() >= maxPerMinute) {
                player.sendMessage(ChatColor.RED + "Bạn đã đạt giới hạn thao tác trong phút này.");
                plugin.getLogger().warning("Rate limit blocked " + player.getName() + " for action " + action + ".");
                return false;
            }
            timestamps.addLast(now);
        }
        lastAction.put(id, now);
        return true;
    }

    public boolean beginTransaction(Player player) {
        return inFlightTransactions.add(player.getUniqueId());
    }

    public void endTransaction(UUID playerId) {
        inFlightTransactions.remove(playerId);
    }

    public void clear(UUID playerId) {
        lastAction.remove(playerId);
        recentActions.remove(playerId);
        inFlightTransactions.remove(playerId);
    }

    public void clearAll() {
        lastAction.clear();
        recentActions.clear();
        inFlightTransactions.clear();
    }
}
