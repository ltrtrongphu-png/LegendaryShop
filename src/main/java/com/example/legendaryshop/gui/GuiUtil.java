package com.example.legendaryshop.gui;

import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class GuiUtil {
    private GuiUtil() {
    }

    public static String colorize(String value) {
        return ChatColor.translateAlternateColorCodes('&', value == null ? "" : value);
    }

    public static ItemStack item(Material material, String name, String... loreLines) {
        if (material == null || material.isAir()) material = Material.BARRIER;
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(colorize(name));
            if (loreLines != null && loreLines.length > 0) {
                List<String> lore = new ArrayList<>(loreLines.length);
                for (String line : loreLines) lore.add(colorize(line));
                meta.setLore(lore);
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    public static ItemStack filler(Material material) {
        return item(material, " ");
    }

    /**
     * Uses the Bukkit Sound enum so the same bytecode runs on Spigot and Paper-derived
     * servers. Accepts enum-style names and namespaced/dotted Minecraft sound keys.
     */
    public static void playSound(Player player, String rawName, float volume, float pitch) {
        if (player == null || rawName == null || rawName.isBlank()) return;

        String soundName = rawName.trim();
        int namespace = soundName.lastIndexOf(':');
        if (namespace >= 0) soundName = soundName.substring(namespace + 1);
        soundName = soundName.replace('.', '_').toUpperCase(Locale.ROOT);

        try {
            player.playSound(player.getLocation(), Sound.valueOf(soundName), volume, pitch);
        } catch (IllegalArgumentException ignored) {
            // An invalid or unavailable optional sound should never break a shop action.
        }
    }

    public static String properCase(String input) {
        if (input == null || input.isEmpty()) return input;
        String[] words = input.toLowerCase(Locale.ROOT).replace('_', ' ').split(" ");
        StringBuilder result = new StringBuilder();
        for (String word : words) {
            if (word.isEmpty()) continue;
            result.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1)).append(' ');
        }
        return result.toString().trim();
    }
}
