# VicColor

Minecraft particle mod monorepo — formula-driven `/particlevic` commands, Python script effects, and a GPU instanced rendering pipeline.

## Repository layout

| Path | Purpose |
|------|---------|
| `common/` | Loader-independent code (extraction in progress) |
| `fabric/mc-26.1.2/` | **Primary dev target** — Minecraft 26.1.2 Fabric |
| `fabric/mc-1.20.1/` | LTS — Minecraft 1.20.1 Fabric |
| `fabric/mc-1.21.10/` | Reserved — Minecraft 1.21.10 Fabric |
| `forge/mc-1.20.1/` | Legacy Forge port |
| `neoforge/` | Reserved for future NeoForge support |
| `docs/` | Architecture, development, public roadmap |
| `examples/` | Sample Python effects (public) |
| `scripts/` | Build helper scripts |

**Local-only content** (backups, third-party refs, personal presets, IDE config) lives in the sibling folder **`../粒子模组-local/`** — not uploaded to the public repository. See [docs/migration/local-workspace.md](docs/migration/local-workspace.md).

Placeholder pointers in-repo: `archive/README.md`, `third_party/README.md`, `assets/README.md`, `tools/README.md`.

See [docs/architecture/repository-overview.md](docs/architecture/repository-overview.md) for module relationships and branch strategy.

## Quick build

**MC 26.1.2 (primary)** — from repository root:

```bash
./gradlew :fabric:mc-26.1.2:build
```

**MC 1.20.1 (LTS)** — standalone module (Gradle 8.6):

```bash
cd fabric/mc-1.20.1 && ./gradlew build
```

Windows shortcuts: `scripts/build-fabric-mc-26.1.2.bat` · `scripts/build-fabric-mc-1.20.1.bat`

Build guides:

- [MC 26.1.2 Fabric](docs/development/build-fabric-mc-26.1.2.md)
- [MC 1.20.1 Fabric](docs/development/build-fabric-mc-1.20.1.md)

## Documentation

- [中文用户指南 (1.20.1)](fabric/mc-1.20.1/README-cn.md)
- [Python effects API](docs/development/effects-README.md)
- [Architecture whitepaper (P7)](docs/roadmap/P7-架构白皮书.md)
- [Repository governance rules](docs/architecture/仓库治理规则.md)

## License

MIT — see [LICENSE](LICENSE).
