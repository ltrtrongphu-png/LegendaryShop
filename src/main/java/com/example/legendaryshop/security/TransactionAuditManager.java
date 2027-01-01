package com.example.legendaryshop.security;

import com.example.legendaryshop.LegendaryShop;
import org.bukkit.entity.Player;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public final class TransactionAuditManager {
    private static final String HEADER = "timestamp,event,player_uuid,player_name,item,quantity,currency,total";
    private static final int HISTORY_PAGE_SIZE_DEFAULT = 8;
    private final LegendaryShop plugin;
    private final Path directory;
    private final ExecutorService writer = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "AetherisShop-Audit-History");
        thread.setDaemon(true);
        return thread;
    });

    public TransactionAuditManager(LegendaryShop plugin) {
        this.plugin = plugin;
        this.directory = plugin.getDataFolder().toPath().resolve("logs");
    }

    public void record(String event, Player player, String item, int quantity, String currency, double total) {
        boolean auditEnabled = plugin.getConfig().getBoolean("security.audit-log-enabled", true);
        boolean historyEnabled = plugin.getConfig().getBoolean("history.enabled", true);
        if (!auditEnabled && !historyEnabled) return;
        if (player == null || !isValidHistoryRecord(event, quantity, currency, total, item, player.getName())) return;

        String line = String.join(",",
                csv(Instant.now().toString()),
                csv(event),
                csv(player.getUniqueId().toString()),
                csv(player.getName()),
                csv(item),
                Integer.toString(quantity),
                csv(currency),
                Double.toString(total)) + System.lineSeparator();

        try {
            writer.execute(() -> append(line));
        } catch (RuntimeException exception) {
            plugin.getLogger().warning("Could not queue transaction audit entry: " + exception.getMessage());
        }
    }

    /**
     * Reads transaction history off-thread. Pass a UUID for a player's own history,
     * a name for an offline player's history, or neither for the global history.
     * Filter accepts ALL, BUY or SELL.
     */
    public void queryHistory(UUID playerId, String playerName, String filter, int requestedPage,
                             Consumer<HistoryPage> callback) {
        int pageSize = Math.max(1, Math.min(20,
                plugin.getConfig().getInt("history.page-size", HISTORY_PAGE_SIZE_DEFAULT)));
        queryHistory(playerId, playerName, filter, requestedPage, pageSize, callback);
    }

    /**
     * Reads transaction history off-thread. The requested page size is capped to keep
     * inventory-backed history views within a predictable bound.
     */
    public void queryHistory(UUID playerId, String playerName, String filter, int requestedPage,
                             int requestedPageSize, Consumer<HistoryPage> callback) {
        String normalizedFilter = normalizeFilter(filter);
        if (!plugin.getConfig().getBoolean("history.enabled", true)) {
            callback.accept(new HistoryPage(List.of(), 1, 1, 0, playerName, normalizedFilter));
            return;
        }
        int pageSize = Math.max(1, Math.min(28, requestedPageSize));
        int page = Math.max(1, requestedPage);
        String normalizedName = playerName == null ? null : playerName.toLowerCase(Locale.ROOT);

        try {
            writer.execute(() -> {
                List<HistoryEntry> entries = new ArrayList<>();
                Path file = directory.resolve("transactions.csv");
                if (Files.isRegularFile(file)) {
                    try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                        String line;
                        boolean header = true;
                        while ((line = reader.readLine()) != null) {
                            if (header) {
                                header = false;
                                if (line.startsWith("timestamp,")) continue;
                            }
                            List<String> fields = parseCsvLine(line);
                            if (fields.size() != 8) continue;
                            try {
                                String event = fields.get(1);
                                String uuid = fields.get(2);
                                String name = fields.get(3);
                                if (playerId != null && !playerId.toString().equalsIgnoreCase(uuid)) continue;
                                if (normalizedName != null && !normalizedName.equals(name.toLowerCase(Locale.ROOT))) continue;
                                if (!matchesFilter(event, normalizedFilter)) continue;
                                int quantity = Integer.parseInt(fields.get(5));
                                double total = Double.parseDouble(fields.get(7));
                                String currency = fields.get(6);
                                if (!isValidHistoryRecord(event, quantity, currency, total, fields.get(4), name)) {
                                    continue;
                                }
                                entries.add(new HistoryEntry(
                                        Instant.parse(fields.get(0)),
                                        event,
                                        uuid,
                                        name,
                                        fields.get(4),
                                        quantity,
                                        currency,
                                        total
                                ));
                            } catch (RuntimeException malformedLine) {
                                // Skip malformed or partially written rows without breaking history.
                            }
                        }
                    } catch (IOException exception) {
                        plugin.getLogger().warning("Could not read transaction history: " + exception.getMessage());
                    }
                }

                Collections.reverse(entries);
                int total = entries.size();
                int pageCount = Math.max(1, (int) Math.ceil(total / (double) pageSize));
                int safePage = Math.min(page, pageCount);
                int from = Math.min(total, (safePage - 1) * pageSize);
                int to = Math.min(total, from + pageSize);
                List<HistoryEntry> slice = List.copyOf(entries.subList(from, to));
                String displayName = playerId == null && playerName == null
                        ? "All players"
                        : (slice.isEmpty() ? playerName : slice.get(0).playerName());
                callback.accept(new HistoryPage(slice, safePage, pageCount, total, displayName, normalizedFilter));
            });
        } catch (RuntimeException exception) {
            plugin.getLogger().warning("Could not queue history query: " + exception.getMessage());
            callback.accept(new HistoryPage(List.of(), 1, 1, 0, playerName, normalizedFilter));
        }
    }

    private boolean matchesFilter(String event, String filter) {
        if ("ALL".equals(filter)) return true;
        if ("BUY".equals(filter)) return "PURCHASE".equalsIgnoreCase(event);
        return event != null && event.toUpperCase(Locale.ROOT).startsWith("SELL");
    }

    private String normalizeFilter(String filter) {
        if (filter == null) return "ALL";
        String value = filter.toUpperCase(Locale.ROOT);
        return value.equals("BUY") || value.equals("SELL") ? value : "ALL";
    }

    static boolean isValidHistoryRecord(String event, int quantity, String currency,
                                         double total, String item, String playerName) {
        boolean supportedEvent = "PURCHASE".equalsIgnoreCase(event)
                || "SELL_HAND".equalsIgnoreCase(event)
                || "SELL_ALL".equalsIgnoreCase(event)
                || "SELL_GUI".equalsIgnoreCase(event);
        boolean supportedCurrency = "MONEY".equalsIgnoreCase(currency)
                || "SHARDS".equalsIgnoreCase(currency);
        return quantity >= 1 && Double.isFinite(total) && total > 0.0
                && item != null && !item.isBlank()
                && playerName != null && !playerName.isBlank()
                && supportedEvent && supportedCurrency;
    }

    static List<String> parseCsvLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char current = line.charAt(i);
            if (current == '"') {
                if (quoted && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    field.append('"');
                    i++;
                } else {
                    quoted = !quoted;
                }
            } else if (current == ',' && !quoted) {
                fields.add(field.toString());
                field.setLength(0);
            } else {
                field.append(current);
            }
        }
        fields.add(field.toString());
        return fields;
    }

    private String csv(String value) {
        String safe = value == null ? "" : value.replace("\"", "\"\"");
        return "\"" + safe + "\"";
    }

    private void append(String line) {
        Path file = directory.resolve("transactions.csv");
        try {
            Files.createDirectories(directory);
            if (Files.notExists(file)) {
                Files.writeString(file, HEADER + System.lineSeparator(), StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            }
            Files.writeString(file, line, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException exception) {
            plugin.getLogger().severe("Transaction history write failed: " + exception.getMessage());
        }
    }

    public void shutdown() {
        writer.shutdown();
        try {
            if (!writer.awaitTermination(3, TimeUnit.SECONDS)) writer.shutdownNow();
        } catch (InterruptedException exception) {
            writer.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    public record HistoryEntry(Instant timestamp, String event, String playerId, String playerName,
                               String item, int quantity, String currency, double total) { }

    public record HistoryPage(List<HistoryEntry> entries, int page, int pages, int totalEntries,
                              String playerName, String filter) { }
}
