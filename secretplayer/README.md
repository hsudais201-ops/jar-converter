# SecretPlayer

**Not everyone on the list is real.**

Standalone Paper plugin for the VisSMP ARG. Targets **Paper 1.21.4** and **Java 21**. VisSMP integration is optional.

## Implemented

### Stage 1 — phantom identities
- Persistent phantom name registry (default maximum: 10).
- Validates Minecraft usernames (3–16 letters, numbers, underscores).
- Rejects names used by current players, previously joined players, and known server/plugin commands.
- /fake add <name|amount>, /fake remove <name|all>, /fake list.
- ProtocolLib 5.4.0 player-info packets create client-side Tab entries. These are not Bukkit Player objects and do not increase the real online-player count.
- Fake join/leave chat announcements.
- Tab entries restored for joining players and removed when the plugin shuts down.

### Stage 2 — first individual controls
Each phantom gets a dynamic command named after it. For example, after /fake add SleepyyHedd, staff can use:
- /sleepyyhedd follow <player> — keeps a visible proxy near the target.
- /sleepyyhedd stalk <player> — keeps a visible proxy behind the target.
- /sleepyyhedd goto <x> <y> <z> — moves the proxy in the command sender's world.
- /sleepyyhedd hold <item> — equips the proxy with an item.
- /sleepyyhedd stop — stops its active movement task.
- Tab completion is available for actions, online targets, and item materials.

**Important technical boundary:** Stage 2 currently uses a named ArmorStand as a visible world proxy. It is not a real player NPC, does not use player skins, and does not yet walk with pathfinding. Follow/stalk reposition the proxy by teleporting it periodically. This is an early behaviour slice, not the finished phantom AI.

## Requirements
- Paper 1.21.4
- Java 21
- ProtocolLib 5.4.0 for phantom Tab entries

Without ProtocolLib, identity storage and world proxy commands can still load, but phantom Tab display is unavailable.

## Build
From this directory run:

    mvn --batch-mode clean verify

Output: target/SecretPlayer-1.1.0.jar

## Install
1. Install Paper 1.21.4 and ProtocolLib 5.4.0.
2. Put SecretPlayer-1.1.0.jar in the server plugins folder.
3. Start the server and review plugins/SecretPlayer/config.yml.
4. Run /fake add SleepyyHedd as an operator.
5. Try /sleepyyhedd follow YourPlayerName or /sleepyyhedd hold torch.

## Staff commands
    /fake add <name|amount>
    /fake remove <name|all>
    /fake list
    /fake auto on
    /fake auto off
    /fake auto max <1-3>

Per-phantom commands:
    /<phantom> follow <player>
    /<phantom> stalk <player>
    /<phantom> goto <x> <y> <z>
    /<phantom> hold <item>
    /<phantom> stop

## Not implemented yet
The complete specification still includes safe sign writing/building, doors, player-like NPCs and pathfinding, full stalk logic, scenes, the 300-action catalogue, /all, jumpscares with crash-safe inventory recovery, autopilot behaviour, optional AI, and VisSMP Seeing Glass integration. The current /fake auto commands only store settings; autonomous behaviour is not active.

Test on a copy of the world before installing on a live server. The Stage 2 proxy is a visible ArmorStand and should be treated as experimental.