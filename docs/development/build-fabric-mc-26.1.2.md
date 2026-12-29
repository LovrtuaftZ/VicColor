# 构建与安装 VicColor 2.0.0

本文用于 Minecraft Java 26.1.2 的 Fabric 模块。其他目标请看[版本与构建入口](../architecture/repository-overview.md)。

## 直接安装

1. 在对应实例安装 Java 25、Fabric Loader 和同游戏版本的 Fabric API。加载器最低版本为 0.19.0。本次构建使用 Loader 0.19.3、Fabric API 0.151.0+26.1.2，实机另测了 Fabric API 0.153.0+26.1.2。
2. 退出游戏或关闭服务端，备份 `config/viccolor`。将旧版 VicColor JAR 移出 `mods`，保留自己的工程和预设。
3. 只将 `VicColor-26.1.2-fabric-2.0.0.jar` 放入该实例的 `mods`。`-sources.jar` 是源码。无需额外安装共享核心、Python、Sodium、Iris 或光影包。
4. 进入世界，输入 `/vicpreview studio:twin_koi`。双锦游可见时，试试「打开」和「另存」。[从一件作品开始](viccolor-2.md)

在独立服共享播放时，服务端和客户端都安装匹配版本。只有客户端的预览场景留在本地。服务器需要先拿到你要播放的自定义工程。访客客户端接收可支持的播放数据。

## 从源码构建

需要 JDK 25。第一次构建需联网获取 Gradle、Minecraft、Fabric 和 Maven 依赖。根目录的 Wrapper 使用 Gradle 9.4.0。共享核心由同一个 JDK 按 Java 17 目标编译，无需再安装第二个 JDK。请从含 `settings.gradle` 的仓库根目录运行。

### Windows PowerShell

```powershell
.\gradlew.bat --version
.\scripts\build-fabric-mc-26.1.2.bat
```

快捷脚本优先使用 `VICCOLOR_JAVA_HOME`。如果本机已有相邻的 `../粒子模组-local/gradle/local-overrides.properties`，其中有效的 `org.gradle.java.home` 也可以指定该项目的 JDK。其他情况下使用 `JAVA_HOME` 或系统路径中的 Java。这些选择只对脚本进程生效。完成后只显示当前版本的安装文件。已在当前终端选择 JDK 25 时也可以直接运行以下命令。

```powershell
.\gradlew.bat :fabric:mc-26.1.2:build :common:test
```

### Linux 和 macOS

```sh
sh ./gradlew --version
sh ./gradlew :fabric:mc-26.1.2:build :common:test
```

构建会运行核心与 Fabric 的测试并打包共享代码。成品在 `fabric/mc-26.1.2/build/libs/`。版本由 [模块配置](../../fabric/mc-26.1.2/gradle.properties) 的 `mod_version` 决定。构建目录可能有多次构建留下的旧包，请核对文件名。

## 排查问题

- **Java 版本不符**　用 Wrapper 的 `--version` 查看实际运行 JDK。检查 `JAVA_HOME` 和本机 Gradle 用户配置。Java 21 无法编译此模块。
- **依赖下载失败**　首次构建先检查网络和代理。只有缓存完整时才能追加 `--offline`。
- **签名或混入错误**　先检查是否误装了多份 VicColor、源码包或不匹配的加载器。开发者可再执行 `:fabric:mc-26.1.2:clean :fabric:mc-26.1.2:build`。打包逻辑在 [build.gradle](../../fabric/mc-26.1.2/build.gradle)。
- **模组加载了但别人看不到**　`/vicpreview` 是私有创作视口。要在世界中共享，请确认权限、服务端工程文件、播放摘要和客户端版本。参阅[版本与形状](viccolor-2.md#版本与形状)。
- **能播放旧特效，看不到星系或合演**　请确认两端安装的是同一份带 v4 通道的构建。用 `/vicpreview show` 打开本机试演，详情见[巨构演出手册](viccolor-shows.md)。
- **需要性能记录**　按[帧耗时诊断](viccolor-stage3.md)区分首次加载、场景播放和编辑操作。常规测试不执行硬件基准。单独的 Gradle 任务为 `:fabric:mc-26.1.2:particleBenchmark`。
