# Common module

The Java 17 library in `com.viccolor.viccolor.vfx` contains the portable runtime used by Fabric 26.1.2 and both 1.20.1 loaders. It has no Minecraft, loader, rendering or filesystem dependencies.

- `FxTemplate`, `FxParam` and `FxOptions` define the vocabulary, units, completion conditions and source ranges.
- `FxSpec`, `FxLayer`, `FxRepeat` and `FxProject` validate normalized parameters, timing and budgets. Keep the project playhead, the current repeat's local time and the age of an individual sample distinct.
- `FxChannel` owns the range, time domain and interpolation type of each track. `FxCurve` stores easing on the outgoing segment. `FxAnimation` evaluates layer-wide changes once per frame.
- `FxClock` and `FxPlan` drive local-space sampling. `FxGeometry`, `FxOutline`, `FxSilk`, `FxBoltNoise` and `RiftMesh` handle procedural effects. Entity trails depend on the position history in `TrailPath`.
- A mutable `FxFrame` belongs to one plan. Copy vertices before scheduling delayed work. Only the editor may hand storage from a retired plan to its replacement. Never share sample arrays between active layers.

Run `sh ./gradlew :common:test` from the repository root. The main build uses its normal JDK with `--release 17` for this module. All three builds package the classes into their distributable JARs. The 1.20.1 wrappers include this source set via [studio.gradle](../shared/mc-1.20.1/studio.gradle).

Minecraft entity resolution, Brigadier, file access, server synchronization, render passes and editor widgets live in `fabric/mc-26.1.2` and `shared/mc-1.20.1`. The two 1.20.1 loader modules register their own events and network handlers. See the [studio guide](../docs/development/viccolor-stage3.md) and the [command reference](../docs/development/viccolor-stage2.md).

## License scope

`common` is the portable runtime, including its public classes. The 2.0.0 release remains MIT. Starting with 2.1.0 these classes follow the [program terms](../docs/licensing/NOTICE.md), including the Minecraft linking permission where stated. A separately marked MIT API would have its own notice.
