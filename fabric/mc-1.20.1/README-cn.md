# VicColor 2.0.0 · Fabric 1.20.1

[安装与迁移](../../docs/development/viccolor-1201.md) · [游戏内创作](../../docs/development/viccolor-2.md) · [合演与星场](../../docs/development/viccolor-shows.md) · [分类指令](../../docs/development/viccolor-particles.md)

按 `\` 打开粒子编辑器。联装 Better Command Block 1.2.0 时，在「指令预设」顶部点「粒子编辑器」。输入 `/vicpreview` 可直接进入工作台，用 `/vicpreview show celestial` 试演银河双星。输入 `/vicpreview menu` 可打开预设菜单。46 个工程、四场合演和 Python 特效均可在此版本使用。

以下保留 1.x 的公式与预设参考。新作品可先从 `/particlevic help` 和 `/particlevic help hud` 查看分类示例。原有 single、shape、text 指令仍可读取。

适用于 Minecraft Java **1.20.1**、**Fabric**（需安装 **Fabric Loader** 与 **Fabric API**）。在聊天栏输入 **`/particlevic`** 即可生成可编程轨迹、变色、整体旋转/平移、沿曲线「画出来」的扫光效果，或使用 **Python 脚本** 编写粒子特效。

**推荐粒子：** `minecraft:end_rod`（简单粒子类型，RGBA 着色最明显）。

**联机：** 服务端与所有玩家客户端均需安装本模组；仅服务端安装则客户端看不到效果。

**模组体积：** 因内置 GraalPy（Python）运行时，发布 JAR 约 **100 MB**，属正常现象。

**源码版本 2.0.0** · [各版本构建入口](../../docs/architecture/repository-overview.md)

---

## 版本 1.4.7 更新摘要（P0–P7 总览）

| 版本 | 阶段 | 主要能力 |
|------|------|----------|
| 1.4.0 | P0 | Refresh 点云专用通道；双路径路由；perf / HUD 基线 |
| 1.4.1 | P1 | 稳定性 DoD；Iris 下 Billboard Legacy 回退 |
| 1.4.2 | P2 | Worker 预打包；三重缓冲 + PMB；异步 tick |
| 1.4.3 | P3 | GPU 视锥剔除；间接绘制；attribute SSBO cull |
| 1.4.4 | P4 | Sim **零读回**；Ping-Pong SSBO；clear 缩容；`/viccolor gpu_audit` |
| 1.4.5 | P5 | 特效 LOD（D₁/D₂）；Refresh 抽稀；静态编译；VRAM 预算；`@motion:orbit_y` |
| 1.4.6 | P6 | SSBO draw（`drawSync=0`）；DirectBuffer 池；syncBarrier 审计 |
| **1.4.7** | **P7** | LOD 完整档文档；架构白皮书；Effect 作者指南；`@motion:spiral_xy` |

**详细计划与压测：** [../../docs/roadmap/2026-6-29.md](../../docs/roadmap/2026-6-29.md) · [../../docs/roadmap/benchmarks.md](../../docs/roadmap/benchmarks.md)  
**P7 文档：** [P7-架构白皮书](../../docs/roadmap/P7-架构白皮书.md) · [P7-LOD参考](../../docs/roadmap/P7-LOD参考.md) · [P7-effect作者指南](../../docs/roadmap/P7-effect作者指南.md)

### GPU 默认路径（`quality_preset=balanced`）

| 通道 | Sodium（关光影） | Iris（开光影） |
|------|------------------|----------------|
| Refresh（`sphere3`、`bench12k` 等） | `refresh-gpu` | `refresh-buffer` / instanced |
| 公式 single / Billboard | `ssbo`（GPU sim）或 `attribute-instanced` | `legacy`（默认） |
| 仿真 | GPU Compute + **零读回** + Ping-Pong | 同左 |
| 距离 LOD | D₁=**96 m** 停 draw；D₂=**160 m** 停 sim | 同左 |

**诊断命令：**

```mcfunction
/viccolor gpu_audit
/viccolor stats
```

`gpu_audit` 应显示 `drawSync=0`、`zeroReadback: OK`（Sodium 下 bench12k / single GPU preset）。  
perf 日志（`enable_perf_logging=true`）含 `path=`、`cpuTick=`、`lodSim=`、`lodFrozen=`。

**GPU motion preset（exprCurrentX 写 token）：**

| Token | 效果 |
|-------|------|
| `@motion:orbit_y` | 绕 Y 水平圆轨 |
| `@motion:linear_drift` | 匀速漂移（默认 +Y） |
| `@motion:spiral_xy` | XY 平面绕 Z + 缓升（1.4.7） |

详见 [../../docs/roadmap/P7-effect作者指南.md](../../docs/roadmap/P7-effect作者指南.md)。

**实验项（默认关，单独开启测试）：** `enable_iris_instanced`、`enable_iris_pmb_experimental`、`enable_viewspace_billboard`（`config/viccolor_gpu.properties`）。

---

## 版本 1.3.0 更新摘要（Refresh 点云底层）

| 能力 | 说明 |
|------|------|
| **Refresh 专用渲染** | `lifetime=1` 点阵（如 `sphere3`）走 SoA 点云 + 1×1 白点贴图，**不依赖**命令粒子类型的 billboard |
| **Java bootstrap** | 已知特效（`sphere3`）零 Python 延迟；log 可见 `bootstrap=yes slotCount=240` |
| **Refresh GPU instancing** | P0：`sphere3` 等走 `refresh-instanced`（Sodium 下仍启用；Billboard 仍 Legacy） |
| **诊断** | `debug=true` 或 `enable_perf_logging=true` → `VicColor perf:` 含 path / pack / upload / draw / pmb |

详见 [../../docs/development/effects-README.md](../../docs/development/effects-README.md) 第 12.5 节回归测试命令。

---

## 版本 1.2.3 更新摘要（Script Engine）

| 能力 | 说明 |
|------|------|
| **Python 特效** | 在 `config/viccolor/effects/` 放置 `.py` 脚本，用 `/particlevic effect` 播放 |
| **内置示例** | 首次运行自动解压 `heart`、`spiral`、`circle`、`beam`（**不会覆盖**你已修改的文件） |
| **后台预热** | 进世界后约 3 秒在后台加载 Python 引擎，**不阻塞**游戏画面 |
| **按需编译** | 只编译你用到的脚本，首次使用某特效时也不会明显卡顿 |
| **热重载** | `/viccolor reload_effects` 仅重编译**有改动**的脚本 |
| **可配置** | `config/viccolor_script.properties` 可调预热延迟、是否预编译全部脚本等 |

**快速试玩：**

```mcfunction
/particlevic effect heart minecraft:end_rod ~ ~1 ~
```

进世界后若看到 Action Bar「Python 引擎已就绪」再执行更稳；提前执行会**自动排队**，就绪后播放。

### 安装

1. 安装 **Fabric Loader**（1.20.1）与 **Fabric API**。
2. 将 **`VicColor-1.20.1-fabric-2.0.0.jar`**（约 100 MB）放入实例的 `mods/` 文件夹。
3. 启动游戏；首次运行会在 `config/` 下生成 `viccolor_script.properties` 等配置。
4. 联机时**服务端与每位玩家的客户端**均需安装相同版本模组。

在仓库根目录运行 `scripts\build-fabric-mc-1.20.1.bat`，或者在 `fabric/mc-1.20.1/` 下运行 `sh ./gradlew build`。详见[构建与安装](../../docs/development/build-fabric-mc-1.20.1.md)。

---

## 快速开始

| 目标 | 命令要点 | 示例 |
|------|----------|------|
| 清空场上 VicColor 粒子 | `/particlevic clear` | 见下文 |
| 单粒子轨迹 + 变色 + 尺寸 | `single` + 4 段 `colorBundle`（含 `drawDuration:1`）+ 运动/尺寸公式 | `default drawDuration:1` |
| 参数曲线成组（圆、正弦、螺旋） | `shape` + 8 段 `colorBundle`（含 `drawDuration:1`）+ 双层尺寸 | `default drawDuration:1` |
| 路径沿曲线「画出来」 | `shape`，`colorBundle` 内写 `drawDuration:N`（N 越大越慢） | `default drawDuration:60` |
| 粒子组成文字（**推荐 P8**） | `hud text "Hello"` + 可选前缀 | `/particlevic hud text "Hello"` |
| 外部点云文件成组（**推荐 P8**） | `pointcloud file <文件名>` | `/particlevic pointcloud file cloud.ply` |
| OBJ 网格采样成组（**推荐 P8**） | `model static <文件名>` | `/particlevic model static ship.obj` |
| 位图图像成组（**推荐 P8**） | `image sprite <文件名>` | `/particlevic image sprite icon.png` |
| **Python 脚本特效** | `effect` + `config/viccolor/effects/` 下 `.py` | 见 [Python 特效](#python-特效脚本-script-engine) |

根级 `text` / `pointcloud` / `model` / `image` 仍可用（legacy 公式），执行时会提示改用上表 P8 路径；详见各 legacy 详解章节。

### P8 Asset 命令（v1.4.8）

v1.4.8 起 `/particlevic` 按 **10 个 Asset 大类**重组。**每个二级样式只有少量专用参数**，不再挂载公转/自转/velocity 等通用变换尾；公式与通式变换仅保留在 **`/particlevic legacy …`**。

| 大类 | 二级样式 | 编译目标 |
|------|----------|----------|
| `explosion` | sphere / ring / heart / cube / star / random | shape 组 |
| `trail` | ribbon / smoke / magic / laser / beam / lightning | shape 组 |
| `orbit` | circle / ellipse / helix / spiral / galaxy / orbit | shape 组 |
| `plane` | shockwave / magic_circle / wave / disk / rune | shape 组 |
| `curve` | line / arc / bezier / spline / polyline | shape 组 |
| `emitter` | point / linear / radial / cone / ring / projectile / fountain / cylinder | single 粒子 |
| `model` | static / animated / voxel / mesh | 模型点云组 |
| `pointcloud` | file / ply / xyz | 外部点云组 |
| `image` | sprite / icon / sequence | 位图点云组 |
| `hud` | text / floating_text / damage_number / subtitle | 文字点云组 |

全局可选前缀：

```
[particle] [origin] [color] [scale] [drawDuration] [fadeDuration] [lifetime]
```

其后紧跟该样式的**专用参数**（如 `orbit circle` 的 `radius density plane phase`）。旋转、速度、动画等能力由样式内嵌（例：`orbit orbit` 的 `angularSpeed`，`emitter projectile` 的 `gravity`），未覆盖的效果后续版本新增二级命令补充。

默认：`end_rod` / 执行者上方 1 格 / `default` / `1.0` / 无路径动画 / **lifetime=60 tick**。路径动画 duration **直接写整数**（负值=反向次序）；寿命到点**立即清除**，与动画是否播完无关。

**顺序省略，不可跳段：** 前缀各段只能**从右向左连续省略**；要写后面的量必须先写全前面的量（或连同前面一起省略用默认值）。例如指定颜色须先写 `particle` 与 `origin`，不可在二级命令后直接写 `default`。

```mcfunction
/particlevic orbit circle
/particlevic orbit circle default 1 20 0 80
/particlevic emitter linear ~0 ~1 ~ default 1 ~0 ~0 ~0 ~0 ~1 ~0 200
/particlevic hud text "Hello"
/particlevic model static ship.obj
/particlevic pointcloud file cloud.ply
/particlevic image sprite icon.png
/particlevic effect heart
```

原 `single` / `shape` / `text` / `pointcloud` / `model` / `image` 公式与通式变换见 **`/particlevic legacy …`** 或根级同名旧命令（冻结兼容，执行时提示弃用，不参与新 Asset 扩展）。

**legacy 与 P8 区别：** legacy `shape`/`text` 仍在 `colorBundle` 内写 ` drawDuration:N`；P8 Asset 命令的 `color` **仅**颜色 bundle，`drawDuration` / `fadeDuration` / `lifetime` 为**独立整数参数**（语法提示分别显示 `<drawDuration>`、`<fadeDuration>`、`<lifetime>`）。

**重要（legacy）：** 一旦在 legacy 指令里写出 `colorBundle`，末尾**必须**带 ` drawDuration:N`（`drawDuration` 前要有空格）。不需要扫光动画时写 **`drawDuration:1`**（约 1 tick 内全显）；需要动画时把 `N` 调大（20 tick ≈ 1 秒）。

**最小 shape（正弦线，立即全显）：**

```mcfunction
/particlevic shape minecraft:end_rod ~ ~1 ~ 200 1 0 6.2831853 48 t_sample sin(t_sample) 0 default drawDuration:1 - - ~ ~ ~ 0 0 0 0 0 0 ~ ~ ~ 0 0 0 0 0 0 1 0 0 0 0 0 0
```

**最小 shape（正弦线，约 1 秒画完）：** 将 `colorBundle` 改为 `default drawDuration:20`，其余参数顺序不变。

**最小 text（中英混排，立即全显）：**

```mcfunction
/particlevic text minecraft:end_rod ~ ~2 ~ "Hello你好" default drawDuration:1 - - ~ ~ ~ 0 0 0 0 0 0 ~ ~ ~ 0 0 0 0 0 0 1 0 0 0 0 0 0
```

`default` 字体下英文自动放大至与 CJK 同高、**底边对齐**；半角字符后的字距 ×0.5。

**权限：** 等级 **2**（与 `/particle` 相同）。

**最短命令（P8 前缀从右向左连续省略，专用参数同理）：**

```mcfunction
/particlevic orbit circle
/particlevic emitter point
/particlevic hud text "Hello"
/particlevic model static ship.obj
/particlevic pointcloud ply cloud.ply
/particlevic image icon icon.png
```

Legacy 最短命令（根级旧语法，会提示弃用）：

```mcfunction
/particlevic single minecraft:end_rod ~ ~ ~ ~ ~ ~
/particlevic shape minecraft:end_rod ~ ~ ~
/particlevic text minecraft:end_rod ~ ~2 ~ "Hello" default
```

省略时：`maxAge`、自转/公转参数、`wholeScale` 等均为 0 或 1；**text 自转中心默认几何中心**，**shape 自转中心默认原点 (0,0,0)**，**公转中心默认 origin 锚点 (0,0,0)**；`selfPivot` / `orbitPivot` 写 **`~ ~ ~`** 表示使用该默认值。

---

## 自转与公转（二级旋转）

变换顺序：**缩放 → 自转（绕 selfPivot）→ 公转（绕 orbitPivot）→ origin + wholeOffset**。

| 参数 | 含义 | 默认 pivot |
|------|------|------------|
| `selfPivot` | 模型本地自转中心 | text：几何中心；shape：原点 |
| `selfRot*` / `selfRotSpeed*` | 自转初角 / 角速度（弧度/tick） | 0 |
| `orbitPivot` | 公转中心（模型本地坐标） | origin 锚点 `(0,0,0)` |
| `orbitRot*` / `orbitRotSpeed*` | 公转初角 / 角速度 | 0 |
| `wholeScale` `wholeOffset*` `wholeVel*` | 几何缩放与整体平移 | 1 / 0 / 0 |

**`selfPivot` / `orbitPivot` 模型本地坐标：**

| 写法 | 含义 |
|------|------|
| `~ ~ ~` | 使用该 pivot 的默认值 |
| `~ ~1 ~` | 默认值 + 本地 Y 方向 +1 |
| `0.5 -0.5 0` | 绝对模型坐标 |

**single** 仅支持公转（无 `selfPivot`）。公式变量仍兼容旧名 `rotCenter*`、`wholeRot*`（映射到自转）。

**指令块上方文字绕 Y 自转示例：**

```mcfunction
/particlevic text minecraft:end_rod ~ ~1 ~ "旋转" default 600 1 0.0625 1 0 1 default drawDuration:1 - - ~ ~ ~ 0 0 0 0 0.0314159 0 ~ ~ ~ 0 0 0 0 0 0 1 0 0 0 0 0 0
```

---

## 能力一览

| # | 能力 | 命令 | 关键参数 / 变量 |
|---|------|------|-----------------|
| 1 | 单粒子轨迹运动 | `single` | `exprCurrent*`，`localT`，`start*` |
| 2 | 参数曲线粒子组 | `shape` | `exprShape*`，`t_sample`，`sampleRate` |
| 3 | 自转 + 公转 + 平移 | `shape` / `text` | `selfPivot` `selfRot*` `orbitPivot` `orbitRot*` `wholeVel*` |
| 4 | 单色 / 时间变色 | `single` | 4 段 `colorBundle`，`localT` |
| 5 | 固定 / 时间 / 空间 / 时空叠加色 | `shape` | 8 段 `colorBundle`，`t_sample`，`groupT` |
| 6 | **路径绘制生长**（连续扫光） | `shape`、`text` | `colorBundle` 内 `drawDuration:N`（不需动画写 `1`） |
| 7 | 粒子文字（位图栅格） | `text` | `textContent`、`font`、`glyphScale`、`pixelStep` |
| 8 | 外部点云文件 | `pointcloud` | `pointcloudFile`、`modelScale`、`pointStep` |
| 9 | OBJ 网格采样 | `model` | `modelFile`、面积加权采样、`brightness` |
| 10 | 位图图像 | `image` | `imageFile`、`rowSpacing`、`colSpacing`、`alphaThreshold` |
| 11 | **Python 脚本特效** | `effect` | `emit(ctx)`、`ctx.spawn(...)` |

---

## Python 特效脚本（Script Engine）

用 **GraalPy** 在客户端运行 Python，按可配置仿真频率（默认 20 步/秒）对每个「发射器」调用 `emit(ctx)`，由 Java 侧更新粒子位置与 GPU 渲染。**公式类** `/particlevic` 子命令与 Python 特效可并存。

**接口与编写详解（含 AI 结构化附录）：** [../../docs/development/effects-README.md](../../docs/development/effects-README.md)

### 命令

```text
/particlevic effect <effectId> <particle> <origin> [maxTicks]
/viccolor reload_effects
/viccolor simhz
/viccolor simhz <1-240>
/viccolor simhz reset
/viccolor simhz save
/viccolor gpu_audit
/viccolor stats
```

| 参数 | 说明 |
|------|------|
| `effectId` | `config/viccolor/effects/` 下的脚本名（不含 `.py`），如 `heart` |
| `particle` | 简单粒子类型，推荐 `minecraft:end_rod` |
| `origin` | 发射器原点（支持 `~`） |
| `maxTicks` | 可选；发射器存活**仿真步**数，`0` 表示不限 |

**权限：** `/particlevic` 与 `/viccolor reload_effects`、`gpu_audit` 为等级 **2**；`/viccolor simhz`、`stats` **无需 OP**（单人/联机均可直接使用）。

**示例：**

```mcfunction
/particlevic effect heart minecraft:end_rod ~ ~1 ~
/particlevic effect spiral minecraft:end_rod ~ ~2 ~ 400
/viccolor reload_effects
```

### 脚本目录与内置示例

| 路径 | 说明 |
|------|------|
| `config/viccolor/effects/` | 放置自定义 `.py`；Tab 补全读取此目录 |
| 内置（首次缺失时解压） | `heart.py`、`spiral.py`、`circle.py`、`beam.py` |

每个脚本**必须**定义：

```python
def emit(ctx):
    # 每 tick 调用一次
    ctx.spawn(localX, localY, localZ, vx, vy, vz, color, size, lifetimeTicks)
```

**`ctx.spawn` 参数：**

| 参数 | 类型 | 说明 |
|------|------|------|
| 前三个坐标 | 浮点 | 相对 `origin` 的局部偏移 |
| `vx, vy, vz` | 浮点 | 初速度（格/tick） |
| `color` | 整数 | `0xRRGGBB`，如 `0xFF4488` |
| `size` | 浮点 | 显示尺寸倍率 |
| `lifetime` | 整数 | 粒子存活 tick 数 |

**`ctx` 其它字段：** `time`（秒）、`tick`、`random`（`java.util.Random`）。

**编写注意：**

- 使用 `TAU = 2 * math.pi`；不要依赖 `math.tau`（部分运行时未内置）。
- 脚本之间**命名空间隔离**，可各自写全局变量，互不影响。
- 修改 `.py` 后执行 `/viccolor reload_effects`；仅变更过的文件会重新编译。

### 引擎生命周期（用户可见行为）

1. **进世界** → 默认延迟约 **60 tick（3 秒）** 后在后台预热 Python 引擎。
2. **预热完成** → Action Bar 显示「Python 引擎已就绪」；若开启预编译，会后台编译 `effects/` 下全部脚本。
3. **执行 `effect` 命令** → 在 `origin` 创建发射器；若引擎尚未就绪，请求会**排队**，不会卡住游戏。
4. **每仿真步** → 后台线程执行 `emit(ctx)`（默认 20 步/秒，可用 `/viccolor simhz` 提高），主线程渲染粒子。

**仿真频率（仅 Python 特效，与 MC 20 tick/s、显示器 FPS 无关）：**

```mcfunction
/viccolor simhz              # 显示当前 Hz 与配置默认
/viccolor simhz 60           # 会话内设为 60 仿真步/秒（1–240）
/viccolor simhz reset        # 恢复 config 默认值
/viccolor simhz save         # 将当前值写入 viccolor_script.properties
```

SIMULATED 类特效（`lifetime>1`、带速度等）建议 `60`–`120`；**simhz 只提高 Python 采样/物理步频，不改变肉眼动画速度**（角速度请用 `ctx.time`）。REFRESH 类（如 `sphere3`，`lifetime=1`）几乎不受 simhz 影响。

### 配置文件 `config/viccolor_script.properties`

首次启动自动生成。按 **F3+T** 重载资源时会重新读取。

| 键 | 默认 | 说明 |
|----|------|------|
| `warmup_delay_ticks` | `60` | 进世界后延迟多少 tick 再预热（20 tick = 1 秒） |
| `warmup_on_join` | `true` | 是否进世界自动预热；`false` 则仅在使用特效命令时加载 |
| `preload_effects_on_ready` | `true` | 预热完成后是否预编译全部 `.py` |
| `enable_graal_engine_cache` | `false` | Graal 磁盘缓存（**社区版不支持**，保持 `false` 即可） |
| `max_pending_spawns` | `64` | 引擎加载中时最多排队几条 `effect` 命令 |
| `script_sim_hz` | `20` | Python 特效仿真频率（Hz）；可用 `/viccolor simhz` 运行时覆盖，`simhz save` 写回此键 |
| `script_max_steps_per_frame` | `8` | 每渲染帧最多补跑仿真步数 |

**想更快看到特效（单机测试）：**

```properties
warmup_delay_ticks=0
preload_effects_on_ready=true
enable_graal_engine_cache=false
```

### Python 特效排错

| 现象 | 处理 |
|------|------|
| 命令成功但无粒子 | 查看 `logs/latest.log` 中 `VicColor Script Engine`；若 `failed to warm up` 则引擎未启动 |
| `NoClassDefFoundError` / BouncyCastle | 请使用**完整**模组 JAR（约 100 MB），勿用裁剪版 |
| `engine.Cache` 相关警告 | 将 `enable_graal_engine_cache=false`；不影响播放 |
| 引擎加载中执行命令 | 会排队并提示「引擎加载中…」；就绪后自动播放 |
| 脚本报错 | 日志搜 `Python error`；检查是否定义了 `emit(ctx)` |
| 静态球面/图案显示成流线 | 每 tick 重生且 `lifetime` 过长或有 `vy` 等初速；改 `vx=vy=vz=0`，`lifetime=1` |
| 自转点阵变流线/拖线 | 刷新式须 `lifetime=1`；引擎用 in-place 帧缓冲，渲染前 flush 最新 emit |
| 每处两个粒子紧挨 | `lifetime≥2` 致两代重叠；自转/动画点阵用 `lifetime=1` |
| 快动画卡顿、像低帧率 | `/viccolor simhz 60` 或更高；用 `ctx.time` 写旋转（simhz 不改变角速度） |
| simhz 改变后动画变快/变慢 | 更新至墙钟 `ctx.time` 版本；角速度勿用 `ctx.tick` |
| 粒子从原点 (0,0,0) 闪一下再到位 | 旧版 GPU 出生帧插值问题；请更新到含修复的模组版本 |
| 改了脚本不生效 | 执行 `/viccolor reload_effects` |

---

## 目录

1. [命令总览](#命令总览)
2. [公式系统](#公式系统)
3. [变量完整参考](#变量完整参考)
4. [`/particlevic clear`](#particlevic-clear)
5. [`/particlevic single` 详解](#particlevic-single-详解)
6. [`/particlevic shape` 详解](#particlevic-shape-详解)
7. [`/particlevic text` 详解](#particlevic-text-详解)
8. [`/particlevic pointcloud` 详解](#particlevic-pointcloud-详解)
9. [`/particlevic model` 详解](#particlevic-model-详解)
10. [`/particlevic image` 详解](#particlevic-image-详解)
11. [Python 特效脚本](#python-特效脚本-script-engine)
12. [路径绘制动画 `drawDuration`](#路径绘制动画-drawduration)
13. [颜色系统与 `colorBundle`](#颜色系统与-colorbundle)
14. [常用数学换算](#常用数学换算)
15. [示例命令库](#示例命令库)
16. [配置文件一览](#配置文件一览)
17. [`.pvic` 预设文件（概要）](#pvic-预设文件概要)
18. [限制与排错](#限制与排错)
19. [附录：`.pvic` 文件编写教程](#附录pvic-文件编写教程)

---

## 命令总览

```text
/particlevic clear
/particlevic preset reload

/particlevic single <particle> <origin> <start>
    [<exprCurrentX> <exprCurrentY> <exprCurrentZ>
     <maxAge> <speedScale> <colorBundle> <exprParticleScale>
     <orbitPivot> <orbitRotX> <orbitRotY> <orbitRotZ>
     <orbitRotSpeedX> <orbitRotSpeedY> <orbitRotSpeedZ>
     <wholeOffsetX> <wholeOffsetY> <wholeOffsetZ>
     <wholeVelX> <wholeVelY> <wholeVelZ>]

/particlevic shape <particle> <origin>
    [<maxAge> <speedScale> <sampleStart> <sampleEnd> <sampleRate>
     <exprShapeX> <exprShapeY> <exprShapeZ>
     <colorBundle>
     <exprSpatialScale> <exprGlobalScale>
     <selfPivot> <selfRotX> <selfRotY> <selfRotZ>
     <selfRotSpeedX> <selfRotSpeedY> <selfRotSpeedZ>
     <orbitPivot> <orbitRotX> <orbitRotY> <orbitRotZ>
     <orbitRotSpeedX> <orbitRotSpeedY> <orbitRotSpeedZ>
     <wholeScale> <wholeOffsetX> <wholeOffsetY> <wholeOffsetZ>
     <wholeVelX> <wholeVelY> <wholeVelZ>
     [<exprWholeOffsetX> <exprWholeOffsetY> <exprWholeOffsetZ>]

/particlevic text <particle> <origin> <textContent> <font>
    [<maxAge> <speedScale> <glyphScale> <pixelStep> <charSpacing> <lineSpacing>
     <colorBundle>
     <exprSpatialScale> <exprGlobalScale>
     <selfPivot> … <selfRotSpeedZ>
     <orbitPivot> … <orbitRotSpeedZ>
     <wholeScale> … <wholeVelZ>
     [<exprWholeOffsetX> <exprWholeOffsetY> <exprWholeOffsetZ>
      <exprSelfRotX> <exprSelfRotY> <exprSelfRotZ>]]

/particlevic pointcloud <particle> <origin> <pointcloudFile> <maxAge>
    [<speedScale> <modelScale> <pointStep> <maxPoints> <brightness> <drawDuration>
     <exprSpatialScale> <exprGlobalScale>
     <selfPivot> <selfRotX> … <selfRotSpeedZ>
     <orbitPivot> <orbitRotX> … <orbitRotSpeedZ>
     <wholeScale> <wholeOffsetX> … <wholeVelZ>
     [<exprWholeOffsetX> … <exprSelfRotZ>]]

/particlevic model <particle> <origin> <modelFile> <maxAge>
    [可选参数顺序与 pointcloud 相同]

/particlevic image <particle> <origin> <imageFile> <maxAge>
    [<alphaThreshold> <speedScale> <modelScale> <pointStep> <maxPoints>
     <rowSpacing> <colSpacing> <brightness> <drawDuration>
     … 其余变换与公式尾与 pointcloud 相同]

/particlevic effect <effectId> <particle> <origin> [maxTicks]

/viccolor reload_effects
```

| 子命令 | 粒子数 | 说明 |
|--------|--------|------|
| `clear` | — | 清空全部 VicColor 粒子/组；`worldTick` 归零 |
| `preset reload` | — | 重新加载内置与 `config/viccolor/presets/custom/` 下的 `.pvic`，并向客户端同步 |
| `single` | 1 | 独立轨迹 + `localT` 变色 |
| `shape` | `sampleRate` | 参数曲线采样成组 + 整体运动/旋转 + 双层颜色 |
| `text` | 栅格点数 | 由字体位图生成文字粒子；运动/旋转/颜色与 `shape` 相同 |
| `pointcloud` | 文件点数 ÷ `pointStep` | 从 `config/viccolor/pointclouds/` 加载 PLY/XYZ/CSV，整体变换与 `brightness` |
| `model` | 网格采样数 | 从 `config/viccolor/models/` 加载 OBJ，三角面面积加权采样 |
| `image` | 不透明像素 ÷ 行列间距 | 从 `config/viccolor/images/` 加载位图，竖直 XY 平面显示 |
| `effect` | 每 tick 由脚本 `spawn` | 从 `config/viccolor/effects/` 加载 Python，见 [Python 特效](#python-特效脚本-script-engine) |
| `reload_effects`（`/viccolor`） | — | 热重载全部 Python 特效脚本（客户端） |

**粒子类型：** 仅 `SimpleParticleType`（如 `minecraft:end_rod`、`minecraft:flame`）。带 NBT/选项的粒子不支持。

---

## 公式系统

运动与形状参数为**公式字符串**；颜色由 **`colorBundle`** 读取（见后文）。

### 词法规则

| 规则 | 说明 |
|------|------|
| 无空格 | 可不加引号，如 `sin(localT)*0.1`、`t_sample/6.2831853` |
| 含空格 | 须用引号，如 `"startY + sin(localT)"` |
| 单独 `-` 或 `_` | **运动/形状**公式 → **0**；**颜色/尺寸**公式 → **1.0** |
| 空字符串 | 同 `-`，运动为 0 |
| 编译失败 | 运动按 **0**；颜色按 **1.0**（并打日志） |

### 支持的运算与函数

遵循 **exp4j 0.4.8** 默认：

- **运算符：** `+` `-` `*` `/` `^`（幂）、`%`、括号 `()`
- **函数：** `sin` `cos` `tan` `asin` `acos` `atan` `sinh` `cosh` `tanh` `abs` `sqrt` `cbrt` `exp` `log` `log10` `log2` `pow` `ceil` `floor` `signum` 等（exp4j 内置）；**另增** `min(a,b)`、`max(a,b)`（VicColor 扩展，旧版 jar 不含）
- **常量：** `pi` `e`
- **隐式乘法：** 不支持 `2x`，须写 `2*x`
- **时间驱动示例：** `sin(localT*0.1)`（single）、`sin(groupT*0.15)`（shape/text 全局色/尺寸）、`0.5+0.5*cos(t_sample)`（沿曲线空间色）

### 求值流程（每次写入公式前）

1. 将当前 tick 的变量（见下表）代入公式  
2. 计算得到 `double` 结果  
3. 颜色通道再限制在 **[0, 1]**

---

## 变量完整参考

以下名称**区分大小写**，必须拼写一致。

### 全局（所有模式）

| 变量 | 类型 | 含义 |
|------|------|------|
| `worldTick` | 只读 | 自上次 `clear` 起，客户端每 tick +1 的计数 |
| `originX` `originY` `originZ` | 常量 | 命令中 `origin` 解析后的**世界坐标** |
| `maxAge` | 常量 | 命令传入的存活刻数上限 |
| `speedScale` | 常量 | 命令传入的速度缩放；**仅乘在** `wholeVel*` 上 |
| `particleType` | 只读 | 粒子 ID 字符串的 `hashCode()`（opaque，一般不用于美术） |

### `single` 专属

| 变量 | 更新时机 | 含义 |
|------|----------|------|
| `localT` | 每 tick 初 `+1`，首 tick 即为 **1** | 该粒子生命周期刻计数 |
| `startX` `startY` `startZ` | 常量 | 命令 `start` 的世界坐标 |
| `currentX` `currentY` `currentZ` | 每 tick 由公式写入后 | **世界坐标**（非相对 `start` 的偏移） |
| `orbitPivot*` `orbitRot*` `orbitRotSpeed*` | 命令 / 每 tick | 公转 pivot 与弧度；`wholeOffset*`、`wholeVel*` 同理 |
| `colorR` `colorG` `colorB` `colorA` | 每 tick 求色后 | 最终渲染色 0~1 |

**首 tick 相位：** 若需要 `localT=0` 时的相位，公式中用 `localT-1` 或 `localT-0.5` 等。

**移除条件：** 当 tick 内 `localT >= maxAge` 时移除粒子（该 tick 仍会更新一次）。

### `shape` 采样层

| 变量 | 含义 |
|------|------|
| `sampleRate` | 粒子个数 **N**（整数，1~2048） |
| `sampleStart` | 参数曲线起点 \(t_0\) |
| `sampleEnd` | 参数终点 \(t_1\)（**不保证**最后一个粒子恰好取到该值，见下） |
| `sampleStep` | \((sampleEnd - sampleStart) / sampleRate\) |
| `sampleIndex` | 当前粒子下标 \(i\)，从 **0** 到 **sampleRate−1**（**仅**供公式引用；**不参与**路径绘制的可见性判断） |
| `t_sample` | \(sampleStart + sampleIndex \times sampleStep\)；**每个粒子固定**，生成时写入 |

**`t_sample` 的双重用途：**

1. **形状 / 颜色公式：** 在 `exprShape*`、spatial 颜色中写 `sin(t_sample)`、`t_sample/6.2831853` 等。  
2. **路径绘制可见性：** 归一化为 `pathProgress = (t_sample - sampleStart) / (sampleEnd - sampleStart)`，与 `drawProgress = groupT / drawDuration` 比较（**禁止**用 `sampleIndex` 或粒子个数做裁剪）。二者均可写入 **spatial 颜色/尺寸** 公式。

**采样公式（实现定义）：**

\[
\text{sampleStep} = \frac{sampleEnd - sampleStart}{sampleRate},\quad
t\_sample(i) = sampleStart + i \cdot sample{Step},\quad i \in [0,\, sampleRate-1]
\]

**粒子个数：** 恰好 **`sampleRate`** 个，不是 `sampleRate+1`。

**闭合曲线：** 若需 \(t\) 从 \(0\) 到 \(2\pi\) 且首尾相接，令 `sampleEnd = 6.2831853`，`sampleRate = 64`，则最后一点 \(t = sampleStart + 63 \cdot \frac{2\pi}{64} \approx 6.16\)（略小于 \(2\pi\)）。若要包含终点，可把 `sampleEnd` 略调大或增加 `sampleRate`。

### `shape` 形状层（每粒子每 tick）

| 变量 | 含义 |
|------|------|
| `shapeX` `shapeY` `shapeZ` | 由 `exprShapeX/Y/Z` 求得的**局部形状坐标**（参数空间） |

### `shape` / `text` 整体变换层（组内共享，每 tick 更新）

| 变量 | 初值来源 | 每 tick 更新 |
|------|----------|----------------|
| `wholeScale` | 命令 | 不变 |
| `wholeVelX/Y/Z` | 命令 | `wholeOffset* += wholeVel* * speedScale` |
| `selfRotSpeedX/Y/Z` | 命令 | `selfRot* += selfRotSpeed*`（**不**乘 `speedScale`） |
| `orbitRotSpeedX/Y/Z` | 命令 | `orbitRot* += orbitRotSpeed*` |
| `wholeOffsetX/Y/Z` | 命令初值 | 累加 `wholeVel*` |
| `selfRotX/Y/Z` | 命令初值（弧度） | 累加 `selfRotSpeed*` |
| `orbitRotX/Y/Z` | 命令初值（弧度） | 累加 `orbitRotSpeed*` |
| `selfPivotX/Y/Z` | 命令 `selfPivot` | 不变 |
| `orbitPivotX/Y/Z` | 命令 `orbitPivot` | 不变 |
| `groupT` | 0 | 每 tick 初 `+1`，首 tick 为 **1** |

**公式兼容旧名：** `rotCenter*` → `selfPivot*`；`wholeRot*` → `selfRot*`；`rotSpeed*` → `selfRotSpeed*`。

**pivot 说明：** `selfPivot` / `orbitPivot` 为**模型本地坐标**（非世界坐标）。shape 常用 `selfPivot ~ ~ ~`（默认原点）；text 默认几何中心。公转 pivot 默认 origin 锚点 `(0,0,0)`。**勿把执行者世界坐标误作 pivot**——开启旋转后会导致乱飞。世界放置位置由 **`origin`** 决定。

### `shape` 颜色层

| 变量 | 作用域 | 含义 |
|------|--------|------|
| `spatialR/G/B/A` | 每粒子 | 空间基色，可用 `t_sample`、`shapeX` 等 |
| `globalR/G/B/A` | 整组 | 时间叠加色，应使用 **`groupT`** |
| `colorR/G/B/A` | 每粒子输出 | `spatial* * global*` 再 clamp |

### 显示尺寸（`quadSize`）

| 模式 | 命令参数 | 公式变量 | 混合 |
|------|----------|----------|------|
| `single` | `exprParticleScale` | `localT`、`worldTick` 等 | 直接作为倍率 |
| `shape` | `exprSpatialScale`、`exprGlobalScale` | 空间：`t_sample`、`shapeX`…；全局：`groupT` | `spatial × global` |
| `text` | 同 shape | 空间：`shapeX/Y/Z`（栅格局部坐标）、`pathProgress`、`t_sample`；全局：`groupT` | 同 shape |

- 仅对 `SingleQuadParticle` 子类生效；倍率相对 spawn 时捕获的基准 `quadSize`。
- `-` / 空公式 → **1.0**；**`wholeScale` 只缩放轨迹几何，不缩放贴图大小。**

### `text` 补充

| 变量 | 含义 |
|------|------|
| `pathProgress` | 0~1，沿**栅格生成顺序**（用于 `drawDuration` 扫光） |
| `drawProgress` | 0~1，路径绘制动画进度（= `groupT / drawDuration`，每 tick 更新） |
| `sampleRate` | 本组粒子总数（只读，非命令参数） |
| `shapeX` `shapeY` `shapeZ` | 该粒子在文字局部坐标系中的位置（**非**公式输入，由栅格写入） |

无 `exprShape*`；整体变换、颜色层与 `shape` 相同。

**组移除：** `groupT >= maxAge` 时移除组内全部粒子。

### 公式编辑能力速查

| 能力 | single | shape | text | 命令参数（公式） | 常用时间/函数变量 |
|------|--------|-------|------|------------------|-------------------|
| **运动 / 形状** | `exprCurrentX/Y/Z` | `exprShapeX/Y/Z` | —（栅格固定） | 见左 | `localT`、`groupT`、`t_sample`、`sin`/`cos`/`exp`/`log` |
| **颜色** | `colorBundle` 4 段 | `colorBundle` 8 段 | 同 shape | 每段为公式或字面量 | `localT`（single）；`t_sample`、`pathProgress`、`shapeX`（spatial）；`groupT`（global） |
| **显示尺寸** | `exprParticleScale` | `exprSpatialScale`、`exprGlobalScale` | 同 shape | 见左 | `localT`、`groupT`、`pathProgress` |
| **自转 / 公转** | 仅公转（数值） | 自转 + 公转（数值） | 同 shape | `selfRot*`、`orbitRot*`、`selfRotSpeed*`、`orbitRotSpeed*` | 角速度为**常数**；公式可读 **`selfRotX/Y/Z`、`orbitRotX/Y/Z`**（每 tick 累加后的弧度） |
| **整体平移** | 数值 | 数值 | 数值 | `wholeOffset*`、`wholeVel*`、`exprWholeOffset*` | `wholeOffset*` 为初值；`wholeVel*` 每 tick 累加（单向漂移）；**往复摆动**用 `exprWholeOffset*` 公式（如 `0.25*sin(groupT*0.12)`） |
| **几何缩放** | — | 数值 | 数值 | `wholeScale` | 公式可读 **`wholeScale`**（常数）；改变轨迹，**不**改变贴图大小 |
| **路径扫光** | 不生效 | `drawDuration` 在 colorBundle 内 | 同 shape | — | spatial 可用 **`pathProgress`、`drawProgress`** |

**说明：**

- 旋转/平移的**命令参数**为浮点数，不能写 `sin(groupT)`；随时间变化的旋转请用 **`selfRotSpeed*` / `orbitRotSpeed*`**（线性累加），或在 **`exprShape*`** / **`exprCurrent*`** 里用三角函数直接算坐标。
- **左右/上下往复平移**（text/shape）：在 `wholeVel*` 之后写 **`exprWholeOffsetX/Y/Z` 公式**（可读 `groupT`）。
- **招牌式左右倾斜摆动**：再写 **`exprSelfRotX/Y/Z`**，常用 `exprSelfRotY` 如 `0.25*sin(groupT*0.12)`；勿把幅度误写在 `wholeOffsetX` 或 `selfRotSpeedY`（后者是持续旋转）。
- **`pathProgress`** 在 shape 上等于 `(t_sample - sampleStart) / (sampleEnd - sampleStart)`；在 text 上沿书写顺序 0→1。
- 公式编译失败时回退为运动 **0** / 颜色与尺寸 **1**，并在日志中警告（每种公式仅警告一次）。

---

## `/particlevic clear`

```mcfunction
/particlevic clear
```

- 清除当前世界上由本模组生成的全部粒子效果

## `/particlevic preset reload`

```mcfunction
/particlevic preset reload
```

- 重新加载模组内置与 `config/viccolor/presets/custom/` 下的全部 `.pvic`（粒子预设菜单即时更新）

---

## `/particlevic single` 详解

### 参数表（按输入顺序）

| # | 参数名 | Brigadier 类型 | 范围/格式 | 说明 |
|---|--------|----------------|-----------|------|
| 1 | `particle` | 资源 ID | `minecraft:end_rod` | 须为已注册 `SimpleParticleType` |
| 2 | `origin` | `vec3` | 世界坐标，`~` 相对执行者 | 写入 `originX/Y/Z`；公式可引用，**不**自动加到 `current*` |
| 3 | `start` | `vec3` | 世界坐标 | 粒子生成位置；写入 `startX/Y/Z` |
| 4 | `exprCurrentX` | 公式 | `-` / `_` = 0 | 每 tick 的**世界 X**（Brigadier：**紧跟 `start` 之后**） |
| 5 | `exprCurrentY` | 公式 | 同上 | 世界 Y |
| 6 | `exprCurrentZ` | 公式 | 同上 | 世界 Z |
| 7 | `maxAge` | 整数 | 1 ~ 600000 | **可省略**；省略则用原版粒子寿命 |
| 8 | `speedScale` | 浮点 | 0 ~ 1_000_000 | **single 运动公式中**可直接写 `speedScale` 变量 |
| 9 | `colorBundle` | 颜色包 | 4 段 + ` drawDuration:N` | **可省略整段**；若写出颜色段，**必须**带 ` drawDuration:N`（不需动画写 `1`）；**扫光对 single 不生效** |
| 10 | `exprParticleScale` | 公式 | `-` / `_` = 1 | 粒子**显示尺寸倍率**；可用 `localT`、`worldTick`、`orbitRot*` 等 |
| 11+ | 公转/平移 | 数值 | 见命令树 | `orbitPivot`、`orbitRot*`、`orbitRotSpeed*`、`wholeOffset*`、`wholeVel*`；均可省略 |

### 每 tick 执行顺序（`SingleParticle.tick`）

```text
1. worldTick ← 管理器当前值
2. localT ← localT + 1
3. wholeOffset* / orbitRot* ← 累加速度与角速度
4. currentX/Y/Z ← eval(exprCurrent*)（公式内可读 orbitRot*、wholeOffset* 等）
5. 应用公转变换 → 粒子世界坐标
6. colorR/G/B/A ← eval(各颜色公式)
7. exprParticleScale ← eval
8. 若 localT >= maxAge → 移除
```

### 坐标设计提示

- 公式给出的是**绝对世界坐标**，不是相对 `origin` 或 `start` 的偏移。
- 常用写法：用 `startX`/`startY`/`startZ` 作基准，如 `startY+sin(localT)*0.5`。
- 三轴均为 `-` 时粒子停在 `(0,0,0)` 附近，应避免。

### GPU 运动 preset（1.4.7+）

在 **exprCurrentX** 写 token 可启用 GPU literal 仿真（Sodium 下 `drawSync=0`），详见 `../../docs/roadmap/P7-effect作者指南.md`。

| Token | 效果 |
|-------|------|
| `@motion:orbit_y` | 绕 Y 水平圆轨 |
| `@motion:linear_drift` | 匀速漂移（默认 +Y） |
| `@motion:spiral_xy` | XY 平面绕 Z + 缓升 |

```mcfunction
/particlevic single minecraft:end_rod ~ ~1 ~ ~2 ~1 ~ "@motion:spiral_xy" - - 600 1
/viccolor gpu_audit
```

### 原版粒子寿命

内部 `setLifetime(max(maxAge*2+200, 400))`，避免原版先于公式结束删粒子；**逻辑寿命**仍以 `maxAge` 为准。

---

## `/particlevic shape` 详解

### 参数表（按 Brigadier 输入顺序）

| # | 参数名 | 类型 | 范围 | 说明 |
|---|--------|------|------|------|
| 1 | `particle` | 资源 ID | — | 同 single |
| 2 | `origin` | `vec3` | — | 变换后的世界锚点 |
| 3 | `maxAge` | 整数 | 1~600000 | **可省略** → 原版粒子寿命 |
| 4 | `speedScale` | 浮点 | 0~1e6 | **可省略** → `1`；仅作用于 `wholeVel*` |
| 5 | `sampleStart` | 浮点 | — | \(t_0\) |
| 6 | `sampleEnd` | 浮点 | — | \(t_1\) |
| 7 | `sampleRate` | 整数 | 1~2048 | 粒子个数 N |
| 8 | `exprShapeX` | 公式 | `-`/`_`=0 | 形状 X |
| 9 | `exprShapeY` | 公式 | 同上 | 形状 Y |
| 10 | `exprShapeZ` | 公式 | 同上 | 形状 Z |
| 11 | `colorBundle` | 颜色包 | 8 段 + ` drawDuration:N` | 紧跟 `exprShapeZ`；写出颜色段时**必须**带 `drawDuration` |
| 12 | `exprSpatialScale` | 公式 | `-`/`_`=**1** | 沿曲线**显示**尺寸；**勿写 `0`**（会看不见） |
| 13 | `exprGlobalScale` | 公式 | `-`/`_`=**1** | 整组时间尺寸；常用 `groupT` |
| 14 | `selfPivot` | 模型本地 vec3 | `~ ~ ~` 等 | 自转中心；省略逻辑默认 shape 原点 |
| 15–17 | `selfRotX/Y/Z` | 浮点 | 弧度 | 自转初角 |
| 18–20 | `selfRotSpeedX/Y/Z` | 浮点 | 弧度/tick | 自转角速度 |
| 21 | `orbitPivot` | 模型本地 vec3 | `~ ~ ~` 等 | 公转中心；默认 origin 锚点 |
| 22–24 | `orbitRotX/Y/Z` | 浮点 | 弧度 | 公转初角 |
| 25–27 | `orbitRotSpeedX/Y/Z` | 浮点 | 弧度/tick | 公转角速度 |
| 28 | `wholeScale` | 浮点 | 0~1e6 | **几何**缩放（改轨迹，不改贴图） |
| 29–31 | `wholeOffsetX/Y/Z` | 浮点 | — | 形状空间平移初值 |
| 32–34 | `wholeVelX/Y/Z` | 浮点 | — | 每 tick 累加速度（单向） |
| 35–37 | `exprWholeOffsetX/Y/Z` | 公式 | `-` | 可选；覆盖该轴累加，直接按公式求整体平移（如 `0.25*sin(groupT*0.12)`） |

**显示尺寸：** `eval(exprSpatialScale) × eval(exprGlobalScale)`，缺省均为 **1**。

**默认无旋转后缀（可整段复制）：**

```text
- - ~ ~ ~ 0 0 0 0 0 0 ~ ~ ~ 0 0 0 0 0 0 1 0 0 0 0 0 0
```

含义：`exprSpatialScale` `-`、`exprGlobalScale` `-`、默认 pivot、无旋转、无速度、`wholeScale=1`。

**易错：** `exprShapeZ` 与 `colorBundle`、各参数之间**必须有空格**；`colorBundle` 内须写 ` drawDuration:N`（不需动画写 `1`）。

### 世界坐标变换（实现顺序）

记形状点为 \((s_x,s_y,s_z)\)，由 `exprShape*` 求得：

1. **几何缩放：** \(s' = s \cdot wholeScale\)  
2. **自转：** 减 `selfPivot` → 绕 Z/Y/X 用 `selfRot*` 旋转 → 加回 `selfPivot`  
3. **公转：** 减 `orbitPivot` → 绕 Z/Y/X 用 `orbitRot*` 旋转 → 加回 `orbitPivot`  
4. **落位：** \(world = origin + s'' + wholeOffset\)

每 tick：`selfRot* += selfRotSpeed*`，`orbitRot* += orbitRotSpeed*`，`wholeOffset += wholeVel * speedScale`。

### 每 tick 执行顺序（`ShapeParticleGroup.tick`）

```text
1. 组内无存活粒子 → 移除组
2. groupT++；绑定 worldTick、drawProgress
3. 累加 wholeOffset*、selfRot*、orbitRot*
4. 求 global 颜色 / globalScale
5. 对每个粒子：
   a. eval(exprShape*) → shapeX/Y/Z
   b. VicParticleTransform（缩放→自转→公转→origin+offset）
   c. 绑定 pathProgress；求 spatial 色 / 尺寸
   d. color ← spatial × global；按 drawDuration 调制 alpha
6. groupT >= maxAge → 移除全组
```

### 生成时（首帧）

- 对每个 `i ∈ [0, sampleRate-1]` 计算 `t_sample`，求形状与变换，在该世界坐标生成粒子  
- 首 tick 时 `groupT` 变为 1；`drawDuration>0` 时生成后先隐藏，按扫光显现

---

## `/particlevic text` 详解

将字符串按字体**栅格化为粒子点阵**，再作为一组粒子整体平移、自转、公转、变色；**颜色、整体运动、`drawDuration` 扫光**与 `shape` 共用 8 段 `colorBundle` 与自转/公转参数（无 `exprShape*`）。

### 工作原理（简述）

1. 客户端按 `font` 加载字形：  
   - **`default`**：原版 ASCII 8×8 + unihex 16×16（中/日/韩等）  
   - **自定义**：`config/viccolor/fonts/` 下 `.ttf` / `.otf`  
2. 每个实心像素一个粒子；局部坐标以 **`origin` 为文字左上角**（X 右、Y 上）。  
3. 粒子数 = 实心像素数 ÷ `pixelStep²`（非固定 `sampleRate`）。  
4. `shapeX/Y/Z` 为栅格局部坐标；`pathProgress` 沿书写顺序 0→1。

### 参数表（按 Brigadier 输入顺序）

| # | 参数名 | 类型 | 范围 / 默认 | 说明 |
|---|--------|------|-------------|------|
| 1 | `particle` | 资源 ID | — | 同 single / shape |
| 2 | `origin` | `vec3` | — | 文字**左上角**世界锚点 |
| 3 | `textContent` | 字符串 | 非空 | 含空格/中文须加引号 |
| 4 | `font` | 字符串 | — | `default` 或 config 下 TTF 名 |
| 5 | `maxAge` | 整数 | 1~600000 | 可省略 |
| 6 | `speedScale` | 浮点 | 省略 → `1` | 仅乘 `wholeVel*` |
| 7 | `glyphScale` | 浮点 | 省略 → **`0.0625`** | 每字体像素世界长度（1/16 格） |
| 8 | `pixelStep` | 整数 | 1~8，省略 → `1` | 栅格稀疏步长 |
| 9 | `charSpacing` | 浮点 | 省略 → `0` | 字间距（16px em，再 × `glyphScale`） |
| 10 | `lineSpacing` | 浮点 | 省略 → `1` | 行距倍率 |
| 11 | `colorBundle` | 颜色包 | 8 段 + `drawDuration` | 同 shape |
| 12–34 | 尺寸与变换 | — | 同 shape | `exprSpatialScale` `exprGlobalScale` → `selfPivot` … → `wholeVel*` |

**无** `exprShape*`、`sampleStart/End/Rate`。

### 字体 `font`

| 取值 | 说明 |
|------|------|
| `default` | ASCII + unihex CJK；**混排推荐** |
| `PinyonScript-Regular` 等 | `config/viccolor/fonts/` 下 TTF |
| 失败 | 日志警告并回退 `default` |

### 中英混排（`default` 字体）

| 项 | 行为 |
|----|------|
| 字号 | ASCII 自动 **×2** 至 16px em，与 CJK **同高** |
| 垂直 | **底边对齐**（非顶对齐） |
| 字距 | 全角之后：原公式；**半角之后**（英→英、英→中、英后空格）：间距 **×0.5** |

**文本样式（引号内 `textContent`）：**

| 类型 | 写法 | 示例 |
|------|------|------|
| 换行 | `\n`（引号内转义）或真实换行 | `"Line1\nLine2"` |
| 粗体 | `**…**`（成对开关） | `"**VicColor**"` |
| 斜体 | `*…*`（成对开关） | `"*斜体*"` |
| 下划线 | `__…__`（成对开关） | `"__下划线__"` |
| 删除线 | `~~…~~`（成对开关） | `"~~删除~~"` |
| 字面量字符 | 反斜杠转义 | `"\*不是斜体\*"`、`"\\n不是换行"`、`"\_"` |

样式可嵌套，例如 `"**粗体 *粗斜*__下划线__**"`。上述标记均为**开关式**（同一标记再出现一次即关闭）。**不支持** LaTeX 命令写法（如 `\textbf{…}`、`\textit{…}` 等），请勿在命令中使用。

**示例：**

```mcfunction
/particlevic text minecraft:end_rod ~ ~2 ~ "Line1\n**粗体** *斜体* __下划线__ ~~删除~~" default drawDuration:1
```

### 最短命令与推荐写法

```mcfunction
/particlevic text minecraft:end_rod ~ ~2 ~ "Hello" default
```

```mcfunction
/particlevic text minecraft:end_rod ~ ~2 ~ "VicColor" default 600 1 0.0625 1 11 1 _|_|_|_|_|_|_|_ drawDuration:1 - - ~ ~ ~ 0 0 0 0 0 0 ~ ~ ~ 0 0 0 0 0 0 1 0 0 0 0 0 0
```

### 参数索引对照（上例）

```text
… "VicColor"  default  600  1  0.0625  1  11  1   colorBundle   -  -  ~ ~ ~ …  1  0 0 0 0 0 0
   └content─┘ └font┘ └max┘ └spd┘└glyph─┘ └step┘└间距┘ └─8段+drawDuration─┘ └尺寸+自转公转+wholeScale/vel…┘
```

### 书写顺序扫光

```mcfunction
/particlevic text minecraft:end_rod ~ ~2 ~ "VicColor" default 600 1 0.0625 1 0 1 default drawDuration:40 - - ~ ~ ~ 0 0 0 0 0 0 ~ ~ ~ 0 0 0 0 0 0 1 0 0 0 0 0 0
```

### 多行与性能

- 换行：`\n` 或引号内回车。  
- 日文/韩文：同 `default` unihex。  
- 粒子过多时增大 `pixelStep` 或缩短文字；用完 `/particlevic clear`。

---

## `/particlevic pointcloud` 详解

从 **`config/viccolor/pointclouds/`** 读取外部点云（兼容 **color_pointcloud_exporter** 导出的 **PLY / XYZ / CSV**），在客户端转为粒子组；**顶点颜色**来自文件（无颜色时默认为白）。坐标经 **Blender → Minecraft** 变换（X 保持，Y←Z，Z←-Y）后，几何中心对齐 `origin`。

### 文件与路径

| 项 | 说明 |
|----|------|
| 目录 | `.minecraft/config/viccolor/pointclouds/` |
| 兼容目录 | 旧版 `config/viccolor/models/` 下的点云仍可读取 |
| 扩展名 | `.ply`、`.xyz`、`.csv`；命令中可省略扩展名 |
| 示例 | `dragon`、`my_cloud.ply` |

### 命令结构

```text
/particlevic pointcloud <particle> <origin> <pointcloudFile> <maxAge> [可选参数…]
```

**必填：** `particle`、`origin`（点云几何中心锚点）、`pointcloudFile`、`maxAge`（1–600000）。

### 专用参数（`maxAge` 之后，按 Brigadier 顺序）

| 顺序 | 参数 | 默认 | 说明 |
|------|------|------|------|
| — | `speedScale` | `1` | 仅乘 `wholeVel*` |
| — | `modelScale` | `1` | 点云整体缩放（Blender 单位 → 世界） |
| — | `pointStep` | `1` | 加载后每 N 个点取 1 个（运行时抽稀） |
| — | `maxPoints` | `0`（内置上限约 200 万） | 单组最多粒子数 |
| — | `brightness` | `1` | 顶点 RGB 明暗倍率（0=黑，可>1 提亮） |
| — | `drawDuration` | `0` | 逐点显现时长（刻）；`0`=一次全显；**非** `colorBundle` 内参数 |
| — | `exprSpatialScale` `exprGlobalScale` | `-` | 粒子尺寸公式；`-` 或 `_` = 1 |
| — | `selfPivot` … `wholeVel*` | 同 shape | 自转/公转/整体平移；`selfPivot` 默认几何中心 |
| — | `exprWholeOffset*` `exprSelfRot*` | `-` | 公式驱动偏移/自转 |

**无** `colorBundle`；颜色由点云文件顶点色决定，仅受 `brightness` 影响。

### 示例

```mcfunction
/particlevic pointcloud minecraft:end_rod ~ ~1 ~ my_model 600
```

```mcfunction
/particlevic pointcloud minecraft:end_rod ~ ~1 ~ dragon 1200 1 2 4 500000 1 40 - - ~ ~ ~ 0 0 0 0 0 0 ~ ~ ~ 0 0 0 0 0 0 1 0 0 0 0 0 0
```

（`modelScale=2`、`pointStep=4`、`maxPoints=500000`、`brightness=1`、`drawDuration=40`，其余为默认变换。）

---

## `/particlevic model` 详解

从 **`config/viccolor/models/`** 读取 **Wavefront OBJ**，在客户端对三角面做**面积加权随机采样**，生成带顶点/贴图色的粒子组；变换与 `pointcloud` 共用同一套可选尾（含 `brightness`、`drawDuration`）。

### 文件与路径

| 项 | 说明 |
|----|------|
| 目录 | `.minecraft/config/viccolor/models/` |
| 格式 | **`.obj`**（含 `v` / `f`，可选 `vt` 与贴图） |
| FBX | **不支持**；请在 DCC 中导出为 OBJ |
| 扩展名 | 可省略 `.obj` |

### 命令结构

```text
/particlevic model <particle> <origin> <modelFile> <maxAge> [可选参数…]
```

### 专用参数说明

| 参数 | 默认 | 说明 |
|------|------|------|
| `modelScale` | `1` | 模型整体缩放 |
| `pointStep` | `1` | 采样密度步进（越大点越少，与 pointcloud 的「已有点抽稀」含义不同，此处作用于网格采样） |
| `maxPoints` | `0` | 采样上限 |
| `brightness` | `1` | 采样点颜色明暗 |
| `drawDuration` | `0` | 沿 `pathProgress` 逐点显现 |

坐标同样经 Blender→MC 变换，几何中心对齐 `origin`。

### 示例

```mcfunction
/particlevic model minecraft:end_rod ~ ~1 ~ statue 800 1 1 2 300000 1 0
```

---

## `/particlevic image` 详解

从 **`config/viccolor/images/`** 读取位图（**PNG / JPG / JPEG / GIF / BMP / WEBP**），每个**不透明像素**对应一个粒子；图像铺在**竖直 XY 平面**（面向 +Z），几何中心对齐 `origin`。像素坐标以 **MC 像素** 为单位：**1 格 = 16 MC 像素**（与 `text` 的 `glyphScale=0.0625` 一致）。

### 文件与路径

| 项 | 说明 |
|----|------|
| 目录 | `.minecraft/config/viccolor/images/` |
| 透明 | PNG 等 alpha 通道；低于 `alphaThreshold` 的像素不生成粒子 |

### 命令结构

```text
/particlevic image <particle> <origin> <imageFile> <maxAge> [可选参数…]
```

### 专用参数（`maxAge` 之后）

| 顺序 | 参数 | 默认 | 说明 |
|------|------|------|------|
| 1 | `alphaThreshold` | `0.1` | Alpha 下限（0–1），低于此值跳过 |
| 2 | `speedScale` | `1` | 同 pointcloud |
| 3 | `modelScale` | `1` | 在 MC 像素间距上再乘的整体缩放 |
| 4 | `pointStep` | `1` | 对已采样点列再每 N 个取 1 |
| 5 | `maxPoints` | `0` | 点数上限 |
| 6 | `rowSpacing` | `1` | **行间距**（MC 像素）：每隔 N 行取一行 |
| 7 | `colSpacing` | `1` | **列间距**（MC 像素）：每隔 N 列取一列 |
| 8 | `brightness` | `1` | 像素 RGB 明暗 |
| 9 | `drawDuration` | `0` | 逐点显现 |
| 10+ | 变换与公式 | 同 pointcloud | `selfPivot` 默认几何中心 |

**降密度建议：** 大图优先增大 `rowSpacing` / `colSpacing`（如 `8 8` 约降为原来的 1/64），再配合 `pointStep`；`rowSpacing=16` 且 `colSpacing=16` 时约 **每格 1 个粒子**。

### 示例

```mcfunction
/particlevic image minecraft:end_rod ~ ~2 ~ logo 600
```

```mcfunction
/particlevic image minecraft:end_rod ~ ~2 ~ banner 1200 0.1 1 1 1 0 8 8 1 0
```

（`alphaThreshold=0.1`，`rowSpacing=8`，`colSpacing=8`，其余默认；写出 `brightness` 前须按顺序补全前面所有可选项。）

### 与 `text` 的区别

| 项 | `text` | `image` |
|----|--------|---------|
| 内容来源 | 字符串 + 字体栅格 | 外部图片文件 |
| 颜色 | `colorBundle` 8 段公式 | 图片像素 RGB |
| 间距 | `glyphScale`、`pixelStep` | `rowSpacing`、`colSpacing`（MC 像素） |
| 平面 | 文字左上角为 origin | 图像中心为 origin |

---

## 路径绘制动画 `drawDuration`

**`shape` 与 `text`：** `drawDuration` 写在 **`colorBundle` 内**（如 `default drawDuration:20`）。用户只发**一次**指令；模组每 tick 用 `groupT` 推进绘制前沿，视觉效果为光痕沿路径**连续扫过**（shape 沿参数曲线，text 沿栅格书写顺序）。

**`pointcloud` / `model` / `image`：** `drawDuration` 为**独立整数参数**（在 `brightness` 之后），`0` 表示一次全显，`>0` 时按 `pathProgress` 逐点显现。

### 用户怎么写

| 项 | 说明 |
|----|------|
| 参数名 | `drawDuration` |
| 位置 | 写在 **`colorBundle` 同一参数内**，颜色段之后、**空格**再写 `drawDuration:N` |
| 单位 | 游戏刻（tick）；**20 tick ≈ 1 秒** |
| 必填 | 指令里**一旦写出** `colorBundle` 颜色段，就必须带 `drawDuration:N`；不写会语法错误 |
| 不需动画 | 写 **`drawDuration:1`**（约 1 tick 内全显，等同「不要扫光」） |
| 空格 | `drawDuration` 前必须有空格：`default drawDuration:1` ✓，`defaultdrawDuration:1` ✗ |
| single | `drawDuration` 写在 colorBundle 内可过解析，但**扫光仅 shape / text 生效** |
| text | `pathProgress` 沿**栅格顺序**；其它与 shape 相同 |

```text
default drawDuration:1            # 立即全显（推荐默认值）
default drawDuration:20           # 约 1 秒沿曲线画完
_|_|_|_|_|_|_|_ drawDuration:60   # 约 3 秒
t_sample/6.28|0|1|1|_|_|_|_ drawDuration:120
"default drawDuration:60"         # 含空格或特殊字符时整段加引号
```

**推荐时长：**

| drawDuration | 约合时长 | 适用 |
|--------------|----------|------|
| `1` | 极短 | **不需要路径动画时必写** |
| `10`~`20` | 0.5~1 s | 快扫、UI 反馈 |
| `40`~`60` | 2~3 s | 常规展示 |
| `100`~`120` | 5~6 s | 慢速细腻 |

`sampleRate` 越大，曲线越密，扫光越细腻；与 `drawDuration` 独立，可单独调高采样数。

### 时间与进度（唯一时间源：`groupT`）

不新增独立计时器；每 tick **实时**计算（不缓存）：

| 符号 | 何时计算 | 公式 / 说明 |
|------|----------|-------------|
| `pathProgress` | **spawn 时缓存**到每个 `ShapeParticle` | `clamp((t_sample - sampleStart) / (sampleEnd - sampleStart), 0, 1)` |
| `drawFeather` | **组创建时缓存** | `abs(sampleStep) / abs(sampleEnd - sampleStart)` |
| `drawProgress` | **每 tick**（不缓存） | `clamp(groupT / drawDuration, 0, 1)`；`drawDuration≤0` 时恒为 **1** |
| `reveal` | **每 tick** | `(drawProgress - pathProgress) / drawFeather` |

**可见性（只改 alpha，不改坐标与 RGB 计算）：**

| 条件 | 最终 alpha |
|------|------------|
| `reveal ≤ 0` | 0（尚未被前沿扫到） |
| `reveal ≥ 1` | 使用本 tick 求得的 `colorA` |
| 否则 | `colorA × reveal`（连续淡入，避免硬切） |

### 每 tick 执行顺序（与实现对齐）

```text
groupT++
更新 wholeOffset / selfRot / orbitRot（整体运动不暂停）
求 global 颜色
对每个粒子：
  用 t_sample 求 shape → 变换 → 世界坐标
  求 spatial → × global → colorR/G/B/A
  用 t_sample 算 pathProgress，再 modulateDrawAlpha → 写入粒子
```

**禁止：** 用 `sampleIndex`、粒子个数、`i/N` 分段批量显示/隐藏。

### 与其它能力同时开启

| 组合 | 行为 |
|------|------|
| 空间渐变 + 绘制 | 前沿经过处才逐渐露出渐变 |
| `groupT` 时间色 + 绘制 | 已扫到部分继续随 `groupT` 变色 |
| `wholeVel` / `selfRotSpeed` / `orbitRotSpeed` + 绘制 | 整条曲线在运动中「长出来」 |
| `drawDuration:1` | 几乎瞬间全显，无扫光感；其它变色/运动仍可用 |

### 概念示意

```text
参数轴:  sampleStart ●━━━━━━━●━━━━━━━● sampleEnd
                      ↑每个粒子有固定 t_sample

时间轴:  groupT=0        groupT=drawDuration/2    groupT=drawDuration
         drawProgress=0   drawProgress≈0.5         drawProgress=1
         仅起点附近可见    前沿在曲线中部          全路径可见
```

---

## 颜色系统与 `colorBundle`

为避免多个独立的 `-` 被 Brigadier 解析为 `double`，颜色集中在**一个 greedy 参数**内，用 `|` 分段。

| 模式 | `colorBundle` 在命令中的位置 |
|------|---------------------------|
| `single` | 在 `maxAge` 之后、`speedScale` 之前（运动公式须写在 `start` 之后） |
| `shape` | 在 `exprShapeZ` 之后、`exprSpatialScale` 之前 |
| `text` | 在 `lineSpacing` 之后、`exprSpatialScale` 之前 |

### 段数与顺序

| 模式 | 段数 | 顺序 |
|------|------|------|
| `single` | **4** | `colorR \| colorG \| colorB \| colorA` |
| `shape` | **8** | `spatialR \| spatialG \| spatialB \| spatialA \| globalR \| globalG \| globalB \| globalA` |

### 段内占位符

| 写法 | 含义 |
|------|------|
| `_` 或 `-` 或空段 | 该通道公式缺省，求值时为 **1.0** |
| `default`（整包） | 所有通道均为 1.0 |
| `*`（整包） | 同 `default` |

### 语法注意

1. **写出颜色段时，末尾必须带 ` drawDuration:N`**；不需要扫光写 **`drawDuration:1`**  
2. **`drawDuration:N` 只能写在 `colorBundle` 参数内部**：无引号时多为**第二个词**（如 `default drawDuration:1`）；有引号时写在引号内末尾  
3. `colorBundle` 与后续参数**必须有空格**：`0 default drawDuration:1 - -` ✓，`0default` ✗  
4. 含空格或特殊字符须整包加引号：`"default drawDuration:60"`  
5. `shape` 的 8 段中若公式含 `|`，无空格时可单词书写；含空格则须引号包裹整包

### 混合规则（仅 `shape`）

\[
colorR = clamp(spatialR \times globalR),\quad \text{G/B/A 同理}
\]

| 模式 | spatial | global | 效果 |
|------|---------|--------|------|
| 固定色 | 常量 | `_` | 纯色 |
| 时间动画 | `_` | 含 `groupT` | 整组同步变色 |
| 空间渐变 | 含 `t_sample` | `_` | 沿曲线变色 |
| 双重 | 表达式 | 表达式 | 空间 × 时间 |

`single` 无 spatial/global 之分，直接求 `colorR/G/B/A`。

---

## 常用数学换算

| 角度 | 弧度（`selfRot*` / `orbitRot*` / `*RotSpeed*`） |
|------|------------------------------------------|
| 360° | `6.283185307179586` 或 `2*pi` |
| 180° | `3.141592653589793` 或 `pi` |
| 90° | `1.5707963267948966` 或 `pi/2` |
| 45° | `0.7853981633974483` |

| 用途 | 推荐 `sampleStart` | `sampleEnd` | `sampleRate` |
|------|---------------------|-------------|--------------|
| 单位圆 / 正弦周期 | `0` | `6.2831853` | `64`~`128` |
| 双周期螺旋 | `0` | `12.5663706` (`4*pi`) | `96` |

**角速度示例：** 约每 200 tick 转一圈 → `selfRotSpeedY ≈ 0.0314159` rad/tick（写在 `selfRotSpeedY` 位置）。

**空间渐变：** `t_sample/6.2831853` 或 `pathProgress`（text 扫光/渐变）。

---

## 示例命令库

### `single`

**仅运动（默认白）：**

```mcfunction
/particlevic single minecraft:end_rod ~ ~1 ~ ~ ~1 ~ startX startY+sin(localT)*speedScale startZ+localT*speedScale 200 _|_|_|_ drawDuration:1 0.1 -
```

**红色粒子：**

```mcfunction
/particlevic single minecraft:end_rod ~ ~1 ~ ~ ~1 ~ startX startY startZ+localT*0.05 200 1|0|0|1 drawDuration:1 1 -
```

**彩色粒子（`localT` + 尺寸脉动）：**

```mcfunction
/particlevic single minecraft:end_rod ~ ~2 ~ ~ ~2 ~ startX startY+sin(localT*0.08) startZ 300 0.5+0.5*sin(localT*0.2)|0.5+0.5*cos(localT*0.2)|1|1 drawDuration:1 1 0.8+0.2*sin(localT*0.15)
```

**水平圆 + 半透明：**

```mcfunction
/particlevic single minecraft:end_rod ~ ~2 ~ ~ ~2 ~ startX+cos(localT*0.1)*0.5 startY startZ+sin(localT*0.1)*0.5 240 0.2|0.8|1|0.6 drawDuration:1 0.05 -
```

### `shape`

**参数索引（正弦线）：**

```text
… 64  t_sample  sin(t_sample)  0   colorBundle   -  -  ~ ~ ~ …  1  0 0 0 0 0 0
     └sampleRate └─exprShape──────┘ └─color─┘ └尺寸+自转公转+wholeScale/vel…┘
```

**示例 1 — 正弦曲线，静止，默认白：**

```mcfunction
/particlevic shape minecraft:end_rod ~ ~1 ~ 400 1 0 6.2831853 64 t_sample sin(t_sample) 0 default drawDuration:1 - - ~ ~ ~ 0 0 0 0 0 0 ~ ~ ~ 0 0 0 0 0 0 1 0 0 0 0 0 0
```

**示例 1b — 约 3 秒路径绘制：**

```mcfunction
/particlevic shape minecraft:end_rod ~ ~1 ~ 400 1 0 6.2831853 64 t_sample sin(t_sample) 0 default drawDuration:60 - - ~ ~ ~ 0 0 0 0 0 0 ~ ~ ~ 0 0 0 0 0 0 1 0 0 0 0 0 0
```

**示例 1c — 约 1 秒绘制 + 空间渐变：**

```mcfunction
/particlevic shape minecraft:end_rod ~ ~1 ~ 300 1 0 6.2831853 64 t_sample sin(t_sample) 0 t_sample/6.2831853|0|1-t_sample/6.2831853|1|_|_|_|_ drawDuration:20 - - ~ ~ ~ 0 0 0 0 0 0 ~ ~ ~ 0 0 0 0 0 0 1 0 0 0 0 0 0
```

**示例 2 — 圆环 + 绕 Y 自转（`selfRotSpeedY=0.02`）：**

```mcfunction
/particlevic shape minecraft:end_rod ~ ~2 ~ 500 1 0 6.2831853 72 cos(t_sample) sin(t_sample) 0 _|_|_|_|_|_|_|_ drawDuration:1 - - ~ ~ ~ 0 0 0 0 0 0.02 0 ~ ~ ~ 0 0 0 0 0 0 1 0 0 0 0 0 0
```

**示例 3 — 参数红→蓝空间渐变：**

```mcfunction
/particlevic shape minecraft:end_rod ~ ~1 ~ 400 1 0 6.2831853 64 t_sample sin(t_sample) 0 t_sample/6.2831853|0|1-t_sample/6.2831853|1|_|_|_|_ drawDuration:1 - - ~ ~ ~ 0 0 0 0 0 0 ~ ~ ~ 0 0 0 0 0 0 1 0 0 0 0 0 0
```

**示例 4 — 整组 `groupT` 脉动：**

```mcfunction
/particlevic shape minecraft:end_rod ~ ~1.5 ~ 360 1 0 6.2831853 48 t_sample sin(t_sample) 0 _|_|_|_|0.5+0.5*sin(groupT*0.15)|0.5+0.5*sin(groupT*0.15)|1|1 drawDuration:1 - - ~ ~ ~ 0 0 0 0 0 0 ~ ~ ~ 0 0 0 0 0 0 1 0 0 0 0 0 0
```

**示例 5 — 空间 + 时间变色 + 缓慢漂移（`wholeVelX=0.01`）：**

```mcfunction
/particlevic shape minecraft:end_rod ~ ~1 ~ 500 1 0 6.2831853 64 t_sample sin(t_sample) 0 t_sample/6.2831853|0.5|1-t_sample/6.2831853|1|0.6+0.4*sin(groupT*0.12)|0.6+0.4*cos(groupT*0.12)|1|1 drawDuration:1 - - ~ ~ ~ 0 0 0 0 0 0 ~ ~ ~ 0 0 0 0 0 0 1 0.01 0 0 0 0 0 0
```

**示例 6 — 螺旋线上移（`wholeVelY=0.02`）：**

```mcfunction
/particlevic shape minecraft:end_rod ~ ~0.5 ~ 360 0.5 0 12.5663706 96 t_sample*0.08*sin(t_sample) t_sample*0.04 t_sample*0.08*cos(t_sample) _|_|_|_|_|_|_|_ drawDuration:1 - - ~ ~ ~ 0 0 0 0 0 0 ~ ~ ~ 0 0 0 0 0 0 1 0 0 0.02 0 0 0
```

### `text`

**内置预设同款：**

```mcfunction
/particlevic text minecraft:end_rod ~ ~2 ~ "VicColor" default 600 1 0.0625 1 11 1 _|_|_|_|_|_|_|_ drawDuration:1 - - ~ ~ ~ 0 0 0 0 0 0 ~ ~ ~ 0 0 0 0 0 0 1 0 0 0 0 0 0
```

**左右摆动（`exprSelfRotY` 倾斜摇摆）：**

```mcfunction
/particlevic text minecraft:end_rod ~ ~2 ~ "Swing" default 260 1 0.0625 1 0 1 default drawDuration:1 - - ~ ~ ~ 0 0 0 0 0 0 ~ ~ ~ 0 0 0 0 0 0 1 0 0 0 0 0 0 - - - - 0.25*sin(groupT*0.12) -
```

**减速上浮并停住（`exprWholeOffsetY` 三次缓动 + 同步淡入）：**

```mcfunction
/particlevic text minecraft:end_rod ~ ~1 ~ "上浮停住" default 400 1 0.0625 1 0 1 _|_|_|_|_|_|_|1-pow(1-groupT/(groupT+60),3) drawDuration:1 - - ~ ~ ~ 0 0 0 0 0 0 ~ ~ ~ 0 0 0 0 0 0 1 0 0 0 0 0 0 - 1.5*(1-pow(1-groupT/(groupT+60),3)) - - - -
```

**中文 + `pathProgress` 渐变：**

```mcfunction
/particlevic text minecraft:end_rod ~ ~2 ~ "你好" default 400 1 0.0625 1 0 1 pathProgress|0|1-pathProgress|1|_|_|_|_ drawDuration:1 - - ~ ~ ~ 0 0 0 0 0 0 ~ ~ ~ 0 0 0 0 0 0 1 0 0 0 0 0 0
```

**中英混排：**

```mcfunction
/particlevic text minecraft:end_rod ~ ~2 ~ "Hello你好" default drawDuration:1 - - ~ ~ ~ 0 0 0 0 0 0 ~ ~ ~ 0 0 0 0 0 0 1 0 0 0 0 0 0
```

**自定义 TTF（仅拉丁）：**

```mcfunction
/particlevic text minecraft:end_rod ~ ~2 ~ "Hello" PinyonScript-Regular drawDuration:1 - - ~ ~ ~ 0 0 0 0 0 0 ~ ~ ~ 0 0 0 0 0 0 1 0 0 0 0 0 0
```

### `pointcloud` / `model` / `image`

**点云（最简）：**

```mcfunction
/particlevic pointcloud minecraft:end_rod ~ ~1 ~ my_cloud 600
```

**OBJ 模型 + 抽稀：**

```mcfunction
/particlevic model minecraft:end_rod ~ ~1 ~ statue 800 1 1 2 300000 1 0
```

**位图 Logo（行列间距 8 MC 像素，约降为 1/64 密度）：**

```mcfunction
/particlevic image minecraft:end_rod ~ ~2 ~ logo 600 0.1 1 1 1 0 8 8 1 0
```

### `effect`（Python 特效）

```mcfunction
/particlevic effect heart minecraft:end_rod ~ ~1 ~
/particlevic effect spiral minecraft:end_rod ~ ~2 ~ 400
/viccolor reload_effects
```

---

## `.pvic` 预设文件（概要）

`.pvic` 是 VicColor **粒子预设**的 JSON 配置文件：在预设菜单中选中后，会给予一个可放置的预设物品，右键可在世界中放下**已写好 `command` 的命令方块**。

- **一个文件 = 一个预设**，后缀必须为 `.pvic`
- **`command` 必须先在游戏内或文档中拼好**，再整行写入 JSON（参数顺序见上文「命令总览」）
- 可参考作者提供的 `VicColor-pvic文件/` 目录中的范例（如 `正弦动画.pvic`），复制到 `custom/` 使用

完整编写步骤、字段说明、安装与 reload、缩略图与示例见文末 **[附录：`.pvic` 文件编写教程](#附录pvic-文件编写教程)**。

---

## 配置文件一览

| 文件 | 作用 |
|------|------|
| `config/viccolor_gpu.properties` | GPU Compute、LOD、质量档、零读回、perf 日志等（**P4–P7 核心**） |
| `config/viccolor_script.properties` | Python 引擎：预热延迟、预编译、队列上限、simHz |
| `config/viccolor_cpu.properties` | CPU 粒子并行 tick 阈值 |
| `config/viccolor/effects/` | Python 特效脚本（`.py`） |
| `config/viccolor/pointclouds/` | 点云 PLY / XYZ / CSV |
| `config/viccolor/models/` | OBJ 模型 |
| `config/viccolor/images/` | 位图 PNG / JPG 等 |
| `config/viccolor/fonts/` | 自定义 TTF / OTF（`text` 用） |
| `config/viccolor/presets/custom/` | 自定义 `.pvic` 预设 |
| `config/viccolor/custom/` | 预设相关自定义资源 |

### `config/viccolor_gpu.properties` 要点

首次启动自动生成。按 **F3+T** 重载资源时会重新读取（或通过代码 `VicGpuComputeConfig.reload()`）。

| 键 | balanced 默认 | 说明 |
|----|---------------|------|
| `quality_preset` | `balanced` | `low` / `balanced` / `high` / `ultra`；映射多项 GPU 开关与 LOD 距离 |
| `enable_sim_zero_readback` | `true` | 公式 GPU sim 零读回（跳过 tick 全量 SSBO download） |
| `enable_sim_ping_pong` | `true` | 双 SSBO ping-pong（零读回时自动需要） |
| `enable_gpu_draw_ssbo_sample` | `true` | Sodium 下 SSBO draw（P6，`drawSync=0`） |
| `enable_refresh_gpu_transform` | `true` | Refresh 点云 GPU transform（`path=refresh-gpu`） |
| `enable_effect_lod` | `true` | 特效级 LOD（D₁ 停 draw，D₂ 停 sim） |
| `effect_lod_draw_distance` | `96` | D₁（米）；high=128，ultra=160 |
| `effect_lod_sim_distance` | `160` | D₂（米）；high=192，ultra=256 |
| `enable_script_static_compile` | `true` | 大批量 Refresh 脚本（如 bench12k）静态编译 |
| `enable_perf_logging` | `true` | 每 10 s 输出 `VicColor perf:` |
| `vram_budget_mb` | `256` | 粒子 SSBO 显存预算（high=384，ultra=512） |

**质量档 LOD 距离对照：**

| preset | D₁ draw | D₂ sim | VRAM |
|--------|---------|--------|------|
| low | LOD 关 | LOD 关 | 128 MB |
| balanced | 96 m | 160 m | 256 MB |
| high | 128 m | 192 m | 384 MB |
| ultra | 160 m | 256 m | 512 MB |

单项 `enable_*` 可覆盖 preset 映射。完整矩阵见 [../../docs/roadmap/P7-LOD参考.md](../../docs/roadmap/P7-LOD参考.md)。

---

## 限制与排错

| 现象 | 可能原因 |
|------|----------|
| Python `effect` 无粒子 | Script Engine 预热失败；查 `latest.log`；确认使用完整 JAR；`enable_graal_engine_cache=false` |
| GPU 路径异常 / drawSync>0 | `/viccolor gpu_audit`；Sodium 下期望 `drawSync=0`；检查 `quality_preset` 与 `enable_gpu_draw_ssbo_sample` |
| 远距特效仍全量绘制 | 确认 `enable_effect_lod=true`；perf 行应出现 `lodSim≥1` 或 `lodFrozen≥1` |
| `effect` 提示引擎不可用 | 进世界后等待就绪，或看日志中 `failed to warm up` 具体异常 |
| 语法错误在颜色包 | 写出了 `colorBundle` 但**未写** ` drawDuration:N`；或参数粘连（`0default`） |
| `exprSpatialScale` 为 `0` | 粒子不可见；应写 **`-`** 或 **`_`**（=1） |
| 左右摆动没动 / 不像在摆 | 误用 `wholeOffsetX`（固定偏移）或 `exprWholeOffsetX`（整段平移）；招牌式摇摆应写 **`exprSelfRotY`** 如 `- - - - 0.25*sin(groupT*0.12) -` |
| 旋转乱飞 / 形状飞出 | 误用世界坐标作 `selfPivot`/`orbitPivot`；shape 用 `~ ~ ~` 或 `0 0 0`，勿用执行者位置 |
| 中英混排字大/字小/顶对齐 | 须 `font default`；新版已底对齐+半角字距减半；重新编译模组 |
| single 运动不对 | 运动公式须写在 **`start` 之后**，再写 `maxAge`、颜色等 |
| 公式含 `%` | 公式引擎**不支持** `%` 取模 |
| shape 只显示一个点、在 origin 不动 | `exprShape*` 含 `min`/`max` 但**旧版模组未注册**（编译失败→坐标全 0，48 点叠成一点）；空心方框样例即此；**更新模组**后重试 |
| 绘制「一段段跳出」 | 粒子太稀；增大 `sampleRate` |
| 绘制过慢/过快 | 调整 `drawDuration`（20 tick≈1s）；与 `maxAge` 无关 |
| 只有起点闪一下 | `sampleStart==sampleEnd`；检查采样区间 |
| 联机无效果 | 客户端未装模组；或版本不一致 |
| `text` 显示方块 / 问号 | 字体无该字形；中文请用 `default`；检查 `font` 文件名与路径 |
| `text` 仍是原版字体 | TTF 未找到或栅格失败；看日志；`font` 勿写成 `xxx.ttf.ttf` |
| `text` 卡顿 | 粒子过多；增大 `pixelStep` 或 `glyphScale`，缩短文字 |
| `pointcloud` 无显示 | 文件不在 `pointclouds/` 或扩展名不支持；看客户端日志 |
| `model` 无显示 | 非 OBJ、或 FBX 未导出；网格无三角面 |
| `image` 过密 / 卡顿 | 增大 `rowSpacing`、`colSpacing`（如 `8 8` 或 `16 16`），或 `pointStep`、`maxPoints` |
| `image` 全透明 | 降低 `alphaThreshold`；检查 PNG alpha |

**其它限制：**

- 仅支持简单粒子类型（如 `minecraft:end_rod`、`minecraft:flame`），带 NBT 的复杂粒子不支持  
- 粒子效果在**客户端**显示；服务端只转发指令  
- `shape` 的 `sampleRate` 建议不超过 **2048**；`text` 粒子数随字数与 `pixelStep` 增长  
- `pointcloud` / `model` / `image` 在**客户端**加载文件并生成粒子，联机时服务端与客户端均需安装模组且版本一致  
- 大图/高密度点云易卡顿；用完请 `/particlevic clear`

---

## 附录：`.pvic` 文件编写教程

本附录面向**地图作者与数据包作者**，说明如何编写、安装与调试 `.pvic` 预设。正文前文已讲解 `/particlevic` 各参数含义，此处侧重 **JSON 文件本身** 与**落地流程**。

### 1. `.pvic` 是什么

| 项 | 说明 |
|----|------|
| 格式 | 纯 **JSON 文本**（UTF-8），不加密、不压缩 |
| 作用 | 定义预设名称、完整 `/particlevic` 命令、命令方块类型、菜单图标等 |
| 游戏内入口 | 输入 `/vicpreview menu` 打开 **VicColor 粒子预设菜单**，点击条目获得预设物品 |
| 放置结果 | 右键放置 → **命令方块**，自动填入 `command`；默认需**红石**触发（除非 `alwaysActive: true`） |

### 2. 文件放在哪里

| 类型 | 路径 | 说明 |
|------|------|------|
| **玩家自定义（常用）** | `.minecraft/config/viccolor/presets/custom/` | 放入 `.pvic` 后执行 `/particlevic preset reload` 或重进世界 |
| **参考范例** | 模组发布包或作者提供的 `VicColor-pvic文件/` 目录 | 复制 `.pvic` 到上方 `custom/` 即可使用 |

`custom/` 下支持子文件夹；文件名（不含扩展名）作为内部 `fileStem`，用于缩略图等资源解析。

### 3. JSON 字段说明

#### 3.1 必填字段

```json
{
  "name": "显示名称",
  "command": "/particlevic single|shape|text ...",
  "blockType": "pulse",
  "icon": "minecraft:string"
}
```

| 字段 | 类型 | 说明 |
|------|------|------|
| `name` | 字符串 | 预设菜单与物品显示名 |
| `command` | 字符串 | **完整一行**可执行命令；须与当前模组版本参数顺序一致（见「命令总览」） |
| `blockType` | 字符串 | 仅允许 `pulse`（脉冲）、`repeat`（循环）、`chain`（连锁） |
| `icon` | 字符串 | 物品 ID，如 `minecraft:string`、`minecraft:nether_star` |

#### 3.2 可选字段

| 字段 | 类型 | 默认 | 说明 |
|------|------|------|------|
| `tag` | 字符串 | `"pattern"` | 菜单筛选：`"pattern"`（图案）、`"animation"`（动画）、`"text"`（文本） |
| `conditional` | 布尔 | `false` | 放置的命令方块是否为「条件」模式 |
| `alwaysActive` | 布尔 | `false` | `true` = 常开（不需红石）；`false` = 需红石信号 |

JSON **不要**写注释；不要包在数组里（一个文件一个对象）。

### 4. 编写 `command` 的推荐流程

1. **先在聊天栏或命令方块里试通** `/particlevic ...`，确认粒子效果与语法无误。  
2. **复制整条命令**（含开头的 `/particlevic`）到 `.pvic` 的 `command` 字段，用双引号包裹。  
3. 若 `command` 内含双引号（如复杂 `colorBundle`），须对 JSON 内双引号转义：`\"`。  
4. 对照下文「参数顺序速查」与「可省略参数」检查，避免旧版顺序或漏参。

#### 4.1 参数顺序速查（与 Brigadier 一致）

**single（必填：`particle` `origin` `start`；其余自 `maxAge` 起均可省略）：**

```text
/particlevic single <particle> <origin> <start>
    [<exprCurrentX> <exprCurrentY> <exprCurrentZ>
     <maxAge> <speedScale> <colorBundle> <exprParticleScale>
     <orbitPivot> … <wholeVelZ>]
```

**注意：** Brigadier 输入顺序为 **`start` 后先写运动三轴**，再写 `maxAge`、`speedScale`、`colorBundle` 等。

**shape（必填 `particle` `origin`）：**

```text
/particlevic shape <particle> <origin>
    [<maxAge> <speedScale> <sampleStart> <sampleEnd> <sampleRate>
     <exprShapeX> <exprShapeY> <exprShapeZ> <colorBundle>
     <exprSpatialScale> <exprGlobalScale>
     <selfPivot> <selfRotX> <selfRotY> <selfRotZ>
     <selfRotSpeedX> <selfRotSpeedY> <selfRotSpeedZ>
     <orbitPivot> <orbitRotX> <orbitRotY> <orbitRotZ>
     <orbitRotSpeedX> <orbitRotSpeedY> <orbitRotSpeedZ>
     <wholeScale> <wholeOffsetX> <wholeOffsetY> <wholeOffsetZ>
     <wholeVelX> <wholeVelY> <wholeVelZ>
     [<exprWholeOffsetX> <exprWholeOffsetY> <exprWholeOffsetZ>
      <exprSelfRotX> <exprSelfRotY> <exprSelfRotZ>]]
```

**text（必填四项 + 可选后缀同 shape 变换段）：**

```text
/particlevic text <particle> <origin> <textContent> <font>
    [<maxAge> <speedScale> <glyphScale> <pixelStep> <charSpacing> <lineSpacing>
     <colorBundle>
     <exprSpatialScale> <exprGlobalScale>
     <selfPivot> … <wholeVelZ>
     [<exprWholeOffsetX> <exprWholeOffsetY> <exprWholeOffsetZ>
      <exprSelfRotX> <exprSelfRotY> <exprSelfRotZ>]]
```

**注意：**

- `colorBundle` 内**必须**含 ` drawDuration:N`（不需动画写 `1`）。  
- `exprSpatialScale` / `exprGlobalScale` 缺省为 **1**（`-`），**勿写 0**。  
- `wholeScale` 改轨迹几何；贴图大小用尺寸公式 / `glyphScale`（text）。

#### 4.2 省略 `maxAge` 及之后时的默认值

| 项 | single 默认 | shape 默认 | text 默认 |
|----|-------------|------------|-----------|
| `maxAge` | 原版粒子寿命 | 同左 | 同左 |
| `colorBundle` | 整段省略 → 不透明白 | 整段省略 → 不透明白 | 同左 |
| 自行写出颜色段时 | 须带 ` drawDuration:1`（或更大 N） | 同左 | 同左 |
| `speedScale` | `1` | `1` | `1` |
| 运动/形状 | `startX/Y/Z` 静止 | `t_sample` / `sin(t_sample)` / `0`，64 点 | 由字体栅格（无 shape 公式） |
| `glyphScale` 等 | — | — | `0.0625` / `pixelStep=1` / 间距 `0` / 行距 `1` |
| `rotCenter` / 旧 13 数字 | 已改为 `selfPivot` + 自转/公转 + `wholeScale`/`wholeVel`（见「命令总览」默认后缀） |
| 尺寸公式 | `-` / `-`（=1） |

**最短 shape 示例（仅必填）：**

```mcfunction
/particlevic shape minecraft:end_rod ~ ~ ~
```

### 5. 完整示例文件

#### 5.1 shape · 正弦动画（内置同款，带路径绘制）

对应仓库 `粒子模组/VicColor-pvic文件/正弦动画.pvic`：

```json
{
  "name": "正弦动画",
  "command": "/particlevic shape minecraft:end_rod ~ ~1 ~ 400 1 0 6.2831853 64 t_sample sin(t_sample) 0 default drawDuration:10 - - ~ ~ ~ 0 0 0 0 0 0 ~ ~ ~ 0 0 0 0 0 0 1 0 0 0 0 0 0",
  "blockType": "pulse",
  "icon": "minecraft:string",
  "tag": "animation"
}
```

- `drawDuration:10`：约 0.5 秒沿曲线画出（写在 `colorBundle` 内）。  
- 末尾 `- -`：空间/全局尺寸倍率为 1。  
- `blockType: pulse`：单次红石脉冲执行一次。

#### 5.2 single · 彩色浮动（彩虹色 + 轻微上下浮动）

```json
{
  "name": "彩色浮动粒子",
  "command": "/particlevic single minecraft:end_rod ~ ~1 ~ ~ ~1 ~ startX startY+sin(localT*0.12)*0.08 startZ 200 \"0.5+0.5*sin(localT*0.12)|0.5+0.5*sin(localT*0.12+2.094)|0.5+0.5*sin(localT*0.12+4.188)|1 drawDuration:1\" 0.02 -",
  "blockType": "pulse",
  "icon": "minecraft:nether_star",
  "tag": "pattern"
}
```

参数顺序：`start` 后 **`exprCurrentX/Y/Z`（运动三轴）** → `maxAge` → `colorBundle`（含 `\|` 分段与末尾 ` drawDuration:1`，整段加 `\"` 引号）→ `speedScale` → `exprParticleScale`（`-` = 1）。

#### 5.3 text · VicColor 标题（内置同款）

```json
{
  "name": "VicColor文本",
  "command": "/particlevic text minecraft:end_rod ~ ~2 ~ \"VicColor\" default 600 1 0.0625 1 11 1 _|_|_|_|_|_|_|_ drawDuration:1 - - ~ ~ ~ 0 0 0 0 0 0 ~ ~ ~ 0 0 0 0 0 0 1 0 0 0 0 0 0",
  "blockType": "pulse",
  "icon": "minecraft:oak_sign",
  "tag": "text"
}
```

- `tag: "text"`：预设菜单漏斗筛选「文本」、列表名称显示为金色。  
- `charSpacing=11`：内置预设字距；可按地图改 `~ ~2 ~` 等 origin。

#### 5.4 repeat · 回旋动画（single 螺旋轨迹）

对应 `粒子模组/VicColor-pvic文件/回旋动画.pvic`：

```json
{
  "name": "回旋动画",
  "command": "/particlevic single minecraft:end_rod ~ ~1 ~ ~ ~1 ~ startX+sin(localT*0.22)*(localT*0.02) startY+cos(localT*0.22)*(localT*0.02) startZ+sin(localT*0.11)*(localT*0.02) 240 0.11 1|1|1|1 drawDuration:1 -",
  "blockType": "repeat",
  "icon": "minecraft:string",
  "tag": "animation"
}
```

- **运动三轴必须紧接 `start` 之后**；`blockType: repeat` 适合持续刷新。

### 6. 安装自定义预设（玩家）

1. 关闭游戏或先备份存档。  
2. 将 `xxx.pvic` 复制到：  
   `实例目录/config/viccolor/presets/custom/`  
   （可在预设菜单中点击「打开自定义粒子预设文件夹」直达。）  
3. 游戏内执行：`/particlevic preset reload`  
4. 打开粒子预设菜单，在「自定义」分类中应能看到新预设（浅绿色名称）。  
5. 取出预设物品，在目标位置右键放置命令方块，用红石测试。

**缩略图（可选）：** 在 `custom/` 目录放置与预设同名的 `xxx.png`（如 `正弦动画.pvic` 配 `正弦动画.png`），菜单中会显示预览图；缺失则显示占位图。

### 7. 自检清单（写完后逐项核对）

- [ ] JSON 可被解析（无尾逗号、引号配对）  
- [ ] 四个必填字段齐全，`blockType` 拼写正确  
- [ ] `command` 以 `/particlevic single`、`shape`、`text`、`pointcloud`、`model`、`image` 或 `effect` 开头  
- [ ] 粒子 ID 为 `SimpleParticleType`（推荐 `minecraft:end_rod`）  
- [ ] shape：`colorBundle` 在 `exprShapeZ` 之后；含 ` drawDuration:N`  
- [ ] shape / text：`colorBundle` 后为 `- -` 与自转/公转参数（非旧版 `rotCenter`+13 数字）  
- [ ] `exprSpatialScale` 为 `-` 或公式，**不是 0**  
- [ ] single：运动三轴在 `start` 之后  
- [ ] text：`textContent` 含空格或中文时已加引号；`font` 拼写正确  
- [ ] 已在游戏内试跑同一条命令，效果与预期一致  
- [ ] 自定义预设已 `preset reload` 或重启客户端  

### 8. 常见错误

| 现象 | 原因与处理 |
|------|------------|
| 菜单里没有预设 | 路径错误、未 `.pvic` 后缀、未 reload |
| 取出物品无法放置 | 非创造/无权限；命令方块被其他模组拦截 |
| 命令方块内容为空或截断 | JSON 未转义；`command` 被换行截断 |
| 语法错误在颜色包附近 | 写出颜色段但未写 ` drawDuration:1`；或 `0default` 粘连；或 `drawDuration` 写在命令末尾 |
| 效果与试命令时不一致 | `.pvic` 中命令与游戏内测试时不一致 |

## 许可与作品分享

VicColor 2.0.0 的模组程序采用 [GPLv3（仅本版）](../../LICENSE)，附 [Minecraft 链接例外](../../docs/licensing/Minecraft-linking-exception.txt)。分享内置作品改编时，请参照[分层授权与署名示例](../../docs/licensing/README.md)。
