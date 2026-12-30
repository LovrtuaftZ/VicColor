# Third-party notices for VicColor 2.0.0

VicColor's own license does not replace any third-party terms. This inventory describes the baseline dependency versions for the three supported builds. Apply each notice to the components actually present. Upstream notice collections also mention packages that are not shipped.

## Bundled code

| Component | Terms and source |
| --- | --- |
| exp4j 0.4.8 | [Apache 2.0](third-party/Apache-2.0.txt) · [exp4j](https://github.com/fasseg/exp4j) |
| Bouncy Castle 1.78.1 · bcprov, bcpkix, bcutil (jdk18on) | [Bouncy Castle licence](third-party/BouncyCastle.txt) · [BC Java](https://github.com/bcgit/bc-java) |
| GraalVM SDK, Polyglot, Truffle, Regex and related components 24.1.2 | [UPL 1.0](third-party/GraalVM-UPL.txt) where so designated · [GraalVM sources](https://github.com/oracle/graal/tree/vm-24.1.2) |
| GraalPy language and resources 24.1.2 | [Component license](third-party/GraalPy.txt), [additional notices](third-party/GraalPy-Third-Party.txt) and [Python 3.11.7](third-party/Python.txt) · [GraalPy sources](https://github.com/oracle/graalpython/tree/vm-24.1.2) |
| GraalVM shadowed ICU4J, JSON and XZ 24.1.2 | [Unicode and ICU](third-party/ICU.txt), [UPL](third-party/GraalVM-UPL.txt) and included component notices, including the [XZ notices](third-party/GraalPy-Third-Party.txt) |
| LLVM API 24.1.2, where present | [Sulong and LLVM notices](third-party/GraalVM-LLVM.txt) · [sources](https://github.com/oracle/graal/tree/vm-24.1.2/sulong) |
| GraalVM profiler-tool 24.1.2, where present | [GNU GPL version 2 with the Classpath exception](third-party/Profiler-GPL2-Classpath.txt) · [profiler source](https://github.com/oracle/graal/tree/vm-24.1.2/tools/src/com.oracle.truffle.tools.profiler) · [source JAR](https://repo.maven.apache.org/maven2/org/graalvm/tools/profiler-tool/24.1.2/profiler-tool-24.1.2-sources.jar) |

The [Truffle build definitions](https://github.com/oracle/graal/blob/vm-24.1.2/truffle/mx.truffle/suite.py) for this version identify JSON-java 20231013, XZ for Java 1.9 and ICU4J 74.1. The shadowed [JSON sources](https://repo.maven.apache.org/maven2/org/graalvm/shadowed/json/24.1.2/json-24.1.2-sources.jar) contain the upstream public-domain dedication. The JSON.org 20220320 listing in the general GraalVM inventory refers to an older release.

The 26.1.2 Fabric build expands dependency classes into the mod and combines service-provider lists. Per-library notices found in input archives are also retained under `META-INF/licenses/`. The 1.20.1 builds use nested JARs with their own metadata. On this baseline, Fabric 26.1.2 and Forge 1.20.1 include profiler-tool and LLVM API. Fabric 1.20.1 does not.

The Classpath exception permits linking independent modules under their own terms. It does not remove the source obligations for profiler-tool itself. When distributing a build containing it, provide the complete corresponding source for the exact library, including necessary build scripts and any changes, alongside the download. Upstream links above identify provenance. A link to this document or the library's source JAR alone is not a substitute for making complete source available.

## Separately supplied components

- [Minecraft: Java Edition](https://www.minecraft.net/eula), its assets and mappings remain subject to their own terms. Do not bundle the game or a modified game distribution.
- [Fabric Loader](https://github.com/FabricMC/fabric-loader), [Fabric API](https://github.com/FabricMC/fabric) and [Minecraft Forge](https://github.com/MinecraftForge/MinecraftForge) are supplied separately. The [Minecraft linking exception](Minecraft-linking-exception.txt) relates only to VicColor's own program license.
- The [Gradle wrapper](https://github.com/gradle/gradle) and build tooling retain their own notices and applicable terms, including [Apache 2.0](third-party/Apache-2.0.txt). Toolchains are not part of the VicColor grant.
- [Better Command Block](https://github.com/LovrtuaftZ/lovicsbettercommandblock) remains an optional, independently distributed mod under its [MIT license](https://github.com/LovrtuaftZ/lovicsbettercommandblock/blob/main/LICENSE).

## Text provenance

The files in `third-party/` reproduce notices from [exp4j](https://github.com/fasseg/exp4j/blob/master/LICENSE), [BC Java](https://github.com/bcgit/bc-java/blob/r1rv78/LICENSE.html), the [GraalVM 24.1.2 source tree](https://github.com/oracle/graal/tree/vm-24.1.2) (`truffle/LICENSE.md`, `sulong/LICENSE`, `tools/LICENSE`), [GraalPy 24.1.2](https://github.com/oracle/graalpython/tree/vm-24.1.2) (`LICENSE.txt` and `THIRD_PARTY_LICENSE.txt`), [CPython 3.11.7](https://github.com/python/cpython/blob/v3.11.7/LICENSE) and the `LICENSE` entry of `org.graalvm.shadowed:icu4j:24.1.2`. HTML formatting has been removed from the Bouncy Castle notice.
