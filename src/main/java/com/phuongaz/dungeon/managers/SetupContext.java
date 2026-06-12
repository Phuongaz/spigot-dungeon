package com.phuongaz.dungeon.managers;

public final class SetupContext {
    private final String dungeonName;
    private final int floorNumber;
    private final String worldName;

    public SetupContext(String dungeonName, int floorNumber, String worldName) {
        this.dungeonName = dungeonName;
        this.floorNumber = floorNumber;
        this.worldName = worldName;
    }
    public String getDungeonName() { return dungeonName; }
    public int getFloorNumber() { return floorNumber; }
    public String getWorldName() { return worldName; }
}












