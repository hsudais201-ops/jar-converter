# VisSMP SmartGen

A standalone custom structure capture and world-placement plugin for Paper 1.21.4 / Java 21. It does not depend on WorldEdit.

## Build
```bash
mvn test package
```
Output: `target/VisSMP-SmartGen-1.0.0.jar`

Install the jar in `plugins/`, restart Paper, then edit `plugins/VisSMP-SmartGen/config.yml`.

## Capture a build
1. Hold the configured selection wand (default: golden axe).
2. Left-click a block for position 1 and right-click for position 2, or use `/vissmpgen pos1 x y z` and `pos2`.
3. Run `/vissmpgen capture abandoned_lab`.

Captured block data, container inventories and front/back sign text are stored in `plugins/VisSMP-SmartGen/structures/`.

## Commands
- `/vissmpgen list`
- `/vissmpgen info <name>`
- `/vissmpgen paste <name>` — place at your current block location.
- `/vissmpgen generate <name>` — manual placement alias.
- `/vissmpgen status`
- `/vissmpgen reload`

## Generation
SmartGen listens for newly generated chunks and performs a controlled post-generation placement pass. It supports world allowlists, per-chunk chance, spawn-distance bounds, biome allowlists per structure file, minimum spacing, terrain slope checks and placement collision checks. Generated chunk locations are recorded in `generated.yml` to prevent repeat placement.

This is a post-generation placer, not a native biome-provider/vanilla structure registry. Existing chunks are not retroactively populated. Back up worlds before testing custom structures.

## Structure configuration
Each captured structure is saved as YAML. You can edit `rarity` and `biomes` in its file; rarity is a relative selection weight, and an empty biome list allows all biomes. Reload with `/vissmpgen reload`.

## Current limitations
Entity capture, scheduled clue chains, structure rotation/mirroring and full terrain blending are not included in 1.0.0. Containers and sign text are supported. Test on a disposable world before production.
