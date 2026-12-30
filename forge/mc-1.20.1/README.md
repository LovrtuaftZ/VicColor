# VicColor-星芒 2.0.0 · Forge 1.20.1

Press `\` to open the studio. With Better Command Block 1.2.0, choose **Particle Studio** in the Command Presets toolbar. The `/vicpreview` command opens the studio directly. Use `/vicpreview menu` for presets and `/vicpreview show celestial` to rehearse a full production. Both 1.20.1 builds include the same 46 projects, four shows, keyframes, materials, geometry, image sequences and Python runtime.

[Migration and test matrix](../../docs/development/viccolor-1201.md) · [Studio guide](../../docs/development/viccolor-2.md) · [Formula reference](README-cn.md)

## Requirements

- Java **17**
- Minecraft **1.20.1**
- Minecraft Forge **47.x**. Build and play tests use **47.4.2**.

## Build

**Source version 2.0.0** · [Build from the module directory](编译与导出.md) · [Supported builds](../../docs/architecture/repository-overview.md)

```bash
sh ./gradlew build
```

Install `build/libs/viccolor-2.0.0-all.jar`. This full Jar-in-Jar artifact includes GraalPy and exp4j. Its release filename is `VicColor-1.20.1-forge-2.0.0.jar`.

Open this directory as an independent Gradle project to use `runClient` and `runServer`. Keep the full checkout so the build can find common code and assets.

## First rehearsal

Enter `/vicpreview studio:solstice` in chat to edit a sigil locally. Change the radius, try a material, then save a copy as `local:dial`. Reopen it with `/vicpreview local:dial`. Use `/vicpreview show celestial` to inspect a six-instance performance without starting it for other players.

## World playback

Install matching builds on the client and server. Use a world with command permissions (level 2), face an open area and enter one command per line. The tag lets you control this performance separately.

```text
/particlevic show celestial tag=demo
/particlevic pause tag=demo
/particlevic seek tag=demo time=130t
/particlevic resume tag=demo
/particlevic stop tag=demo
```

For a smaller point budget use `/vicpreview budget 120000`. Restore it with `/vicpreview budget full`. This is a local display setting.

## Existing assets

Keep backups of `config/viccolor/custom`, `config/viccolor/projects` and `config/viccolor/effects`. Run `/particlevic preset reload` after adding a preset. Custom projects must also be present on the server for shared playback.

Try the bundled image sequence or [a Python effect](../../docs/development/effects-README.md) in a test world.

```text
/particlevic image sequence end_rod ~ ~1 ~14 - 1 - - - viccolor:demo 4 1
/particlevic effect heart minecraft:end_rod ~ ~1 ~7
```

See `/particlevic help` for formula, preset and asset commands. The [gallery](../../site/README.md) includes ready-to-copy examples.

## License

[2.0.0 stays MIT](../../docs/licensing/MIT.txt). From 2.1.0 the VicColor program uses GPL-3.0-only with a [Minecraft linking exception](../../docs/licensing/Minecraft-linking-exception.txt). [Examples, built-ins, branding and independent works](../../docs/licensing/NOTICE.md) have separate terms.

## Author

Configured in `gradle.properties` as `mod_authors`.
