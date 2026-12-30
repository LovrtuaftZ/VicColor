# VicColor · Licensing notice

**VicColor 2.0.0 · License revision of 2026-12-31.** The program in this source tree and the builds carrying this notice use GPL-3.0-only with the Minecraft linking permission described below. The version number is unchanged. To identify a copy, check its `LICENSE`, this notice and the release checksum.

Copies previously provided under [MIT](MIT.txt) keep that grant. The [earlier license](https://github.com/LovrtuaftZ/VicColor/blob/47113a2536430b189e4bd3502336e72dbd6e1cfc/LICENSE) and original copyright notice are preserved. Existing grants and third-party terms are unaffected.

## Program

The VicColor copyright holders license the program under the [GNU General Public License, version 3 only](GPL-3.0-only.txt), with the [VicColor Minecraft Linking Exception 1.0](Minecraft-linking-exception.txt) under section 7 for material carrying that permission. VicColor is supplied without warranty to the extent permitted by law.

This covers the VicColor implementation under `common/`, `shared/`, `fabric/` and `forge/`, including the runtime, editor, renderer, shaders, script-engine bindings, commands, integration code, tests and functional resources, except as expressly identified below. It also covers VicColor's own build and test scripts. A public Java class or a class in `common/` does not become a separate API by virtue of its visibility or location.

For source files carrying the notice, the permission is specified in `docs/licensing/Minecraft-linking-exception.txt` in the source tree and in the distributed mod. The loader metadata uses `LicenseRef-VicColor-GPL-3.0-only-Minecraft` for this exact combination. This is a project-defined reference. The actual texts govern. The Minecraft permission is separate from the Classpath exception attached to a third-party library.

If you convey a covered modification, mark your changes and dates and keep the required notices. When offering a downloadable mod binary, a practical way to comply with GPL section 6(d) is to provide, next to that binary, equally accessible, no-extra-charge access to its complete matching Corresponding Source. Include the relevant build files, scripts, interfaces and the terms of covered dependencies. A moving branch or an upstream link pointing to a different version is insufficient. No upstream contribution is required.

Mere aggregation of independent mods in a pack does not change their licenses. [Better Command Block](https://github.com/LovrtuaftZ/lovicsbettercommandblock) is a separately distributed, optional MIT project. Each independent component retains its own terms.

## Standalone examples and API

The following VicColor-authored materials are available under the [MIT License](MIT.txt). Preserve the copyright and permission notice with copies or substantial portions.

- The five bundled examples `beam.py`, `bench12k.py`, `circle.py`, `heart.py` and `spiral.py` in `data/viccolor/effects/`, in both source trees and in the mod.
- The tutorial project files in `examples/projects/local/`, including the VicColor-authored content in those specific examples. This permission also covers the tutorial variants derived from built-ins. It does not extend to the whole built-in library.
- Original code and command examples in VicColor tutorials, including the scripting guide.
- Standalone public API files explicitly marked MIT, if supplied. No separate Java API module is currently shipped.

The paths starting with `data/` or `assets/` refer both to JAR entries and to those same paths under the applicable `src/main/resources/` directories. Original documentation and standalone showcase site code retain their MIT terms, subject to the separate content and media terms below.

## Built-in creative material

Lovic offers the following original VicColor material under [Creative Commons Attribution 4.0 International](CC-BY-4.0.txt) to the extent protected and owned by the licensor.

- Built-in projects in `data/viccolor/projects/studio/` and command presets and their catalogue in `data/viccolor/presets/builtin/`.
- The creative arrangements of the built-in shows, including cue choices, timing and placement in `FxShow.java` and matching catalogue entries in `site/viccolor/catalog.js`. The Java implementation remains covered by the program license.
- The original demo sequence in `assets/viccolor/sequences/demo/` and original project and preset previews in `assets/viccolor/textures/gui/projects/` and `assets/viccolor/textures/gui/pvic_thumb/`. Separate game and third-party rights still apply.

When sharing this material or an adaptation, retain the supplied author credits, copyright and license notices, disclaimer notices and source links as required, link to [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/), and identify changes, including prior changes. Credit may be provided in a suitable credits screen, description or accompanying file. For a collection this notice can accompany the files along with any item-specific credits. Use the applicable version or commit link for the original if available.

> “Celestial” from VicColor by Lovic · https://github.com/LovrtuaftZ/VicColor · CC BY 4.0 · https://creativecommons.org/licenses/by/4.0/ · Adapted colors and cue timing.

## Your creations

Creating an original project, preset, script, world, performance, screenshot or video with VicColor does not by itself place it under the mod's license. You choose the terms for your own work. Where you copy or adapt protected material, its terms still apply. Simply running a show is different from distributing mod code. Nothing here licenses third-party music, textures, game content or other creators' contributions on their behalf.

## Artwork and identity

The project name, VC mark, wordmark, `assets/viccolor/icon.png`, promotional artwork, screenshots, video and audio in `docs/assets/`, `site/viccolor/media/` and `site/viccolor/works/` are separate from the software and sample grants above. All applicable rights are retained by their respective owners.

To the extent controlled by the project, you may reproduce and distribute the unaltered icon with the mod, including in a fork or pack, and display the name and icon in launchers, listings, reviews and documentation to identify VicColor accurately. You may copy the repository and its accompanying project materials intact for source distribution and project documentation. You may remove or replace separable branding. No trademark rights or endorsement are granted. Please distinguish unofficial builds clearly. These terms do not restrict rights under the GNU GPL, existing grants or applicable law.

## Other components

The [third-party notices](THIRD-PARTY.md) identify separately licensed components. The game and loaders are supplied independently. Users and redistributors remain responsible for the applicable [Minecraft EULA](https://www.minecraft.net/eula) and other third-party terms. For provenance and upstream source, see [the VicColor repository](https://github.com/LovrtuaftZ/VicColor).
