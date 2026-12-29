# 构建 VicColor 2.0.0 · Fabric 1.20.1

[版本与加载器](../architecture/repository-overview.md) · [本版使用说明](../../fabric/mc-1.20.1/README-cn.md) · [Forge 1.20.1](../../forge/mc-1.20.1/编译与导出.md)

使用 JDK 17 和 `fabric/mc-1.20.1` 自带的 Gradle 8.6 Wrapper。构建目标为 Fabric Loader 0.15.11、Fabric API 0.92.2+1.20.1。首次构建需联网。

请保留完整仓库。构建会从 `common`、`shared/mc-1.20.1`、`examples/projects/local` 和 `fabric/mc-26.1.2/src/main/resources` 读取共用代码、跟练工程与内置美术资源。每个加载器依旧使用自己的 Wrapper。

## 从仓库根目录开始

Windows PowerShell 中运行以下脚本。需要指定 JDK 时先将 `VICCOLOR_JAVA17_HOME` 设为本机的 JDK 17 安装目录。脚本会原样转交 Gradle 参数和失败退出码。

```powershell
.\scripts\build-fabric-mc-1.20.1.bat
```

在 macOS 或 Linux 中使用以下命令。

```sh
cd fabric/mc-1.20.1
sh ./gradlew build
```

进入模块目录后，也可以用 `gradlew.bat clean build` 或 `sh ./gradlew clean build` 全量构建，用 `runClient` 启动开发客户端。根工程的 Gradle 9 不包含此模块。

## 安装与版本

- 安装包位于 `fabric/mc-1.20.1/build/libs/VicColor-1.20.1-fabric-2.0.0.jar`。文件名读取本模块 [gradle.properties](../../fabric/mc-1.20.1/gradle.properties) 的 `mod_version`。
- 先备份实例配置。使用 Minecraft 1.20.1、Fabric Loader 和匹配的 Fabric API，将安装包放进实例的 `mods`，同一实例只保留一份 VicColor。源码包 `-sources.jar` 供阅读代码使用。
- 更新版本时修改本模块的 `mod_version` 并重新构建。下载 Gradle 失败时先核对模块的 `gradle/wrapper/gradle-wrapper.properties` 和网络连接，保留发行包校验。

实机整合包使用 Java 21、Loader 0.18.4 与 Fabric API 0.92.7+1.20.1。模组仍编译为 Java 17 字节码。
