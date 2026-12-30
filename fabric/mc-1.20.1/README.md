# VicColor-星芒 2.0.0 · Fabric 1.20.1

Press `\` to open the studio. With Better Command Block 1.2.0, choose **Particle Studio** in the Command Presets toolbar. The `/vicpreview` command opens the studio directly. Use `/vicpreview menu` for presets and `/vicpreview show celestial` to rehearse a full production. Both 1.20.1 builds include the same 46 projects, four shows, keyframes, materials, geometry, image sequences and Python runtime.

[Migration and test matrix](../../docs/development/viccolor-1201.md) · [Studio guide](../../docs/development/viccolor-2.md) · [Formula reference](README-cn.md)

**Source version 2.0.0** · [Supported builds](../../docs/architecture/repository-overview.md)

**Full user guide (Chinese):** [README-cn.md](README-cn.md)  
**Python effects API:** [../../docs/development/effects-README.md](../../docs/development/effects-README.md)  
**Architecture & LOD (P7):** [../../docs/roadmap/P7-架构白皮书.md](../../docs/roadmap/P7-架构白皮书.md) · [../../docs/roadmap/P7-LOD参考.md](../../docs/roadmap/P7-LOD参考.md) · [../../docs/roadmap/P7-effect作者指南.md](../../docs/roadmap/P7-effect作者指南.md)

## Requirements

- Java **17+**
- Minecraft **1.20.1**
- Fabric Loader **0.15+** (tested with 0.18.x)
- Fabric API

**Multiplayer:** install on **both** server and every client that should see effects.

**JAR size:** ~**100 MB** — GraalPy (embedded Python) is included for script effects.

## Build & install

```bash
sh ./gradlew build
```

Output (P6+ naming): `build/libs/VicColor-1.20.1-fabric-<version>.jar`  
Example: **`VicColor-1.20.1-fabric-2.0.0.jar`**

See [docs/development/build-fabric-mc-1.20.1.md](../../docs/development/build-fabric-mc-1.20.1.md) for Windows/macOS commands and version bumps.

## Quick start

**Formula particles (exp4j):**

```text
/particlevic shape minecraft:end_rod ~ ~1 ~ 200 1 0 6.2831853 48 t_sample sin(t_sample) 0 default drawDuration:1 - - ~ ~ ~ 0 0 0 0 0 0 ~ ~ ~ 0 0 0 0 0 0 1 0 0 0 0 0 0
```

**Python script effect:**

```text
/particlevic effect heart minecraft:end_rod ~ ~1 ~
```

**GPU motion preset (1.4.7+):**

```text
/particlevic single minecraft:end_rod ~ ~1 ~ ~2 ~1 ~ "@motion:spiral_xy" - - 600 1
/viccolor gpu_audit
```

Recommended particle: `minecraft:end_rod`.

After joining a world, wait ~3 seconds (or for the “Python engine ready” action bar message) before the first `effect` command. Commands issued earlier are **queued**, not blocking the game.

## P0–P7 milestone summary

| Version | Phase | Highlights |
|---------|-------|------------|
| 1.4.0 | P0 | Refresh point-cloud path; dual render routing; perf / HUD baseline |
| 1.4.1 | P1 | Stability DoD; Iris Legacy fallback for billboards |
| 1.4.2 | P2 | Worker render pack; triple-buffer + PMB; async tick |
| 1.4.3 | P3 | GPU frustum cull; indirect draw; attribute SSBO cull |
| 1.4.4 | P4 | Sim zero readback; ping-pong SSBO; shrink on clear; `/viccolor gpu_audit` |
| 1.4.5 | P5 | Effect LOD (D₁/D₂); refresh decimation; static compile; VRAM budget; `@motion:orbit_y` |
| 1.4.6 | P6 | SSBO draw (`drawSync=0`); DirectBuffer pool; syncBarrier audit |
| **1.4.7** | **P7** | LOD docs; architecture whitepaper; effect author guide; `@motion:spiral_xy` |

Detailed plan & benchmarks: [../../docs/roadmap/2026-6-29.md](../../docs/roadmap/2026-6-29.md) · [../../docs/roadmap/benchmarks.md](../../docs/roadmap/benchmarks.md)

## GPU pipeline (1.4.7 defaults, `quality_preset=balanced`)

| Path | Sodium (no shaders) | Iris (shaders) |
|------|---------------------|----------------|
| Refresh (e.g. `sphere3`, `bench12k`) | `refresh-gpu` | `refresh-buffer` / instanced |
| Billboard / formula single | `ssbo` (GPU sim) or `attribute-instanced` | `legacy` (default) |
| Sim | GPU compute, **zero readback**, ping-pong SSBO | same |
| LOD | D₁=96 m stop draw; D₂=160 m stop sim | same |

**Diagnostics:** `enable_perf_logging=true` → `VicColor perf:` lines; `/viccolor gpu_audit` → readback / ping-pong / buffer pool / syncBarrier audit.

**Experimental (opt-in):** `enable_iris_instanced`, `enable_iris_pmb_experimental`, `enable_viewspace_billboard` in `config/viccolor_gpu.properties`.

## Commands

### Studio and world playback

Use `/vicpreview studio:solstice` to open an editable sigil. Save a copy as `local:dial`, then enter `/vicpreview local:dial` to reopen it. To play a custom project on a dedicated server, put a copy in the matching directory under the server's `config/viccolor/projects/`.

Enter one command per line in an open area with command permissions. The tag keeps the controls specific to this show.

```text
/particlevic show celestial tag=demo
/particlevic pause tag=demo
/particlevic seek tag=demo time=130t
/particlevic resume tag=demo
/particlevic stop tag=demo
```

`/vicpreview budget 120000` limits the local point budget. Use `/vicpreview budget full` to restore it. The [gallery](../../site/README.md) has ready-to-copy commands for all 50 works.

### Other `/particlevic` commands

```text
/particlevic clear
/particlevic preset reload
/particlevic single|shape|text|pointcloud|model|image|effect …
```

Permission level **2** (same as `/particle`).

### `/viccolor`

```text
/viccolor reload_effects
/viccolor simhz [<1-240>|reset|save]
/viccolor gpu_audit          # GPU sim / readback / ping-pong audit (client)
/viccolor stats              # perf HUD lines (client)
```

`simhz` does **not** require OP. `reload_effects` and `gpu_audit` require permission **2** on integrated server.

## Script Engine (1.2.3+)

| Feature | Description |
|---------|-------------|
| Python effects | Place `.py` files in `config/viccolor/effects/`; each defines `emit(ctx)` |
| Built-in samples | `heart`, `spiral`, `circle`, `beam` (extracted only if missing) |
| Background warmup | GraalPy loads on a worker thread after join (~60 ticks by default) |
| Hot reload | `/viccolor reload_effects` recompiles **changed** scripts only |
| Static compile | Large refresh effects (e.g. `bench12k`) can compile to GPU refresh path |

See [../../docs/development/effects-README.md](../../docs/development/effects-README.md) for the full Python API.

### Config (`config/viccolor_script.properties`)

| Key | Default | Meaning |
|-----|---------|---------|
| `warmup_delay_ticks` | `60` | Delay before background warmup (20 ticks = 1 s) |
| `warmup_on_join` | `true` | Auto-warm on world join |
| `preload_effects_on_ready` | `true` | Precompile all effects after warmup |
| `enable_graal_engine_cache` | `false` | Disk cache (not supported on CE builds — keep `false`) |
| `max_pending_spawns` | `64` | Max queued `effect` commands while warming up |
| `script_sim_hz` | `20` | Python sim frequency (Hz) |

Press **F3+T** to reload this file.

## Other config files

| Path | Purpose |
|------|---------|
| `config/viccolor_gpu.properties` | GPU compute, LOD, quality preset, zero readback, perf logging |
| `config/viccolor_cpu.properties` | CPU parallel tick threshold |
| `config/viccolor_script.properties` | Python engine warmup / sim Hz |
| `config/viccolor/effects/` | Python effect scripts |
| `config/viccolor/pointclouds/` | Point clouds |
| `config/viccolor/models/` | OBJ models |
| `config/viccolor/images/` | Images for `image` mode |
| `config/viccolor/fonts/` | TTF/OTF for `text` |
| `config/viccolor/presets/custom/` | Custom `.pvic` presets |

### `quality_preset` (GPU)

| Preset | D₁ draw (m) | D₂ sim (m) | VRAM (MB) |
|--------|-------------|------------|-----------|
| `low` | LOD off | LOD off | 128 |
| `balanced` | 96 | 160 | 256 |
| `high` | 128 | 192 | 384 |
| `ultra` | 160 | 256 | 512 |

Individual `enable_*` keys in the same file override preset defaults.

## Troubleshooting

| Issue | Fix |
|-------|-----|
| No particles after `effect` | Check `logs/latest.log` for `VicColor Script Engine failed to warm up` |
| `engine.Cache` warning | Set `enable_graal_engine_cache=false` (harmless with auto-fallback) |
| `NoClassDefFoundError` (BouncyCastle) | Use the full ~100 MB mod JAR, not a stripped build |
| GPU path check | `/viccolor gpu_audit` — expect `drawSync=0`, `zeroReadback: OK` on Sodium |
| Edits not applied | Run `/viccolor reload_effects` |

## License

[2.0.0 stays MIT](../../docs/licensing/MIT.txt). From 2.1.0 the VicColor program uses GPL-3.0-only with a [Minecraft linking exception](../../docs/licensing/Minecraft-linking-exception.txt). [Examples, built-ins, branding and independent works](../../docs/licensing/NOTICE.md) have separate terms.
