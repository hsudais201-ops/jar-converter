## Player-shaped phantom actors (1.9.9)
- With ProtocolLib enabled, encounter actors now spawn as viewer-only fake player entities using the phantom's deterministic profile UUID. The ArmorStand remains hidden from that target only after player spawning succeeds; it remains the safe fallback on packet failure.
- Position, body rotation, and head rotation are synchronized during encounter movement. The initial player loadout mirrors the ArmorStand's hand and armor slots, and a main-hand swing animation plays on reveal.
- Profile removal, entity destroy retry, viewer changes, target lifecycle events, chunk unload, and plugin shutdown are wired into cleanup. Failed destroy/profile-removal packets are retried once per second for online viewers.
- Geyser/Floodgate detection routes identified Bedrock players to the ArmorStand fallback. If Geyser is present but Floodgate cannot identify a client, the plugin conservatively uses the fallback.
- The player-shaped transport is compile- and unit-tested, but a live Paper 1.21.4 Java-client/skin test and a real Geyser server test are still required before claiming universal client compatibility.

## Client entity cleanup reliability (1.9.8)
- Failed client-side destroy writes are retained by viewer and retried without losing the synthetic entity ID.
- Cleanup continues across every viewer/entity even when one packet send fails; successful retries are removed from the queue.
- Pending cleanup is discarded when the viewer disconnects, because that client's entity world is no longer retained.

## Client entity lifecycle foundation (1.9.7)
- Added a tested per-viewer registry for synthetic client entity IDs. IDs are negative, stable for a viewer/phantom pair, unique across allocations, and not recycled after removal.
- Viewer disconnect cleanup is isolated so one viewer's cleanup cannot affect another viewer's phantom.

## Configuration cleanup (1.9.6)
- Removed a duplicate root-level `tab-list` YAML section so the Tab integration settings and optional skin settings live in one unambiguous section.
- Added a regression test to prevent duplicate root declarations from returning.

# SecretPlayer
**Not everyone on the list is real.**

## Player profile foundation (1.8.8)
- Phantom identities now use a validated profile model with deterministic UUIDs derived from the case-insensitive registered name.
- ProtocolLib Tab entries consume this shared profile, establishing a consistent identity source for future player-entity rendering.
- The shared profile is used by both Tab-list metadata and the optional player-shaped client entity. The optional texture and signature apply to the fake player's skin; unsupported clients receive the ArmorStand fallback.

**Not everyone on the list is real.**

Standalone Paper plugin for the VisSMP ARG. Targets **Paper 1.21.4** and **Java 21**. Direct VisSMP API integration is not implemented yet; the plugin runs independently.

## Reliability fixes (1.8.9)
- Target cleanup now cancels both continuous behaviours and scheduled scene sequences on disconnect or death.
- Temporary clue signs are removed only while every front- and back-side text line remains unchanged; player-edited signs are preserved.
- Optional ProtocolLib failures, including API linkage errors, are reported without crashing phantom commands. Disabling Tab integration no longer produces a misleading missing-dependency warning.
- Persisted phantom names are limited to the configured maximum during load, and startup reports the descriptor's actual plugin version.

## Safe lifecycle and spawn handling (1.9.0)
- Follow, stalk, stare, and hold now require a safe position in an already-loaded chunk. If the preferred spot is blocked or unsafe, a deterministic nearby search checks a small bounded set of alternatives; no chunk is loaded to find a spawn.
- Group follow/stalk/stare commands report the number of phantoms that actually started. Group hold assigns separate nearby positions instead of stacking every mannequin in one block.
- Active scenes and other phantom behaviours are stopped, and per-target Autopilot/activity memory is cleared, when a target changes worlds.
- A failed safe-spawn search is reported instead of claiming the phantom started.

## Custom-scene validation hardening (1.9.1)
- Custom scene IDs are treated case-insensitively; duplicate IDs are rejected rather than silently replacing an existing definition.
- Custom-scene weights are found case-insensitively, matching the normalized scene ID.
- Scene sequences cannot contain an early VANISH followed by more actions, and scene text cannot contain line breaks/control characters.
- The plugin no longer declares an unused VisSMP soft dependency; no VisSMP API integration is currently shipped.

## Runtime and command lifecycle fixes (1.9.2)
- /phantom goto and /all goto now reject unsafe destinations and unloaded chunks. The command does not force-load or generate chunks, and only reports a move after the teleport succeeds.
- Active phantom bodies are removed when their target disconnects, dies, or changes worlds; the temporary peek action is now included in target cleanup.
- Dynamic /all and per-phantom commands are tracked and unregistered when a phantom is removed or the plugin is disabled. Startup also clears stale commands left by older plugin reloads before checking reserved labels.
- If a dynamic phantom command cannot claim its bare command label, the phantom identity is rolled back instead of being saved without a usable command.

## Runtime guard fixes (1.9.3)
- Follow/stare tasks now remove their proxy if the target or actor becomes invalid between Bukkit lifecycle events; cross-world relocation checks the teleport result and removes the proxy if relocation fails.
- Hold and stare validate a safe spawn before cancelling the phantom's existing behaviour, so a rejected command no longer interrupts a working action.

## Implemented

- **Height-aware bounded A* navigation (1.8.7):** when direct movement and short detours are blocked, phantoms search a deterministic 3D grid over an 8-block horizontal radius, a 2-block vertical range, and at most 200 expanded nodes. The planner can route around obstacles and plan one-block rises/drops. Diagonal corner cutting is rejected. Every waypoint is checked for loaded chunks, safe floor/headroom, hazards, border, and collision; upward steps require head-height clearance. It never loads chunks or changes blocks, and safely pauses when no route is found.

## Additional built-in scene
- `late_arrival` approaches the target, waits silently for 5 seconds, knocks, waits again, leaves the clue `TOO LATE.`, and vanishes. It is available through the normal `/fake` scene command and tab completion because the command catalog is generated from the built-in scene definitions.
- `whisper` and `footsteps` are sound-focused scenes: the former plays a quiet phantom ambient cue to the target; the latter plays two distant grass-step sounds behind the target before a knock. Their sound cues are staggered during multi-phantom scenes.
- `whisper` approaches quietly, pauses, plays a distant phantom ambient sound only to the target, waits again, and vanishes. In multi-phantom scenes, the sound cue is staggered by group rank.

- Persistent phantom identity registry (default maximum 10), username validation, collision protection, fake join/leave announcements, and ProtocolLib client-side Tab entries. Fake Tab entries are not real Bukkit players and do not change the real online count.
- `/fake add <name|amount>`, `/fake remove <name|all>`, `/fake list`.
- Opt-in Autopilot event scheduler: when enabled, periodically selects an online, living non-spectator player, adapts its built-in scene to activity and nearby-player context, and runs it with up to the configured phantom maximum. Each targeted player receives an independent cooldown. It does not run while disabled and defaults to off.
- Dynamic per-phantom commands: follow, stalk, stare, peek, goto, hold, scene, stop; global `/all` controls; public `/calm`.
- Follow/stalk movement uses bounded steps, direct ray checks, short detours, and a bounded height-aware A* fallback. It is local navigation, not full-world pathfinding.

## Stalk awareness (1.4.8)
- During stalk mode, the plugin checks whether the target looks toward the phantom within a 30-degree cone and has line of sight.
- When detected, the phantom records the location where it was seen, hides, and seeks nearby cover. When the player looks away, it uses the remembered sighting point to circle to the opposite side before resuming its normal stalk. The orbit side alternates on successive discoveries for each phantom; movement is bounded and obstruction-checked.
- Stalking resumes after the short orbit completes or a safe orbit route is unavailable. If no cover is found while watched, the original bounded retreat remains the fallback.
- Retreat uses the same obstruction guard. A blocked retreat no longer consumes one of the three retreat attempts. This is geometric look detection, not AI perception; persistent cover-seeking is now available during watched stalking, using bounded local cover candidates.
- Stalk movement now varies its preferred distance inside the established 2.1–3.6 block band: it stays closer when the target is stationary, widens the gap while the target moves, and keeps more distance immediately after being discovered. Corrections use bounded, obstruction-checked steps.
- When the player moves toward the phantom's last known hiding area, the phantom attempts an immediate bounded retreat instead of waiting for the player to regain direct sight.
- While already in its preferred distance band, the phantom sometimes pauses for a short, variable interval rather than continuously adjusting position. Pause chances are lower while the player is moving; each stalk session has its own seed, and pause state is cleared when stalking stops or changes worlds.
- Pause settings: `phantom.stalk-pause-chance-percent` defaults to 14, `phantom.moving-pause-chance-percent` defaults to 5, and `phantom.max-stalk-pause-updates` defaults to 3. Each update is 10 ticks (0.5 seconds); all values are bounded internally.
- The server-side proxy remains an ArmorStand for compatibility and fallback. When ProtocolLib is available, supported Java clients see the viewer-only player-shaped representation; this is a client-side visual, not a real Bukkit Player.

## Stalking personalities and distant watching
- Each phantom receives a stable, deterministic stalking profile derived from its registered identity. Profiles vary preferred following distance, pause tendency, and how often they stop to watch from farther away.
- When the target is not looking, a stalking phantom may hold position and face the target from a bounded 4–8 block distance band rather than continuously closing distance. The hold lasts a short, profile-specific number of 10-tick updates.
- Distant-watch decisions are deterministic for a given encounter seed and sample number, making the pure policy testable. The profile does not change every tick or depend on external AI.
- `phantom.distant-watch-enabled` defaults to `true`; set it to `false` to disable only the distant hold behaviour while keeping each phantom's preferred distance and pause personality.
- Existing close-range correction, line-of-sight retreat, cover seeking, orbiting, and chunk-safety checks remain in place. The feature does not load chunks, alter blocks, or perform pathfinding.

## Encounter abandonment and alternate hiding (1.5.2)
- Each separate direct discovery during one stalk command is counted once; continuous staring does not rapidly increase the count.
- After the configured discovery threshold (default 3), the phantom disappears and abandons the immediate encounter. Its return timer advances only while the target is no longer watching.
- After a deterministic 8–16 second delay by default, the phantom searches a bounded ring around the target for a safe, concealed position. It rejects unloaded chunks, unsafe floor/feet/head space, visible positions, and its six most recently used cover destinations.
- If no valid alternate hiding position exists, it stays hidden and retries on a later stalking update rather than forcing an unsafe teleport. Once a valid location is found, it relocates and resumes stalking.
- phantom.encounter-abandonment-enabled defaults to true; phantom.abandon-after-discoveries defaults to 3; phantom.abandon-min-seconds and phantom.abandon-max-seconds default to 8 and 16. All settings are bounded internally.
- Discovery counts and return timers are scoped to the active stalk command and cleared on stop, target lifecycle cleanup, world change, or plugin shutdown. No blocks are changed and no chunks are loaded.
## Learned cover memory and varied approaches
- During a direct discovery, the stalker remembers the exposed proxy position and its current cover destination as compromised. If the player later gets a clear view of a chosen cover destination, that location is also marked compromised.
- Compromised locations are kept in a bounded, per-stalk-session history (maximum eight). New cover and post-abandonment relocation candidates skip both recently used and compromised positions. If every candidate is rejected, the phantom stays hidden and retries safely on a later update.
- After each separate discovery, the stalker deterministically selects a small angular offset for its next orbit around the last sighting. This varies the approach line while retaining the existing bounded radius, safe-position, loaded-chunk, and obstruction checks.
- Memory is cleared when stalking stops, the target changes worlds or leaves/dies, or the plugin shuts down. The policy is deterministic and rule-based; it does not inspect player chat, inventory, or private data, and it does not load chunks or modify blocks.

## Shared phantom encounter memory (next stage)
- Phantoms assigned to the same target share a short-lived, target-scoped record of compass sectors where a phantom was directly exposed.
- When a focused phantom distracts the player, other group members choose a less recently exposed approach sector, with deterministic role-based tie breaking. This produces more varied group reveals instead of always using the same left/right flank.
- Memory is bounded to eight sectors and expires after 45 seconds. It is held only in memory, is not written to disk, and is cleared on target disconnect/death, world changes, or plugin shutdown.
- The policy does not inspect chat, inventory, or private player data. It does not load chunks, modify blocks, or use pathfinding; existing safe movement checks still guard each movement step.

## Player search-pattern memory
- During an active stalk session, SecretPlayer samples the target's horizontal facing direction on each 10-tick update and records changes between eight compass sectors. It stores only a bounded recent sequence (up to eight sectors), not a long-term player profile.
- When the player discovers the phantom and looks away, the next orbit route is selected to favour an approach sector the player has investigated less recently. If all candidate sectors have been checked, the policy favours the least recently checked candidate and uses a deterministic seed to break ties.
- The memory is scoped to the current stalk command and cleared when stalking stops, the target changes worlds or leaves/dies, or the plugin shuts down. It does not record chat, inventory, messages, or persistent personal data.
- This is lightweight direction sampling, not behavioural machine learning or full pathfinding. Existing safe-position, obstruction, loaded-chunk, and bounded-movement checks still decide whether the route can be used.

## Reactive stalking and reveal behaviour (1.5.0)
- A stalking phantom now hides immediately when directly watched, but waits for consecutive look-away samples before reappearing. A renewed look resets the reveal window, preventing rapid flicker at the edge of the look cone.
- The stalker samples the target's horizontal movement. If the target is moving toward the phantom while within the configured proactive distance, the phantom retreats by a bounded, obstruction-checked step before the player reaches it. Existing distance-band correction and watched retreat remain active.
- `phantom.look-away-reveal-updates` defaults to 2 (each sample is 10 ticks); `phantom.proactive-retreat-distance-blocks` defaults to 6 and is bounded to 4–10. State is per active stalk command and cleared when it stops, changes worlds, or the plugin shuts down.
- These are local geometric reactions, not pathfinding or predictive AI. Failed/unsafe movement steps are skipped; no blocks or chunks are changed or loaded.

## Cover-aware peek (1.5.1)
- `/phantom peek <player>` and `/all peek <player>` evaluate up to 12 bounded side-and-forward offsets around the current cover position instead of always trying the same two sides.
- Candidates must be in already-loaded chunks, inside the world border and height limits, have safe dry feet/head/floor space, avoid hazard blocks, have an unobstructed movement segment, and provide a clear view of the target.
- A pure scoring policy prefers a viewing distance near 3.5 blocks and skips the six most recently used positions for that phantom. Equal scores use a stable coordinate tie-break; recent-position memory is bounded and cleared when the phantom is removed or the plugin shuts down.
- It returns to its original position after 30 ticks. It never places, breaks, or changes blocks, and never loads chunks. This is a bounded local cover peek, not persistent navigation or pathfinding.

## Target lifecycle safety (1.4.8)
- Active follow, stalk, and stare behaviours are stopped when their target disconnects or dies.
- The plugin tracks target UUIDs rather than player names, so name changes do not confuse cleanup.
- `/calm` remains limited to phantoms stalking the player who runs it.

## Movement safety and facing (1.4.9)
- Follow, stalk, and watched-retreat steps now turn the proxy toward its horizontal direction of travel instead of retaining an unrelated yaw.
- Before a movement step, feet and head space must be passable and dry, the floor must be solid, the destination must be inside the world border and height limits, and the destination chunk must already be loaded.
- Hazard blocks (lava, fire, magma, campfires, cactus, berry bushes, and powder snow) are rejected at the feet/head/floor position. Movement ray traces now treat fluids as obstructions.
- Unsafe or obstructed steps are skipped; cross-world follow only teleports when its destination passes the same safety checks. This is a conservative local movement guard, not full pathfinding or entity collision simulation.

## Smooth turning and watched disappearance (1.5.0)
- Movement-facing and target-looking rotations now advance toward their desired yaw/pitch with bounded angular changes instead of snapping instantly.
- Yaw uses the shortest turn across the -180/180 degree boundary; pitch is independently rate-limited.
- While stalking, a phantom and its visible nameplate disappear when the target directly watches it and reappear after the target looks away. The Tab identity remains present; only the world ArmorStand proxy is hidden. Visibility is restored when stalking stops or the target changes worlds.
- The watched-state transition is covered by unit tests. This improves presentation but does not add true player walking animation, skins, or pathfinding.

## Automatic horror events (Autopilot)
- `/fake auto on` starts the scheduler; `/fake auto off` stops it. Autopilot is disabled by default and remains disabled on a fresh install unless enabled by an administrator.
- Administrators can exclude exact world names using `autopilot.disabled-worlds`; players with `secretplayer.autopilot-opt-out` are skipped when `autopilot.respect-opt-out-permission` is true (default).
- The scheduler waits a random interval between `autopilot.min-interval-seconds` (default 600) and `autopilot.max-interval-seconds` (default 1200), then selects an online, living, non-spectator player who is not on cooldown.
- It matches the scene pool to recent activity (exploring, travelling, mining, building, sleeping, eating, using containers, resting, or idle), world conditions, environment, and nearby-player context. Targets with no other player within `autopilot.isolation-radius-blocks` are treated as alone; grouped targets use quieter `watcher`/`visitor` scenes. By default, it prefers isolated targets but falls back to all eligible players if nobody is isolated (`autopilot.prefer-isolated-targets`). `autopilot.grouped-player-threshold` controls how many nearby players classify a target as grouped. The same selected scene runs for up to `autopilot.max` registered phantoms. By default, each player avoids their two most recently used scenes when alternatives exist (`autopilot.recent-scene-history`). The default maximum is 3. Each selected player has a separate cooldown (`autopilot.player-cooldown-seconds`, default 900).
- All timing values are seconds. Values are bounded internally to prevent invalid or extreme schedules. If no eligible player or phantom is available, the scheduler retries after 30 seconds.
- Cooldowns and recent-scene history are in-memory and reset on plugin restart or when the player disconnects/dies. Activity observations are also in-memory and cleared on disconnect or death; stale observations become idle after `autopilot.activity-memory-seconds` (default 180). Movement sampling is throttled by `autopilot.movement-sample-seconds` (default 5) to avoid processing every movement packet. Mining, placing blocks, entering a bed, consuming food or potions, opening block containers, sprinting, entering vehicles, and meaningful block-to-block movement are observed. Sprinting and vehicle travel are classified as travelling; ordinary sampled movement is exploring. Recent-scene avoidance falls back to another built-in scene if all activity-matched choices were recently used. The scheduler does not create custom scenes or use AI.

### Advanced encounter intelligence
- Autopilot checks whether the target is directly looking at a visible, nearby phantom proxy (within `autopilot.gaze-awareness-radius-blocks`, default 12). A watched target receives a quieter `watcher`/`doorstep` scene override when available; line of sight and the existing 30-degree look cone are reused.
- Successful Autopilot encounters build a small in-memory familiarity level. Repeated encounters shift later scenes toward less repetitive, quieter choices and progressively lengthen that player's cooldown. Familiarity decays by one level per configured interval (`autopilot.familiarity-decay-minutes`, default 10), is capped, and resets on disconnect, death, or plugin restart.
- This is deterministic rule-based adaptation, not machine learning. Gaze checks inspect only existing visible ArmorStand proxies in the same world and a bounded radius; they do not load chunks or create entities. If no proxy is nearby, normal weather/environment/activity scene selection remains in control.

### Situational activity awareness
- Autopilot now observes more than mining/building/movement: entering a bed is treated as sleeping, consuming an item as eating, opening a block container as using a container, and sprinting or entering a vehicle as travelling.
- Sleeping favours quiet `watcher`/`whisper`/`late_arrival`/`doorstep` scenes; eating favours `visitor`/`watcher`; container use favours `knocker`/`visitor_twice`; travelling and exploring can also select `footsteps`.
- These are short-lived activity observations, not intrusive inventory inspection. SecretPlayer does not read item contents, move items, close inventories, interrupt sleep, or control vehicles. Observations expire using `autopilot.activity-memory-seconds` and are cleared on disconnect/death.

### Environmental awareness
- Autopilot now adapts built-in scenes to a coarse environment classification: outdoors favours `watcher`/`visitor`, sheltered locations favour `knocker`/`doorstep`, and deep-below-surface locations favour `visitor_twice`/`knocker`.
- Classification uses the target's already-loaded chunk and the local `MOTION_BLOCKING_NO_LEAVES` surface height. If the chunk is not loaded, the environment is `UNKNOWN` and the existing activity/isolation scene policy is used.
- `autopilot.underground-depth-blocks` defaults to 8 (bounded internally to 4–32). A target at or above the local surface is outdoors; a target below it by less than the threshold is sheltered; deeper targets are underground.
- This is deliberately a terrain-height heuristic, not room/house recognition: a deep building or mountain overhang may be classified as underground. The check does not load chunks, scan neighbouring chunks, or modify blocks.

### Weather and time awareness
- Autopilot now considers the target world's current weather and day cycle when choosing a built-in scene. Thunderstorms favour `knocker`/`visitor_twice`, rain favours `watcher`/`doorstep`, nighttime favours `watcher`/`visitor_twice`/`visitor`/`late_arrival`/`whisper`, and daytime favours `visitor`/`doorstep`.
- Weather and time preferences are combined with the existing environment, isolation, and activity preferences; recent-scene avoidance and built-in fallback remain active.
- Night is classified from Minecraft world time 13,000 (inclusive) to 23,000 (exclusive); other times are classified as day. Thunder takes precedence over rain.
- The check reads the target world's current weather and time only. It does not change weather, time, blocks, or chunks. `autopilot.world-conditions-aware` documents the feature and defaults to true.

## Custom horror scene catalog
- Add definitions under `scenes.custom` in `config.yml`. Each custom scene has a lowercase ID, 1–16 steps, and must end with `VANISH`. Up to 24 scenes and 128 total steps are accepted; invalid entries are skipped with a server warning, not allowed to crash startup. Custom scenes cannot replace built-in IDs.
- Supported actions are `APPROACH_TARGET`, `KNOCK`, `WHISPER`, `FOOTSTEP`, `WAIT`, `LEAVE_SIGN`, `SHOW_TITLE`, `SHOW_ACTION_BAR`, `PARTICLE_BURST`, `AMBIENT_SOUND`, `GLASS_TAP`, `DOOR_CREAK`, `BLINDNESS_PULSE`, and `VANISH`. `SHOW_TITLE` and `SHOW_ACTION_BAR` require `text`; particle and ambient-sound cues are sent only to the target player. Use `delay-ticks` for timing (20 ticks = 1 second); only `LEAVE_SIGN`, `SHOW_TITLE`, and `SHOW_ACTION_BAR` accept `text`, limited to 80 characters.
- Use `/fake scenes` to list the merged catalog and `/fake scenes reload` after editing the file. Custom scenes are available to `/<phantom> scene <name>` and `/all scene <name>`. Each custom scene may set `weight: 1..100` (default 1); Autopilot uses weighted selection and avoids recently played custom scenes when alternatives exist. `autopilot.custom-scene-chance-percent` controls the chance of selecting a custom scene instead of a context-matched built-in (default 15%, bounded to 0–50).

## Built-in horror scene catalog
- Run `/<phantom> scene <visitor|knocker|watcher|doorstep|visitor_twice|late_arrival|whisper|footsteps|distant_echo|window_tap|blackout|handle_turn|random>` in-game to start a built-in sequence.
- It approaches from behind when a safe, already-loaded ground position is available, plays a quiet wooden-door close sound, pauses, then tries to place a temporary oak sign reading `I was here.`. If no safe location is available or a protection plugin cancels the simulated placement event, it falls back to floating text. The fake Tab identity remains registered.
- A knock searches a small radius around the target for the nearest already-loaded door and plays the matching door sound at that door; if none is found, it plays at the target. It does not open, close, or otherwise change the door or its redstone state.
- The `knocker` scene approaches, knocks, waits, knocks again, and vanishes. The `late_arrival` scene approaches, waits silently for five seconds, knocks, waits again, leaves `TOO LATE.`, and vanishes. The `whisper` scene approaches quietly, pauses, plays a distant phantom ambient sound to the target, then vanishes. The whisper cue is also staggered between actors during group scenes. The `footsteps` scene plays two quiet grass-step sounds behind the target, followed by a knock and disappearance. The `window_tap` scene plays a quiet glass-hit cue behind the target. The `handle_turn` scene plays a nearby door-opening creak cue, waits, knocks, and vanishes without changing the door block. The `blackout` scene uses a configurable 1–40 tick blindness pulse, heartbeat sound, and title cue; it never changes inventory or blocks. The `distant_echo` scene adds a target-only ash particle burst, a cave ambience cue, and the action-bar message `I HEARD YOU.` before vanishing. The `watcher` scene approaches, waits for 60 ticks, and vanishes without leaving a clue. The `doorstep` scene knocks, waits, leaves `You heard me.`, then vanishes. The `visitor_twice` scene knocks twice with pauses, leaves `Still here.`, then vanishes. All twelve scene names and `random` are tab-completed for individual phantom commands and `/all scene`. Using `scene random` chooses one built-in scene for that command; `/all scene random` uses the same randomly selected scene for all registered phantoms.
- Sign placement is deliberately conservative: only exact air blocks with air above, solid support below, loaded chunks, and world-border clearance are considered. Existing blocks are never replaced. A Bukkit `BlockPlaceEvent` is fired so compatible protection plugins can deny placement; the plugin rechecks the target block before placing.
- Plugin-owned signs carry a persistent marker. Unedited signs are removed after the configurable `scenes.sign-lifetime-seconds` interval (default 300 seconds), when the behaviour is stopped, or during plugin shutdown. Marked signs are also cleaned on startup for already-loaded chunks and whenever their chunk loads after a restart. If a player edits the sign text, SecretPlayer relinquishes ownership and leaves the edited sign untouched.
- Scene tasks are cancellable: `/<phantom> stop`, removing the phantom, plugin shutdown, or the target disconnecting/dying cancels the sequence. Stopping also removes an unedited sign owned by that phantom.
- Scene definitions are immutable and validate action order, timing bounds, and note text. The first scene is a foundation, not the full scene editor/catalog.
- This is a temporary clue, not a permanent build system. The `scenes.sign-lifetime-seconds` setting controls sign lifetime (default 300 seconds, bounded to 30–3600). Protection plugins must honor Bukkit's `BlockPlaceEvent` for this simulated placement; test compatibility on a copied world before live deployment.

See [RELEASE_NOTES.md](RELEASE_NOTES.md) for the 1.6.0 feature summary, compatibility, and verification status. Follow [TESTING.md](TESTING.md) before deploying to a live server.

## Tab-list profile skin metadata (1.9.6)

SecretPlayer can attach an optional Minecraft skin texture property to its client-side Tab-list profile. This requires ProtocolLib 5.4.0 and does not change the ArmorStand world proxy.

In `config.yml`, set:
- `tab-list.skin.texture-value`: the Base64-encoded `textures` property value from a Minecraft session profile.
- `tab-list.skin.signature`: the matching Base64 signature. Keep it empty only when using an unsigned profile property.
- `tab-list.display-name-prefix`: optional text prepended to the Tab-list display name.

Malformed Base64, invalid texture JSON, or an invalid signature is ignored with a warning. Empty defaults preserve existing behavior. Do not paste account credentials or access tokens into this configuration.

## Requirements
- Paper 1.21.4
- Java 21
- ProtocolLib 5.4.0 for fake Tab entries

Without ProtocolLib, identity storage and world proxy commands can still load, but phantom Tab display is unavailable.

## Build
Run `mvn --batch-mode clean verify` from this directory.
Output: `target/SecretPlayer-1.9.9.jar`

## Install
1. Install Paper 1.21.4 and ProtocolLib 5.4.0.
2. Put `SecretPlayer-1.9.9.jar` in the server `plugins` folder.
3. Run `/fake add SleepyyHedd` as operator.
4. Try `/sleepyyhedd stalk YourPlayerName`; turn around and look at the phantom to trigger retreat.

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
    /<phantom> peek <player>
    /<phantom> goto <x> <y> <z>
    /<phantom> hold <item>
    /<phantom> scene <visitor|knocker|watcher|doorstep|visitor_twice|late_arrival|whisper|footsteps|distant_echo|window_tap|blackout|handle_turn|random>
    /<phantom> stop
    /all follow <player>
    /all stalk <player>
    /all stare <player>
    /all peek <player>
    /all hold <item>
    /all scene <visitor|knocker|watcher|doorstep|visitor_twice|late_arrival|whisper|footsteps|distant_echo|window_tap|blackout|handle_turn|random>
    /all goto <x> <y> <z>
    /all stop
    /calm

## Not implemented
Player-like NPCs/full pathfinding, safe builds beyond the temporary visitor clue, opening/closing doors, an in-game visual scene editor and the 300-action catalogue, jumpscares with crash-safe inventory recovery, optional AI, and VisSMP Seeing Glass integration remain unfinished. `/fake auto on` and `/fake auto off` control the live scheduler. Test on a copied world before live deployment.

## Multi-phantom stalking coordination
- When multiple registered phantoms stalk the same player, the service assigns each one a deterministic lateral lane around the target instead of sending every proxy to the same point directly behind the player.
- Lane assignments are based on the sorted phantom identities, so the result does not depend on the order in which the target registry returns its entries. A single stalker keeps the original centered approach.
- Stalk tasks receive a small stagger (eight ticks per lane, capped at 40 ticks) so multiple proxies do not all begin their movement updates on the same tick. Their regular update interval remains 10 ticks.
- The spacing is a movement preference, not a forced teleport destination. Existing loaded-chunk, safe-position, obstruction, and bounded-step checks still govern movement; unsafe or blocked movement is skipped.
- Assignment state is scoped to the active behaviour and cleared when that phantom stops, is removed, or the plugin shuts down. This is deterministic coordination logic, not multi-agent pathfinding.

## Player-responsive group encounters
- During stalking, each phantom compares the player's recent horizontal movement with its own position. Slow movement and sideways movement are ignored to avoid noisy reactions.
- If the player moves toward the group, the lead phantom retreats by a bounded safe step while its partners hold position and face the player. Directly watching a phantom still invokes the existing hide-and-cover response first.
- If the player moves away from the group, the outer actors disperse to opposite lateral sides while inner actors hold; a lone actor retreats instead of attempting group choreography.
- Roles come from the deterministic stalking roster. Movement still passes the existing loaded-chunk, safe-position, obstruction, and bounded-step checks; failed movement never forces a teleport.
- The policy is a lightweight directional heuristic, not intent recognition, predictive AI, or pathfinding. It uses only current-session movement samples and is cleared with the actor's existing stalking state.

## Coordinated group deception
- When a player directly discovers one stalking phantom, that actor becomes the temporary focus of the encounter. Its existing hide-and-cover response remains the immediate reaction.
- For a short bounded window, other phantoms assigned to the same stalking group use the discovered actor as a reference and move toward deterministic left/right flank positions around the player. Additional actors on the same side use different distances to avoid stacking.
- A flank actor may become visible while the player's attention is occupied by the discovered phantom, creating a second-direction reveal. If the player looks toward it, it becomes the new focus and the others can reposition around it.
- Focus expires automatically, and is cleared on target world changes, target cleanup, actor stop/removal, and plugin shutdown. Flank movement uses the existing safe, loaded-chunk, obstruction-checked, bounded-step movement routine; it does not load chunks or change blocks.
- This is short-lived scripted deception based on the current stalking roster, not real player-intent prediction, pathfinding, or autonomous AI.

## Multi-phantom encounter choreography
- Built-in scene playback now maintains its own per-target scene roster, separate from ordinary follow/stare behaviours and from stalk-only coordination.
- When multiple phantoms run scenes against one player, their approach positions use separate lateral lanes. Each actor still must pass the existing safe-position checks; if its assigned position is unsafe, that scene safely stops rather than forcing a placement.
- Scene actions are staggered by roster rank: approaches, knocks, whisper and footstep cues, clue placement, and vanish timing each receive a small additional delay. Silence/wait steps retain their authored duration. Delays are bounded to the scene step limit.
- Ranks are assigned deterministically from phantom identity, so repeated runs with the same roster produce consistent turn order. A single phantom keeps the original timing and centered approach.
- Scene roster and rank state are cleared when a scene ends, a phantom is stopped/removed, or the plugin shuts down. This is scripted turn-taking, not adaptive AI or full navigation.


### Phantom appearance

The world proxy uses an invisible-to-real-player-list armor-stand actor with a configurable mannequin outfit. Set `phantom.appearance.helmet`, `chestplate`, `leggings`, and `boots` to matching Bukkit armor material names (or `AIR` to hide that slot). Leather armor is automatically tinted near-black. `phantom.appearance.main-hand` accepts an item material name or `AIR`. Invalid or wrong-slot materials are ignored safely. Equipment is non-droppable, and a subtle idle pose is applied. By default, a lightweight five-tick animation gently moves the head and arms, with a stable per-phantom rhythm and subtle amplitude variation; disable it with `phantom.appearance.idle-animation: false`. This is an armor-stand proxy, not a true player NPC or player skin.

### Sensory effects opt-out

Players with `secretplayer.scene-effects-opt-out` do not receive scene sounds, particles, titles, action-bar cues, or the short blindness pulse. Phantom movement and non-effect scene flow continue; plugin-owned clue signs remain unaffected. This permission is separate from `secretplayer.autopilot-opt-out`, which excludes a player from automatic events entirely.
