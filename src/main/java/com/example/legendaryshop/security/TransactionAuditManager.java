package com.example.legendaryshop.security;

import com.example.legendaryshop.LegendaryShop;
import org.bukkit.entity.Player;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public final class TransactionAuditManager {
    private static final String HEADER = "timestamp,event,player_uuid,player_name,item,quantity,currency,total";
    private final LegendaryShop plugin;
    private final Path directory;
    private final ExecutorService writer = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "AetherisShop-Audit");
        thread.setDaemon(true);
        return thread;
    });

    public TransactionAuditManager(LegendaryShop plugin) {
        this.plugin = plugin;
        this.directory = plugin.getDataFolder().toPath().resolve("logs");
    }

    public void record(String event, Player player, String item, int quantity, String currency, double total) {
        if (!plugin.getConfig().getBoolean("security.audit-log-enabled", true)) return;
        if (player == null || quantity < 0 || !Double.isFinite(total)) return;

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
            plugin.getLogger().severe("Transaction audit write failed: " + exception.getMessage());
        }
    }

    private String csv(String value) {
        String safe = value == null ? "" : value.replace("\"", "\"\"");
        return "\"" + safe + "\"";
    }

    public void shutdown() {
        writer.shutdown();
        try {
            if (!writer.awaitTermination(2, TimeUnit.SECONDS)) writer.shutdownNow();
        } catch (InterruptedException exception) {
            writer.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
