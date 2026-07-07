# Repository Overview

VicColor monorepo supporting multiple Minecraft versions and mod loaders with minimal duplicated code.

## Module relationships

```mermaid
flowchart TB
    subgraph loaders [Loader modules]
        F26[fabric/mc-26.1.2]
        F20[fabric/mc-1.20.1]
        F21[fabric/mc-1.21.10]
        FG[forge/mc-1.20.1]
        NF[neoforge]
    end
    C[common]
    C --> F26
    C --> F20
    C --> F21
    C --> FG
    C --> NF
```

## Dependency direction

Loader modules depend on `common` (when extracted). Loader modules must not depend on each other.

## Version support strategy

| Branch (planned) | Module | Status |
|------------------|--------|--------|
| `mc26-lts` | `fabric/mc-26.1.2` | Active development |
| `mc1.20-lts` | `fabric/mc-1.20.1` | Maintenance |
| `mc1.21-lts` | `fabric/mc-1.21.10` | Reserved placeholder |
| — | `forge/mc-1.20.1` | Legacy / low priority |

## Build process

## Build model

| Module | Gradle entry | Wrapper |
|--------|--------------|---------|
| `fabric/mc-26.1.2` | Repository root `./gradlew :fabric:mc-26.1.2:build` | Gradle 9.x |
| `fabric/mc-1.20.1` | `fabric/mc-1.20.1/gradlew build` | Gradle 8.6 (standalone) |
| `forge/mc-1.20.1` | `forge/mc-1.20.1/gradlew build` | Standalone |

Mixed Gradle/Loom versions prevent a single root build for all MC lines.

## Future expansion

- Extract loader-independent logic into `common/`
- Add `neoforge/` when needed
- Domain modules (`particle/`, `timeline/`, `editor/`, etc.) documented as reserved locations in governance rules

See also:

- [长期维护仓库架构标准.md](长期维护仓库架构标准.md)
- [仓库治理规则.md](仓库治理规则.md)
