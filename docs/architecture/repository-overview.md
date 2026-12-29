# VicColor-星芒工程与版本

[项目首页](../../README.md) · [更新记录](../../CHANGELOG.md) · [参与开发](../../CONTRIBUTING.md)

## 先选游戏版本，再选加载器

同一个 `main` 分支保存各条版本线。每个模块独立声明 `mod_version`。下表是源码状态，已发布文件以 [Releases](https://github.com/LovrtuaftZ/VicColor/releases) 为准。

| Minecraft | 加载器 | 模块与版本 | JDK / Gradle | 状态 |
| --- | --- | --- | --- | --- |
| 26.1.2 | Fabric | [fabric/mc-26.1.2](../../fabric/mc-26.1.2) · 2.0.0 | 25 / 9.4.0 | 主开发版，含星芒编辑器与巨构演出 |
| 26.1.2 | Forge | 预留路径 `forge/mc-26.1.2` | 待适配 | 尚无模块或安装包 |
| 1.20.1 | Fabric | [fabric/mc-1.20.1](../../fabric/mc-1.20.1) · 1.4.8 | 17 / 8.6 | 独立维护，命令与资源见本模块文档 |
| 1.20.1 | Forge | [forge/mc-1.20.1](../../forge/mc-1.20.1) · 1.2.2 | 17 / 8.1.1 | 独立维护，使用内嵌 exp4j 的 `-all.jar` |

## 构建入口

Windows 在仓库根目录执行下表的脚本。多个 JDK 并存时可分别设置 `VICCOLOR_JAVA_HOME` 和 `VICCOLOR_JAVA17_HOME`。在 macOS 和 Linux 上先切到表中的目录，用目标 JDK 运行对应命令。

| 目标 | Windows | 工作目录 | macOS / Linux |
| --- | --- | --- | --- |
| [26.1.2 Fabric](../development/build-fabric-mc-26.1.2.md) | `.\scripts\build-fabric-mc-26.1.2.bat` | 仓库根目录 | `sh ./gradlew :fabric:mc-26.1.2:build :common:test` |
| [1.20.1 Fabric](../development/build-fabric-mc-1.20.1.md) | `.\scripts\build-fabric-mc-1.20.1.bat` | `fabric/mc-1.20.1` | `sh ./gradlew build` |
| [1.20.1 Forge](../../forge/mc-1.20.1/编译与导出.md) | `.\scripts\build-forge-mc-1.20.1.bat` | `forge/mc-1.20.1` | `sh ./gradlew build` |

根构建只包含 `common` 和 `fabric:mc-26.1.2`。两个 1.20.1 工程分别有自己的 `settings.gradle` 和 Wrapper，IDE 中按独立 Gradle 工程导入。首次构建需要联网下载工具链依赖，Wrapper 会校验对应 Gradle 发行包的 SHA-256。

## 代码和素材放在哪里

- [common](../../common) 以 Java 17 为目标，保存工程模型、几何采样、动画和编解码。26.1.2 Fabric 在构建时将它打进模组。两个 1.20.1 工程目前各自实现运行逻辑。
- `fabric/mc-26.1.2/src/main` 放指令、网络协议、服务端播放以及可分发资源。客户端渲染、菜单与预览只放在 `src/client`。测试位于对应工程的 `src/test`。
- [examples/projects](../../examples/projects) 放可公开分享的示例。[使用文档](../development/viccolor-2.md)和[实机记录](../development/viccolor-2-validation.md)可随版本更新。自用工程、游戏实例、编译产物、崩溃报告和视频母版留在本地。
- `fabric/mc-1.21.10` 与 `neoforge` 是预留位置。引入新目标时先确定游戏 API、加载器和工具链，再建立可独立验证的模块。

## 如何记录一个可回退的版本

1. 改动前记录基线提交，单独备份尚未提交的源码、已验收 JAR 及校验值。开发时将共用改动与特定加载器的改动分开检查。
2. 调整版本时只改目标模块 `gradle.properties` 的 `mod_version`，同步首页、模块说明和更新记录。保持同一未发布版本号的候选包用提交号和 SHA-256 区分。
3. 从干净检出目录构建。核对文件名、包内元数据、游戏版本及依赖，再做对应客户端和服务端测试。根构建通过只覆盖上表第一项。
4. 发布时建议用 `mc-<游戏版本>-<加载器>-v<模组版本>` 标识已验证提交，例如 `mc-26.1.2-fabric-v2.0.0`。已发布的标签和二进制保留原样，后续修复另开补丁版本。

[长期架构规划](长期维护仓库架构标准.md) · [仓库治理规则](仓库治理规则.md)
