# SecretPlayer 1.9.7 — Client entity lifecycle regression tests

The automated `PhantomClientEntityRegistryTest` suite checks stable IDs for repeated tracking, unique negative IDs across viewer/profile pairs, idempotent removal, viewer-only disconnect cleanup, non-recycled IDs after clear, and null identity rejection. These tests validate registry bookkeeping only; they do not verify Minecraft packet rendering.

For the future packet-backed player phantom, live testing is still required on Paper 1.21.4 with ProtocolLib 5.4.0 and at least two Java clients. Verify profile registration precedes spawn, entity IDs never collide with tracked server entities, head/body rotation and movement stay synchronized, equipment and skin layers render, and remove/quit/world-change/death/plugin-disable clean every viewer without ghost entities. Also test Geyser/Bedrock separately; ProtocolLib player packet behavior is Java-client focused.

# SecretPlayer 1.9.6 — Release Test Checklist

## 0. Default YAML structure
- [ ] Confirm `config.yml` contains exactly one root-level `tab-list:` section.
- [ ] Confirm `tab-list.enabled`, `display-name-prefix`, and `skin` values load from that section.


## 0. Tab skin profile validation
- [ ] A valid Base64 texture JSON using a `textures.minecraft.net/texture/<hex-hash>` SKIN URL is accepted.
- [ ] External texture hosts, malformed hashes, missing SKIN URLs, invalid Base64, and oversized payloads are ignored.
- [ ] Invalid or oversized optional signatures are ignored without disabling the plugin.
- [ ] Confirm the plugin does not claim cryptographic signature verification.
- [ ] Confirm skin properties affect only the client Tab profile, not the ArmorStand world proxy.

# SecretPlayer 1.9.6 — Release Test Checklist

Run this on a disposable Paper 1.21.4 test server with Java 21. Install ProtocolLib 5.4.0 to test fake Tab entries.

## 0. Phantom profile metadata
- [ ] Leave `tab-list.skin.texture-value` and `signature` empty; confirm startup has no invalid-skin warning and Tab entries still appear.
- [ ] Set a known Base64 skin texture value and matching signature; confirm the Tab profile uses the configured skin property.
- [ ] Set malformed Base64 or a non-texture JSON payload; confirm it is ignored and the plugin continues operating.
- [ ] Set `tab-list.display-name-prefix`; confirm only the Tab display name receives the prefix, while the registered phantom command/name remains unchanged.
- [ ] Confirm this affects profile metadata only; the world ArmorStand proxy is not a skinned player model.

# SecretPlayer 1.9.4 — Release Test Checklist

Run this on a disposable Paper 1.21.4 test server with Java 21. Install ProtocolLib 5.4.0 to test fake Tab entries. Do not start on the production world.

## 1. Startup and dependencies
- [ ] Start the server with SecretPlayer and ProtocolLib installed.
- [ ] Confirm `/plugins` lists SecretPlayer and the console has no SecretPlayer errors.
- [ ] Restart once and confirm phantom identity data persists.
- [ ] Repeat without ProtocolLib: the plugin should still enable, with a warning that fake Tab entries are unavailable.

## 2. Identity and commands
- [ ] Run `/fake add TestShade`; confirm it appears in `/fake list` and the Tab list when ProtocolLib is present.
- [ ] Try a real player name and a command-colliding name; both should be rejected.
- [ ] Run `/fake remove TestShade`; confirm its Tab entry is removed.
- [ ] Confirm non-operators cannot use admin commands.
- [ ] Try `/calm` while a phantom is stalking you; only stalkers targeting you should stop.

## 3. Built-in scenes
Run each command individually:
- [ ] `/testshade scene visitor`
- [ ] `/testshade scene knocker`
- [ ] `/testshade scene watcher`
- [ ] `/testshade scene doorstep`
- [ ] `/testshade scene visitor_twice`
- [ ] `/testshade scene late_arrival`
- [ ] `/testshade scene whisper`
- [ ] `/testshade scene footsteps`
- [ ] `/testshade scene random`

Confirm scenes end, clue signs disappear after the configured lifetime, and stopping/removing the phantom cancels its scene. Check that edited clue signs are not deleted.

## 4. Stalking and movement
- [ ] Run `/testshade stalk <player>`; turn to look directly at the proxy, then look away.
- [ ] Confirm the proxy hides while watched and reappears after the configured look-away samples.
- [ ] Confirm it seeks cover and varies its approach after repeated discoveries.
- [ ] Test around walls, liquids, hazards, world borders, and chunk boundaries.
- [ ] Confirm blocked movement does not force teleportation or load new chunks.
- [ ] Test follow, stare, peek, hold, goto, and stop separately.

## 5. Multiple phantoms
- [ ] Register at least three phantoms and run `/all stalk <player>`.
- [ ] Confirm they use separate lanes and do not all stack in one position.
- [ ] Watch one phantom and confirm the others reposition to different approach sectors.
- [ ] Stop one phantom and confirm remaining actors rebalance their lanes.
- [ ] Run `/all scene late_arrival` and `/all scene whisper`; confirm actions are staggered.

## 6. Autopilot and lifecycle
- [ ] Confirm Autopilot is OFF on a fresh install.
- [ ] Run `/fake auto on`; confirm status reports ON and events occur according to configured intervals.
- [ ] Run `/fake auto off`; confirm no further automatic events start.
- [ ] Test rain, thunder, day, night, underground, sleeping, mining, and grouped players.
- [ ] Disconnect and kill the target during stalking and during a scene; confirm tasks stop and temporary signs are cleaned safely.
- [ ] During a scene, disconnect or kill the target between scheduled actions; confirm no later sound, title, blindness pulse, or clue placement occurs.
- [ ] Edit each line on both sides of a temporary clue sign; confirm any edited sign is preserved when its lifetime expires or the phantom is stopped.
- [ ] Change worlds, stop the plugin, and restart; confirm no phantom tasks or orphaned unedited signs remain.
- [ ] Change worlds during follow, stalk, stare, and a multi-step scene; confirm behaviours stop and no later scene effects occur.
- [ ] Try follow/stare/hold beside walls, above liquids, on hazards, near the world border, and beside unloaded chunks; confirm unsafe spawns are rejected and no chunk is loaded.
- [ ] Run `/all hold diamond_sword`; confirm phantoms use separate nearby positions and the command reports any failed placements.

## 7. Protection plugins and Bedrock
- [ ] Test sign placement with the actual protection plugins used on the server; confirm cancelled placement events are respected.
- [ ] If using Geyser/Floodgate, verify Bedrock clients see Tab entries, sounds, and signs as expected.

## Report
Record the server build, Java version, installed plugins, console errors, and exact steps for any failure. Automated CI tests do not replace this live-server checklist.


For custom-scene validation, add the sample `distant_call` under `scenes.custom`, run `/fake scenes reload`, then execute it with `/<phantom> scene distant_call` and `/all scene distant_call`. Verify invalid actions, missing final `VANISH`, oversized delays/text, and aggregate limits are logged and skipped without disabling the plugin.

Verify weighted custom-scene selection: set one scene to `weight: 100` and another to `weight: 1`, then run Autopilot repeatedly. Confirm recently used custom scenes are avoided when an alternative exists and that all-recent scenes remain eligible as a fallback.


Test Autopilot safety controls: add a world name to `autopilot.disabled-worlds` and confirm players there are skipped. Grant `secretplayer.autopilot-opt-out` to a test player and confirm they are skipped while other eligible players can still be selected. Set `respect-opt-out-permission: false` and verify the permission is ignored.


Obstacle-navigation regression: create a short corridor with a corner or a single-block obstruction in a loaded area, then issue a stalking/approach scene. Confirm the phantom tries a short side-step instead of remaining permanently stuck, never crosses solid blocks, never enters hazards or unloaded chunks, and resumes direct movement when the route clears. Test narrow corridors where no safe detour exists; the phantom must stop safely rather than force movement.


Test appearance configuration: change each armor slot to a valid matching material, restart the plugin, and confirm the mannequin updates. Set a slot to `AIR`; verify the slot is empty. Put a chestplate material in the helmet slot and an unknown material in another slot; verify neither crashes startup nor creates invalid equipment. Confirm equipment cannot be dropped.

Test `window_tap`: confirm the target hears a quiet glass-hit cue behind their position, the phantom faces the sound location, and no blocks are changed. Test it with multiple phantoms to confirm cues are staggered.

Toggle `phantom.appearance.idle-animation` off and on and confirm the subtle head/arm motion stops and resumes. Remove a phantom during animation and verify no orphaned scheduler task remains.


### Obstacle movement regression
- Put a phantom behind a wall/corner and issue follow/stalk/goto.
- Confirm it tries bounded side-step candidates in twelve horizontal directions rather than only four.
- Confirm no candidate crosses into an unloaded chunk, unsafe floor, liquid, hazard, blocked ray, or outside the world border.
- Confirm it stops safely when all candidate paths are blocked; it must not load chunks or modify terrain.


### Blackout scene safety
- Run `/fake scene blackout` or `/<phantom> scene blackout` on a test player.
- Confirm the blindness pulse lasts only the configured 1–40 ticks (default 12), then expires automatically.
- Confirm the heartbeat and title are delivered to the target only.
- Confirm inventory, blocks, and player location are unchanged by the effect.
- Test with an existing longer blindness effect and verify Bukkit effect replacement behavior is acceptable for the server's plugin stack before enabling this scene in public events.

Test `handle_turn`: run it beside a wooden door and an iron door. Confirm the target hears the appropriate door-opening sound at the nearest door, the phantom faces that sound, and the actual door state never changes. Test with no nearby door to verify the fallback sound remains target-only.

Spawn several phantoms and verify their idle head/arm motion is subtly out of phase rather than synchronized. Confirm the rhythm remains stable for each phantom across its animation task lifetime.

Grant `secretplayer.scene-effects-opt-out` to a test player and run each sound/visual scene. Confirm the player receives no scene sounds, particles, titles, action-bar messages, or blindness pulse, while the phantom scene still completes and vanishes. Revoke the permission and verify cues resume. Confirm this permission does not itself disable Autopilot targeting.


### Custom scene validation (1.9.1)
- Configure two custom scene IDs that differ only by letter case; confirm the duplicate is rejected and the first accepted definition is not overwritten.
- Configure a scene with VANISH before its final action; confirm it is rejected on reload.
- Configure scene text containing a newline or tab; confirm it is rejected without affecting other valid scenes.
- Use a mixed-case custom scene ID with a weight; confirm its configured weight is applied after the ID is normalized.


### Runtime and dynamic-command lifecycle (1.9.2)
- Attempt /phantom goto and /all goto into an unloaded chunk; confirm no chunk loads or generates and the command reports that the destination was rejected.
- Attempt goto into a wall, liquid, hazard, outside the world border, and outside build height; confirm the phantom stays in its previous position and the command reports failure.
- Run follow, stalk, stare, peek, and a scene, then disconnect, die, or change worlds with the target; confirm the actor disappears and no delayed peek/scene action runs afterward.
- Remove a phantom, then add the same name again; confirm its bare command works exactly once and no stale fallback command remains.
- Disable/re-enable SecretPlayer on a test server; confirm /all and per-phantom commands belong to the active plugin instance and no duplicate namespaced command remains.


### Runtime guard regressions (1.9.3)
- Start follow/stalk and stare, then disconnect, kill, or change worlds with the target; confirm the proxy is removed even if a scheduled task observes the invalid state before the lifecycle event cleanup.
- Force a cross-world relocation failure in a disposable test setup; confirm the stale proxy is removed instead of remaining stranded.
- Start an active follow/stalk/scene, then issue hold or stare where no safe spawn exists; confirm the command is rejected and the existing behaviour continues.
- Verify a valid hold/stare command still replaces the previous behaviour and starts normally.
