# VisSMP SmartGen

A standalone custom structure capture and world-placement plugin for Paper 1.21.4 / Java 21. It does not depend on WorldEdit.

## Test build and installation
The GitHub Actions test-build workflow runs `mvn clean verify`, which compiles the plugin, runs unit tests and packages `target/VisSMP-SmartGen-1.0.0.jar`. It verifies that the archive contains `plugin.yml`, `config.yml` and the main plugin class, then uploads the JAR as the `VisSMP-SmartGen-1.0.0-test` workflow artifact (14-day retention). Download it from the successful workflow run's **Artifacts** section.

This is a test build, not a production release. The automated tests do not replace testing on a real Paper server. Install the JAR in `plugins/` on a disposable Paper 1.21.4 / Java 21 server, restart, then edit `plugins/VisSMP-SmartGen/config.yml`. Back up the world first.

## Capture a build
1. Hold the configured selection wand (default: golden axe).
2. Left-click a block for position 1 and right-click for position 2, or use `/vissmpgen pos1 x y z` and `pos2`.
3. Run `/vissmpgen capture abandoned_lab`.

Captured block data, container inventories, front/back sign text, armor stands and item frames (including glow item frames) are stored in `plugins/VisSMP-SmartGen/structures/`. Entity support currently preserves armor-stand size/arms/base-plate flags, custom name and six equipment slots, plus item-frame facing, rotation and displayed item. Other entity types are intentionally ignored.

## Commands

Command arguments support permission-checked tab completion: the plugin suggests subcommands, saved structure names, rotation and mirror values, and generation tuning keys. Suggestions are filtered as you type.
- `/vissmpgen import <filename>` — import a Sponge `.schem` file from `plugins/VisSMP-SmartGen/schematics/` into SmartGen's native YAML structure store. No WorldEdit or other plugin is required.
- `/vissmpgen imports` — list available `.schem` files in the import folder.
- `/vissmpgen list`
- `/vissmpgen capture <name> [confirm]` — capture a new structure; if the name already exists, the first request displays a confirmation command and does not overwrite the saved structure. Confirm with `/vissmpgen capture <name> confirm`.
- `/vissmpgen info <name>` — inspect dimensions, volume, captured blocks/entities, rarity and biome restrictions.
- `/vissmpgen delete <name> confirm` — permanently delete a saved structure; the first `/vissmpgen delete <name>` request only displays the confirmation command.
- `/vissmpgen test <name> [rotation] [mirror]` — dry-run the placement checks at your current block location; displays footprint dimensions, terrain surface range/delta, blocked and liquid block counts, and a green (valid) or red (invalid) particle outline without changing blocks or entities.
- `/vissmpgen spawn <name> [rotation] [mirror]` — place a structure at your current block location after the generation safety checks pass.
- `/vissmpgen random <name> <count>` — randomly place 1–50 copies of one selected structure inside the X/Z rectangle defined by your two selection points. SmartGen picks safe terrain heights, random quarter-turn rotations, and checks biome, collision, spacing, world-border, spawn-distance and per-chunk limits. It stops after a bounded number of candidate checks; every successful placement is added to your undo history.
- `/vissmpgen paste <name> [rotation] [mirror]` — safe manual placement alias; runs the same terrain, collision, liquid, biome, spacing and world-border checks as `/spawn`, then records the successful footprint in the generation ledger.
- `/vissmpgen generate <name>` — safe manual placement alias (same checks as `spawn`).
- `/vissmpgen undo [1-5]` — undo the latest one to five manual placements made by you in this server session. Restores previous block states and container contents, removes entities created by the placement, and releases its generation-spacing reservation. History is per-player, limited to five placements, and is cleared on restart. Undo is bounded by `undo.max-blocks` (default 50,000).
- `/vissmpgen status` — show saved structures, successful generation chunks and checked chunks.
- `/vissmpgen retry` — retry the current chunk if it was checked but no structure was placed; already-generated chunks are protected.
- `/vissmpgen tune <setting> <value>` — adjust generation live and save the setting: `chance` (0–1), `spacing` (blocks), `mindistance`, `maxdistance`, `terrain` (0–64), `repeatcooldown` (0–100), `attempts` (1–16 positions per structure), `candidates` (1–20 weighted structure types), `rotation` (`NONE`, `CLOCKWISE_90`, `CLOCKWISE_180`, `COUNTERCLOCKWISE_90`, `RANDOM`) or `mirror` (`true`/`false`).
- `/vissmpgen reload`

## Undo and rollback
Manual `/spawn`, `/paste` and `/generate` placements capture a bounded pre-placement snapshot. `/vissmpgen undo` restores the last snapshot; `/vissmpgen undo 3` restores up to three recent placements in reverse order. The undo history is held in memory per player (five entries maximum) and is intentionally not persisted across restarts. Natural world-generation placements are not included in player undo history. The default snapshot limit is 50,000 structure blocks and can be adjusted with `undo.max-blocks`.

## Generation
SmartGen listens for newly generated chunks and performs a controlled post-generation placement pass. It supports world allowlists, per-chunk chance, spawn-distance bounds, biome allowlists per structure file, minimum spacing, persistent footprint-overlap prevention, terrain slope checks, placement collision checks, world-border padding, configurable natural-terrain replacement, random quarter-turn rotation and optional random mirroring. `generation.structure-repeat-cooldown` (default `3`) avoids choosing the last few successfully placed structure types when other eligible structures exist; if every candidate is in cooldown, SmartGen falls back to the full eligible pool so generation does not stall. This history is saved in `generated.yml` and includes successful manual `/spawn` placements. Rotation is configurable globally with `generation.rotation` (`NONE`, `CLOCKWISE_90`, `CLOCKWISE_180`, `COUNTERCLOCKWISE_90`, or `RANDOM`); `generation.random-mirror` optionally enables random mirroring. Generated and already-checked chunk locations are recorded in `generated.yml` to prevent repeat attempts. Successful `/vissmpgen spawn` placements are added to this same persistent ledger after the paste succeeds, so manual structures count toward minimum spacing and their chunks cannot be reused by later safe placements. `/test` remains a dry-run and never reserves a chunk. `generation.new-chunks-only: true` limits checks to freshly generated chunks; set it to `false` to check already-existing chunks once as they load. `storage.save-generated-locations: false` keeps this ledger in memory only, so repeat protection resets on restart. Rotated footprint dimensions are included in terrain, height and world-border checks. `generation.replaceable-materials` lists natural blocks that structures are allowed to replace; water and lava remain separately protected by their own options.

For each eligible chunk, SmartGen now selects a weighted candidate order without replacement and tests several random positions per candidate. The defaults are four positions per structure and up to five candidate types; the first safe placement wins, so no chunk receives more than one generated structure. The base Y is now selected from the median height across the complete structure footprint (not one random column), and candidates exceeding the configured terrain-height delta are rejected. With `generation.prevent-overlap: true` (default), SmartGen also rejects any new horizontal footprint that intersects a previously placed structure. The `/test` command reports terrain height range and collision/liquid counts, and uses green/red particle outlines to make valid and invalid placement previews easier to distinguish. Exact bounds are saved in `generated.yml`; legacy ledger entries reserve their containing 16×16 chunk as a conservative fallback. Set `generation.debug-placement: true` to log per-chunk rejection counts such as terrain slope, biome, spacing, world border and blocked/liquid checks. Tune these at runtime with `/vissmpgen tune attempts 8` and `/vissmpgen tune candidates 10`. This is a post-generation placer, not a native biome-provider/vanilla structure registry. Existing chunks are not retroactively populated. Back up worlds before testing custom structures.

## Structure configuration
Each captured structure is saved as YAML. You can edit `rarity` and `biomes` in its file or use the `rarity` and `biome` commands; rarity is a relative selection weight, and an empty biome list allows all biomes. Reload with `/vissmpgen reload` after manual file edits.

## Current limitations
Entity capture, scheduled clue chains, full terrain blending and a native Paper structure-generation registry are not included yet. Rotation and mirroring are supported by the placement engine. Containers, sign text, armor stands and item frames are supported. Entity placement is attempted after blocks; item frames may fail to attach if their supporting block is missing or unsuitable. Other entity types are not captured. Test on a disposable world before production.


## Built-in schematic import
SmartGen creates `plugins/VisSMP-SmartGen/schematics/` for uploaded schematic files. Upload Sponge Schematic Format `.schem` files there using the hosting file manager, then run `/vissmpgen imports` and `/vissmpgen import castle` (without the file extension). The importer is built into SmartGen and does not require WorldEdit or any other plugin. It supports Sponge schematic NBT with palette/block data (v2 root layout and v3 Blocks compound layout), validates palette states and dimensions, and converts imported block states into SmartGen's native structure YAML. Imported structures are then usable by the existing test, spawn, biome, rarity and natural generation systems.

The first importer version imports block states only. Block-entity data such as container contents, sign text, command block data, and schematic entity payloads are not yet imported. Legacy WorldEdit `.schematic` files are not supported; use Sponge `.schem` format. Import size is limited by `selection.max-blocks` (default 50,000) and the file safety limit (64 MiB). Back up your world and test imported structures before enabling natural generation.
