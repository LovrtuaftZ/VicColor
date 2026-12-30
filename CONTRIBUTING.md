# Contributing to VicColor

## Pick a target

Use the [module and toolchain table](docs/architecture/repository-overview.md) to choose a game version and loader. Each target has its own directory in this repository. Open a branch for the change and state the affected modules in the pull request.

- **Fabric 26.1.2** uses JDK 25 at the repository root. Run `sh ./gradlew :fabric:mc-26.1.2:build :common:test` or `scripts\build-fabric-mc-26.1.2.bat`. Keep game APIs in the loader module and maintain Java 17 compatibility in `common`.
- **Fabric 1.20.1** and **Forge 1.20.1** have separate JDK 17 builds. From the affected module run `sh ./gradlew build`, or run its helper from `scripts` on Windows. Verify both targets after changing `shared/mc-1.20.1`, `common` or the shared 26.1.2 assets. Keep the complete checkout available to both wrappers.
- **Forge 26.1.2** is a planned port. Confirm the toolchain and the module's tests before listing a distributable build.

## Prepare the change

- Each module has its own `mod_version` in `gradle.properties`. For a release, update just that target's version, documentation and changelog. Identify candidate builds by commit and JAR checksum.
- Keep game profiles, personal projects, credentials, captures, build outputs and logs out of Git. Public examples belong in `examples/projects/local/`. See the [repository guidelines](docs/architecture/仓库治理规则.md).
- For a new 2.0 project, update the resource, `FxLibrary.CATALOG`, thumbnail, both language files and [catalogue](docs/development/viccolor-2.md). Update [the site catalogue](site/viccolor/catalog.js) and compare in-game preview with shared playback. Run `python tools/check_viccolor.py` with Python 3.11+ to check the gallery. Pass the 1.20.1 mod JARs as additional arguments to check packaged resources.
- For changes to rendering or client lifecycle, test a world change, save and quit, rejoin and close the window with an active effect. Include loader and GPU details along with observed results. Redact personal data from any logs.

Use the [pull request template](.github/PULL_REQUEST_TEMPLATE.md). Include the exact commands or manual steps used for verification.

## Privacy before publishing

Run `python tools/check_privacy.py` at the repository root to scan staged files. Review the commit email, images, video and release archives separately. Keep game profiles, worlds, launcher reports and unredacted logs out of Git. Use synthetic test data and crop identifying details from screenshots.

## Contributing under the right terms

The 2.0.0 line retains its MIT grant. For 2.1.0 and later, check [the licensing map](docs/licensing/NOTICE.md) before contributing. Identify the source, copyright holders, license and modifications of any reused material. Only submit material you have the right to contribute on the applicable terms.

- For new implementation code intended for use with Minecraft, indicate that you grant GPL-3.0-only and the [section 7 permission](docs/licensing/Minecraft-linking-exception.txt) for your contribution. Keep the notice pointing to the exception in covered source files. Leave GLSL `#version` first.
- Mark a standalone MIT API explicitly. Public members in `common` or the script engine are part of the implementation. Keep sample scripts and tutorial examples separate from built-in creative material.
- Preserve applicable MIT notices, CC BY 4.0 credits and third-party notices. State any exceptions in the PR so maintainers can review the rights before merging. Do not assume a contributor can extend the Minecraft permission to someone else's code.

The first 2.1.0 transition affects the shared code across all three targets. Follow [the release checklist](docs/licensing/RELEASE.md). Run `python tools/check_licenses.py` and pass the final JARs to the same command before distribution.
