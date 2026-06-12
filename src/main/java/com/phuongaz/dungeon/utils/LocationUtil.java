package com.phuongaz.dungeon.utils;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;

import java.util.Optional;

/**
 * Location helpers.
 */
public final class LocationUtil {

    private LocationUtil() {}

    /**
     * Parses a string in the form "x,y,z" optionally with world as "world:x,y,z".
     * If world is omitted, returns a location with null world.
     */
    public static Optional<Location> parseToGlobalLocation(String input) {
        if (input == null || input.isBlank()) return Optional.empty();
        try {
            String s = input.trim();
            World world = null;
            String coords = s;
            if (s.contains(":")) {
                String[] split = s.split(":", 2);
                world = Bukkit.getWorld(split[0]);
                coords = split[1];
            }
            String[] parts = coords.split(",");
            double x = Double.parseDouble(parts[0]);
            double y = Double.parseDouble(parts[1]);
            double z = Double.parseDouble(parts[2]);
            return Optional.of(new Location(world, x, y, z));
        } catch (Exception e) {
            return Optional.empty();
        }
    }
}

