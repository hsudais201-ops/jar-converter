# jar-converter

This repository contains several plugin and application projects. The actively maintained Minecraft plugin is **VisSMP SmartGen**, located in [`vissmp-smartgen/`](vissmp-smartgen/).

## VisSMP SmartGen

A custom structure capture, schematic import, terrain-aware placement and world-generation plugin for **Paper 1.21.4 / Java 21**. It is standalone and does not require WorldEdit.

### Current version

**1.3.1** — built from the `smartgen/full-version` branch.

- Capture builds in-game and save them as reusable structures.
- Import Sponge `.schem` files from the plugin's hosting-folder directory.
- Generate structures in LAND, SKY or UNDERGROUND placement modes, globally or per structure.
- Score candidate terrain locations to find more natural placement areas.
- Randomize loot in chests, trapped chests, barrels and shulker boxes using Minecraft item rarity.
- Configure a separate rarity-based mob pool for each structure.
- Test placements, tune generation, remove selected regions and undo manual changes.

### Download and verification

The latest verified build is published as a GitHub Actions artifact by the [SmartGen release verification workflow](https://github.com/hsudais201-ops/jar-converter/actions/workflows/smartgen-build.yml). Open the latest successful run on `smartgen/full-version` and download the artifact named **VisSMP-SmartGen-1.3.1-Paper-1.21.4**. The artifact contains the plugin JAR and `SHA256SUMS.txt`; workflow artifacts are retained for 30 days.

The 1.3.1 release candidate is subject to compilation, unit tests, JAR-content checks and a disposable Paper 1.21.4 startup smoke test in GitHub Actions. Always test on a backup or disposable world before installing on a production server.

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
