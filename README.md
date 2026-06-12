
## Dungeon (Paper/Spigot plugin)

[![Demo Video](https://img.youtube.com/vi/o5OIVa19Vt4/0.jpg)](https://www.youtube.com/watch?v=o5OIVa19Vt4)

This is a dungeon instance-style plugin that uses Slime worlds (AdvancedSlimePaper/SlimeWorldManager) and integrates with MythicMobs to spawn mobs and bosses according to multi-floor configurations. It supports basic parties, a time limit, a BossBar HUD, and an in-world setup mode with visual markers.

### Features
- **Template-based dungeon instances**: Each run clones a temporary world from a template (Slime), isolating it from the main world. Temporary worlds are automatically cleaned up after the run.
- **MythicMobs integration**: Spawn mobs using `mob-id`/`mobs` or a list of `mob-spawns`. Supports single or multiple bosses with `together`/`sequential` modes.
- **Party management**: Create/Invite/Join/Leave/Disband parties. Only the party leader can start a dungeon.
- **Per-dungeon time limits**: BossBar HUD shows remaining time and remaining mobs; the dungeon ends when time runs out.
- **Boss HP bar**: Track boss health and automatically attach party players to the BossBar.
- **Spawn control**: Blocks natural mob spawns inside instance worlds; only MythicMobs or plugin-spawned entities (tagged `dungeon_mob`) are allowed. Boss-summoned minions are tagged `dungeon_summoned` so they don't count toward the mob quota.
- **In-world setup mode**: Clone a template into a temporary setup world and shows markers (ArmorStand) for mob/boss/floor spawns. Right-click a marker to remove the nearest point; sneak + left-click the air to set a floor spawn.
- **Developer events**: Fires custom events other plugins can listen to:
  - `com.phuongaz.dungeon.events.DungeonFloorStartEvent`
  - `com.phuongaz.dungeon.events.DungeonFloorEndEvent`
  - `com.phuongaz.dungeon.events.PlayerCompleteDungeonFloorEvent`

### Limitations & Missing Features
- **MythicMobs is effectively required** for gameplay (spawn of mobs/bosses). Without MythicMobs the dungeon will have no mobs/bosses and will mostly wait for the timer to expire.
- **Item rewards**: The `rewards.items.items` field in the config is not yet parsed into `ItemStack`s for dropping. Only EXP and `drop-location` are currently supported.
- **Persistence**: Party and runtime data are stored in memory and are not persisted across restarts.
- **Wand region selection command**: There is a listener for wooden axe region selection but no command to toggle wand mode for players yet.
- **Permissions**: Only `dungeon.command` (defaults to OP) exists. Party commands do not have separate permissions.
- **`open` configuration**: The `open` field in dungeon config is not yet enforced by time-based open/close logic.
- **Autocomplete mismatch**: Tab-complete suggests `setboss` but the actual command is `addboss`.
- **No GUI/menu**: Interaction is via chat commands; there is no GUI menu.

### Requirements
- Paper/Spigot API 1.20+
- Java 17+
- Dependencies:
  - MythicMobs (recommended/required for mobs/bosses)
  - AdvancedSlimePaper or SlimeWorldManager (for Slime world templates). If absent, the plugin falls back to creating vanilla worlds with reduced functionality.

### Installation
1. Install required plugins (MythicMobs, AdvancedSlimePaper/SlimeWorldManager).
2. Drop `dungeon-*.jar` into your `plugins/` folder and start the server.
3. Edit `plugins/Dungeon/config.yml` to define your dungeons and floors.
4. Prepare a world template for each floor:
   - Quick import via plugin: `/dungeon edit <name> floor <n> save <template-world>` to import a vanilla world as a Slime template.
   - Or use AdvancedSlimePaper/SlimeWorldManager commands (e.g. `swm import <world> file <templateId>`).

### Build from source
- This project uses Maven.
- Command: `mvn clean package`
- Output: `target/dungeon-1.0.0-SNAPSHOT.jar`

### Configuration (`config.yml`)
```yaml
hub-command: "hub"  # Command to send players back to hub when they finish/leave a dungeon

dungeons:
  TheBeginOfDeath:
    time: "30m"          # Dungeon time limit (h, m, s, ms)
    open: "always"       # Not enforced yet
    min-players: 2
    max-players: 4
    floors:
      1:
        template: "floor1_template_id"  # Required: Slime template id for the floor
        spawn: "100,64,100"             # Player spawn for the floor
        # Option 1 - spawn by count and mob-id
        mobs: 15
        mob-id: "ZombieBasic"           # Optional; fallback to mob-spawns if missing
        # Option 2 - spawn by list of positions and ids
        mob-spawns:
          - id: "ZombieBasic"
            pos: "100,64,110"
        # Single boss (legacy)
        boss: "BossFloor1"              # Or use `bosses` list (recommended)
        boss-spawn: "105,64,105"
        # Multiple bosses (preferred when declared)
        bosses:
          - id: "BossA"
            spawn: "105,64,105"
          - id: "BossB"
            spawn: "110,64,110"
        boss-mode: "together"           # together | sequential
        rewards:
          exp: 500
          items:
            drop-location: "4,5,6"
            items: []                    # Not yet processed into drops
```

Notes:
- You can declare either `mob-id` + `mobs` or a list of `mob-spawns`. If both are present, `mob-spawns` takes precedence.
- For bosses, prefer using the `bosses` list together with `boss-mode` for multi-boss behavior.

### Commands & Permissions
- `dungeon.command` (defaults to OP): permission to use `/dungeon`.

#### `/dungeon`
- No args: show brief help.
- `list`: list dungeon names in config.
- `create <name>`: create an empty dungeon entry in `config.yml` (add floors later).
- `reload`: reload plugin config (does not stop running instances).
- `start <name> [floor]`: party leader starts the dungeon at the specified floor (default 1). Clones a temporary world, teleports party, and spawns mobs.
- `rejoin`: return to your currently open dungeon world (if any).
- `end`: end your current dungeon (if any); returns party to hub using `hub-command`.
- `next`: after clearing bosses, proceed to the next floor (if available).
- `edit <name> floor <n> <action>`: setup tools for a floor:
  - `save <template-world>`: import a vanilla world as a Slime template (template id becomes `<dungeon>_floor<n>` and is written to config).
  - `setup`: clone a temporary world from the template and teleport you to setup mode; shows markers for mob/boss/floor spawns.
  - `done`: save changes from setup world back to the template (prefers slime-save), clean up the temporary world and exit setup.
  - `setspawn`: set the floor spawn at your current position.
  - `addmob <id>`: add a MythicMobs spawn point at your current position.
  - `addboss <id> <together|sequential>`: add a boss to the floor's boss list and update `boss-mode`.

In-world setup tips:
- Right-click an ArmorStand marker to remove the nearest spawn point (mob/boss). Sneak + left-click the air to set the floor spawn.

#### `/party`
- `create`: create a new party.
- `invite <player>`: invite a player.
- `join <leader>`: join a party you were invited to.
- `leave`: leave a party (leader leaving disbands it).
- `disband`: disband the party (leader only).

### Dungeon lifecycle (summary)
1. Leader runs `/dungeon start <name> [floor]` when the party meets min/max player requirements.
2. Plugin clones a temporary world from the template, sets gamerules, and teleports the party.
3. Mobs spawn (from `mob-spawns` or `mob-id`/`mobs`). After normal mobs are cleared, a 5-second countdown triggers boss spawns (according to the list and `boss-mode`).
4. After all bosses are defeated: distribute EXP (damage-proportional), fire events, and open a 5-minute window to choose next or end. If time runs out or `end` is chosen, return party to hub and delete the temporary world.
5. If dungeon time runs out: fail the run, return party to hub, and fire events.

### Developer events
- `DungeonFloorStartEvent(instanceId, dungeonName, floorNumber, world, players)`
- `DungeonFloorEndEvent(instanceId, dungeonName, floorNumber, world, success, damageData)`
- `PlayerCompleteDungeonFloorEvent(player, instanceId, dungeonName, floorNumber, clear, damageData)`

### MythicMobs integration (technical)
- Calls MythicMobs via reflection for compatibility across versions.
- Plugin-spawned entities are tagged `dungeon_mob`. Minions summoned by bosses shortly after spawn are tagged `dungeon_summoned` so they are not counted as regular mobs.
- A listener cleans up any mobs in instance worlds that are not MythicMobs or do not have the expected tags.

### Roadmap / Suggestions
- Parse & drop item rewards from config.
- Add `/dungeon wand` to toggle wand-based region editing.
- Add persistent storage for parties, stats, and clear history (file/SQL).
- Add finer-grained permissions for party, edit, start, etc.
- Enforce `open` schedules and access restrictions.
- Add GUI/menu for dungeon/floor selection and confirmations.
- Improve reload safety and handling of running instances.











