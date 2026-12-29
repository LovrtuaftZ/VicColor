# P8 `/particlevic` 指令重构计划

> **文档日期：** 2026-07-04（修订：全局前缀与颜色顺序）  
> **目标版本：** VicColor Fabric 1.4.8+（P8）  
> 早期方向见 [2026-6-29.md](./2026-6-29.md)，现行用法见 [2.0 创作手册](../development/viccolor-2.md)。
> **范围：** 彻底拆解 `single` / `shape` 子命令，按 Asset 大分类重组指令树；保留 `effect` / 资源加载类命令并纳入同一规范。

---

## 1. 重构目标

| 现状问题 | 目标 |
|----------|------|
| `single` / `shape` 暴露大量公式与 positional 参数，学习成本高 | 每个二级子命令对应**预制运动/几何框架**，用户只填语义化参数 |
| 参数顺序随分支变化，AI 与 Tab 补全困难 | 全局统一：**可选粒子/坐标 → 颜色 → 缩放 → 时序 → 该样式专用参数** |
| 与 V2 Asset 架构脱节 | 一级子命令 = Asset 大分类；二级子命令 = 该分类下的固定样式 |
| 旧工程与预设 `.pvic` 可能失效 | 保留 `legacy` 分支（**冻结**，仅兼容）；新效果一律走 Asset 专用参数 |

### 1.2 设计原则（2026-07-04 修订）

**放弃通解框架：** 不再为 P8 Asset 暴露「公转 + 自转 + velocity + 公式槽位」等通用尾。朝向、角速度、动画、漂移等能力**内嵌在各二级样式的少量专用参数里**（如 `orbit orbit` 的 `angularSpeed`，`emitter linear` 的 `velocity`）。

- 每个小模型：**全局前缀 + ≤12 个语义化专用参数**，其余用默认值。
- 不追求完全自定义或高度自由化；未覆盖的效果**后续版本逐个补充**，不提前堆参数。
- `legacy single|shape` 保留旧通式，但**不参与**新 Asset 扩展。

**不在本次拆除范围（仅调整挂载位置或语法归一）：**

- `/particlevic clear`
- `/particlevic preset reload`
- `/particlevic effect …`（Python 脚本特效，独立路径，同样适用全局前缀默认值）

### 1.1 分步实施约定

本重构采用**分批交付**（见 Cursor 计划 `p8_particlevic_refactor`：Batch 1 基础设施 + `orbit`/`emitter`，后续每次 2 个大类）。**后续每一步指令制作均参考 Batch 1 确立的标准**，包括但不限于：

| 维度 | 标准（以 Batch 1 代码为准） |
|------|------------------------------|
| 前缀与默认 | `VicParticleGlobalPrefixBuilder` + `VicParticleCommandDefaults` |
| 命令树生成 | `VicParticleAssetDefinitions` + `VicParticleAssetCommandFactory`（**仅**前缀 + 专用参数） |
| 变换/运动 | `VicParticleAssetTransforms` + `*AssetCompiler` 内嵌逻辑（**无** G1–G10 通用尾） |
| 编译 | `*AssetCompiler` → 现有 `VicParticleShapeSpawnPacket` / `VicParticleSingleSpawnPacket` |
| 提示 | Tab + `ArgumentType.getExamples()` + `commands.viccolor.vicparticle.<category>.<sub>_ok` |
| 兼容 | `legacy` 分支保留原语法；根级旧命令 deprecated 转发 |

**有额外问题再单独问**——规范未覆盖或存在歧义时，先与用户确认，勿擅自引入与 Batch 1 不一致的模式。

---

## 2. 全局语法规范

### 2.1 统一参数顺序（所有 Asset 二级命令）

```
/particlevic <大类> <二级样式> [particle] [origin] [color] [scale] [drawDuration] [fadeDuration] [lifetime] [专用参数…]
```

**最简调用示例（全部使用默认值）：**

```
/particlevic orbit circle
```

等价于：`minecraft:end_rod` @ 执行者位置上方 1 格、`default` 颜色、缩放 `1.0`、无路径动画、`lifetime=60` tick，以及该 Asset 的全部专用/通用默认值。

#### 全局前缀（四类命令共享，顺序固定）

| 段 | 名称 | 必填 | 默认值 | 说明 |
|----|------|------|--------|------|
| `[particle]` | 粒子 ID | ❌ | **`minecraft:end_rod`** | 原版 `ResourceLocation`，仅 `SimpleParticleType`；Brigadier 使用 `ResourceLocationArgument.id()`，**Tab 行为与 `/particle` 一致** |
| `[origin]` | 锚点坐标 | ❌ | **`~ ~1 ~`** | `Vec3`，相对执行者；支持 `~` `^` |
| `[color]` | 颜色 | ❌ | **`default`** | 格式沿用现有 `default` / `R\|G\|B\|A`（shape 类为 8 通道 bundle）；**不再**在 bundle 内写 `drawDuration:` |
| `[scale]` | 粒子缩放 | ❌ | **`1.0`** | 单一标量，控制该 Asset 整体显示尺度（内部映射到 `particleScale` / `wholeScale` / `modelScale` 等） |
| `[drawDuration]` | 起始路径动画 | ❌ | **`0`** | 单位 tick；**直接写整数**，无需 `drawDuration:` 前缀；`0`=无起始动画（瞬间全显）；**负值**=沿路径**反向**次序显现，持续时长为绝对值 |
| `[fadeDuration]` | 结束路径动画 | ❌ | **`0`** | 单位 tick；**直接写整数**；`0`=无结束路径动画（寿命结束时整组直接回收，**不等于**立即消失）；**负值**=沿路径**反向**次序消失，持续时长为绝对值 |
| `[lifetime]` | 粒子总显示时长 | ❌ | 见 §2.6 | 单位 tick；**寿命结束时立即整组清除**，与路径动画是否播完无关 |

#### 后续段

| 段 | 说明 |
|----|------|
| `[专用参数…]` | 每个二级命令单独定义，**按重要性从高到低**；含该 Asset 的**必填项**（如 `radius`、`velocity`、`<end>` 等），一律排在 **`[lifetime]` 之后** |
| ~~`[通用参数…]`~~ | **已取消**（原 G1–G10 公转/自转/velocity 通式尾）；同类能力并入各二级专用参数或编译器默认值 |

**Brigadier 实现要点：** 在 `<二级样式>` 之后挂载可选链，允许在**未输入** `[particle]` 时直接 `executes`（使用默认粒子/坐标/颜色/缩放/时序）；每多输入一段，向后延伸下一可选参数。

**顺序省略，不可跳段：** 「可选」指**仅可省略末尾连续段**，**不可**跳过中间段直接写后面的量。例如要写 `[color]`，须先按顺序补全 `[particle]` 与 `[origin]`（或连同它们一起省略以使用默认值）；**不可**在二级样式后直接写 `default` 当作颜色。Brigadier 链式 `.then()` 强制此顺序。

### 2.6 时序与路径动画（P8 修订）

**指令格式（color 之后、专用参数之前）：**

```
[color] [scale] [drawDuration] [fadeDuration] [lifetime]
```

**暂定英文参数 ID：** `drawDuration` · `fadeDuration` · `lifetime`（实现以代码为准，后续可更名）。

| 参数 | 默认 | 含义 |
|------|------|------|
| `drawDuration` | `0` | 起始：粒子沿路径**出现**；0=瞬间全显 |
| `fadeDuration` | `0` | 结束：粒子沿**同一路径**（几何不反转）**消失**；0=无结束动画，仅寿命到点整组清除 |
| `lifetime` | 见下 | **总显示时长**（tick）；到点**立即**回收/清除 |

**`lifetime` 默认规则：**

1. 用户未写 `lifetime`，且 `drawDuration`、`fadeDuration` **至少一个非 0** → `lifetime = |drawDuration| + |fadeDuration|`
2. 三者均未写（两 duration 均为 0）→ `lifetime = 60`
3. 用户显式写出 `lifetime` → 以用户值为准（**硬截止**：动画未播完也立即清除）

**结束动画起始时刻：** `lifetime - |fadeDuration|`（使结束动画完成时刻与寿命结束对齐）。

**负值 duration：** 绝对值为动画 tick 数；符号表示沿路径显现/消失的**次序反向**（路径几何不逆向；完整路径逆向另有方案）。

**与 legacy 区别：** legacy `shape` 仍在 colorBundle 内使用 ` drawDuration:N` 语法；P8 Asset 命令使用上表独立数值参数。

**示例：**

```mcfunction
/particlevic orbit circle                          # 默认 lifetime=60，无路径动画
/particlevic orbit circle default 1 20 0 80        # 20 tick 正向画出，80 tick 后整组消失
/particlevic orbit circle default 1 -30 20 50      # 30 tick 反向画出 + 20 tick 正向消失，共 50 tick
```

### 2.2 坐标与向量约定

- 所有「位置/方向/速度」类参数优先使用 **相对 origin 的局部 Vec3**（与现有 `ModelLocalVec3` 一致），避免再引入公式字符串。
- 需要额外锚点的样式（如 `curve line` 的 `<end>`）排在 **`[scale]` 之后**，作为专用参数段首部。

### 2.3 专用参数（取代通用尾）

P8 **不再**挂载 `selfRot` / `orbitRot` / `velocity` 等通用变换尾。每个二级命令在 `VicParticleAssetDefinitions` 中声明 **≤12 个** camelCase 专用参数；未列出即表示该样式不需要用户调节（编译器内写死默认行为）。

**示例（Batch 1）：**

| 二级 | 专用参数 | 含义 |
|------|----------|------|
| `orbit circle` | `radius`, `density`, `plane`, `phase` | 圆环几何 |
| `orbit orbit` | `radius`, `angularSpeed`, `height`, `axis`, `direction` | 倾斜轨道 + 整体旋转（`angularSpeed` 内嵌，非通用尾） |
| `orbit galaxy` | `radius`, `arms`, `density`, `spin`, `flatten` | 螺旋盘 |
| `emitter linear` | `start`, `velocity` | 起点 + 匀速方向 |
| `emitter projectile` | `start`, `velocity`, `gravity` | 抛射 + 重力 |

**扩展规则：** 新样式优先增加**语义化**专用参数；禁止恢复公式槽位或 G 段通用尾。未覆盖的效果留待后续批次新增二级命令。

**legacy：** `/particlevic legacy single|shape` 仍保留完整旧变换与公式参数，与 P8 Asset **隔离**。

### 2.4 专用参数命名原则

- 使用英文小写 **camelCase** 标识符（与 Python Asset 参数一致，便于 AI 生成）。
- 每个二级命令专用参数 **≤ 12 个**；单命令可见参数（含全局前缀 + 专用段）**≤ 20**。
- 禁止在新命令中暴露 `exprShapeX`、`exprCurrentY` 等公式槽位（仅 `legacy` 保留）。

### 2.5 语法模板速查

```
/particlevic <大类> <二级>
/particlevic <大类> <二级> [particle]
/particlevic <大类> <二级> [particle] [origin]
/particlevic <大类> <二级> [particle] [origin] [color]
/particlevic <大类> <二级> [particle] [origin] [color] [scale] [drawDuration] [fadeDuration] [lifetime]
/particlevic <大类> <二级> [particle] [origin] [color] [scale] [drawDuration] [fadeDuration] [lifetime] <必填专用…> [可选专用…]
```

---

## 3. 指令树总览

```
/particlevic
├── clear
├── preset
│   └── reload
├── effect                          ← Python 脚本
│   └── <effectId> [particle] [origin] [color] [maxTicks]
│
├── explosion                       ← ① 爆炸类
│   ├── sphere / ring / heart / cube / star / random
├── trail                           ← ② 拖尾类
│   ├── ribbon / smoke / magic / laser / beam / lightning
├── orbit                           ← ③ 环绕类
│   ├── circle / orbit / galaxy / dna / helix / infinity
├── plane                           ← ④ 平面类
│   ├── shockwave / magic_circle / wave / disk / rune
├── curve                           ← ⑤ 曲线类
│   ├── line / arc / bezier / spline / polyline
├── emitter                         ← ⑥ 发射器类
│   ├── point / linear / projectile / fountain / cone / sphere / box / cylinder
├── model                           ← ⑦ 模型类
│   ├── static / animated / voxel / mesh
├── pointcloud                      ← ⑧ 点云类
│   ├── file / ply / xyz
├── image                           ← ⑨ 图片类
│   ├── sprite / icon / sequence
├── hud                             ← ⑩ HUD 类
│   ├── text / floating_text / damage_number / subtitle
└── legacy                          ← 兼容
    ├── single / shape
```

**统计：** 系统命令 3 组 + Asset 大类 10 个 + 二级样式 **54** 个 + Legacy 2 个。

---

## 4. 旧命令 → 新命令映射（迁移）

| 旧命令 | 新命令 | 备注 |
|--------|--------|------|
| `/particlevic single …` | `/particlevic emitter point …` 等 | 公式仍用 `legacy single` |
| `/particlevic shape …`（圆环） | `/particlevic orbit circle …` | 最简：`/particlevic orbit circle` |
| `/particlevic text …` | `/particlevic hud text …` | 前缀顺序见 §2.1 |
| `/particlevic pointcloud …` | `/particlevic pointcloud file …` | |
| `/particlevic model …` | `/particlevic model static …` | |
| `/particlevic image …` | `/particlevic image sprite …` | |
| 内置预设 `builtin_rainbow_ring` | `/particlevic orbit circle …` + `[color]` 等 | 预设 JSON 同步改 command 字段 |

---

## 5. 系统命令语法

### 5.1 清空

```
/particlevic clear
```

### 5.2 预设重载

```
/particlevic preset reload
```

### 5.3 Python 特效

```
/particlevic effect <effectId> [particle] [origin] [color] [maxTicks]
```

| 参数 | 默认 |
|------|------|
| `particle` | `minecraft:end_rod` |
| `origin` | `~ ~1 ~` |
| `color` | `default`（若 effect 脚本支持着色则传入，否则忽略） |
| `maxTicks` | `0`（无限，直至 clear） |

**最简示例：**

```
/particlevic effect heart
```

等价于：`/particlevic effect heart minecraft:end_rod ~ ~1 ~ default`

---

## 6. 各二级命令完整语法

以下格式统一采用全局前缀 **`[particle] [origin] [color] [scale]`**（均可省略，默认值见 §2.1）。

- 专用参数写在 **`[scale]` 之后**。
- 专用参数见 §2.3，未写出时使用 `VicParticleAssetDefinitions` 默认值。
- 下文语法行中，全局前缀段用 **`[P] [O] [C] [S]`** 缩写（实现时为可选参数，非字面量）。

---

### 6.1 explosion（爆炸类）

#### `explosion sphere`

```
/particlevic explosion sphere [P] [O] [C] [S] [count] [radius] [speed] [gravity] [life] [random] …
```

| 专用参数 | 顺序 | 类型 | 默认 | 说明 |
|----------|------|------|------|------|
| count | 1 | int | 200 | 粒子数 |
| radius | 2 | double | 1.0 | 爆炸半径 |
| speed | 3 | double | 1.0 | 初速度倍率 |
| gravity | 4 | double | 0.0 | 重力系数 |
| life | 5 | int | 40 | 寿命 tick |
| random | 6 | double | 0.2 | 方向/速度随机度 0~1 |

#### `explosion ring`

```
/particlevic explosion ring [P] [O] [C] [S] [count] [radius] [thickness] [speed] [life] …
```

| 专用参数 | 默认 |
|----------|------|
| count | 300 |
| radius | 2.0 |
| thickness | 0.15 |
| speed | 0.8 |
| life | 50 |

#### `explosion heart`

```
/particlevic explosion heart [P] [O] [C] [S] [count] [size] [speed] [life] [fill] …
```

| 专用参数 | 默认 |
|----------|------|
| count | 400 |
| size | 1.5 |
| speed | 0.5 |
| life | 60 |
| fill | 0.8 |

#### `explosion cube`

```
/particlevic explosion cube [P] [O] [C] [S] [count] [size] [speed] [life] …
```

#### `explosion star`

```
/particlevic explosion star [P] [O] [C] [S] [count] [size] [points] [speed] [life] …
```

| 专用参数 | 默认 |
|----------|------|
| points | 5 |

#### `explosion random`

```
/particlevic explosion random [P] [O] [C] [S] [count] [radius] [speed] [spread] [life] …
```

---

### 6.2 trail（拖尾类）

#### `trail ribbon`

```
/particlevic trail ribbon [P] [O] [C] [S] [length] [width] [segments] [alpha] [uvScroll] …
```

| 专用参数 | 默认 |
|----------|------|
| length | 3.0 |
| width | 0.3 |
| segments | 32 |
| alpha | 1.0 |
| uvScroll | 0.0 |

#### `trail smoke`

```
/particlevic trail smoke [P] [O] [C] [S] [length] [width] [density] [fade] …
```

#### `trail magic`

```
/particlevic trail magic [P] [O] [C] [S] [length] [width] [twist] [glow] …
```

#### `trail laser`

```
/particlevic trail laser [P] [O] [C] [S] <direction> [length] [width] [pulse] …
```

| 专用参数 | 默认 |
|----------|------|
| direction | **必填** Vec3（局部方向） |
| length | 10.0 |
| width | 0.1 |
| pulse | 0.0 |

#### `trail beam`

```
/particlevic trail beam [P] [O] [C] [S] <direction> [length] [width] [duration] …
```

#### `trail lightning`

```
/particlevic trail lightning [P] [O] [C] [S] <target> [branches] [jitter] [duration] …
```

| 专用参数 | 默认 |
|----------|------|
| target | **必填** Vec3（局部终点） |
| branches | 3 |
| jitter | 0.4 |
| duration | 10 |

---

### 6.3 orbit（环绕类）

#### `orbit circle`

```
/particlevic orbit circle [P] [O] [C] [S] [radius] [density] [plane] [phase] …
```

| 专用参数 | 默认 | 对应旧 shape |
|----------|------|------------|
| radius | 1.0 | 圆半径 |
| density | 64 | 原 `sampleRate` |
| plane | `xy` | `xy` `xz` `yz` |
| phase | 0.0 | 起始相位（弧度） |

**最简：** `/particlevic orbit circle`

#### `orbit orbit`

```
/particlevic orbit orbit [P] [O] [C] [S] [radius] [angularSpeed] [height] [axis] [direction] …
```

#### `orbit galaxy`

```
/particlevic orbit galaxy [P] [O] [C] [S] [radius] [arms] [density] [spin] [flatten] …
```

#### `orbit dna`

```
/particlevic orbit dna [P] [O] [C] [S] [radius] [pitch] [turns] [density] …
```

#### `orbit helix`

```
/particlevic orbit helix [P] [O] [C] [S] [radius] [pitch] [height] [turns] [density] …
```

#### `orbit infinity`

```
/particlevic orbit infinity [P] [O] [C] [S] [size] [thickness] [speed] [density] …
```

---

### 6.4 plane（平面类）

#### `plane shockwave`

```
/particlevic plane shockwave [P] [O] [C] [S] [radius] [thickness] [expandSpeed] [life] …
```

#### `plane magic_circle`

```
/particlevic plane magic_circle [P] [O] [C] [S] [radius] [thickness] [rotation] [runes] …
```

#### `plane wave`

```
/particlevic plane wave [P] [O] [C] [S] [radius] [amplitude] [frequency] [rings] …
```

#### `plane disk`

```
/particlevic plane disk [P] [O] [C] [S] [radius] [thickness] [fill] …
```

#### `plane rune`

```
/particlevic plane rune [P] [O] [C] [S] [radius] [pattern] [rotation] …
```

---

### 6.5 curve（曲线类）

#### `curve line`

```
/particlevic curve line [P] [O] [C] [S] <end> [density] …
```

| 专用参数 | 默认 |
|----------|------|
| end | **必填** Vec3（局部终点） |
| density | 32 |

#### `curve arc`

```
/particlevic curve arc [P] [O] [C] [S] [radius] [startAngle] [endAngle] [plane] [density] …
```

#### `curve bezier`

```
/particlevic curve bezier [P] [O] [C] [S] <control1> <control2> <end> [density] …
```

#### `curve spline`

```
/particlevic curve spline [P] [O] [C] [S] <pathId|waypoints…> [density] [tension] …
```

#### `curve polyline`

```
/particlevic curve polyline [P] [O] [C] [S] <waypoints…> [density] [closed] …
```

---

### 6.6 emitter（发射器类 · 原 single 拆解）

#### `emitter point`

```
/particlevic emitter point [P] [O] [C] [S] <start> …
```

| 专用参数 | 默认 |
|----------|------|
| start | **必填** Vec3（相对 origin） |

#### `emitter linear`

```
/particlevic emitter linear [P] [O] [C] [S] <start> <velocity> [life] …
```

#### `emitter projectile`

```
/particlevic emitter projectile [P] [O] [C] [S] <start> <velocity> [gravity] [life] …
```

#### `emitter fountain`

```
/particlevic emitter fountain [P] [O] [C] [S] [spread] [upSpeed] [gravity] [rate] [life] …
```

#### `emitter cone`

```
/particlevic emitter cone [P] [O] [C] [S] <direction> [angle] [speed] [rate] [life] …
```

#### `emitter sphere`

```
/particlevic emitter sphere [P] [O] [C] [S] [radius] [speed] [rate] [life] …
```

#### `emitter box`

```
/particlevic emitter box [P] [O] [C] [S] [size] <direction> [speed] [rate] [life] …
```

#### `emitter cylinder`

```
/particlevic emitter cylinder [P] [O] [C] [S] [radius] [height] <axis> [speed] [rate] [life] …
```

---

### 6.7 model（模型类）

#### `model static`

```
/particlevic model static [P] [O] [C] [S] <modelFile> [maxAge] [pointStep] [maxPoints] …
```

| 专用参数 | 默认 |
|----------|------|
| modelFile | **必填** |
| maxAge | 600 |
| pointStep | 1 |
| maxPoints | 0 |

#### `model animated`

```
/particlevic model animated [P] [O] [C] [S] <modelFile> [maxAge] [frameRate] [loop] [pointStep] [maxPoints] …
```

#### `model voxel`

```
/particlevic model voxel [P] [O] [C] [S] <modelFile> [voxelSize] [maxAge] [pointStep] …
```

#### `model mesh`

```
/particlevic model mesh [P] [O] [C] [S] <modelFile> [surfaceOnly] [maxAge] [pointStep] [maxPoints] …
```

---

### 6.8 pointcloud（点云类）

#### `pointcloud file`

```
/particlevic pointcloud file [P] [O] [C] [S] <pointcloudFile> [maxAge] [pointStep] [maxPoints] …
```

#### `pointcloud ply`

```
/particlevic pointcloud ply [P] [O] [C] [S] <plyFile> [maxAge] [pointStep] [maxPoints] …
```

#### `pointcloud xyz`

```
/particlevic pointcloud xyz [P] [O] [C] [S] <xyzFile> [maxAge] [pointStep] [maxPoints] …
```

---

### 6.9 image（图片类）

#### `image sprite`

```
/particlevic image sprite [P] [O] [C] [S] <imageFile> [maxAge] [alphaThreshold] [rowSpacing] [colSpacing] …
```

#### `image icon`

```
/particlevic image icon [P] [O] [C] [S] <imageFile> [maxAge] [alphaThreshold] …
```

#### `image sequence`

PNG 帧序列 → **贴图面片**播放（1080p 友好，非整图像素点云）。见 `docs/development/image-sequence-video.md`。

```
/particlevic image sequence [P] [O] [C] [S] <sequenceId> [fps] [loop] …
```

- 资源：`config/viccolor/sequences/<id>/` 或资源包 `assets/<ns>/sequences/<id>/`
- 默认宽度 = 16 × scale（格）；高度按帧宽高比
- 客户端流式上传当前帧纹理，上限 1920×1080

---

### 6.10 hud（HUD 类）

#### `hud text`

```
/particlevic hud text [P] [O] [C] [S] <textContent> [font] [maxAge] [glyphScale] [pixelStep] [charSpacing] [lineSpacing] …
```

| 专用参数 | 顺序 | 默认 |
|----------|------|------|
| textContent | **必填** | — |
| font | 1 | `default` |
| maxAge | 2 | 600 |
| glyphScale | 3 | 0.0625 |
| pixelStep | 4 | 1 |
| charSpacing | 5 | 0 |
| lineSpacing | 6 | 1 |

**示例：**

```
/particlevic hud text "Hello"
/particlevic hud text minecraft:end_rod ~ ~2 ~ 1|0|1|1 1.5 "Hello" default
```

#### `hud floating_text`

```
/particlevic hud floating_text [P] [O] [C] [S] <textContent> [font] [floatHeight] [floatSpeed] [maxAge] …
```

#### `hud damage_number`

```
/particlevic hud damage_number [P] [O] [C] [S] <number> [crit] [maxAge] …
```

#### `hud subtitle`

```
/particlevic hud subtitle [P] [O] [C] [S] <textContent> [font] [duration] [fadeIn] [fadeOut] …
```

---

### 6.11 legacy（兼容模式）

> **定位：** Advanced Generic Asset。新用户 Tab 补全不优先展示。

#### `legacy single`

```
/particlevic legacy single [P] [O] [C] [S] <start> [maxAge] [speedScale] [exprCurrentX] [exprCurrentY] [exprCurrentZ] [orbitPivot] [orbitRot…] [offset…] [velocity…]
```

与 **1.4.7** `single` 一致，但 **`color` 已前移**至 `[origin]` 与 `[scale]` 之间（原 `colorBundle` 位置）；`[S]` 映射原 `exprParticleScale` 缺省 `-` 时的整体缩放语义。

#### `legacy shape`

```
/particlevic legacy shape [P] [O] [C] [S] [maxAge] [speedScale] [sampleStart] [sampleEnd] [sampleRate] [exprShapeX] [exprShapeY] [exprShapeZ] [exprSpatialScale] [exprGlobalScale] [transform…]
```

与 **1.4.7** `shape` 一致，**`color` 前移**（原 `colorBundle`）；`[S]` 为可选整体缩放快捷入口，未填时内部仍用 `-` 公式。

---

## 7. 实现分期建议

| 阶段 | 内容 | 交付 |
|------|------|------|
| **P8.0** | 指令树骨架 + 全局前缀默认值 + `legacy` 别名 | 旧命令 deprecation 并转发 |
| **P8.1** | `orbit circle/helix`、`curve line/arc`、`emitter point/linear/projectile` | 支持最简零参数调用 |
| **P8.2** | `hud text`、`pointcloud file`、`model static`、`image sprite` 语法归一 | |
| **P8.3** | `explosion` / `trail` / `plane` 全二级 | |
| **P8.4** | 其余二级 + 预设迁移 + Tab 本地化 | 移除旧根级 `single`/`shape`/`text` |

---

## 8. 技术要点（开发 checklist）

- [ ] `VicParticleCommandDefaults` 增加 `DEFAULT_PARTICLE = end_rod`、`DEFAULT_ORIGIN = ~ ~1 ~`
- [ ] Brigadier：`<二级>` 后直接 `executes`，再 optional 链 `[particle]→[origin]→[color]→[scale]`
- [x] 颜色参数使用 P8 专用 `VicParticlePrefixSingleColorBundleArgumentType` / `prefixShapeBundle`（单 token，不含 `drawDuration:`）；legacy 仍用 greedy bundle
- [ ] 每个 Asset 一份 `defaults.json`，与命令默认值同步
- [ ] 预设 `.pvic` 的 `command` 字段批量替换为新语法

---

## 9. 示例命令（新旧对照）

| 场景 | 旧 (1.4.7) | 新 (P8) |
|------|------------|---------|
| 最简圆环 | （无等价） | `/particlevic orbit circle` |
| 水平圆环 | `/particlevic shape minecraft:end_rod ~ ~1 ~ 400 1 0 6.28 64 …` | `/particlevic orbit circle ~ ~1 ~ default 1 1 64 xy 0 drawDuration:10` |
| 彩色圆环 | … | `/particlevic orbit circle minecraft:flame ~ ~2 ~ 1\|0.5\|0\|1 1.5 64 xy` |
| 单粒子上升 | `/particlevic single minecraft:end_rod ~ ~ ~ ~ ~1 ~ …` | `/particlevic emitter linear ~ ~1 ~ default 1 ~ ~1 ~ 0 0.05 0 200` |
| 文字 | `/particlevic text minecraft:end_rod ~ ~2 ~ "Hello" default …` | `/particlevic hud text ~ ~2 ~ default 1 "Hello"` |
| Python 心形 | `/particlevic effect heart minecraft:end_rod ~ ~1 ~` | `/particlevic effect heart` |
| 公式调试 | `/particlevic shape …` | `/particlevic legacy shape …` |

---

## 10. 附录：二级命令索引表

| 大类 | 二级命令 | 一句话 |
|------|----------|--------|
| explosion | sphere / ring / heart / cube / star / random | 径向爆发 |
| trail | ribbon / smoke / magic / laser / beam / lightning | 拖尾与光束 |
| orbit | circle / orbit / galaxy / dna / helix / infinity | 闭合/螺旋轨道 |
| plane | shockwave / magic_circle / wave / disk / rune | 平面结构 |
| curve | line / arc / bezier / spline / polyline | 开放曲线 |
| emitter | point / linear / projectile / fountain / cone / sphere / box / cylinder | 单粒子/发射器 |
| model | static / animated / voxel / mesh | 网格模型点云 |
| pointcloud | file / ply / xyz | 外部点云文件 |
| image | sprite / icon / sequence | 位图粒子 |
| hud | text / floating_text / damage_number / subtitle | 文字与 UI |
| legacy | single / shape | 公式通用模型（兼容） |

---

## 11. 附录：全局默认值一览

| 参数 | 默认值 |
|------|--------|
| `particle` | `minecraft:end_rod` |
| `origin` | `~ ~1 ~`（相对命令执行者） |
| `color` | `default` |
| `scale` | `1.0` |

---

*本文档为 P8 指令重构的规范基线。全局前缀四段 **`[particle] [origin] [color] [scale]`** 为最高优先级约定，所有新增 Asset 必须遵守。分步实施时以 Batch 1 实现为参照标准，有额外问题再单独确认。*
