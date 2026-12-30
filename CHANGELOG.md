# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## 2.0.0 · Licensing revision · 2026-12-31

- The mod now uses [GPL-3.0-only](LICENSE) with the [Minecraft linking exception](docs/licensing/Minecraft-linking-exception.txt). Existing MIT grants for earlier copies are preserved.
- [Separate terms](docs/licensing/NOTICE.md) cover MIT examples, CC BY 4.0 built-in creative material, independent creations, and brand assets. Better Command Block remains a separate MIT project.
- The version and filenames are unchanged. Use the published checksums to identify this revision. Each mod JAR carries the licensing notice, permission and third-party notices.

## [2.0.0 · Fabric 26.1.2, Fabric and Forge 1.20.1](https://github.com/LovrtuaftZ/VicColor/releases/tag/v2.0.0)

- All three builds ask before loading new or edited external Python code. Save an allow or decline choice for that file revision, or use `/vcscript reset` to decide again. Unmodified bundled effects remain available.
- Reduced identifying details in preset, script and local asset diagnostics. Upgrading leaves edited example files intact.
- This release includes all three builds. The earlier Fabric 26.1.2 release remains available under its original tag. Replace older files with the build for your game version and loader, even if the filename matches.
- Press `\` to open Particle Studio. When installed alongside [Better Command Block 1.2.0](https://github.com/LovrtuaftZ/lovicsbettercommandblock), the same key opens Command Presets. Select **Particle Studio** in its toolbar. Escape returns to the same list and search.
- Use `/vicpreview` for direct access or `/vicpreview menu` for particle presets. Both mods work independently.
- Preserve export drafts across screen changes and check that commands fit a command block before saving a preset or creating an item.
- Share the 1.20.1 preset interface between Fabric and Forge. Use the same dark panels, selection highlights and navigation as the 26.1.2 editor.

## 2.0.0 for Minecraft 1.20.1 · Forge and Fabric

- Fabric and Forge share the editor, timeline, four stage plans, 46 project files, particle commands, sequence playback and embedded Python effects. See [installation and migration](docs/development/viccolor-1201.md).
- Support OpenGL 3.2 field rendering and safe per-instance attribute selection. Rebuild shows from the server timeline after reconnecting.
- Open the studio with `\`. Use `/vicpreview` for the editor or `/vicpreview menu` for particle presets.
- Detect overlong command exports and preserve custom scripts.
- Load dedicated servers without client-only mixins. Check custom argument registration before synchronizing command trees.
- Add the [offline gallery](site/README.md) with examples, three silent short films and installation instructions for all three supported builds.

## [2.0.0 for Fabric 26.1.2](https://github.com/LovrtuaftZ/VicColor/releases/tag/mc-26.1.2-fabric-v2.0.0) - 2026-12-29

### Added

- Browse [46 editable projects](docs/development/viccolor-2.md) on Fabric 26.1.2. The new collections cover small props, map signals, combat, nature, celebrations, sigils, deep space, structures and stage effects.
- Rehearse [four multi-project shows](docs/development/viccolor-shows.md) with `/vicpreview show`. Orbit, scrub, edit individual parts or copy a coordinated world command. Starting or seeking a group checks every cue before changing state.
- Arrange up to 256 copies of a layer, offset their start times, and draw engraved sigils, tesseracts, arches, spires, Möbius strips and skylines. The new `field` template uses instanced GPU rendering, with a separate point budget and a sampled fallback.
- Adjust the local point limit from the rehearsal screen. Choose world shading or direct stage drawing after the shader pack's composite. The latter keeps the main depth test. The same options are available through `/vicpreview budget` and `/vicpreview lighting`.
- Save the solar dial [tutorial project](examples/projects/local/dial.vfx.json). The frame inspector now reads field load, draw calls, culling and reuse from the optional local capture.
- Draw hearts, stars, crescents, chevrons and crosses with `weave`. Animate koi, jellyfish and folding fans with `silk`.
- Follow the [in-game tutorial](README.md) or try its [saved project](examples/projects/local/rose.vfx.json). The library includes English and Simplified Chinese descriptions.

### Changed

- v1 through v3 projects keep their original channels. Arrays, fields, sigils, new large-scale shapes and oriented stage playback require v4. Earlier 2.0.0 test builds lack this channel. Keep a backup of your original project when editing for an older viewer.
- The editor fits its camera to the project, preserves bead size when changing looks and explains how much space a project needs when it cannot be inserted. Commands copied from the studio estimate placement from the composition so floor markers, fountains and tall effects stay in view.
- The renderer shares identical samples, culls off-screen geometry, sorts translucent layers across instances, reuses common edges in dense strips and retains stationary draws within a fixed memory budget. Unsupported formats keep the standard game buffer path. See the [real-client measurements](docs/development/viccolor-2-validation.md).
- The Fabric build packages the new icon, the project's license and the included dependency notices. The Windows build helper reports the artifact for the current release.

### Fixed

- Saving and quitting a world with a live star field could abort the JVM with `No context is current`. Detaching the world or closing the client now releases GPU resources on the render thread, once per session. Reconnecting restores the server's active shows and presets.

## [1.7.0] - 2026-12-27

### Added

- Fabric 26.1.2 now has an in-game curve editor with 13 tracks, six interpolation modes, eight motion presets and direct manipulation of 3D translation keys.
- Arrange clips across layers, stretch keys, repeat, insert projects, select groups, stagger starts and copy animation between clips. Recover drafts, compare edits and search projects inside the studio.
- Create woven paths, animated surfaces and branching lightning with `weave`, `silk` and `bolt`. Combine four light materials, eight sprite masks, tinted halos and six editable looks.
- Explore four layered projects with `/vicpreview studio:morpho`, `studio:orchid`, `studio:tempest` or `studio:polaris`. Edit a supported play command from the preset library and write the result back to the command field.
- Run `/vicpreview profile 30` for an optional local frame-time report. See the [authoring and diagnostics guide](docs/development/viccolor-stage3.md).

### Changed

- Reuse sampled geometry on a stationary playhead and cache surface coefficients. Keep editable layer labels, locks and extension data in the project file.
- Compatible projects retain the v1 playback format. Projects requiring v2 features use a separate clientbound channel. A 1.6.0 viewer can still watch v1 effects on a 1.7.0 server. Keep original files when moving back to the older player.

## [1.6.0] - 2026-12-27

### Added

- Fabric 26.1.2 has a Java 17 sampling library, five live effect templates and six built-in projects. Two additional editable examples live in [examples/projects/local](examples/projects/local/).
- `/vicpreview` opens a local studio with an orbit camera, world placement, timeline, layer controls, numeric inputs, sliders, RGBA editing, undo and project files.
- `/particlevic play` supports named parameters, optional placement, tags, completion and versioned project references. Instance controls are scoped to their creator and dimension.
- The new renderer draws procedural light sprites, curved spark trails, tracked entity ribbons and volumetric apertures. Ring, burst and fountain also support the end-rod material.

### Compatibility

- Existing instruction branches, presets, scripts and image sequences remain available. Store new projects under `config/viccolor/projects`. Use matching builds on the server and viewing clients. Other game versions are unchanged.
- See the [command reference and test notes](docs/development/viccolor-stage2.md) for limits, synchronization, migration and rollback.

## [1.4.7] - 2026-07-03 — P7 封板

### Added

- **P7 documentation:** LOD reference (`计划/P7-LOD参考.md`), effect author guide, architecture whitepaper, P7 test checklist.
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
