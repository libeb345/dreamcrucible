# Dream Crucible

[![Build](https://github.com/libeb345/dreamcrucible/actions/workflows/build.yml/badge.svg)](https://github.com/libeb345/dreamcrucible/actions/workflows/build.yml)

Content pack for **Dream Crucible**: daytime experience becomes memories, memories become a text dream when you sleep, and the dream can take you into a walkable dream dimension.

- 36 memories captured from vanilla activities, with 36 triggers
- 6 dream places and 31 reactions (blueprints, coordinates, intel)
- 17 forgeable blueprints: a solved recipe leaves a scroll you cash in at a bed for real materials
- 18 lure items that steer the night toward one dream family when left by the pillow
- Dream dimension (`dreamcrucible:reaction`) with 3x3 room layers, wake bell, dream well and relic altar
- 10 relics and a trauma boss, the Shadow Wolf
- 48 configuration keys

- Minecraft 1.21.1 / NeoForge 21.1.248+ / Java 21
- Mod ID: `dreamcrucible`
- Version: `0.1.0`
- Author: libeb345
- License: GPL-3.0-only

## Requirements

- [dreamcore](https://github.com/libeb345/dreamcore) 0.1.0 (required)

## Installation

1. Install NeoForge 1.21.1 (21.1.248 or newer).
2. Put `dreamcore-0.1.0.jar` and `dreamcrucible-0.1.0.jar` into `mods/`.
3. Sleep in a bed as usual.

## Commands

| Command | Permission | Purpose |
|---|---|---|
| `/dreamtest arena` | OP | Build one arena room per affinity and report block counts and bell/altar/well placement |
| `/dreamtest enter` | OP | Enter a test run directly |
| `/dreamtest scroll` | OP | Hand out every blueprint scroll and its knowledge, for checking the forge |

The `/dream ...` commands come from [dreamcore](https://github.com/libeb345/dreamcore).

## Configuration

`config/dreamcrucible-common.toml` holds capture thresholds, run economy, arena dimensions and relic tuning. It is generated with defaults on first launch; restart the game after changes.

## Building

```bash
./gradlew build        # produces build/libs/dreamcrucible-0.1.0.jar
./gradlew test         # runs the content test suite
```

A `dreamcore-0.1.0.jar` is bundled in `libs/` so this repository builds on its own. When a sibling `../core` checkout has a newer build in `../core/build/libs/`, that jar is used instead.

Gradle runs on JDK 21. Dependencies come from `maven.neoforged.net` and Maven Central. If a local mirror exists at `~/.gradle/dreamworld-offline-repo/`, the build script detects and uses it; otherwise it uses the official repositories.

## License

GPL-3.0-only. See [LICENSE](LICENSE).
