package com.example.legendaryshop.gui;

import org.bukkit.Bukkit;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/** Identifies AetherisShop menus without relying on a display title that other plugins can reuse. */
public final class ShopInventoryHolder implements InventoryHolder {
    public enum Type {
        MAIN,
        CATEGORY,
        SHARD,
        BUY
    }

    private final Type type;
    private final String key;
    private Inventory inventory;

    private ShopInventoryHolder(Type type, String key) {
        this.type = type;
        this.key = key;
    }

    public static Inventory create(Type type, String key, int size, String title) {
        ShopInventoryHolder holder = new ShopInventoryHolder(type, key);
        Inventory inventory = Bukkit.createInventory(holder, size, title);
        holder.inventory = inventory;
        return inventory;
    }

    public Type getType() {
        return type;
    }

    public String getKey() {
        return key;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
