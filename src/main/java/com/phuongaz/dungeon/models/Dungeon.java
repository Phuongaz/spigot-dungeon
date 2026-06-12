package com.phuongaz.dungeon.models;

import java.time.Duration;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class Dungeon {
    private final String name;
    private final String displayName;
    private final String description;
    private final Duration timeLimit;
    private final String openSchedule;
    private final int minPlayers;
    private final int maxPlayers;
    private final Map<Integer, Floor> floorsByNumber;

    public Dungeon(
        String name,
        String displayName,
        String description,
        Duration timeLimit,
        String openSchedule,
        int minPlayers,
        int maxPlayers,
        Map<Integer, Floor> floorsByNumber
    ) {
        this.name = name;
        this.displayName = (displayName == null || displayName.isBlank()) ? name : displayName;
        this.description = description == null ? "" : description;
        this.timeLimit = timeLimit;
        this.openSchedule = openSchedule;
        this.minPlayers = minPlayers;
        this.maxPlayers = maxPlayers;
        this.floorsByNumber = new LinkedHashMap<>(floorsByNumber);
    }

    public Dungeon(
        String name,
        Duration timeLimit,
        String openSchedule,
        int minPlayers,
        int maxPlayers,
        Map<Integer, Floor> floorsByNumber
    ) {
        this(name, name, "", timeLimit, openSchedule, minPlayers, maxPlayers, floorsByNumber);
    }

    public String getName() {
        return name;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }

    public Duration getTimeLimit() {
        return timeLimit;
    }

    public String getOpenSchedule() {
        return openSchedule;
    }

    public int getMinPlayers() {
        return minPlayers;
    }

    public int getMaxPlayers() {
        return maxPlayers;
    }

    public Map<Integer, Floor> getFloorsByNumber() {
        return Collections.unmodifiableMap(floorsByNumber);
    }

    public Floor getFloor(int floorNumber) {
        return floorsByNumber.get(floorNumber);
    }
}

