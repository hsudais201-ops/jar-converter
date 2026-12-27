# SecretPlayer 1.9.7

## Client phantom entity lifecycle groundwork
- Added a per-viewer registry for synthetic client entity IDs, using negative IDs to avoid collisions with normal positive server entity IDs.
- Repeated tracking of the same phantom for one viewer returns the same ID; separate viewers and phantom profiles receive distinct IDs.
- Disconnect cleanup removes only that viewer's mappings. Removed IDs are not recycled, preventing delayed packets from affecting a newer phantom.
- Added regression tests for stable allocation, viewer isolation, idempotent removal, disconnect cleanup, clear behavior, and null identities.
- This is lifecycle groundwork only: no player entity spawn, movement, skin rendering, equipment synchronization, or packet cleanup has been enabled yet.

---

# SecretPlayer 1.9.6

## Configuration cleanup
- Removed a duplicate top-level `tab-list` section from the default `config.yml`. The duplicate could cause one section to silently override the other during YAML loading.
- Added a regression test that requires exactly one root `tab-list` declaration and verifies the skin configuration remains present.

---

# SecretPlayer 1.9.6

## Skin profile validation hardening
- Validate decoded texture payload size before processing (maximum 16 KiB).
- Require a SKIN texture URL on the official `textures.minecraft.net` host with a hexadecimal texture hash.
- Validate optional signature Base64 and cap decoded signature size at 8 KiB.
- Ignore malformed, external-host, missing-skin, and oversized profile properties rather than passing them to ProtocolLib.
- Added regression coverage for valid payloads, invalid hosts/hashes, missing SKIN URLs, malformed signatures, and size limits.
- Signature data is syntax-checked only; this plugin does not cryptographically verify Mojang signatures.
- This remains Tab-list profile metadata only, not a rendered player entity.

---

# SecretPlayer 1.9.4

## Phantom profile groundwork
- Added optional Mojang-compatible skin texture properties to client-side phantom Tab profiles through ProtocolLib. Configure the Base64 texture JSON and its signature under `tab-list.skin`; empty values preserve the default profile.
- Validate texture payloads and optional signatures before attempting to attach them, so malformed configuration is ignored instead of breaking Tab packet delivery.
- Apply the configured `tab-list.display-name-prefix` to phantom Tab display names.
- Added regression tests for valid/invalid texture payloads, signatures, and default configuration.
- Important: this changes Tab profile metadata only. It does not create a player-shaped world entity, render a skin on the ArmorStand proxy, or implement player animation.

---

# SecretPlayer 1.9.3

## Runtime guard fixes
- Follow and stare safety tasks now remove invalid proxies rather than only cancelling their scheduler, closing a stale-entity edge case between lifecycle events.
- Cross-world relocation now checks both safe-position validation and the actual teleport result; failed relocation removes the proxy.
- Hold and stare validate their safe spawn before cancelling the existing behaviour, so rejected actions no longer interrupt a running phantom.
- Added regression coverage for the target/proxy invalidation policy and updated release metadata and test checklist.

---

# SecretPlayer 1.9.2

## Runtime and lifecycle bug fixes
- Made /phantom goto require finite coordinates, safe floor/headroom, world-border clearance, and an already-loaded chunk. It no longer loads or generates chunks and returns the actual teleport result.
- Target cleanup now removes the target's in-world proxy as well as cancelling its tasks; peek is included in the target registry so disconnect/death/world changes cancel its delayed return.
- Dynamic /all and per-phantom command objects are tracked and removed from Paper's command map on phantom removal and plugin shutdown. Startup clears stale SecretPlayer dynamic commands from older plugin reloads before checking name collisions.
- A failed dynamic command registration now rolls back the phantom identity rather than retaining an identity without a command.
- Added pure goto validation tests and documented live-server regressions for goto, target cleanup, and command reloads.

---

# SecretPlayer 1.9.1

## Scene validation and metadata
- Reject case-insensitive duplicate custom scene IDs instead of silently overwriting the earlier accepted scene.
- Resolve custom-scene weights case-insensitively so weight settings work for mixed-case YAML keys.
- Reject early VANISH steps and scene text containing line breaks/control characters.
- Removed the unused VisSMP soft dependency declaration because direct VisSMP API integration is not implemented in this release.
- Added regression tests for each validation case.

---

# SecretPlayer 1.9.0

## Safe lifecycle and spawn handling
- Active scene, follow, stalk, and stare behaviours now stop when their target changes worlds; per-target Autopilot and activity observations are cleared at the same time.
- Follow, stalk, stare, and hold choose a verified safe spawn in an already-loaded chunk, using a bounded deterministic fallback search when the preferred position is unsafe.
- Group commands report actual successful starts, and `/all hold` distributes phantoms into separate nearby slots.
- Added a pure deterministic spawn-candidate policy with regression tests.

---

# SecretPlayer 1.8.9

## Reliability and bug fixes
- Fixed target lifecycle cleanup so death/disconnect stops both follow/stalk behaviours and scheduled scene sequences.
- Fixed temporary clue ownership checks: edits to any front- or back-side sign line now preserve the sign instead of deleting it.
- Hardened optional ProtocolLib initialization and packet operations against runtime and linkage errors.
- Corrected startup version reporting, aligned Maven coordinates with plugin metadata, and added release-version consistency tests.
- Enforced the configured phantom limit when loading persisted names.

## Regression coverage
- Added target-assignment union tests, full sign-edit preservation tests, persisted registry-limit tests, and metadata-version consistency tests.

---

# SecretPlayer 1.8.8

## Included
- Added a validated, stable phantom profile model with deterministic case-insensitive UUID identity.
- Reused the profile model for ProtocolLib Tab entries so future player-entity packets can share the same identity.
- Added tests for stable identity, case handling, distinct names, and invalid profile names.
- This stage adds profile metadata only; phantom bodies remain ArmorStand proxies.

---

# SecretPlayer 1.8.7

## Included
- Extended the local A* planner to 3D nodes with a bounded 8-block horizontal radius, 2-block vertical range, and 200-node expansion budget.
- Added safe one-block rise/drop route planning, while preserving collision checks, loaded-chunk-only behavior, floor/headroom/hazard/world-border validation, deterministic tie-breaking, and diagonal corner protection.
- Added tests for climbing, descending, vertical limits, pure vertical movement rejection, blocked corners, and expansion budgets.

---

# SecretPlayer 1.8.6

## Included
- Added deterministic bounded local A* navigation as a fallback after direct movement and short detours fail. Search is limited to an 8-block radius and 160 node expansions, rejects diagonal corner cutting, and validates loaded chunks, safe floor/headroom, hazards, world border, and every movement edge. It does not load chunks, modify blocks, or teleport through obstacles; no route means safely pause.

---

# SecretPlayer 1.8.5

**Tagline:** Not everyone on the list is real.

## Compatibility
- Paper 1.21.4
- Java 21
- ProtocolLib 5.4.0 for fake Tab-list entries (optional; without it, phantom Tab entries are unavailable)
- VisSMP integration remains optional.

## Included
- Persistent phantom identities and ProtocolLib-backed fake Tab entries.
- Opt-in automatic horror events with activity, environment, weather, time, isolation, and familiarity-aware scene selection.
- Twelve built-in scenes, including `distant_echo` with target-only ash particles, cave ambience, and an action-bar message.
- Configurable custom scene catalog with strict validation, bounded scene/step counts, reload support, weighted Autopilot selection, and recent-scene avoidance.
- Autopilot safety controls: exact disabled-world list and per-player opt-out permission.
- Configurable phantom mannequin equipment and subtle animated idle motion, with safe task cleanup and stable per-phantom rhythm variation.
- Expanded obstacle detours: tries twelve short-angle side-step candidates around blocked direct paths, ordered toward the destination, while preserving loaded-chunk, floor, headroom, hazard, border, and collision checks.
- New `window_tap` scene and `GLASS_TAP` custom action: a quiet glass-hit sound cue behind the target, with group choreography staggering.
- New `handle_turn` scene and `DOOR_CREAK` custom action: target-only door-opening sound at a nearby wooden or iron door, without changing its block state.
- Fixed escaped newline sequences in the default YAML configuration so comments and settings parse as intended.
- Expanded scene actions: title, action bar, particle burst, ambient sound, and a bounded short blindness pulse.
- New `blackout` scene combines a configurable 1–40 tick blindness pulse, heartbeat cue, and title without touching player inventory or blocks.
- Follow, stalk, stare, peek, hold, goto, scene, stop, and calm controls.
- Reactive stalking with gaze awareness, cover seeking, alternate approaches, bounded encounter memory, and safe local movement.
- Multi-phantom lane assignment, player-responsive group behaviour, coordinated scene timing, focus distraction, flank reveals, and short-lived shared encounter memory.
- Configurable temporary clue-sign lifetime through `scenes.sign-lifetime-seconds` (default 300 seconds; internally bounded to 30–3600).
- Player sensory-effects opt-out permission for scene audio, particles, titles, action bars, and short screen effects.
- Target lifecycle cleanup for disconnect, death, world change, actor stop, removal, and plugin shutdown.

## Safety notes
- Automatic movement does not load chunks and does not modify terrain.
- Temporary clue signs are the only intentional block placement; they are guarded by a Bukkit placement event, marked as plugin-owned, removed after their configured lifetime, and left alone if edited.
- Phantom proxies are ArmorStands, not real player NPCs. They do not have player skins, full Minecraft player animation, or full pathfinding.
- Behaviour is deterministic policy and geometry, not machine learning or autonomous AI.

## Verification
- Latest recorded GitHub Actions run: 208 automated tests passed, 0 failures, 0 errors, 0 skipped.
- Java 21 Maven `clean verify`: successful.
- Artifact inspection confirmed the JAR contains `plugin.yml`, `config.yml`, the shared encounter memory policy, and the scene/runtime classes.
- Live Paper 1.21.4 multiplayer testing has not yet been performed. Test on a copied world before deploying to a live server, especially if protection plugins are installed.
