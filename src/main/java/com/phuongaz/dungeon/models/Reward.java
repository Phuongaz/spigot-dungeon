package com.phuongaz.dungeon.models;

import org.bukkit.Location;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;


public final class Reward {
    private final int exp;
    private final Location dropLocation;
    private final List<ItemStack> items;

    public Reward(int exp, Location dropLocation, List<ItemStack> items) {
        this.exp = exp;
        this.dropLocation = dropLocation;
        this.items = new ArrayList<>(items);
    }

    public int getExp() {
        return exp;
    }

    public Location getDropLocation() {
        return dropLocation;
    }

    public List<ItemStack> getItems() {
        return Collections.unmodifiableList(items);
    }
}

