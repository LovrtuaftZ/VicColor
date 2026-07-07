# Local workspace (not in open-source repo)

Private / local-only files are consolidated in:

```
../粒子模组-local/
```

## What moved out of the public repository

| Was in `粒子模组/` | Now in `粒子模组-local/` |
|--------------------|--------------------------|
| `archive/` | `archive/` |
| `third_party/` | `third_party/` |
| `assets/presets`, screenshots | `assets/` |
| `docs/reference/` | `docs/reference/` |
| `docs/tools/` | `docs/tools/` |
| `tools/converters/cv-particle-converter/` | `tools/cv-particle-converter/` |
| `examples/commands/` | `examples/commands/` |
| `.vscode/`, `viccolor.code-workspace` | `workspace/` |
| `org.gradle.java.home` in gradle.properties | `gradle/local-overrides.properties` |
| GPT internal roadmap | `docs/roadmap-internal/` |

## IDE setup

Open:

```
../粒子模组-local/workspace/viccolor.code-workspace
```

This workspace includes both the open-source repo and the local folder.

## Publishing checklist

Before `git push` to a public remote, confirm:

- [ ] No `../粒子模组-local/` content inside the repo
- [ ] No `org.gradle.java.home` with personal paths in committed `gradle.properties`
- [ ] No `build/`, `.gradle/`, crash logs, or decompiled JARs
- [ ] No third-party vendored trees (Nebula, ColorBlock decompile, etc.)
