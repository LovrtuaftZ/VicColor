# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [2.0.0] - Local validation for Fabric 1.20.1

- Add [the shared studio, renderer and stage plans](../../docs/development/viccolor-1201.md), 46 editable projects and four shows. Support legacy formulas, image sequences and Python effects.
- Add a studio shortcut and a direct preset-menu command. Allow 32,500-character preset commands and warn on overflow.
- Exercise login, world changes, resource reloads, server-side show recovery and render-thread cleanup.

## [1.4.7] - 2026-07-03 — P7 封板

### Added

- **P7 documentation:** LOD reference (`docs/roadmap/P7-LOD参考.md`), effect author guide, architecture whitepaper, P7 test checklist.
- **Motion preset v2:** `@motion:spiral_xy` in `VicMotionModelLibrary` (GPU literal single-particle orbit + drift).

### Changed

- User-facing README / README-cn synced for P0–P7 GPU pipeline, LOD, and diagnostics.

### Verified (benchmarks)

- bench12k `refresh-gpu` regression on Sodium (`cpuTick=0`, `drawSync=0`).
- LOD three-tier distance test (ACTIVE / SIM_ONLY / FROZEN at D₁/D₂).
- `spiral_xy` gpu_audit: ping-pong draw OK, `path=ssbo`.

---

## [1.4.6] - 2026-07-03 — P6 封板

### Added

- **SSBO draw path** for GPU sim singles on Sodium (`enable_gpu_draw_ssbo_sample`); target `drawSync=0`.
- **`VicGpuDirectBufferPool`:** pooled DirectBuffers for hot-path uploads; stats in `gpu_audit`.
- **`VicGpuSyncAudit`:** sim / refresh / cull `glMemoryBarrier` counts exposed in `/viccolor gpu_audit`.

### Changed

- **JAR naming (P6+):** `VicColor-{MC}-fabric-{mod_version}.jar` (e.g. `VicColor-1.20.1-fabric-1.4.6.jar`).

### Fixed

- Iris Legacy readback timing; indirect buffer flip; spawn flush; dual ping-pong dirty upload; >64 particle indirect draw.

---

## [1.4.5] - 2026-07-02 — P5 封板

### Added

- **Effect LOD:** `VicEffectLodGate` — D₁ stop draw, D₂ stop sim (`enable_effect_lod`, distances in `viccolor_gpu.properties`).
- **`quality_preset`:** `low` / `balanced` / `high` / `ultra` maps GPU flags, LOD distances, VRAM budget.
- **Refresh decimation:** distance-based stride thinning for refresh point clouds.
- **Script static compile:** large refresh effects (e.g. `bench12k`) compile to GPU refresh path, skip per-frame Python.
- **VRAM budget:** `vram_budget_mb` with evict; perf reports `vram=`.
- **Motion preset v1:** `@motion:orbit_y`, `@motion:linear_drift` GPU literal tokens.

---

## [1.4.4] - 2026-07-02 — P4 封板

### Added

- **Sim zero readback:** skip full SSBO download each tick when `enable_sim_zero_readback=true`.
- **Ping-pong SSBO:** compute read/write on separate buffers (`enable_sim_ping_pong`).
- **Refresh GPU transform:** compute shader transforms refresh templates (`path=refresh-gpu`).
- **GPU shrink on clear:** release SSBO / instance / triple-buffer peaks after `/particlevic clear`.
- **`/viccolor gpu_audit`:** readback violations, ping-pong binding audit, draw-sync count.

### Changed

- Sodium draw-sync semantics documented; `gpu_audit` status messages for zero-readback compliance.

---

## [1.4.3] - 2026-07-01 — P3 封板

### Added

- **GPU frustum cull** + **indirect draw** for instanced billboard path.
- **Attribute cull SSBO** input path; compact compute shader.
- Optional **Sodium frustum cull** (`enable_frustum_cull_sodium`).

---

## [1.4.2] - 2026-07-01 — P2 封板

### Added

- **Worker render pack:** background thread packs instances; render thread upload+draw only.
- **Triple-buffer + PMB** with fence (`VicGpuTripleBuffer`); Iris fallback to single buffer.
- **Async CPU tick** threshold in `viccolor_cpu.properties`.

---

## [1.4.1] - 2026-06-07 — P1 封板

### Added

- Stability DoD for Refresh + billboard routing under Sodium and Iris.
- Perf logging `route=` (post-world vs particle-engine).

### Notes

- Iris raw GL instancing / view-space billboard remain **opt-in experimental**, not in production default.

---

## [1.4.0] - 2026-06-29 — P0 封板

### Added

- **Refresh point-cloud renderer** (SoA, `lifetime=1`, dedicated 1×1 white quad path).
- **Dual render routing:** Refresh instanced vs Legacy billboard under Sodium/Iris.
- **Perf monitor** baseline (`VicColor perf:` with path / pack / upload / draw).
- Java bootstrap for known refresh effects (e.g. `sphere3`).

---

## [1.3.0] - Refresh 点云底层

### Added

- Refresh-specific rendering decoupled from vanilla particle billboards.
- `refresh-instanced` path on Sodium; Iris refresh-buffer fallback.

---

## [1.2.3] - Script Engine

### Added

- **Python effects** via GraalPy (`/particlevic effect`, `config/viccolor/effects/`).
- Background warmup, on-demand compile, `/viccolor reload_effects`.
- Built-in samples: `heart`, `spiral`, `circle`, `beam`.

---

## [1.0.8] - 2026-05-14

### Changed

- Server command root renamed from **`kineticparticle`** to **`particlevic`**.

## [1.0.7] - 2026-05-14

### Fixed

- **White flash at spawn** for tinted particles: apply command tint immediately after attach.

## [1.0.6] - 2026-05-14

### Changed

- **Client memory / allocations:** one compiled plan per spawn packet; reused formula variable maps.

## [1.0.5] - 2026-05-14

### Fixed

- **Tint stability** for `SimpleAnimatedParticle` types (e.g. end rod).

## [1.0.0] - 2026-05-14

### Added

- Initial **VicColor** Fabric 1.20.1 mod.
- Formula-driven particles with **exp4j**; `/particlevic` commands.
