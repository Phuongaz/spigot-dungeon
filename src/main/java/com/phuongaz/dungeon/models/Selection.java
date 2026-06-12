package com.phuongaz.dungeon.models;


public final class Selection {
    private Integer x1;
    private Integer z1;
    private Integer x2;
    private Integer z2;

    public void setFirst(int x, int z) {
        this.x1 = x;
        this.z1 = z;
    }

    public void setSecond(int x, int z) {
        this.x2 = x;
        this.z2 = z;
    }

    public boolean isComplete() {
        return x1 != null && z1 != null && x2 != null && z2 != null;
    }

    public int getMinX() { return Math.min(x1, x2); }
    public int getMaxX() { return Math.max(x1, x2); }
    public int getMinZ() { return Math.min(z1, z2); }
    public int getMaxZ() { return Math.max(z1, z2); }
}

