# SecretPlayer

**Not everyone on the list is real.**

Standalone Paper plugin for the VisSMP ARG. Targets **Paper 1.21.4** and **Java 21**. VisSMP integration is optional.

## Implemented

### Stage 1 — phantom identities
- Persistent phantom name registry (default maximum: 10).
- Validates Minecraft usernames (3–16 letters, numbers, underscores).
- Rejects names used by current players, previously joined players, and known server/plugin commands.
- `/fake add <name|amount>`, `/fake remove <name|all>`, `/fake list`.
- ProtocolLib 5.4.0 player-info packets create client-side Tab entries. These are not Bukkit Player objects and do not increase the real online-player count.
- Fake join/leave chat announcements.
- Tab entries restored for joining players and removed when the plugin shuts down.

### Stage 2 — phantom proxy controls
Each phantom gets a dynamic command named after it. For example, after `/fake add SleepyyHedd`, staff can use:
- `/sleepyyhedd follow <player>`
- `/sleepyyhedd stalk <player>`
- `/sleepyyhedd stare <player>`
- `/sleepyyhedd goto <x> <y> <z>`
- `/sleepyyhedd hold <item>`
- `/sleepyyhedd stop`
- Tab completion for actions, online targets, and item materials.

The visible world proxy is currently a named ArmorStand. Follow/stalk move it in bounded small steps and check the path at two body heights before each step; a detected solid-block obstruction pauses that movement update instead of teleporting through the block. This is a conservative ray-trace guard, **not full collision-aware navigation or pathfinding**. Stalking pauses while the target stands still. Stare keeps the proxy in place and turns it toward the selected player. Follow/stalk safely handle a target changing worlds by repositioning directly in the new world. These proxies are **not** real player NPCs and have no player skin.

### Global controls
- `/all follow <player>` — all phantoms follow one online player.
- `/all stalk <player>` — all phantoms stalk one online player.
- `/all stare <player>` — all phantoms face one online player.
- `/all hold <item>` — equip all proxies with the selected item.
- `/all goto <x> <y> <z>` — move all proxies to coordinates in the sender's world.
- `/all stop` — stop all active phantom behaviour tasks.
- `/calm` — available to every player; stops only phantoms currently stalking the command sender.

Staff controls require `secretplayer.admin` (default: operators). The `/calm` command is intentionally public. Coordinate moves reject non-finite values, invalid build height, and positions outside the world border.

## Requirements

- Paper 1.21.4
- Java 21
- ProtocolLib 5.4.0 for phantom Tab entries

Without ProtocolLib, identity storage and world proxy commands can still load, but phantom Tab display is unavailable.

## Build

From this directory:

    mvn --batch-mode clean verify

Output: `target/SecretPlayer-1.4.3.jar`

## Install

1. Install Paper 1.21.4 and ProtocolLib 5.4.0.
2. Put `SecretPlayer-1.4.3.jar` in the server `plugins` folder.
3. Start the server and review `plugins/SecretPlayer/config.yml`.
4. Run `/fake add SleepyyHedd` as an operator.
5. Try `/sleepyyhedd stare YourPlayerName` or `/all hold torch`.

## Commands

    /fake add <name|amount>
    /fake remove <name|all>
    /fake list
    /fake auto on
    /fake auto off
    /fake auto max <1-3>

    /<phantom> follow <player>
    /<phantom> stalk <player>
    /<phantom> stare <player>
    /<phantom> goto <x> <y> <z>
    /<phantom> hold <item>
    /<phantom> stop

    /all follow <player>
    /all stalk <player>
    /all stare <player>
    /all hold <item>
    /all goto <x> <y> <z>
    /all stop
    /calm

## Not implemented yet

The full specification still includes player-like NPCs and pathfinding, safe physical sign placement, block-by-block builds, doors, full stalk logic, scenes, the 300-action catalogue, jumpscares with crash-safe inventory recovery, active autopilot behaviour, optional AI, and VisSMP Seeing Glass integration. The current `/fake auto` commands only store settings; autonomous behaviour is not active.

The public `/calm` command does not require staff permission and only affects stalkers targeting the player who runs it.

The proxy is experimental. Test on a copy of the world before installing on a live server.
