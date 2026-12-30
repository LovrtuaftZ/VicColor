# Examples

Public sample content for VicColor.

| Directory | Contents |
|-----------|----------|
| [`projects/local/`](projects/local/) | Eleven editable projects for Fabric 26.1.2, including the solar dial and heart saved in the 2.0.0 tutorials |
| `python-effects/` | Python effect scripts (when present) |

Copy the desired `.vfx.json` file into `config/viccolor/projects/local/` in the instance directory. Preserve any existing work with the same ID. Enter `/vicpreview local:astrolabe` to open the seven-layer astrolabe. The blue burst starts at ticks 34 and 90. A gold afterglow joins it at tick 105. The [studio guide](../docs/development/viccolor-stage3.md) covers editing, timing and server playback.

| Project | Format | What to explore |
| --- | --- | --- |
| [dial](projects/local/dial.vfx.json) | v4 | Solar Dial with a crystal finish and breathing keyframes, saved directly in the 2.0.0 editor |
| [rose](projects/local/rose.vfx.json) | v3 | Try the crystal material and the breathing scale keys from the [2.0 tutorial](../docs/development/viccolor-2.md) |
| [star_blue](projects/local/star_blue.vfx.json) | v1 | Reach a radius of four blocks in one second and fade out in six ticks |
| [keyfire](projects/local/keyfire.vfx.json) | v2 | Drag opacity and tint keys, then stretch the clip |
| [trio](projects/local/trio.vfx.json) | v2 | Play two bursts and a ring in sequence with matching scale curves |
| [astrolabe](projects/local/astrolabe.vfx.json) | v2 | Synchronize two rings, orbiting strands and repeated bursts |
| [combined](projects/local/combined.vfx.json) | v2 | Inspect the position keys and a second project inserted into the timeline |
| [morpho_lite](projects/local/morpho_lite.vfx.json) | v2 | Compare the three half-sampled wing surfaces with `studio:morpho` at tick 62 |
| [polaris_lite](projects/local/polaris_lite.vfx.json) | v2 | Compare the two auroras and the reflected light with `studio:polaris` at tick 105 |
| [polar_gate](projects/local/polar_gate.vfx.json) | v1 | Change a three-layer aperture |
| [eclipse](projects/local/eclipse.vfx.json) | v1 | Study an eleven-layer, 144-tick performance |

This 2.0.0 build supports v1 through v4. Previous same-version test builds do not support v4. Version 1.7 reads v1 and v2. Version 1.6 reads v1. Run `/vicpreview` to explore the 46 built-in projects without installing any examples.

Each loader module ships its built-in game presets under `src/main/resources/data/viccolor/presets/builtin/`.

## Reusing the tutorials

The finished tutorial projects in `projects/local/` are [MIT examples](../docs/licensing/MIT.txt), including the project's own material in these tutorial versions. Include the MIT notice when sharing copies or substantial portions. Starting with 2.1.0, the separate library of [built-in projects and arrangements](../docs/licensing/NOTICE.md) uses CC BY 4.0. You choose the terms for original material you create yourself.
