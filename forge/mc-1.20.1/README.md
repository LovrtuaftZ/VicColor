# VicColor

Minecraft **Java Edition 1.20.1** mod for **Forge 47.x**. VicColor adds a small **“Kinetic”** subsystem: server-side command broadcasts a payload so clients spawn **vanilla simple particles** whose motion and tint are driven each tick by **exp4j** formulas (Mixin replaces `Particle#tick` when a driver is attached).

This project is **not** affiliated with any third-party “particle command extension” mod; the implementation is original (Mixin + exp4j + `SimpleChannel`).

## Requirements

- Java **17**
- Minecraft **1.20.1**
- Forge **47.2+** (build targets `47.4.2` in `gradle.properties`; any 47.x loader in range should work)

## Build

**Source version 1.2.2** · [Build from the module directory](编译与导出.md) · [Supported builds](../../docs/architecture/repository-overview.md)

```bash
sh ./gradlew build
```

Output: `build/libs/viccolor-<version>-all.jar` (Jar-in-Jar embeds **exp4j**; use this file in `mods`. The plain `viccolor-<version>.jar` without `-all` is the slim mod-only jar and is not enough for a standalone game install.)

IDE: open this directory as a **Gradle** project (or add it as a module in a multi-root workspace). Use Gradle tasks `runClient` / `runServer`.

## Usage

Install the jar on **both** client and server if you use the command on a dedicated server (the mod registers networking and a server command).

### Command

Permission level **2** (same idea as `/particle`):

```text
/particlevic spawn <particle> <pos> <vx> <vy> <vz> <count> <lifetime> <time_scale> <dx> <dy> <dz> <r> <g> <b> <a>
```

- **particle**: resource location, e.g. `minecraft:end_rod`
- **pos**: coordinates (supports `~` like vanilla)
- **vx, vy, vz**: initial velocity passed to `ParticleEngine#createParticle`
- **count**: 1–2048
- **lifetime**: particle lifetime in ticks
- **time_scale**: multiplied with the internal driver tick to form variable `t` in expressions
- **dx, dy, dz**: exp4j expressions for **per-tick world-space displacement** (vanilla physics are skipped while driven)
- **r, g, b, a**: optional tint expressions; use `-` to keep that channel from the particle’s **spawn** RGBA (captured when the particle is created). When any of these is set, VicColor re-applies tint after vanilla fades (e.g. `minecraft:end_rod` / `SimpleAnimatedParticle`) so the command color stays stable for the whole lifetime. **One spawn packet compiles exp4j once** and shares the plan across all particles in `count` (lower client allocation churn than duplicating per particle). Tint is also **applied once on attach** so the first draw is not a one-frame vanilla white at the origin when looping spawns.

Each formula argument is one **space-delimited token** (so `sin(t)*0.04` works without quotes). Use **double quotes** if you need spaces inside one expression, e.g. `"sin(t) * 0.04"`.

Formula variables: `t`, `age`, `lx`, `ly`, `lz` (offset from spawn origin), `pi`, `e`.

Example (horizontal wobble on end rod, mild upward drift; leave color unchanged):

```text
/particlevic spawn minecraft:end_rod ~ ~1 ~ 0 0.02 0 24 160 0.1 sin(t)*0.03 0 cos(t)*0.03 - - - -
```

### Limitations

- Only **`SimpleParticleType`** particles are accepted (no custom `ParticleOptions` payload in this version).
- Tint “stability” after vanilla fades is implemented for particles using **`SimpleAnimatedParticle`** (includes **end rod**). Other particle types may still mutate color in their own `tick` after VicColor runs.
- No image sequencing, particle groups, or file-based paths (by design; can be added later).

### Memory / JVM notes

- VicColor reuses a **single variable map per driven particle** each tick (no `new HashMap` per tick) and **shares one compiled `KineticPlan` per spawn packet** across `count`.
- If **heap usage stays high after leaving a world**, that is often **G1GC / ZGC not uncommitting RAM to the OS** while live-set is already small—use a profiler’s “heap used” vs “committed” to tell. Fully releasing memory usually only happens when the **JVM process** exits (closing the game). Avoid `-Xmx` far above what you need for the pack so the JVM does not reserve an oversized heap.

## License

See `gradle.properties` (`mod_license`, default MIT in this template).

## Author

Configured in `gradle.properties` as `mod_authors`.
