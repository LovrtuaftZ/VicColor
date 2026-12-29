# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [2.0.0] - Local validation for Forge 1.20.1

- Add [the shared studio, renderer and stage plans](../../docs/development/viccolor-1201.md), 46 editable projects and four shows. Support legacy formulas, image sequences and Python effects.
- Add a studio shortcut and a direct preset-menu command. Allow 32,500-character preset commands and warn on overflow.
- Exercise login, world changes, resource reloads, server-side show recovery and render-thread cleanup.

## [1.0.8] - 2026-05-14

### Changed

- Server command root renamed from **`kineticparticle`** to **`particlevic`** (e.g. `/particlevic spawn …`).

## [1.0.7] - 2026-05-14

### Fixed

- **White flash at spawn** for tinted kinetic particles (e.g. end rod): apply command tint once immediately after attach so the first render frame is not vanilla white before the first `tick`.

## [1.0.6] - 2026-05-14

### Changed

- **Client memory / allocations**: one **`KineticPlan` (compiled exp4j) per spawn packet** shared by all particles in that `count`; per-particle **`KineticParticleDrive`** holds spawn RGBA and a **reused `HashMap`** for formula variables instead of allocating a new map every tick (and again for tint reapply).

## [1.0.5] - 2026-05-14

### Fixed

- **Tint stability** for particles using `SimpleAnimatedParticle` (e.g. `minecraft:end_rod`): vanilla color fade runs after `Particle#tick`, so VicColor now re-applies command tint at `SimpleAnimatedParticle#tick` **TAIL** (similar goal to ColorBlock / exparticle). Spawn-time RGBA is stored in `KineticPlan` so partially specified tint channels do not read post-fade values.

## [1.0.0] - 2026-05-14

### Added

- Initial **VicColor** standalone Forge 1.20.1 mod (`mod_id`: `viccolor`).
- **Kinetic** scripted particles: Mixin on `Particle#tick` cancels vanilla tick when a driver is present; position and RGBA updated from **exp4j** expressions.
- Server command **`/particlevic spawn …`** (permission level 2) and **client-bound** `SimpleChannel` packet `viccolor:kinetic_channel` (protocol `viccolor-kinetic-1`).
- **`KineticSpawnDispatch`** indirection so dedicated servers do not load client particle spawner classes at startup.
- English and Simplified Chinese strings for command feedback (`assets/viccolor/lang/`).

### Notes

- Migrated from an earlier experimental implementation bundled inside another workspace mod; paths, `mod_id`, and packages are aligned to **VicColor** only.
