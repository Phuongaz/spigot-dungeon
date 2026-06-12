package com.phuongaz.dungeon.models;


public final class BossDialogues {
    private final DialogueGroup beforeSpawn;
    private final DialogueGroup afterSpawn;
    private final DialogueGroup beforeDeath;
    private final DialogueGroup afterDeath;

    public BossDialogues(DialogueGroup beforeSpawn, DialogueGroup afterSpawn, DialogueGroup beforeDeath, DialogueGroup afterDeath) {
        this.beforeSpawn = beforeSpawn == null ? DialogueGroup.empty() : beforeSpawn;
        this.afterSpawn = afterSpawn == null ? DialogueGroup.empty() : afterSpawn;
        this.beforeDeath = beforeDeath == null ? DialogueGroup.empty() : beforeDeath;
        this.afterDeath = afterDeath == null ? DialogueGroup.empty() : afterDeath;
    }

    public DialogueGroup getBeforeSpawn() { return beforeSpawn; }
    public DialogueGroup getAfterSpawn() { return afterSpawn; }
    public DialogueGroup getBeforeDeath() { return beforeDeath; }
    public DialogueGroup getAfterDeath() { return afterDeath; }
}









