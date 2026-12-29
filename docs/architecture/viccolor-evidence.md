# VicColor 26.1.2 复现实验与源码索引

2026-12-27 · [架构决策](viccolor-architecture-review.md) · [实施与验收](../roadmap/viccolor-next.md)

下文记录第一阶段改造前的现象。更新后的命令矩阵、轨迹对照、分配和客户端帧时间见[第一阶段实机验收](../development/viccolor-stage1.md)。

**适用范围**　`main` 分支 `3d4610abdc` 加评估开始时已有的工作区变更。Fabric 26.1.2，模组 1.5.0。在研的 `image sequence` 也算入 50 个样式，纯提交或已发布包可能不同。旧版 [P7 白皮书](../roadmap/P7-架构白皮书.md)和[历史基准](../roadmap/benchmarks.md)仅用于了解设计目标。

**证据分层**　前四节来自隔离 JVM 的可重复实验。第五节是静态代码检查和需要实机验证的风险。执行了 Minecraft 注册表引导、真实 Brigadier 解析、模组编译器与部分客户端逻辑。没有连接玩家世界、运行光影或启动独立服务器。本文不提供游戏 FPS、显卡吞吐、联网成功率或主观画质评分。

## 1. 参数是否真的传到网络包

以[注册入口](../../fabric/mc-26.1.2/src/main/java/com/viccolor/viccolor/vicparticle/VicParticleCommands.java)生成指令树，使用具有全部权限的编译上下文。枚举[样式定义](../../fabric/mc-26.1.2/src/main/java/com/viccolor/viccolor/vicparticle/command/VicParticleAssetDefinitions.java)，由实际类别编译器生成包。逐一换掉一个参数，比较完整编码字节，并解码检查记录相等且无剩余字节。这里统计“样式和字段的组合”，同名字段在不同样式下分别计数。

- 范围为爆炸 6、轨迹 6、轨道 6、平面 5、曲线 5、发射器 8、模型 4、点云 3、图片 3、文字 4。独立的脚本、旧公式和控制命令不算入这 50 项。
- 第一组使用样式建议值，公共段显式填入 `minecraft:end_rod`、默认颜色、缩放 1、显现 0、消隐 0、寿命 80。第二组按适用性更换非零向量、轴、相位和螺旋高度，并采用另一组数值扰动。布尔或枚举字段可能使用相同替换。两组共 `2 × (50 + 205 + 350) = 1,210` 次编译与编解码，均通过。
- 209 项专用字段中，4 个 `facingEntity` 需要世界与实体，未计入离线结果。其余 205 项中 168 项两组均改变包，2 项在一组改变，35 项两组均未改变。后者意味着这些输入无法通过该包区分。未穷举所有输入组合。

### 两组改值后均未改变数据包的 35 项

| 样式 | 字段 |
| --- | --- |
| `explosion sphere` | `speed`、`gravity`、`life`、`random` |
| `explosion ring` | `speed`、`life` |
| `explosion heart` | `speed`、`life` |
| `explosion cube` | `speed`、`life` |
| `explosion star` | `speed`、`life` |
| `explosion random` | `speed`、`life` |
| `trail ribbon` | `alpha`、`uvScroll` |
| `orbit infinity` | `thickness`、`speed` |
| `plane shockwave` | `expandSpeed` |
| `emitter fountain` | `rate` |
| `emitter cone` | `angle`、`rate` |
| `emitter sphere` | `rate` |
| `emitter box` | `rate` |
| `emitter cylinder` | `height`、`axis`、`rate` |
| `model animated` | `frameRate`、`loop` |
| `model voxel` | `voxelSize` |
| `model mesh` | `surfaceOnly` |
| `hud floating_text` | `floatHeight`、`floatSpeed` |
| `hud subtitle` | `duration`、`fadeOut` |

两个条件项是 `orbit helix` 的 `pitch`，在 `height=0` 时有影响，以及 `curve spline` 的 `tension`，控制点不重合时有影响。属性面板应展示条件，防止把条件失效误判为参数丢失。

### 公共段和“发生了变化”的陷阱

显式指定寿命时，350 项公共参数中有 42 项在两组均未改变数据包。8 种发射器的显现与消隐共 16 项，9 种模型、点云与静态图片的颜色和消隐共 18 项，序列的颜色、显现和消隐共 3 项，4 种文字的消隐及字幕显现共 5 项。

[时序解析](../../fabric/mc-26.1.2/src/main/java/com/viccolor/viccolor/vicparticle/command/VicParticleTimingArgs.java)会区分“完全省略寿命”和“填一个占位符”。实测 `orbit circle - - default 1 10 20` 得到寿命 30，末尾再加 `-` 得到 60。省略寿命时显现或消隐可以间接改变寿命，以上 42 项不应解读为所有输入都无效。

| 有变化的参数 | 本次观察到改变的字段 | 下一步必须核验 |
| --- | --- | --- |
| `plane shockwave life`、`trail beam duration`、`trail lightning duration` | 只有 `sampleRate` | 活多久与采多少点分开控制 |
| `plane wave rings` | 只有 `sampleRate` | 数出实际波环数量 |
| `trail smoke fade`、`trail magic glow` | `exprShapeY`、`exprShapeZ` | 几何宽度、透明度和发光效果分别验证 |
| `orbit galaxy spin` | `exprShapeX`、`exprShapeZ` | 形状缠绕程度与每秒旋转角度分开验证 |

## 2. 指令是否有清楚的最短写法

按“分类 + 样式 + 必填字段的建议值”生成最短样本，39/50 到达执行节点并可编译。其余 11 条的单个参数都被读入 `particle` 节点，输入结束却没有可执行分支。涉及 4 个模型、3 个点云、3 个图像和 `hud damage_number`。另测的两份内置 `.pvic` 均可解析，未执行命令方块或加载素材。

下表省略公共根 `/particlevic`。成功表示通过语法节点，不能保证素材存在。

| 输入 | 结果 | 输入 | 结果 |
| --- | --- | --- | --- |
| `model static dragon` | 未完整 | `model static dragon 1 0` | 通过 |
| `pointcloud file cloud` | 未完整 | `pointcloud file - - - - - - - cloud` | 通过 |
| `hud damage_number 123` | 未完整 | `hud damage_number - - 123` | 通过 |
| `hud text hello` | 未完整 | `hud text "Hello"` | 通过 |
| `image sequence demo` | 未完整 | `image sequence demo 24 1` | 通过 |
| `image sequence scale 2 demo 24 1` | 未完整 | `image sequence - - - 2 - - - demo 24 1` | 通过 |

[颜色参数示例](../../fabric/mc-26.1.2/src/main/java/com/viccolor/viccolor/vicparticle/VicParticlePrefixShapeColorBundleArgumentType.java)中的 `1|0|0|1|0|0|0|0` 计算出合成透明度 0。`1|0|0|1|_|_|_|_` 可得到可见红色。[旧颜色解析](../../fabric/mc-26.1.2/src/main/java/com/viccolor/viccolor/vicparticle/VicParticleColorBundles.java)处理 `default - -` 时提前消耗后面的分隔空格。带这一段的完整旧形状命令无法继续解析。修复前需保留带 `drawDuration:10` 的历史测试。

## 3. 客户端状态是否符合预期

用 [VicParticleManager](../../fabric/mc-26.1.2/src/client/java/com/viccolor/viccolor/vicparticle/VicParticleManager.java) 的实际生成逻辑建立组。以默认精灵绑定代替真实图集，关闭 LOD 与计算着色器。逐 tick 调用 [ShapeParticleGroup](../../fabric/mc-26.1.2/src/client/java/com/viccolor/viccolor/vicparticle/ShapeParticleGroup.java) 的开始、逐点更新与结束步骤。在第 1、5、10、20、40 tick 将同一索引的位置与第 0 tick 比较，位移阈值为 0.000001 格。

- **运动。** 28 个几何样式中，只有 `orbit orbit` 的 32 点发生位移。其余 27 个位置不变，包括 6 种爆炸和 `plane shockwave`。静态轮廓本身可以是合理设计。此项仅测位置，不统计颜色、尺寸、可见性或相机运动。
- **几何。** `curve line`、`curve bezier`、`curve spline`、`curve polyline` 默认均为 32 点重合于一个位置。`explosion cube` 的 200 点只有 101 个位置，坐标为 `(cos u, cos 2u, cos 3u)`。默认 `explosion sphere` 的 200 个点为 `(cos u × cos 2.4u, sin u, cos u × sin 2.4u)`，`u = 2πi / 200`。这是一条绕球面的参数曲线。
- **出生与插值。** 红色圆环首点为 `(100,64,100)`，前一位置为 `(0,0,0)`。出生时插值 0.5 读到 `(50,32,50)` 和白色，下一 tick 读到目标位置与红色。是否在屏幕上闪烁还取决于生成和提取的时机。
- **显现。** [combinedReveal](../../fabric/mc-26.1.2/src/client/java/com/viccolor/viccolor/vicparticle/VicParticleShapeDraw.java) 以 `i/64`、寿命 80、羽化宽度 `1/64` 测试。显现时长 ±10，正向在第 10、20、60 tick 均为 64 个可见点，反向均为 63 个。
- **快照。** 单粒子从 x=10 到 11，插值 0.25 时实时值为 10.25，[打包快照](../../fabric/mc-26.1.2/src/client/java/com/viccolor/viccolor/vicparticle/gpu/VicParticleRenderPack.java)存入 11。打包后同 tick 再生一个同类型粒子，当前有 2 个，复用渲染器的跳过条件会跳过 2 个，而包内仅 1 个。这能复现数据覆盖不一致，屏幕漏画仍需实际绘制验证。
- **缩放。** 比较 4 种模型、3 种点云、2 种静态图片，输入两个相距 1 格的合成点。[编译器](../../fabric/mc-26.1.2/src/main/java/com/viccolor/viccolor/vicparticle/command/DisplayAssetCompilerSupport.java)同时写入 `modelScale` 和 `wholeScale`，[采样后处理](../../fabric/mc-26.1.2/src/client/java/com/viccolor/viccolor/vicparticle/VicParticlePointDisplayPostProcess.java)与[世界变换](../../fabric/mc-26.1.2/src/main/java/com/viccolor/viccolor/vicparticle/VicParticleTransform.java)各乘一次。倍率 0.5、1、2 时最终间距均为 0.25、1、4。共 27 组，无实际文件解码，未涵盖序列贴图。

## 4. 静态局部坐标缓存能省多少

**对照变量**　仅在独立 JVM 的类路径中替换形状组。三个局部坐标表达式必须成功编译且只引用 `t_sample`、`sampleIndex`、`sampleRate`、`sampleStart`、`sampleEnd`、`sampleStep` 的子集或常量，才把 XYZ 存入按采样序号索引的双精度数组。其他计算照旧。正式实现还需要校验表达式纯度和缓存失效条件。

**负载**　24 个逻辑 CPU，JDK 25.0.3+9，最大堆 2 GiB。单个静态圆环 `orbit circle minecraft:end_rod ~ ~1 ~ default 1 0 0 600000 2 N xy`，只计 [tickSinglesAndGroups](../../fabric/mc-26.1.2/src/client/java/com/viccolor/viccolor/vicparticle/cpu/VicParticleGlobalTickScheduler.java) 耗时。每组先预热 45 次，再量 100 次。每种实现各 4 个独立 JVM，编号 5–8，奇偶轮交换串行和默认阈值的顺序。每行合并 400 个样本，升序取第 200、380、396 个值。分配量为 JVM 所有线程累计已分配字节的增量均值，不代表常驻内存。

| 点数 | 调度 | 版本 | P50 ms | P95 ms | P99 ms | MiB/tick |
| ---: | --- | --- | ---: | ---: | ---: | ---: |
| 64 | 默认 | 原版 | 0.1081 | 0.1509 | 0.2240 | 0.2426 |
| 64 | 默认 | 局部缓存 | 0.0050 | 0.0223 | 0.0497 | 0.0033 |
| 2,048 | 默认 | 原版 | 5.5660 | 8.8307 | 12.0537 | 7.7602 |
| 2,048 | 默认 | 局部缓存 | 0.2584 | 0.3903 | 0.5349 | 0.1040 |
| 2,048 | 强制串行 | 原版 | 3.1438 | 4.0687 | 7.0537 | 7.7513 |
| 2,048 | 强制串行 | 局部缓存 | 0.0911 | 0.2987 | 0.4122 | 0.0950 |
| 12,000 | 默认 | 原版 | 29.7043 | 35.1595 | 40.3108 | 45.3977 |
| 12,000 | 默认 | 局部缓存 | 0.4744 | 0.7599 | 0.9578 | 0.5368 |
| 12,000 | 强制串行 | 原版 | 23.1568 | 36.7071 | 42.0630 | 45.3887 |
| 12,000 | 强制串行 | 局部缓存 | 0.5392 | 1.2366 | 1.6747 | 0.5278 |

默认并行阈值为 256，强制串行的试验阈值为 `Integer.MAX_VALUE`。12,000 点默认阈值下，原版四轮中位数范围 28.09–31.47 ms，样机 0.41–0.59 ms。只适用于该稳定更新负载。没有计入首次创建、图集、脚本、网络、渲染提取、上传、光影或 GPU 等待。

**等价性对照**　28 个默认几何样式、28 个带非默认输入及动态颜色的样式、1 个依赖 `groupT` 的合成动态表达式。逐组写出第 0–40 tick 含两端的采样索引、组时间与数量、当前及前一位置、RGBA、尺寸、存活和年龄。样机走缓存 56 组，动态回退 1 组。共 264,696 条粒子状态，两个文件均为 20,403,908 字节，`Files.mismatch` 返回 −1。该对照也会保留原实现的错误，不等同于视觉正确性。

**代价与限制**　每点多 24 字节及数组开销。12,000 点约 281 KiB，200 万点约 45.8 MiB。第一版样机在创建时额外算了一遍局部坐标，上表未覆盖这一段。正式实现应限制总驻留量，按资源或参数版本失效。不得从一次圆环实验外推动态脚本、点云、所有 CPU 或游戏帧率。

### 补测创建成本和动态回退

第二版样机在隔离类路径中同时替换创建逻辑和形状组。直接保存[创建循环](../../fabric/mc-26.1.2/src/client/java/com/viccolor/viccolor/vicparticle/VicParticleManager.java)第一次求出的局部 XYZ，避免在组构造器中重新求值。与原版及第一版样机再次对照，57 组、264,696 条状态的轨迹文件三者完全一致。

每种实现各 3 个新 JVM，轮换启动顺序。命令和包事先编译，创建测量包括反射转换消息、生成组和检查点数，组回收在计时外。先记录引导后第一个大圆环，再预热 15 次，测 30 次创建。随后分别对静态和动态组预热 45 次、测 100 次更新，阈值均为 256。动态对照含 2,048 点，使用 `2*cos(t_sample+groupT*0.05)` 与 `2*sin(t_sample+groupT*0.05)` 控制运动，必须回退逐点求值。每格为合并后的 P50 / P95，单位毫秒。

| 场景 | 原版 | 构造时重复采样 | 复用首次采样 |
| --- | ---: | ---: | ---: |
| 创建 12,000 点圆环，90 次 | 26.09 / 44.06 | 51.95 / 91.55 | 21.73 / 29.09 |
| 更新 12,000 点静态圆环，300 次 | 36.12 / 70.67 | 0.52 / 0.69 | 0.52 / 0.80 |
| 更新 2,048 点动态圆环，300 次 | 6.26 / 8.58 | 6.43 / 9.44 | 7.33 / 8.77 |

- **创建成本。** 预热后每次创建平均分配量依次为 44.53、88.94、44.81 MiB。重复采样的代价很大。复用首轮坐标可以避免这笔开销，但仍有约 45 MiB 的瞬时分配，后续应验证专用圆环算子。
- **首次出场。** 首个大圆环每种只有 3 次，原版范围 87.59–173.25 ms，重复采样 108.92–237.27 ms，复用首轮 95.01–137.21 ms。含类加载与 JIT 影响，样本不足以判断冷启动改善。需在实际客户端测首次播放的帧尖峰。
- **动态场景。** 复用版动态 P50 高约 17%，P95 高约 2%。三者平均分配均约 7.64 MiB/tick。不同轮次原版静态 P95 也存在较大波动。现有证据支持静态几何的优化方向，无法证明动态回退没有开销。进入生产前需固定负载，交替多轮复测并检查热点。

## 5. 上线前仍需实机确认的风险

| 源码线索 | 要做的验证 |
| --- | --- |
| [参数注册](../../fabric/mc-26.1.2/src/main/java/com/viccolor/viccolor/registration/VicColorRegistries.java)与命令树比对，24 个模组自定义参数类型中找到 23 个，缺少工作区新加的 `VicParticleSequenceArgumentType` | 单机和专服执行命令树同步、重新连接与补全。属于在研改动的同步风险，尚未观察到联机崩溃 |
| [绘制路由](../../fabric/mc-26.1.2/src/client/java/com/viccolor/viccolor/vicparticle/gpu/VicGpuRenderRouting.java)停用旧补绘分支。[当前提取](../../fabric/mc-26.1.2/src/client/java/com/viccolor/viccolor/vicparticle/gpu/VicGpuParticleRenderer.java)逐组清空批次，末尾统计使用每类最后一个批次的数量 | 同场放多组，对比存活数、实际提交数和 HUD，区分少计与漏画 |
| [计算路径](../../fabric/mc-26.1.2/src/client/java/com/viccolor/viccolor/vicparticle/gpu/VicGpuComputePipeline.java)在特定开关和着色器就绪时可跳过位置读回。[模拟池](../../fabric/mc-26.1.2/src/client/java/com/viccolor/viccolor/vicparticle/gpu/VicGpuParticleSimPool.java)与 [SingleParticle](../../fabric/mc-26.1.2/src/client/java/com/viccolor/viccolor/vicparticle/SingleParticle.java)分担寿命管理 | 逐后端记录位置来自 CPU 或 GPU，逐帧核对运动与死亡时刻，检查切换、暂停及离开视野后返回 |
| [脚本发射器](../../fabric/mc-26.1.2/src/client/java/com/viccolor/viccolor/scriptengine/ScriptEmitterManager.java)某些 Refresh 批次会等待 [Python 工作线程](../../fabric/mc-26.1.2/src/main/java/com/viccolor/viccolor/scriptengine/ScriptManager.java)，超时参数为 3,000 ms | 测正常、慢脚本、超时和取消。该值是等待上限配置。编辑器不能自动执行不受信任的导入脚本 |
| [序列播放器](../../fabric/mc-26.1.2/src/client/java/com/viccolor/viccolor/vicparticle/VicParticleSequencePlayer.java)用 tick 推进，涉及[纹理解码与上传](../../fabric/mc-26.1.2/src/client/java/com/viccolor/viccolor/vicparticle/VicParticleSequenceTextureCache.java) | 用帧号素材测 24/30/60 fps 请求的实际展示帧、解码耗时和峰值内存。播放进度正确与逐帧展示应分别统计 |
| [粒子参数](../../fabric/mc-26.1.2/src/main/java/com/viccolor/viccolor/vicparticle/command/VicParticleParticleArgumentType.java)补全范围与执行端允许的简单粒子类型有差异。[发送入口](../../fabric/mc-26.1.2/src/main/java/com/viccolor/viccolor/vicparticle/command/VicParticleAssetCommands.java)会广播给服务器玩家 | 验证无权限用户、跨维度、缺失素材与旧客户端。编辑预览须完全隔离，不调用广播和全局清理 |

## 6. 复验入口

在仓库根目录使用 JDK 25。普通源码编译命令为 `.\gradlew.bat :fabric:mc-26.1.2:classes :fabric:mc-26.1.2:clientClasses`。实验依赖本次工作区的类与在研序列分支。仅有旧版发布 JAR 无法重建这一工作区。

本次交付另附本地复验包 `viccolor-probes.zip`。解压根目录为 `build/viccolor-audit/`，保留 `src/`、`probe.gradle` 与 `create-cache-trial.ps1` 的层级。实验由独立 Gradle 初始化脚本临时注册，未修改正常构建。先看包内说明，原始结果放在 `reference/`，复跑输出写入 `output/`、`cached/` 和 `reuse/`。仓库的 `clean` 可清除整个临时目录，复验包应在清理前另存。
