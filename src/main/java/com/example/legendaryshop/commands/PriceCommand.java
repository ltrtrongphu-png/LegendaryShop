package com.example.legendaryshop.commands;

import com.example.legendaryshop.LegendaryShop;
import com.example.legendaryshop.gui.GuiUtil;
import com.example.legendaryshop.util.PriceCalculator;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.Locale;

public final class PriceCommand implements CommandExecutor {
    private final LegendaryShop plugin;

    public PriceCommand(LegendaryShop plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender.hasPermission("aetherisshop.use") || sender.hasPermission("legendaryshop.use"))) {
            sender.sendMessage(ChatColor.RED + "You do not have permission to use price lookup.");
            return true;
        }

        Material material;
        if (args.length == 0 || (args.length == 1 && args[0].equalsIgnoreCase("hand"))) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(ChatColor.YELLOW + "Usage: /price <material> (console cannot inspect a held item).");
                return true;
            }
            material = player.getInventory().getItemInMainHand().getType();
        } else {
            material = Material.matchMaterial(String.join("_", args).replace(' ', '_'));
        }

        if (material == null || material.isAir()) {
            sender.sendMessage(ChatColor.RED + "Unknown material. Use a Minecraft material name, e.g. DIAMOND_SWORD.");
            return true;
        }

        sender.sendMessage(ChatColor.GOLD + "════ AetherisShop Price: " + ChatColor.WHITE
                + GuiUtil.properCase(material.name()) + ChatColor.GOLD + " ════");
        boolean foundBuy = false;
        ConfigurationSection categories = plugin.getConfig().getConfigurationSection("categories");
        if (categories != null) {
            for (String category : categories.getKeys(false)) {
                ConfigurationSection items = categories.getConfigurationSection(category + ".items");
                if (items == null) continue;
                for (String id : items.getKeys(false)) {
                    ConfigurationSection entry = items.getConfigurationSection(id);
                    if (entry == null || !material.name().equalsIgnoreCase(entry.getString("material", ""))) continue;
                    double price = entry.getDouble("price", Double.NaN);
                    if (!PriceCalculator.isValidUnitPrice(price)) continue;
                    String categoryName = ChatColor.stripColor(GuiUtil.colorize(
                            categories.getString(category + ".display-name", category)));
                    sender.sendMessage(ChatColor.YELLOW + "Buy (" + categoryName + "): "
                            + ChatColor.GREEN + "$" + format(price) + ChatColor.GRAY + " per item");
                    foundBuy = true;
                }
            }
        }
        if (material == Material.SPAWNER) {
            ConfigurationSection spawners = plugin.getConfig().getConfigurationSection("shard-shop.spawners");
            if (spawners != null) {
                for (String id : spawners.getKeys(false)) {
                    ConfigurationSection spawner = spawners.getConfigurationSection(id);
                    if (spawner == null) continue;
                    double shardPrice = spawner.getDouble("price", Double.NaN);
                    if (!PriceCalculator.isValidWholeNumberUnitPrice(shardPrice)) continue;
                    String entity = spawner.getString("entity-type", id);
                    sender.sendMessage(ChatColor.YELLOW + "Buy (" + GuiUtil.properCase(entity) + " Spawner): "
                            + ChatColor.LIGHT_PURPLE + format(shardPrice) + " Shards");
                    foundBuy = true;
                }
            }
        }
        if (!foundBuy) sender.sendMessage(ChatColor.GRAY + "Buy price: not configured.");

        if (plugin.getSellManager().isSellable(material)) {
            sender.sendMessage(ChatColor.YELLOW + "Sell: " + ChatColor.GREEN + "$"
                    + format(plugin.getSellManager().getUnitPrice(material)) + ChatColor.GRAY + " per item");
        } else {
            sender.sendMessage(ChatColor.GRAY + "Sell price: not configured.");
        }
        return true;
    }

    private String format(double value) {
        return value == Math.floor(value)
                ? String.format(Locale.ROOT, "%,.0f", value)
                : String.format(Locale.ROOT, "%,.2f", value);
    }
}