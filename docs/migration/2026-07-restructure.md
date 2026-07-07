# Repository restructure (2026-07)

Summary of the migration from flat version folders to the long-term monorepo layout.

## Before → After

| Old path | New path |
|----------|----------|
| `VicColor-26.1.2 Fabric/` | `fabric/mc-26.1.2/` |
| `VicColor-1.20.1 Fabric/` | `fabric/mc-1.20.1/` |
| `VicColor-1.20.1 Forge/` | `forge/mc-1.20.1/` |
| `VicColor-1.20.1 Forge-GPU多线程尝试/` | `archive/versions/mc-1.20.1-forge-gpu-experiment/` |
| `总计划书/` | `docs/architecture/` |
| `VicColor-1.20.1 Fabric/计划/` | `docs/roadmap/` |
| `VicColor样例/` | `examples/` |
| `VicColor-pvic文件/` | `assets/presets/` (+ copy in `examples/pvic/`) |
| `VicColor粒子命令预览图片/` | `assets/screenshots/particle-commands/` |
| `CV粒子指令转换器/` | `tools/converters/cv-particle-converter/` |
| `Nebula-main/` | `third_party/nebula/` |
| `NewNoteBlock-main-26.1.2 Fabric/` | `third_party/newnoteblock/` |
| `colorBlock-1.16.5 fabric/` | `third_party/colorblock-1.16.5-fabric/` |
| Root `*.md` / `【*】*.txt` | `粒子模组-local/docs/reference/` or `docs/tools/` |

## Local workspace (2026-07 follow-up)

Non-open-source content moved to sibling folder `../粒子模组-local/`. See [local-workspace.md](local-workspace.md).

## Build command changes

| Old | New |
|-----|-----|
| `cd VicColor-26.1.2 Fabric && gradlew build` | `./gradlew :fabric:mc-26.1.2:build` (repo root) |
| `cd VicColor-1.20.1 Fabric && gradlew build` | `cd fabric/mc-1.20.1 && gradlew build` |
| Root `build.bat` | `scripts/build-fabric-mc-26.1.2.bat` |

> MC 1.20.1 and MC 26.1.2 use different Gradle/Loom versions and build independently.

## Not changed (by design)

- Java package names (`com.viccolor.viccolor`)
- Mod ID (`viccolor`)
- Gameplay / rendering behavior
- Minecraft runtime resources (still under each module's `src/main/resources/`)

## Next steps

1. Incrementally extract loader-independent code into `common/`
2. Populate `fabric/mc-1.21.10/` and add to `settings.gradle`
3. Add NeoForge module when needed
4. Initialize git at repository root with branch strategy (`mc1.20-lts`, `mc26-lts`)
