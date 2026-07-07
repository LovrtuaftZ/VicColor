# VicColor（Fabric 1.20.1）：编译与导出 JAR

模块路径：`fabric/mc-1.20.1/`  
Forge 实验版见 `../粒子模组-local/archive/versions/mc-1.20.1-forge-gpu-experiment/`；Forge 正式版见 `forge/mc-1.20.1/`。

## 环境要求

| 项目 | 要求 |
|------|------|
| **JDK** | **17** |
| **Minecraft** | **1.20.1** |
| **模组加载器** | **Fabric Loader** ≥ 0.15 |
| **依赖模组** | **Fabric API** |

> `gradlew.bat` 位于**仓库根目录**（`粒子模组/`），不在 `fabric/mc-1.20.1/build/libs/` 里。

---

## 最快方式：一键编译

双击：

```text
scripts/build-fabric-mc-1.20.1.bat
```

---

## 从仓库根目录编译

**1. 进入仓库根目录**

PowerShell：

```text
# 从仓库根目录执行
```

**2. 编译 MC 1.20.1 Fabric 模块**（使用模块内 Gradle 8.6，与根目录 Gradle 9.x 分离）

```text
cd fabric\mc-1.20.1
.\gradlew.bat build
```

或双击 `scripts/build-fabric-mc-1.20.1.bat`。

**3.（可选）清理后再全量编译**

```text
.\gradlew.bat :fabric:mc-1.20.1:clean :fabric:mc-1.20.1:build
```

**4.（可选）启动带模组的客户端**

```text
.\gradlew.bat :fabric:mc-1.20.1:runClient
```

---

## 导出结果在哪里

```text
fabric/mc-1.20.1/build/libs/VicColor-1.20.1-fabric-<mod_version>.jar
```

示例：`VicColor-1.20.1-fabric-1.4.8.jar`（版本见 `fabric/mc-1.20.1/gradle.properties`）。

| 文件名 | 用途 |
|--------|------|
| **`VicColor-<MC>-fabric-<mod_version>.jar`** | **安装用这个** |
| `*-sources.jar` | 源码包，**不要**放进 `mods` |

---

## 修改版本号

1. 编辑 `fabric/mc-1.20.1/gradle.properties` 中的 `mod_version`。
2. 重新执行 `scripts/build-fabric-mc-1.20.1.bat` 或根目录 `gradlew :fabric:mc-1.20.1:build`。
3. 在 `fabric/mc-1.20.1/build/libs/` 查看新 JAR。

---

## 常见问题

**Gradle 下载很慢**

- 检查 `gradle/wrapper/gradle-wrapper.properties` 中的镜像配置。

**游戏里找不到模组**

- 确认 Fabric **1.20.1** 实例，已安装 **Fabric API**，且 `mods` 中为 `VicColor-1.20.1-fabric-*.jar`（非 `-sources.jar`）。

**与 Forge 版能否共存**

- 同一实例不要同时安装 Forge 版与 Fabric 版 VicColor。
