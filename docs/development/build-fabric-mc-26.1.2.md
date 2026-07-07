# VicColor（Fabric 26.1.2）：编译与导出 JAR

模块路径：`fabric/mc-26.1.2/`  
版本：**1.5.0**，目标 Minecraft **26.1.2**。  
1.20.1 版说明见 [build-fabric-mc-1.20.1.md](build-fabric-mc-1.20.1.md)。

## 环境要求

| 项目 | 要求 |
|------|------|
| **JDK** | **25**（与 `fabric/mc-26.1.2/build.gradle` 一致） |
| **Minecraft** | **26.1.2** |
| **模组加载器** | **Fabric Loader** ≥ 0.19（见 `fabric/mc-26.1.2/gradle.properties`） |
| **依赖模组** | **Fabric API**（见 `gradle.properties` 的 `fabric_version`） |
| **网络** | 首次构建需下载 Minecraft、Fabric、Gradle 与 Maven 依赖 |

> **注意：** `gradlew.bat` 位于**仓库根目录**（`粒子模组/`），不在 `fabric/mc-26.1.2/build/libs/` 里。

---

## 最快方式：一键编译（推荐）

双击：

```text
scripts/build-fabric-mc-26.1.2.bat
```

或在 PowerShell 中：

```text
& ".\scripts\build-fabric-mc-26.1.2.bat"
```

---

## 从仓库根目录编译

**1. 进入仓库根目录**

PowerShell：

```text
# 从仓库根目录执行
```

**2. 编译 MC 26.1.2 Fabric 模块**

```text
# 将 JAVA_HOME 设置为本机 JDK 25 目录
.\gradlew.bat :fabric:mc-26.1.2:build
```

**3.（可选）清理后再全量编译**

```text
.\gradlew.bat :fabric:mc-26.1.2:clean :fabric:mc-26.1.2:build
```

**4.（可选）启动带模组的客户端**

```text
.\gradlew.bat :fabric:mc-26.1.2:runClient
```

---

## 导出结果在哪里

```text
fabric/mc-26.1.2/build/libs/VicColor-26.1.2-fabric-1.5.0.jar
```

| 文件名 | 用途 |
|--------|------|
| **`VicColor-<MC>-fabric-<mod_version>.jar`** | **安装用这个** |
| `*-sources.jar` | 源码包，**不要**放进 `mods` |

---

## 修改版本号

1. 编辑 `fabric/mc-26.1.2/gradle.properties` 中的 `mod_version`。
2. 重新执行 `scripts/build-fabric-mc-26.1.2.bat` 或根目录 `gradlew :fabric:mc-26.1.2:build`。
3. 在 `fabric/mc-26.1.2/build/libs/` 查看新 JAR。

---

## 常见问题

**提示 JAVA_HOME 无效 / Loom 要求 Java 21+**

- 需要 **JDK 25**（至少 21）。修改 `fabric/mc-26.1.2/gradle.properties` 中的 `org.gradle.java.home` 或设置 `JAVA_HOME`。

**Mixin 报错 `Invalid signature file digest`**

- 用最新源码重新 **`clean build`**，确保 `jar` 任务已排除 BouncyCastle 签名文件。

**游戏里找不到模组**

- 确认 Fabric **26.1.2** 实例，已安装 **Fabric API**，且 `mods` 中为 `VicColor-26.1.2-fabric-*.jar`（非 `-sources.jar`）。
