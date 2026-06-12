package com.phuongaz.dungeon.events;

import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.Collections;
import java.util.List;

public final class DungeonFloorStartEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();

    private final String instanceId;
    private final String dungeonName;
    private final int floorNumber;
    private final World world;
    private final List<Player> players;

    public DungeonFloorStartEvent(String instanceId, String dungeonName, int floorNumber, World world, List<Player> players) {
        this.instanceId = instanceId;
        this.dungeonName = dungeonName;
        this.floorNumber = floorNumber;
        this.world = world;
        this.players = List.copyOf(players);
    }

    public String getInstanceId() { return instanceId; }
    public String getDungeonName() { return dungeonName; }
    public int getFloorNumber() { return floorNumber; }
    public World getWorld() { return world; }
    public List<Player> getPlayers() { return Collections.unmodifiableList(players); }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}

