package com.phuongaz.dungeon.events;

import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.Map;
import java.util.UUID;

public final class PlayerCompleteDungeonFloorEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();

    private final Player player;
    private final String instanceId;
    private final String dungeonName;
    private final int floorNumber;
    private final boolean clear;
    private final Map<UUID, Double> damageData;

    public PlayerCompleteDungeonFloorEvent(Player player, String instanceId, String dungeonName, int floorNumber, boolean clear, Map<UUID, Double> damageData) {
        this.player = player;
        this.instanceId = instanceId;
        this.dungeonName = dungeonName;
        this.floorNumber = floorNumber;
        this.clear = clear;
        this.damageData = Map.copyOf(damageData);
    }

    public Player getPlayer() { return player; }
    public String getInstanceId() { return instanceId; }
    public String getDungeonName() { return dungeonName; }
    public int getFloorNumber() { return floorNumber; }
    public boolean isClear() { return clear; }
    public Map<UUID, Double> getData() { return damageData; }

    @Override
    public HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}

