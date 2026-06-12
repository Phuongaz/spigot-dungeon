package com.phuongaz.dungeon.events;

import org.bukkit.World;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.Map;
import java.util.UUID;

public final class DungeonFloorEndEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();

    private final String instanceId;
    private final String dungeonName;
    private final int floorNumber;
    private final World world;
    private final boolean success;
    private final Map<UUID, Double> damageData;

    public DungeonFloorEndEvent(String instanceId, String dungeonName, int floorNumber, World world, boolean success, Map<UUID, Double> damageData) {
        this.instanceId = instanceId;
        this.dungeonName = dungeonName;
        this.floorNumber = floorNumber;
        this.world = world;
        this.success = success;
        this.damageData = Map.copyOf(damageData);
    }

    public String getInstanceId() { return instanceId; }
    public String getDungeonName() { return dungeonName; }
    public int getFloorNumber() { return floorNumber; }
    public World getWorld() { return world; }
    public boolean isSuccess() { return success; }
    public Map<UUID, Double> getDamageData() { return damageData; }

    @Override
    public HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}

