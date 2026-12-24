# jar-converter

This repository contains several plugin and application projects. The actively maintained Minecraft plugin is **VisSMP SmartGen**, located in [`vissmp-smartgen/`](vissmp-smartgen/).

## VisSMP SmartGen

A custom structure capture, schematic import, terrain-aware placement and world-generation plugin for **Paper 1.21.4 / Java 21**. It is standalone and does not require WorldEdit.

### Current development candidate

**1.3.2 candidate** — developed on `feature/per-biome-generation-limits` and proposed for `smartgen/full-version` through [PR #16](https://github.com/hsudais201-ops/jar-converter/pull/16). The pull request is still open; this candidate is not yet merged into the full-version branch.

- Capture builds in-game and save them as reusable structures.
- Import Sponge `.schem` files from the plugin's hosting-folder directory.
- Generate structures in LAND, SKY or UNDERGROUND placement modes, globally or per structure.
- Score candidate terrain locations to find more natural placement areas.
- Randomize loot in chests, trapped chests, barrels and shulker boxes using Minecraft item rarity.
- Configure a separate rarity-based mob pool for each structure.
- Set per-structure biome generation caps for natural generation.
- Test placements, tune generation, remove selected regions and undo manual changes.

### Download and verification

The 1.3.2 candidate is built by the [SmartGen release verification workflow](https://github.com/hsudais201-ops/jar-converter/actions/workflows/smartgen-build.yml). Open a successful run associated with PR #16 / branch `feature/per-biome-generation-limits` and download the artifact named **VisSMP-SmartGen-1.3.2-Paper-1.21.4**. The artifact contains the plugin JAR and `SHA256SUMS.txt`; workflow artifacts are retained for 30 days.

Automated verification includes compilation, unit tests, JAR-content checks and a disposable Paper 1.21.4 startup smoke test. Always test on a backup or disposable world before installing on a production server.

### Documentation

- **[Full SmartGen guide and command reference](vissmp-smartgen/README.md)**
- **[SmartGen Maven project](vissmp-smartgen/pom.xml)**
- **[SmartGen build workflow](.github/workflows/smartgen-build.yml)**

## Development

SmartGen targets Java 21 and Paper 1.21.4. From the plugin directory:

```bash
cd vissmp-smartgen
mvn clean verify
```

The build runs the unit tests and packages the plugin JAR under `target/`.
