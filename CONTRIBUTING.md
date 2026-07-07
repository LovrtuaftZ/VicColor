# Contributing to VicColor

Thank you for your interest in contributing.

## Repository structure

Read [docs/architecture/repository-overview.md](architecture/repository-overview.md) and [docs/architecture/仓库治理规则.md](architecture/仓库治理规则.md) before adding files.

## Development workflow

1. Pick the correct loader module (`fabric/mc-26.1.2` for new features, `fabric/mc-1.20.1` for LTS backports).
2. Build from repository root: `./gradlew :fabric:mc-26.1.2:build`
3. Do not commit build outputs, IDE files, or temporary logs.

## Branch strategy (planned)

```
main → development → feature/* → release/* → hotfix/*
```

Long-term maintenance branches: `mc1.20-lts`, `mc1.21-lts`, `mc26-lts`.

## Pull requests

Use the PR template in `.github/PULL_REQUEST_TEMPLATE.md`. Architecture-only refactors must not change gameplay behavior.
