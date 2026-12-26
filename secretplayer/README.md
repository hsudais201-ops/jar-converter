# SecretPlayer

**“Not everyone on the list is real.”**

A standalone Paper plugin for the VisSMP ARG. SecretPlayer targets **Paper 1.21.4** and **Java 21**. VisSMP integration is optional; the Stage 1 foundation does not require VisSMP.

## Stage 1 scope

- Persistent phantom identity registry (default maximum: 10).
- Minecraft username validation (3–16 letters, numbers, underscores).
- Rejects names used by current players, previously joined players, and known plugin/server commands.
- /fake add <name|amount>, /fake remove <name|all>, /fake list.
- /fake auto on|off|max <1-3> setting persistence. The behavior engine is not implemented in this stage.
- ProtocolLib player-info packets create client-side Tab entries. These entries are not Bukkit Player objects and do not increase the real online-player count.
- Fake join and leave chat announcements when a phantom is added or removed.
- Tab entries are restored for joining players and removed when the plugin shuts down.

## Requirements

- Paper 1.21.4
- Java 21
- ProtocolLib 5.4.0 installed on the server for phantom Tab entries

Without ProtocolLib, the plugin loads and stores identities but logs that Tab packet display is unavailable.

## Build

From this directory, run:

    mvn test package

Output: target/SecretPlayer-1.0.0.jar

## Install

1. Install Paper 1.21.4 and ProtocolLib 5.4.0.
2. Put SecretPlayer-1.0.0.jar in the server plugins folder.
3. Start the server; review plugins/SecretPlayer/config.yml.
4. Run /fake add SleepyyHedd as an operator.

## Commands

    /fake add <name|amount>
    /fake remove <name|all>
    /fake list
    /fake auto on
    /fake auto off
    /fake auto max <1-3>

## Honest stage boundary

This is the clean Stage 1 foundation, not the complete horror system. Physical NPC movement, doors, signs, held items, stalking, per-phantom action commands, scenes, jumpscares, crash-safe inventory recovery, 300 actions, AI, and VisSMP Seeing Glass integration are not implemented yet. Autopilot settings are stored, but autonomous behavior is not active. Those features are staged after the registry and Tab foundation is verified.

Test each stage on a copy of the world before installing on a live server.
