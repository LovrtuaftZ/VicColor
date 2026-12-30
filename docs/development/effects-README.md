# VicColor Python 粒子特效编写指南

随包的 5 个 Python 示例及本页原创示例代码适用 [MIT](../licensing/MIT.txt)。分享副本时保留版权和许可声明。你自行编写的独立脚本可自行选择许可。引用内置作品、复制宿主实现时另见[授权边界](../licensing/README.md)。脚本执行确认只管理本机运行权限。

> 本文档专门说明 **Script Engine**（GraalPy）如何用 Python 编写粒子效果。  
> [2.0 游戏内创作](viccolor-2.md) · [原有公式与预设指令](viccolor-particles.md#现有公式和外部素材)

---

## 运行前确认

**加载脚本时会执行顶层 Python 代码。** 从整合包、别人分享的工程或网络获得脚本时，先阅读代码并核对来源。授权意味着你已评估并接受运行此文件的风险。主机接口受到限制，脚本仍可能引起卡顿或资源消耗。若不确定，请按 Esc 或拒绝。

- 确认框会显示文件名与 SHA-256 的前 12 位。首次提示可能在进入世界后预载时出现，也可能在首次调用或重载时出现。服务器不能代替本机作出选择。
- 勾选「对此版本不再显示」可在本机记住允许或拒绝，未勾选时仅本次连接有效。Esc 视为本次拒绝。文件改名或修改后需要重新确认，即使修改时间相同。
- 选择记录位于用户目录的 `.viccolor/script-consent-v1/`，使用目录、文件名和内容的摘要，不保存路径原文、玩家 UUID 或脚本正文。不要分享此目录。输入 `/vcscript reset` 会停止当前脚本发射器、清除本实例的选择并重新检查。
- 官方内置脚本及内容相同的副本无需授权。若同名外部脚本被拒绝，会回到随包示例。不会覆盖你修改过的脚本。
- 如果只希望按需加载，可在 `config/viccolor_script.properties` 将 `preload_effects_on_ready` 设为 `false`。调用和手动重载仍会检查授权。

## 1. 五分钟上手

1. 在 `.minecraft/config/viccolor/effects/` 新建 `my_effect.py`
2. 写入：

```python
import math

def emit(ctx):
    ctx.spawn(0, 1, 0, 0, 0.02, 0, 0xFFFFFF, 0.2, 40)
```

3. 进入世界，等待引擎就绪。在提示中核对 `my_effect.py` 的来源，确定信任后选「允许运行」。
4. 执行：

```mcfunction
/particlevic effect my_effect minecraft:end_rod ~ ~1 ~
```

5. 修改脚本后：

```mcfunction
/viccolor reload_effects
```

---

## 2. 文件与命名

| 项 | 规则 |
|----|------|
| 目录 | `config/viccolor/effects/` |
| 扩展名 | `.py` |
| 特效 ID | 文件名去掉 `.py`，如 `heart.py` → ID `heart` |
| 命令引用 | `/particlevic effect heart ...`（无需写 `.py`） |
| 子目录 | **不支持**；请把脚本平铺在 `effects/` 根目录 |
| 内置示例 | 首次缺失时自动解压 `heart`、`spiral`、`circle`、`beam`、`bench12k`，**已存在则不覆盖** |
| 模块隔离 | 每个特效在独立 Python 模块命名空间运行，全局变量互不干扰 |

**加载失败常见原因：** 未定义 `emit(ctx)`、语法错误、文件不在 `effects/` 目录。

---

## 3. 运行模型（必读）

理解下面流程，才能写出「动起来」而不是「闪一下」的效果。

```
/particlevic effect …  →  创建「发射器」(Emitter)
         ↓
每 script 仿真步（默认 20 步/秒，可调）对每个发射器调用一次 emit(ctx)
         ↓
emit 内多次 ctx.spawn(...)  →  本步新生成的粒子
         ↓
Java VicParticle 每仿真步更新位置（x+=vx …）并渲染 GPU 粒子
```

| 概念 | 含义 |
|------|------|
| **发射器** | 一次 `effect` 命令创建一个发射器，固定在命令给出的 `origin` |
| **`emit(ctx)`** | 每个 **script 仿真步**调用**一次**；应用在这里 `spawn` 的粒子 |
| **粒子** | `spawn` 创建后独立存活 `lifetime` 个仿真步；**不会**在下一步再次由 Python 更新 |
| **`maxTicks`** | 发射器寿命（**仿真步**数，非 MC 游戏 tick）；`0` = 不限 |
| **仿真频率** | 默认 **20 Hz**；`/viccolor simhz` 只提高 emit/物理**仿真步频**（更顺滑），**不改变**肉眼动画速度 |
| **坐标** | `spawn` 的 `x,y,z` 为相对 `origin` 的**局部偏移**（格 block） |
| **线程** | `emit` 在后台 worker 执行；`spawn` 结果在主线程应用 |

**设计含义：**

- 想**持续喷射**：每个 tick 在 `emit` 里 `spawn` 新粒子（见内置 `heart`）。
- 想**静态点阵/图案**：每 tick 重 `spawn` 同一几何，但须 **`vx=vy=vz=0`** 且 **`lifetime=1`**（刷新令牌：每 **渲染帧** 同步 emit 一次 + in-place 帧缓冲，与 simHz 解耦）
- **运动**靠 `vx,vy,vz`（格/tick），不是每 tick 改坐标；Python 不负责已生成粒子的位移。

---

## 4. 入口函数

### `emit(ctx)` — 必填

```python
def emit(ctx):
    ...
```

| 要求 | 说明 |
|------|------|
| 函数名 | 必须为 `emit` |
| 参数 | 单个参数 `ctx`（`EmitterContext`） |
| 返回值 | 忽略（应无返回值或 `None`） |
| 调用频率 | 每个活动发射器每 tick 一次 |
| 副作用 | 仅允许通过 `ctx.spawn(...)` 产生粒子 |

模块顶层可定义常量、辅助函数、`import math` 等；**不要**依赖其它 `.py` 文件的 `import`（当前版本未提供包路径）。

---

## 5. `ctx` 接口参考（EmitterContext）

以下为 GraalPy 可调用的 **Java 导出** 成员。区分大小写。

### 5.1 属性（只读或每 tick 更新）

| 成员 | Python 类型 | 说明 |
|------|-------------|------|
| `ctx.time` | `float` | **墙钟经过秒数**（自上次 `/particlevic clear`）；与 `simHz` 无关，用于角速度/频率 |
| `ctx.tick` | `int` | 脚本仿真步计数（非 MC `worldTick`） |
| `ctx.sim_hz` | `int` | 当前仿真刷新率（Hz），只读 |
| `ctx.random` | `java.util.Random` | 确定性随机源；种子随发射器与仿真步变化 |

**随机种子（实现细节）：** `seed = emitter_seed ^ script_tick`，同一发射器在同一步内 `random` 序列可复现。

**角速度与 simhz：** 用 **`ctx.time`**（墙钟秒）写 `sin(t * ω)` 等；提高 `/viccolor simhz` 仅增加采样帧数，**角速度不变**。勿用 `ctx.tick` 驱动角速度（会随 simHz 变化）。

**注意：** `origin` 世界坐标**不**暴露在 `ctx` 上；请用 `spawn` 的局部坐标表达相对位置。

### 5.2 `ctx.spawn(...)` — 核心 API

```python
ctx.spawn(x, y, z, vx, vy, vz, color, size, lifetime)
```

| 参数 | 类型 | 单位 / 范围 | 说明 |
|------|------|-------------|------|
| `x` | `float` | 格（block） | 相对 `origin` 的 X 偏移 |
| `y` | `float` | 格 | 相对 `origin` 的 Y 偏移 |
| `z` | `float` | 格 | 相对 `origin` 的 Z 偏移 |
| `vx` | `float` | 格/仿真步（**20Hz 基准**） | 初速度 X；引擎按当前 simHz 缩放，墙钟速度不变 |
| `vy` | `float` | 格/仿真步（**20Hz 基准**） | 初速度 Y |
| `vz` | `float` | 格/仿真步（**20Hz 基准**） | 初速度 Z |
| `color` | `int` | `0xRRGGBB` | RGB 打包色；非数字时默认 `0xFFFFFF` |
| `size` | `float` | 倍率 | 相对该粒子类型基准贴图尺寸的显示倍率 |
| `lifetime` | `int` | 仿真步（**20Hz 基准**） | **`1` = 刷新令牌**（每渲染帧同步 emit + in-place 缓冲；不随 simHz 叠代）；`>1` 按 simHz 缩放 |

**世界坐标换算：**

```
world_x = origin_x + x
world_y = origin_y + y
world_z = origin_z + z
```

**颜色：**

- 使用十六进制整数：`0xFF4488`（粉）、`0x66CCFF`（青）
- 仅 RGB 有效（24 位）；alpha 在引擎内固定为 **1.0**（不透明）
- 可用位运算拼色：`color & 0xFFFFFF`

**速度示例：**

- `vy = 0.02` → 约每秒向上 0.4 格（20 tick/s）
- `vy = 0.0` → 该轴无初速；之后每 tick 位置不变（无重力）

### 5.3 预留 API（当前版本为占位）

以下方法已挂载，**恒返回空/零**，未来版本可能实现。请勿依赖其返回值。

| 方法 | 签名 | 当前行为 |
|------|------|----------|
| `ctx.noise` | `noise(x, y, z) -> float` | 恒 `0.0` |
| `ctx.player_pos` | `player_pos() -> [float, float, float]` | 恒 `[0.0, 0.0, 0.0]` |
| `ctx.entity_pos` | `entity_pos(uuid: str) -> [float, float, float]` | 恒 `[0.0, 0.0, 0.0]` |
| `ctx.world_time` | `world_time() -> int` | 恒 `0` |

时间驱动请使用 **`ctx.time`** 或 **`ctx.tick`**。

---

## 6. 粒子在 Java 侧的行为

`spawn` 之后由 `VicParticle` 更新（Python 不再介入）：

```text
每 tick:
  x += vx
  y += vy
  z += vz
  age += 1
  if age >= lifetime: 移除粒子
```

| 项 | 说明 |
|----|------|
| 重力 | **无**（当前版本） |
| 阻力 | **无** |
| 碰撞 | **无** |
| 最大粒子数 | 全局限额约 **65536**（超出时丢弃最旧粒子） |
| 最大发射器数 | 约 **256**（超出时移除最早发射器） |
| 推荐粒子类型 | `minecraft:end_rod`（简单粒子，着色明显） |

---

## 7. 游戏命令

### 播放特效

```text
/particlevic effect <effectId> <particle> <origin> [maxTicks]
```

| 参数 | 说明 |
|------|------|
| `effectId` | `effects/` 下脚本 ID |
| `particle` | 资源 ID（Simulated 特效用）；**Refresh 特效忽略贴图**，仅协议兼容 |
| `origin` | 发射器原点，`~` 相对执行者 |
| `maxTicks` | 可选；发射器运行 tick 数，`0` = 不限 |

权限等级 **2**（与 `/particle` 相同）。服务端广播，**客户端**执行 Python 并渲染。

### 热重载

```text
/viccolor reload_effects
```

修改 `.py` 后执行此命令。引擎按实际内容检查变更，外部脚本经过确认后才会加载。

### 仿真频率（仅 Python 特效）

```text
/viccolor simhz              # 显示当前 Hz 与配置默认
/viccolor simhz 60           # 设为 60 仿真步/秒（1–240，会话内有效）
/viccolor simhz reset        # 恢复 config 默认值
/viccolor simhz save         # 将当前值写入 viccolor_script.properties
```

公式类 `/particlevic single|shape|text` 仍使用 MC **20 tick/s** 的 `worldTick`，不受影响。提高 simhz **不会**改变动画播放速度，只提高 SIMULATED 类 Python 特效的采样/物理步频。

### 清空

```text
/particlevic clear
```

清除全部 VicColor 粒子（含公式粒子与 Python 发射器）。

---

## 8. 配置（`config/viccolor_script.properties`）

| 键 | 默认 | 对脚本作者的意义 |
|----|------|------------------|
| `warmup_delay_ticks` | `60` | 进世界后延迟预热；测试可设 `0` |
| `warmup_on_join` | `true` | `false` 时仅首次 `effect` 命令才加载引擎 |
| `preload_effects_on_ready` | `true` | 预热后在后台加载内置与已允许的脚本，其他脚本等待本机确认 |
| `enable_graal_engine_cache` | `false` | CE 版 GraalVM 不支持磁盘缓存，保持 `false` |
| `max_pending_spawns` | `64` | 引擎未就绪时命令队列长度 |
| `script_sim_hz` | `20` | Python 特效仿真频率（Hz）；可用 `/viccolor simhz` 运行时覆盖，`simhz save` 写回 |
| `script_max_steps_per_frame` | `8` | 每渲染帧最多补跑仿真步数（防卡顿后追赶过猛） |

---

## 9. Python 运行时说明

| 项 | 说明 |
|----|------|
| 引擎 | GraalPy（嵌入模组 JAR） |
| 标准库 | 可用 `math`、`random` 等；**建议** `import math` |
| `math.tau` | 运行时可能已注入；为兼容性请写 `TAU = 2 * math.pi` |
| 不支持 | 访问 Minecraft 世界、方块、实体、玩家（除预留占位 API） |
| 不支持 | `import` 其它特效 `.py`、读写磁盘、`requests` 等 |
| 错误 | Python 异常写入 `logs/latest.log`，该 tick 该发射器不生成新粒子 |

---

## 10. 内置示例解读

### `heart.py` — 持续心形

- 每 tick 在参数曲线上采样 48 点并 `spawn`
- `y * scale + 1.2` 将心形抬离原点
- `z` 用 `sin(t*0.5+u)` 做轻微波动
- `vy=0.02` 整体缓慢上浮

### `spiral.py` — 三臂螺旋

- 双重循环：`arms × points`
- 半径随 `progress` 增大，角度随 `ctx.time` 旋转

### `circle.py` — 水平圆环

- XZ 平面圆，`y` 用正弦起伏
- 整圈随 `t` 缓慢旋转

### `beam.py` — 竖直光柱

- `progress` 沿高度插值
- 用位运算构造渐变 RGB（非 HSV 真实现，但视觉效果足够）

---

## 11. 编写模式与模板

### 11.1 每 tick 喷射少量粒子（喷泉）

```python
import math

def emit(ctx):
    t = ctx.time
    for _ in range(5):
        angle = ctx.random.nextDouble() * math.pi * 2
        speed = 0.05 + ctx.random.nextDouble() * 0.05
        ctx.spawn(
            0, 0, 0,
            math.cos(angle) * speed,
            0.1,
            math.sin(angle) * speed,
            0xFFFFAA,
            0.15,
            30,
        )
```

### 11.2 静态图形（点云式刷新）

Python 粒子**生成后坐标不再更新**；若每 tick 在**不同位置**重复 `spawn` 且 `lifetime` 较长、或设置了 `vy` 等初速，旧粒子会留在原处，视觉上像「流线」或拖尾，而非离散点阵。

**推荐写法：** 速度全为 `0`，`lifetime=1`，每 tick 重绘同一几何（仅保留当前帧，每处一颗粒子）：

```python
import math
TAU = 2 * math.pi

def emit(ctx):
    n = 32
    for i in range(n):
        a = (i / n) * TAU
        ctx.spawn(math.cos(a), 0, math.sin(a), 0, 0, 0, 0xFFAA33, 0.2, 1)
```

命令端可用 `maxTicks` 限制发射器寿命：

```mcfunction
/particlevic effect my_ring minecraft:end_rod ~ ~1 ~ 100
```

**完全静止、不需每 tick 动画时：** 仅在首 tick 生成一次，并设较长 `lifetime`：

```python
def emit(ctx):
    if ctx.tick > 1:
        return
    ctx.spawn(0, 1, 0, 0, 0, 0, 0x66CCFF, 0.2, 600)
```

### 11.3 球面均匀点阵（Fibonacci 采样 + 自转）

Fibonacci 球面采样可得到近似均匀的离散点；配合 `vy=0` 与 **`lifetime=1`** 每 tick 刷新，可呈现自转球壳（每处单点）。`lifetime=2` 在慢自转时易叠成双点：

```python
import math
TAU = 2 * math.pi
GOLDEN = (1 + math.sqrt(5)) / 2

def fibonacci_sphere(n):
    pts = []
    for i in range(n):
        theta = TAU * i / GOLDEN
        phi = math.acos(1 - 2 * (i + 0.5) / n)
        pts.append((
            math.sin(phi) * math.cos(theta),
            math.sin(phi) * math.sin(theta),
            math.cos(phi),
        ))
    return pts

POINTS = fibonacci_sphere(240)

def emit(ctx):
    t = ctx.time
    radius = 1.5
    cr, sr = math.cos(t * 0.4), math.sin(t * 0.4)
    for x, y, z in POINTS:
        ctx.spawn(
            (x * cr - z * sr) * radius,
            y * radius + 1.3,
            (x * sr + z * cr) * radius,
            0, 0, 0,
            0x66CCFF,
            0.18,
            1,
        )
```

> **注意：** 本引擎不支持用 Python 更新已生成粒子的位置；动画应通过每 tick 重 `spawn`（`lifetime=1`）或 `vx/vy/vz` 初速实现，而非改坐标。

### 11.4 用 `ctx.time` 做动画（不依赖 `ctx.tick`）

```python
import math

def emit(ctx):
    t = ctx.time
    ctx.spawn(
        math.sin(t) * 2,
        1 + math.cos(t * 1.5) * 0.5,
        0,
        0, 0.01, 0,
        0x66CCFF,
        0.18,
        25,
    )
```

### 11.5 颜色辅助函数

```python
def rgb(r, g, b):
    return (int(r) & 0xFF) << 16 | (int(g) & 0xFF) << 8 | (int(b) & 0xFF)

def emit(ctx):
    ctx.spawn(0, 1, 0, 0, 0.02, 0, rgb(255, 68, 136), 0.2, 40)
```

---

## 12. 性能与限额

| 建议 | 原因 |
|------|------|
| 每 tick `spawn` 控制在数百以内 | 全局粒子上限 65536 |
| 合理设置 `lifetime` | 过长会导致粒子堆积 |
| 调试时用有限 `maxTicks` | 避免发射器永久运行 |
| 大图景拆多个发射器 | 单发射器每 tick 逻辑过重会占 worker 时间 |
| 用完 `/particlevic clear` | 释放 GPU 与内存 |

---

## 12.5 Refresh 点阵回归测试（1.3.0+）与 GPU 路径（1.4.7）

**Refresh 特效**（`lifetime=1` 全帧刷新，如 `sphere3`、`bench12k`）使用专用点渲染通道，**忽略**命令中的粒子贴图类型；颜色与大小由 `ctx.spawn` 的 RGB / `size` 决定。

```mcfunction
/viccolor reload_effects
/particlevic clear
/viccolor simhz 15
/particlevic effect sphere3 minecraft:end_rod ~ ~1 ~
/viccolor simhz 120
/particlevic effect sphere3 minecraft:electric_spark ~ ~1 ~
/particlevic effect bench12k minecraft:end_rod ~ ~1 ~
/viccolor gpu_audit
```

**验收：**

- `latest.log` 出现：`VicColor script emitter active: sphere3 emitMode=REFRESH bootstrap=yes slotCount=240`
- `bench12k` 静态编译：`VicColor script static compile: bench12k refresh points=12000`
- simhz 15 与 120 **视觉一致**（单点、不随 simhz 变化）
- `end_rod` 与 `electric_spark` **视觉相同**（已脱离原版粒子贴图）
- Sodium bench12k 稳态：`path=refresh-gpu`，`cpuTick=0`，`gpu_audit` 中 `drawSync=0`

**GPU 渲染路径（1.4.7，`quality_preset=balanced`）：**

| 通道 | 关光影（Sodium） | 开光影（Iris，默认） | 配置键 |
|------|------------------|----------------------|--------|
| Refresh | `refresh-gpu` | `refresh-buffer` / instanced | `enable_refresh_gpu_transform=true` |
| Billboard / GPU single | `ssbo` 或 `attribute-instanced` | `legacy` | `enable_gpu_draw_ssbo_sample=true` |
| Sim | GPU compute + 零读回 + ping-pong | 同左 | `enable_sim_zero_readback=true` |
| LOD | D₁=96 m 停 draw；D₂=160 m 停 sim | 同左 | `enable_effect_lod=true` |

perf 日志（`enable_perf_logging=true`）示例：

```text
VicColor perf: refresh=12000pt path=refresh-gpu … cpuTick=0.00ms … lodSim=0 lodFrozen=0
```

**`/viccolor gpu_audit` 关键行（P4–P6）：**

```text
readback: calls=0 bytes=0 violations=0 drawSync=0
bufferPool: hits=… misses=… pooled=…
syncBarrier: sim=… refresh=… cull=…
zeroReadback: OK (no particle SSBO glGetBufferSubData)
pingPong draw: OK (draw reads post-compute write buffer)
```

**实验性（默认关闭，单独开启一项测试）：**

```properties
enable_iris_instanced=false       # Iris instancing（P2-4 / P7-6 并行债）
enable_iris_pmb_experimental=false # Iris PMB 试验（P7-6）
enable_viewspace_billboard=false  # VS billboard（P1 待验收）
```

perf 日志含 `route=post-world`（关光影）或 `route=particle-engine`（开光影）；`pmb=` / `triple=` 表示 PMB 与三重缓冲状态。

**Sodium + Iris 建议配置：**

```properties
quality_preset=balanced
# 光影下粒子偏暗/偏透明时可调高（默认 2.5，范围 0.5–8.0）
iris_emissive_strength=3.5
```

**公式单粒子的 GPU 运动预设**　在 `exprCurrentX` 中填写 `@motion:orbit_y`、`@motion:linear_drift` 或 `@motion:spiral_xy`。参数和示例见 [P7 特效作者指南](../roadmap/P7-effect作者指南.md)。

[P7 架构白皮书](../roadmap/P7-架构白皮书.md) · [P7 LOD 参考](../roadmap/P7-LOD参考.md)

---

## 13. 排错

| 现象 | 检查 |
| 完全无粒子 | `latest.log` 搜 `VicColor Script Engine failed`；确认 JAR 完整（~100MB） |
| 命令成功无效果 | 引擎是否 `READY`；是否看到「引擎加载中」后未等待 |
| `effect 'x' could not be loaded` | 文件名、ID、`emit` 是否定义、Python 语法 |
| `Python error` | 日志中的行号与异常；GraalPy 与 CPython 细微差异 |
| 粒子一闪而过 | 增大 `lifetime`；检查 `maxTicks` 是否过小 |
| 粒子越积越多/卡顿 | 减少每 tick `spawn` 数或缩短 `lifetime` |
| 静态图案变成流线/拖尾 | 检查是否每 tick 在变化坐标重生且 `lifetime` 过长；设 `vx=vy=vz=0`，`lifetime=1` 刷新 |
| 自转点阵变流线 | 刷新式须 `lifetime=1`；Sodium/Iris 下由渲染边界同步 emit，勿用异步叠代 |
| 每处两个粒子紧挨（双点） | `lifetime≥2` 时上一代未消失又与新一代重叠；动画/自转点阵用 `lifetime=1` |
| 动画卡顿、自转不顺滑 | 提高 `/viccolor simhz 60` 或 `120`；脚本用 `ctx.time` 写角速度 |
| simhz 提高后动画变慢/变快 | 应已修复：确保使用含墙钟 `ctx.time` 的版本；角速度请用 `ctx.time` 而非 `ctx.tick` |
| 改了没变化 | `/viccolor reload_effects` |
| `enable_graal_engine_cache=true` 警告 | 改为 `false`（不影响播放） |

---

## 14. AI 解读附录（结构化契约）

> 供自动化工具、代码生成模型解析；与上文语义一致。

```yaml
viccolor_script_effect:
  version: "1.4.7"
  platform: "Minecraft 1.20.1 Fabric Client"
  file:
    directory: "config/viccolor/effects/"
    extension: ".py"
    effect_id: "basename without .py"
    required_entrypoint:
      name: emit
      signature: "emit(ctx) -> None"
  commands:
    play: "/particlevic effect <effectId> <particle> <origin> [maxTicks]"
    reload: "/viccolor reload_effects"
    clear: "/particlevic clear"
    sim_hz: "/viccolor simhz <1-240>"
    sim_hz_reset: "/viccolor simhz reset"
    gpu_audit: "/viccolor gpu_audit"
    stats: "/viccolor stats"
  emitter:
    created_by: play_command
    sim_hz: { default: 20, min: 1, max: 240, config_key: script_sim_hz }
    max_emitters: 256
    max_ticks: "0 means infinite; unit is script sim step"
    calls_per_sim_step: 1 emit(ctx) per emitter
  ctx_api:
    type: EmitterContext
    fields:
      time: { type: float, unit: seconds, formula: "elapsedWallSeconds since clear" }
      tick: { type: int, unit: script_sim_step }
      sim_hz: { type: int, unit: hz, read_only: true }
      random: { type: "java.util.Random" }
    methods:
      spawn:
        signature: "spawn(x,y,z,vx,vy,vz,color,size,lifetime) -> None"
        args:
          x: { type: float, unit: blocks, relative_to: origin }
          y: { type: float, unit: blocks, relative_to: origin }
          z: { type: float, unit: blocks, relative_to: origin }
          vx: { type: float, unit: blocks_per_step_at_20hz_reference }
          vy: { type: float, unit: blocks_per_step_at_20hz_reference }
          vz: { type: float, unit: blocks_per_step_at_20hz_reference }
          color: { type: int, format: "0xRRGGBB", default: 0xFFFFFF }
          size: { type: float, unit: multiplier }
          lifetime: { type: int, unit: "1=refresh_token; else steps_at_20hz_reference", min: 1, default: 40 }
      noise: { status: stub, returns: 0.0 }
      player_pos: { status: stub, returns: [0,0,0] }
      entity_pos: { status: stub, returns: [0,0,0] }
      world_time: { status: stub, returns: 0 }
  particle_physics:
    integrator: "Euler per script sim step"
    gravity: false
    drag: false
    update: "x+=vx; y+=vy; z+=vz; age++"
    max_particles: 65536
  coordinate_system:
    origin: command vec3
    spawn_position: "origin + (x,y,z) local offset"
    axes: "Minecraft: X east, Y up, Z south"
  python_runtime:
    engine: GraalPy
    recommended_imports: [math]
    math_tau: "use TAU = 2*math.pi"
    module_isolation: true
    no_world_access: true
  builtin_effects: [heart, spiral, circle, beam]
```

### 最小合法脚本（机器可验证）

```python
def emit(ctx):
    ctx.spawn(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0xFFFFFF, 1.0, 40)
```

### 生成脚本时的约束清单

- [ ] 文件名与 `effectId` 一致（`foo.py` → `foo`）
- [ ] 存在顶层函数 `def emit(ctx):`
- [ ] 所有粒子通过 `ctx.spawn` 创建
- [ ] 颜色为 `0xRRGGBB` 整数
- [ ] 使用 `TAU = 2 * math.pi` 而非假设 `math.tau`
- [ ] 不 import 其它特效文件、不访问文件系统
- [ ] 考虑每 tick 粒子数与 `lifetime` 防止堆积
- [ ] 文档/注释说明推荐的 `/particlevic effect` 命令与 `maxTicks`

---

## 15. 相关文档

- [VicColor 首页](../../README.md) · [英文快速入门](../../README.md#quick-start-in-english) · [变更记录](../../CHANGELOG.md)
- [构建与安装](build-fabric-mc-26.1.2.md) · [原有粒子与公式](viccolor-particles.md) · [2.0 游戏内创作](viccolor-2.md)
- [P7 架构白皮书](../roadmap/P7-架构白皮书.md) · [LOD 参考](../roadmap/P7-LOD参考.md) · [特效作者指南](../roadmap/P7-effect作者指南.md)
- [历史路线图](../roadmap/2026-6-29.md) · [压测记录](../roadmap/benchmarks.md)
