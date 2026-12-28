# TaskNH

[![CurseForge downloads](https://cf.way2muchnoise.eu/1899405.svg)](https://www.curseforge.com/minecraft/mc-mods/tasknh-modern)

A team task board for Minecraft, ported from GT New Horizons' [TaskNH](https://github.com/GTNewHorizons/TaskNH) (tag `0.16.0`) to 1.20.1 (Forge, Fabric) and 1.21.1, 26.1.2, 26.2, 26.3 and 26.4 (NeoForge, Fabric). Not affiliated with the GTNH team. It adds no items or blocks.

Install it on the server and on each player's client. A single-player world needs only the one jar. On 26.4 NeoForge it needs NeoForge 26.4.0.9-beta or newer.

## Using it

`/tasknh gui` opens the board. You can also set a key under **Controls > TaskNH**; none is set by default.

The board has three tabs: To do, Doing and Done. A task can have a description, an icon, assignees (with a Remind button), a location, subtasks and a checklist. Drag a task to move it up or down, or drop it on "Nest here" to make it a subtask. Right-click a task to delete it or to make a subtask a task of its own.

A task or a checklist line can track an item. Drag the item from JEI or NEI Rewrite onto its slot, and the server closes the task or ticks the line once a team member carries it.

Pin a task with the star to show it on the HUD. The gear button on the list page moves and resizes the HUD.

## Teams

With FTB Teams installed, your FTB team shares one board. Without it, use `/tasknh team invite, accept, deny, leave, kick, info`. Until you join a team you have a board of your own, and joining a team moves your tasks into it.

## Commands

`/tasknh list|gui|create <title>|assign <id> <player>|unassign <id> <player>|done <id>|open <id>`

`/tasknh reload`, `export [name]` and `import <name>` need operator level 2. Export writes to `<world>/tasknh/<name>.json`.

## Config

Server, `config/tasknh-server.properties`:

| Option | Default | What it does |
|---|---|---|
| `item_tracking.enabled` | `true` | Close tasks and tick lines when a member carries the item |
| `item_tracking.announce` | `true` | Say so in chat |
| `reminders.cooldown` | `60` | Seconds before the same reminder can be sent again (0 to 3600) |

Each player's pins and HUD settings are saved in `config/tasknh_pins.json`.

## Maps and FTB

With JourneyMap 6 or Xaero's World Map installed, the map has a **Tasks** button. While it is on, every task that has a location and **Show on map** appears as a marker, on Xaero's Minimap too. Click a marker to open its task, or point at it and press the Action Key (Delete by default, under **Controls > TaskNH**) to set a waypoint there.

With FTB Quests, right-click a quest and pick **Add to TaskNH** to get a task with a checklist line for each item the quest asks for. FTB Library's sidebar gets an **Open TaskNH** button. FTB has no versions after 26.1.2, so neither is there on newer ones. FTB Library's sidebar is hidden while the TaskNH window is open, so it does not cover the window's tabs.

## Building

`tools/build.sh all` builds every version into `dist/dev/`. `tools/build.sh 26.2` builds one.

License: LGPL-3.0-or-later. TaskNH by Eldrinn is MIT, and the window's look comes from ModularUI2 (LGPL-3.0). See `THIRD_PARTY_NOTICES.md`.
