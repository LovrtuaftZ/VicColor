# VicColor P0/P1/P2/P3 性能基准

> **版本约定：** P0 = **1.4.0** … P7 = **1.4.7**（P*N* ↔ 1.4.N）

## 环境

| 项 | 值 |
|----|-----|
| MC | 1.20.1 Fabric 0.18.4 + Sodium 0.5.13 + Iris 1.7.6 |
| GPU | RTX 5060 Laptop，OpenGL 4.6，NVIDIA 592.01 |
| 存档 | 红石音乐音轨测试（命令方块触发） |

---

## P1 封板 — 1.4.1 稳定路径（2026-07-01）

| 场景 | refreshPath | refreshPt | draw ms | billboardPath | billboard | route | pmb |
|------|-------------|-----------|---------|---------------|-----------|-------|-----|
| 关光影 | `refresh-instanced` | 690 | **0.03** | `attribute-instanced` | 2552 | post-world | true |
| 开光影 | `refresh-buffer` | 690 | **0.10** | `legacy` | 2980 | particle-engine | true |

配置：`irisInstanced=false`，`viewSpaceBillboard=false`

---

## P2 压测 — 约 12k Billboard 粒子

> **说明：** 计划书里写的 `sphere3` 只有 **240** 个 Refresh 点（`lifetime=1`），**不能**用来测 12k Billboard / cpuTick。  
> 下面三种方式测的是 **Billboard 路径**（`billboard=` / `cpuTick`），看 F3 或 `/viccolor stats` 里的 `billboard` 与 `cpuTick`。

### 方式 A（推荐）：你已有的 12000 点点云

存档里已有 `config/viccolor/pointclouds/Square01_pointcloud_output.ply`（**12000** 顶点）。

```
/particlevic clear
/particlevic pointcloud minecraft:end_rod ~ ~2 ~ Square01_pointcloud_output 600
/viccolor stats
```

`/viccolor stats` 里应看到 `grouped≈12000`（点云走 model 组）；perf 行 `billboard≈12000`。

### 方式 B：内置压测脚本 `bench12k`（1.4.2+，需 reload）

模组自带 `data/viccolor/effects/bench12k.py`（12000 个 SIMULATED 粒子）。复制到 `config/viccolor/effects/` 或依赖 JAR 内置：

```
/viccolor reload_effects
/particlevic clear
/particlevic effect bench12k minecraft:end_rod ~ ~2 ~
/viccolor stats
```

应看到 `script: simulated≈12000`，perf `billboard≈12000`。

### 方式 C：快速小规模（~2048，无需文件）

`/particlevic shape` 的 `sampleRate` 上限 **2048**：

```
/particlevic clear
/particlevic shape minecraft:end_rod ~ ~2 ~ 600 1 0 6.2831853 2048 t_sample sin(t_sample)*3 cos(t_sample)*3 0 default drawDuration:1 - - ~ ~ ~ 0 0 0 0 0 0 ~ ~ ~ 0 0 0 0 0 0 1 0 0 0 0 0 0
/viccolor stats
```

### P2-3 纯净基线（2026-07-01 23:45，log `latest.log`）

配置：`tripleBuffer=true`，`workerPack=true`，`irisInstanced=false`（Iris 下自动 Legacy）。  
流程：每次 `clear` → 单场景 → 等稳态 → `/viccolor stats` + `VicColor perf:`。

**方式 B — bench12k 单点（P2 DoD 主表）：**

| 版本 | 环境 | 测试内容 | billboardPath | billboard | cpuTick | workerPack | triple | route | 来源 |
|------|------|----------|---------------|-----------|---------|------------|--------|-------|------|
| 1.4.1 | Iris ON | 12k 点云 | — | ~11933 | **~24 ms** | — | — | particle-engine | 历史基线 |
| 1.4.2 | **关光影** | bench12k 单点 | `attribute-instanced` | **12000** | **0.08 ms** | — | **true** | post-world | stats 23:45:15 |
| 1.4.2 | **Iris ON** | bench12k 单点 | `legacy` | **12000** | **0.09 ms** | 0.09 ms | false | particle-engine | perf 23:45:31 |

**方式 A — 点云 12k 单点（同次 log 补充）：**

| 版本 | 环境 | 测试内容 | billboardPath | billboard | cpuTick | triple | route | 来源 |
|------|------|----------|---------------|-----------|---------|--------|-------|------|
| 1.4.2 | 关光影 | 点云 12k | `attribute-instanced` | 12000 | 0.57 ms | true | post-world | perf 23:45:11 |
| 1.4.2 | Iris ON | 点云 12k | `legacy` | 12000 | 0.60 ms | false | particle-engine | stats 23:45:36 |

**P2 目标（关光影 12k）：** `cpuTick` 相对 1.4.1 下降 ≥15%；`upload ms` 无回归或下降。

**结论：** bench12k 单点关光影 `cpuTick=0.08 ms`、Iris `cpuTick=0.09 ms`，相对 1.4.1 Iris 点云基线 ~24 ms **大幅达标**。Iris 下 Billboard 走 `legacy`（`triple=false`，PMB 禁用属预期）；P2-4 目标为恢复 Iris instancing。

### 历史混场 / Refresh 参考（2026-06-07，非 P2-3 主表）

| 版本 | 环境 | 测试内容 | billboard | cpuTick | 备注 |
|------|------|----------|-----------|---------|------|
| 1.4.2 | 关光影 | bench12k 双点 | 24000 | 0.90 ms | 混场 |
| 1.4.2 | 关光影 | sphere3 Refresh | — | 0.00 ms | draw≈0.11 ms，`refresh-buffer` |
| 1.4.2 | Iris ON | sphere3 Refresh | — | 0.00 ms | draw≈0.15 ms，`refresh-instanced` |
| 1.4.2 | Iris ON | sphere3 + bench12k 混场 | 29586 | 0.00 ms | 压力场景 |

---

## P3 压测 — GPU cull compact + indirect 零读回

> **目标：** draw 侧剔除可量化；`visible` / `culled` / `indirect` 写入 perf；cpuTick 相对 P2 无 >10% 回归。  
> **前置：** P3-1～P3-3 代码落地；`enable_frustum_cull_sodium=true`（P3-2 验收后）。  
> **命令：** 见 `计划/P3-测试.md`。

### 固定场景 — bench12k 单点

```
/particlevic clear
/particlevic effect bench12k minecraft:end_rod ~ ~2 ~
```

**视角说明：**

- **全屏** — 准星对准粒子球心，距离约 5–8 格
- **背对** — 转身 180°，确保球体在视锥外

### P3 记录表（1.4.3 实测，2026-07-02）

| 版本 | 环境 | 视角 | billboard | visible | culled | cpuTick | indirect | path | route | 备注 |
|------|------|------|-----------|---------|--------|---------|----------|------|-------|------|
| 1.4.3 | 关光影 | **全屏 单点** | 12000 | **12000** | **0** | **0.04–0.08 ms** | **12000** | attribute-instanced | post-world | §2.3 通过；log 02:04–02:05 |
| 1.4.3 | 关光影 | **背对 单点** | 12000 | **0** | **12000** | **0.06 ms** | **0** | attribute-instanced | post-world | 100% culled；log 02:05:48 |
| 1.4.3 | 关光影 | **转回 单点** | 12000 | **12000** | **0** | **0.07 ms** | **12000** | attribute-instanced | post-world | ~4 s 恢复；log 02:06:12 |
| 1.4.3 | Iris ON | **全屏 单点** | 12000 | — | — | **0.07–0.10 ms** | 0 | legacy | particle-engine | frustumCull=off；视觉 ✓（01:25 log） |
| 1.4.3 | 关光影 | sphere3 | 690 refresh | — | — | 0.02 ms | — | refresh-instanced | post-world | 自转/shake 修复 ✓ |

**2026-07-02 §2.3 正式验收（log `latest.log` 02:04–02:06，修复后 jar）：**

| 检查项 | 结果 |
|--------|------|
| GPU compute cull 无 bypass | **通过** — 无 `false negative` WARN/ERROR |
| `indirect = visible`（稳态） | **通过** — 面向 12000/12000；背对 0/0 |
| Phase6 perf | `scanned=12000 visible=12000 culled=0 indirect=12000`（面向） |
| 崩溃 / GL 错误 | **通过** — 无 `GL_INVALID`、无 JVM crash |
| cpuTick 回归 | **通过** — 0.04–0.08 ms vs P2 基线 0.08 ms（≤+10%） |

**2026-07-02 代码修复（归档）：**

| 修复项 | 说明 |
|--------|------|
| `visibleCounterSsbo` | attribute cull 路径补 `glBufferData(4)`，修复 GPU `atomicAdd` 恒为 0 |
| bypass 移除 | 不再跳过 compact/finalize；debug 模式仅 ERROR 日志 |
| indirect 返回值 | cull 成功且 `enable_indirect_draw=true` 时恒 `-2`（含 visible=0 背对场景） |
| perf 统计 | `recordCull` / `recordIndirectDraw` 每帧写入；不再被 `recordFrameRendered` 覆盖 |
| `ensureGpuCapacityForInstances` | indirect 路径跳过 `uploadStaging` 时预分配实例 VBO，修复 `glCopyBufferSubData` → 驱动崩溃 |

**2026-07-02 早期验收（log 01:25–01:27，visibleCounter 修复前）：** 背对 `culled=12000` ✓；面向曾 bypass（`false negative`）→ 已由上表 §2.3 替代。

**2026-07-02 早期混场（log 01:13–01:18，归档）：** 背对混场 `visible=0 culled=33576`；混场 cpuTick 0.19–0.31 ms。

**P3 目标：**

| 指标 | 相对 P2 |
|------|---------|
| 全屏 cpuTick | ≤ **+10%**（关光影 ≤0.09 ms） |
| 背对 culled | **>50%**（visible <6000） |
| draw 热路径 | 无 `readVisibleCount()` 参与 instanced draw（P3-1） |

**P2 对照（勿删）：** 关光影 0.08 ms / Iris 0.09 ms（§P2-3 纯净基线）。

---

## P1 实验路径（归档，勿生产开启）

| 开关 | 期望 path | 结果 |
|------|-----------|------|
| `enable_iris_instanced=true` | iris-instanced | ❌ 视觉未验收 → **P2-4** |
| `enable_viewspace_billboard=true` | attribute-instanced | 🟡 无视觉差异，默认 false |

---

## 验收清单

- [x] P1 稳定路径可复现（1.4.1）
- [x] P2 三重缓冲关光影无回归（sphere3 refresh-buffer draw≈0.11 ms）
- [x] P2-3 12k single 两行填完（bench12k：关光影 0.08 ms / Iris 0.09 ms，2026-07-01）
- [x] P3 cull 三档填完（纯净 bench12k 全屏/背对/转回 + Iris 全屏，2026-07-02）
- [x] P3 面向可见性 / sphere3 无回归
- [x] P3 cpuTick 相对 P2 回归 ≤10%（单点 0.04–0.08 ms vs 基线 0.08 ms）
- [x] P3 §2.3 GPU cull 无 bypass + `indirect=visible`（2026-07-02 02:04 log）
- [x] P4 bench12k 三档（zeroReadback false + true，2026-07-02）
- [x] P4 点云 12k 三档 perf（2026-07-02 11:56–11:58）
- [x] P4 公式 GPU single ≥60 s 无崩溃（会话 C 12:25–12:27）
- [x] P4 sphere3 / Iris 回归（会话 D）
- [x] P4 封板（会话 E gpu_audit）
- [x] P5 全项（会话 F–M：LOD / VRAM / 混场 / decimation / static / motion preset）

---

## P4 压测 — Sim 零读回 + 内存（1.4.4）

> **说明：** P4 主测 bench12k（Script SIMULATED，验证 P3 无回归）+ 点云 12k + 公式 GPU single（验证零 readback）。  
> 测试流程见 `计划/P4-测试.md`。  
> **JVM 建议：** `-Xmx8G`（勿用 12G；Native OOM 与堆上限正相关）。

### 会话 A — 默认关零读回（2026-07-02 04:16）

配置：`simZeroReadback=false` · log `latest.log` 04:16–04:17

#### bench12k 三档

| 版本 | 环境 | 视角 | billboard | visible | culled | cpuTick | indirect | path | 备注 |
|------|------|------|-----------|---------|--------|---------|----------|------|------|
| 1.4.4 | 关光影 | **全屏 单点** | 12000 | **12000** | **0** | **0.04–0.05 ms** | **0** | attribute-instanced | log 04:16:40–04:17:00 |
| 1.4.4 | 关光影 | **背对 单点** | 12000 | **0** | **12000** | **0.07–0.08 ms** | **0** | attribute-instanced | 100% culled；log 04:17:20–30 |
| 1.4.4 | 关光影 | **转回 单点** | 12000 | **12000** | **0** | **0.08–0.09 ms** | **0** | attribute-instanced | ~6 s 恢复；log 04:17:40–50 |

| 检查项 | 结果 |
|--------|------|
| cull 三档 | **通过** — 12000/0、0/12000、12000/0 |
| cpuTick 相对 P3 | **通过** — 0.04–0.09 ms vs P3 0.04–0.08 ms（≤+10%） |
| 崩溃 / GL 错误 | **通过** — 无 `GL_INVALID`、无 JVM crash |
| `indirect=0` | **预期** — bench12k 为 `end_rod`（半透明）；半透明走 CPU 保序 cull |

---

### 会话 B — 零读回 + Ping-Pong（2026-07-02 11:53–11:58）

配置：`simZeroReadback=true` · `simPingPong=true` · `-Xmx8G` · log `latest.log` 11:53–11:59 · 崩溃报告 `错误报告-2026-7-2_11.59.02`

#### 公式 GPU single（P4-1/2 冒烟）

| 版本 | 环境 | scanned | visible | cpuTick | path | 备注 |
|------|------|---------|---------|---------|------|------|
| 1.4.4 | 关光影 | **1** | **1** | **0.03–0.07 ms** | attribute-instanced | 11:53:59–11:55:09，~2 min 稳定 |
| 1.4.4 | 关光影 | **1** | **1** | **0.02 ms** | attribute-instanced | 11:58:49，点云测后复测 |

| 检查项 | 结果 |
|--------|------|
| 运动连续 / 无整批消失 | **通过**（perf 侧） |
| ≥60 s 无崩溃 | **未通过** — 11:58:52 GL OOM（见下） |
| Ping-Pong / 零 readback | **工具就绪** — `enable_sim_debug_audit=true` + `/viccolor gpu_audit` | 待游戏内一行 OK |

#### bench12k 三档（零读回开启下回归）

| 版本 | 环境 | 视角 | billboard | visible | culled | cpuTick | indirect | path | 备注 |
|------|------|------|-----------|---------|--------|---------|----------|------|------|
| 1.4.4 | 关光影 | **全屏 单点** | 12000 | **12000** | **0** | **0.04–0.10 ms** | **0** | attribute-instanced | log 11:55:19–59 |
| 1.4.4 | 关光影 | **背对 单点** | 12000 | **0** | **12000** | **0.08–0.09 ms** | **0** | attribute-instanced | log 11:56:09–19 |
| 1.4.4 | 关光影 | **转回 单点** | 12000 | **12000** | **0** | **0.06–0.10 ms** | **0** | attribute-instanced | log 11:56:29+ |

| 检查项 | 结果 |
|--------|------|
| cull 三档 | **通过** |
| cpuTick 相对 P3 | **通过** — ≤+10% |
| 与 simZeroReadback=false 对比 | **perf 等价**（Script 不走 GPU sim SSBO） |

#### 点云 12k 三档（闪烁修复验收）

命令：`/particlevic pointcloud minecraft:end_rod ~ ~2 ~ Square01_pointcloud_output 600`

| 版本 | 环境 | 视角 | billboard | visible | culled | cpuTick | path | 备注 |
|------|------|------|-----------|---------|--------|---------|------|------|
| 1.4.4 | 关光影 | **全屏 单点** | 12000 | **12000** | **0** | **0.37–0.81 ms** | attribute-instanced | log 11:56:59–11:58:09 |
| 1.4.4 | 关光影 | **背对 单点** | 12000 | **0** | **12000** | **0.60–0.69 ms** | attribute-instanced | log 11:57:39–49 |
| 1.4.4 | 关光影 | **转回 单点** | 12000 | **12000** | **0** | **0.37 ms** | attribute-instanced | log 11:57:59 |

| 检查项 | 结果 |
|--------|------|
| cull 三档 | **通过** — perf 12000/0、0/12000、12000/0 |
| cpuTick | **预期偏高** — 12k 点云 vs bench12k 0.04–0.10 ms |
| 视觉无闪烁 | **待用户确认** |
| clear 后 GPU 显存释放 | **疑似不足** — 见崩溃 |

#### 会话 B 崩溃（11:58:52–53）

| 时间 | 事件 |
|------|------|
| 11:58:49 | 公式 single `scanned=1`，cpuTick 0.02 ms，正常 |
| 11:58:52 | **GL_OUT_OF_MEMORY**（NVIDIA）→ instancing 禁用 → legacy 回退 |
| 11:58:53 | **JVM Native OOM**（malloc 失败）→ 进程退出 |

**归因：** 非 ping-pong 逻辑 bug；同 session 内 bench12k + 点云 12k 后 GPU 缓冲未释放（**W4-A 已修复**：`enable_gpu_shrink_on_clear=true` 时 clear 会 shrink）。

---

**归因：** 非 ping-pong 逻辑 bug；同 session 内 bench12k + 点云 12k 后 GPU 缓冲未释放（**W4-A 已修复**：`enable_gpu_shrink_on_clear=true` 时 clear 会 shrink）。

---

### 会话 C — shrink 修复 + W4-B 正式验收（2026-07-02 12:24–12:27）

配置：`simZeroReadback=true` · `simPingPong=true` · `enable_gpu_shrink_on_clear=true` · log `latest.log` 12:24–12:27 · **无崩溃正常退出**

#### shrink 触发

| 时间 | 事件 |
|------|------|
| 12:24:20 | `shrink after clear`（测前 clear） |
| 12:25:09 | `shrink after clear`（点云 12k 后 clear） |

#### 点云 12k（shrink 前）

| 时间 | billboard | visible | cpuTick | path |
|------|-----------|---------|---------|------|
| 12:24:50 | 12000 | 12000 | **0.69 ms** | attribute-instanced |
| 12:25:00 | 12000 | 12000 | **0.86 ms** | attribute-instanced |

#### 公式 GPU single（点云 clear + shrink 后，P4-1/2 正式）

| 时间 | scanned | visible | cpuTick | path | 备注 |
|------|---------|---------|---------|------|------|
| 12:25:30 | **1** | **1** | **0.10 ms** | attribute-instanced | 12:25:27 spawn |
| 12:25:50–12:26:50 | **1** | **1** | **0.04–0.05 ms** | attribute-instanced | 稳定 |
| 12:27:00 | **1** | **1** | 0.01 ms | — | 12:27:03 正常存档退出 |

| 检查项 | 结果 |
|--------|------|
| shrink 后 single 无 OOM | **通过** — 对比会话 B 11:58:52 崩溃 |
| ≥60 s 稳定 | **通过** — 12:25:27 → 12:27:03 ≈ **96 s** |
| GL / JVM 崩溃 | **通过** — 无 |
| 连发 single | ⚠️ 12:25:42–12:26:47 多次 spawn；`scanned` 仍=1 |

**W4-B 正式验收：✅ 通过**

---

### 会话 D — sphere3 + Iris bench12k（2026-07-02 12:31–12:35）

配置：`simZeroReadback=true` · log `latest.log` 12:31–12:35 · **无崩溃正常退出**

#### sphere3 Refresh（§1.2）

| 时间 | refresh | path | draw | upload | cpuTick |
|------|---------|------|------|--------|---------|
| 12:31:48–12:33:28 | **240 pt** | **refresh-instanced** | **0.10–0.25 ms** | 0.08–0.43 ms | 0.01 ms |

| 检查项 | 结果 |
|--------|------|
| refresh-instanced 路径 | **通过** |
| GL 错误 / 崩溃 | **通过** — 无 |
| 视觉无颤抖 | **待用户确认** |

#### Iris ON bench12k 面向（§1.3）

光影：`ComplementaryReimagined_r5.7.1.zip`（12:33:53 开启）

| 时间 | billboard | path | cpuTick | route |
|------|-----------|------|---------|-------|
| 12:34:08–12:35:28 | **12000** | **legacy** | **0.05–0.11 ms** | particle-engine |

| 检查项 | 结果 |
|--------|------|
| 12000 可见 | **通过** |
| Legacy cpuTick 0.07–0.10 ms | **通过** — 峰值 0.11 ms |
| pmb/triple | false（Iris 下预期） |

**P4 §1.2 + §1.3：✅ perf 通过**

---

### P4 汇总表

| 版本 | 环境 | 场景 | simZeroReadback | cpuTick | 状态 | 备注 |
|------|------|------|-----------------|---------|------|------|
| 1.4.4 | 关光影 | bench12k 三档 | false | 0.04–0.09 ms | ✅ | 会话 A |
| 1.4.4 | 关光影 | bench12k 三档 | true | 0.04–0.10 ms | ✅ | 会话 B |
| 1.4.4 | 关光影 | pointcloud 12k 三档 | true | 0.37–0.81 ms | ✅ perf | 会话 B；视觉待确认 |
| 1.4.4 | 关光影 | pointcloud 12k 面向 | true | 0.69–0.86 ms | ✅ | 会话 C |
| 1.4.4 | 关光影 | 公式 GPU single ≥60s | true | 0.04–0.10 ms | ✅ | 会话 C；点云 shrink 后 |
| 1.4.4 | 关光影 | sphere3 Refresh | false | refresh draw **0.10–0.25 ms** | ✅ | 会话 D 12:31–12:33 |
| 1.4.4 | Iris ON | bench12k 面向 | false | cpuTick **0.05–0.11 ms** legacy | ✅ | 会话 D 12:34–12:35 Complementary |
| 1.4.4 | shrink on clear | 点云→clear→single | true | — | ✅ | 会话 C；W4-A 验证 |
| 1.4.4 | gpu_audit Sodium | 公式 single | true | drawSync=74 violations=0 | ✅ | 会话 E 15:04 |
| — | — | 无 GL/JVM 崩溃（W4-B） | — | — | ✅ | 会话 C；会话 B 仍 ❌ 历史 |

### 会话 E — gpu_audit + 视觉验收（2026-07-02 15:04）

配置：`simZeroReadback=true` · `simPingPong=true` · `audit=true` · Sodium · log `latest.log`

| 检查项 | 结果 |
|--------|------|
| ping-pong compute | ✅ `swaps=74` `computeRead=691` `computeWrite=690` |
| readback violations | ✅ `violations=0` |
| draw-sync（Sodium） | ✅ `drawSync=74`（预期） |
| GL 越界 / ERROR 刷屏 | ✅ 无（ping-pong write 缓冲预分配后） |
| 视觉 | ✅ 用户确认正常 |

**P4 正式封板：✅**

---

## P5 压测 — LOD + VRAM 预算 + quality_preset（1.4.5）

> **配置：** `quality_preset=balanced` · `enable_effect_lod=true` · `vram_budget_mb=256` · `enable_refresh_gpu_transform=true`  
> **主路径：** Sodium 开、Iris 关 · 测试流程见 `计划/P5-测试.md`

### 会话 F — P5 首包 + P5-3 LOD 回归（2026-07-02 22:18–22:20）

log `latest.log` · jar **1.4.5**

#### bench12k 单点 + 球内回归

| 版本 | 环境 | 视角 | billboard | visible | culled | cpuTick | lodSim | path | 备注 |
|------|------|------|-----------|---------|--------|---------|--------|------|------|
| 1.4.5 | 关光影 | 正常观看 | **12000** | **12000** | 0 | **0.00 ms** | 0 | attribute-instanced | 22:19:20–40 |
| 1.4.5 | 关光影 | 球内斜向 | **12000** | 1166→12000 | 部分 | 0.00 ms | 0 | attribute-instanced | 较旧 ~308 visible 已修复 |
| 1.4.5 | 关光影 | 背对 | **12000** | **0** | 12000 | 0.00 ms | 0 | attribute-instanced | GPU cull 100%；22:19:50 |
| 1.4.5 | 关光影 | 背对 LOD | 0 | 12000 | 0 | 0.00 ms | **1** | — | emitter 停 draw；22:19:10 |

#### Refresh GPU + 混场（P5-6 子集）

| 版本 | 场景 | refresh | path | billboard | cpuTick | gpu_audit | 备注 |
|------|------|---------|------|-----------|---------|-----------|------|
| 1.4.5 | sphere3 | **240 pt** | **refresh-gpu** | 0 | 0.00 ms | — | 22:20:00 |
| 1.4.5 | 点云 12k + single | 0 | — | **12001** | 0.68 ms | **OK** | 22:20:20；混场收口 |

| 检查项 | 结果 |
|--------|------|
| quality_preset=balanced | ✅ log 启动 |
| Refresh GPU transform | ✅ `refresh-gpu` |
| 混场 lone single | ✅ `billboard=12001` + gpu_audit |
| clear + shrink | ✅ 多次 `shrink after clear` |
| P5-3 距离 LOD（>96 / >160） | ⬜ 本 session 未飞测（`lodFrozen=0`） |

---

### 会话 H — P5-3 距离 LOD 正式验收（2026-07-02 22:54–22:58）

log `latest.log` · jar **1.4.5** · spawn `(275.5, 66.5, -49.5)` · `effectLod=true` `lodDraw=96` `lodSim=160`

#### bench12k 距离分档（TP 飞测）

| 时间 | 位置（约） | 距 spawn | billboard | lodSim | lodFrozen | cpuTick | 备注 |
|------|------------|----------|-----------|--------|-----------|---------|------|
| 22:54:09 | 近距 spawn | ~0 | **12000** | 0 | 0 | 0.00 ms | 稳态 ACTIVE |
| 22:54:51→59 | Y≈167 | **~100** | **0** | **1** | 0 | 0.00 ms | >D₁ 停 draw |
| 22:55:34→39 | Y≈231 | **~164** | **0** | 0 | **1** | 0.07 ms | >D₂ FROZEN |
| 22:55:59 | 回 spawn | ~0 | **12000** | 0 | 0 | 0.00 ms | 恢复 ACTIVE |
| 22:56:55→59 | Z≈-151 | **~101** | **0** | **1** | 0 | 0.00 ms | 水平距 D₁ |
| 22:57:30→39 | Z≈-215 | **~165** | **0** | 0 | **1** | 0.00 ms | 水平距 D₂ |
| 22:57:59 | 回 spawn | ~0 | **12000** | 0 | 0 | 0.00 ms | 恢复 |

| 检查项 | 结果 |
|--------|------|
| D₁（96）停 draw | ✅ `billboard=0` `lodSim=1` |
| D₂（160）停 sim | ✅ `lodFrozen=1` |
| 飞回恢复 | ✅ `billboard=12000` |
| cpuTick 远距不升 | ✅ 0.00–0.07 ms |

**P5-3 距离 LOD 正式验收：✅**

---

### P5-6 — 双点 24k + Refresh+Billboard 混场

#### 双点 bench12k（24k Billboard）

```
/particlevic clear
/particlevic effect bench12k minecraft:end_rod ~ ~2 ~
/particlevic effect bench12k minecraft:end_rod ~3 ~2 ~
/viccolor stats
```

| 版本 | 环境 | billboard | cpuTick | path | route | 来源 |
|------|------|-----------|---------|------|-------|------|
| 1.4.2 | 关光影 | **24000** | **0.90 ms** | attribute-instanced | post-world | §P2 历史混场 |
| 1.4.5 | 关光影 | **24000** | **0.00 ms** | attribute-instanced | post-world | log 22:44:23–33 |
| 1.4.5 | 关光影 | refresh 240 + **12000** | **0.00–0.01 ms** | refresh-gpu + attribute-instanced | post-world | log 22:44:53–22:45:23 |

**目标：** `billboard≈24000`；`cpuTick` 相对单点 12k（0.00–0.08 ms）可接受上升，无 GL OOM。

#### Refresh + Billboard 混场（推荐脚本）

```
/particlevic clear
/particlevic effect sphere3 minecraft:end_rod ~ ~2 ~
/particlevic effect bench12k minecraft:end_rod ~3 ~2 ~
/viccolor stats
```

| 版本 | 环境 | refresh | billboard | cpuTick | 备注 |
|------|------|---------|-----------|---------|------|
| 1.4.2 | 关光影 | 240 pt | 29586 | 0.00 ms | §P2 历史 |
| 1.4.5 | 关光影 | **240 pt** `refresh-gpu` | **12000** | **0.00–0.01 ms** | log 22:44:53+；✅ |

---

### 会话 G — P5-2 + P5-6 正式验收（2026-07-02 22:42–22:45）

log `latest.log` · jar **1.4.5**（含 P5-2 evict 代码）

#### P5-2 VRAM

| 时间 | 场景 | vram= | 事件 |
|------|------|-------|------|
| 22:42:53 | bench12k 12k | **2 MB** | 稳态（旧 jar 为 0） |
| 22:43:37 | clear | **1 MB** | `shrink after clear` |
| 22:44:23 | 双点 24k | **4 MB** | billboard=24000 |
| 22:44:43 | clear | shrink | — |
| 22:44:53 | sphere3+bench12k | **2 MB** | refresh-gpu 240pt |
| 22:45:32 | clear | **1 MB** | shrink |

| 检查项 | 结果 |
|--------|------|
| 12k 稳态 vram= >0 | ✅ **2 MB** |
| 24k vram 上升 | ✅ **4 MB** |
| clear 后 vram 下降 | ✅ 2→1 MB |
| 超预算 evict log | ⬜ 未触发（256MB 预算，峰值 4MB） |
| GL / 崩溃 | ✅ 正常退出 |

#### P5-6 双点 24k

| 时间 | billboard | visible | cpuTick | workerPack | vram |
|------|-----------|---------|---------|------------|------|
| 22:44:23 | **24000** | 18095 | 0.00 ms | 0.40 ms | 4 MB |
| 22:44:33 | **24000** | **24000** | 0.00 ms | 0.30 ms | 4 MB |

#### P5-6 Refresh + Billboard

| 时间 | refresh | path | billboard | draw |
|------|---------|------|-----------|------|
| 22:44:53 | 240 pt | refresh-gpu | 12000 | 0.06 ms |
| 22:45:03+ | 240 pt | refresh-gpu | 12000 | 0.01 ms |

**P5-2 / P5-6 正式验收：✅**

---

### P5-2 — VRAM 预算器（1.4.5 二段）

| 能力 | 说明 |
|------|------|
| `vram_budget_mb` | quality_preset 映射；Sim 槽位 `maxSlotsFromVramBudget()` |
| perf `vram=` | **全量估算**：Sim SSBO + Refresh 模板/输出 + Billboard/Refresh VBO + attribute cull |
| evict | 超预算：FROZEN Refresh GPU 模板丢弃 · sim 死亡槽 compact · 峰值 VBO/cull shrinkToFit |
| shrink on clear | W4-A 保留；clear 后 `vram=` 应下降 |

**验收命令：**

```
/particlevic effect bench12k minecraft:end_rod ~ ~2 ~
# 等 10s → log Phase6 perf 行 vram= 应 >0（12k 实例缓冲）
/particlevic clear
# shrink 后 vram= 下降
```

| 检查项 | 结果 |
|--------|------|
| 12k 稳态 vram= >0 | ✅ **2 MB**（22:42:53） |
| clear 后 vram 下降 | ✅ 2→**1 MB**（22:43:37） |
| 超预算 evict log | ⬜ 未触发（256MB 预算内，正常） |

---

### 会话 I — P5-5 static compile + P5-4 decimation 首验（2026-07-02 23:29–23:32）

log `latest.log` · jar **1.4.5** · `enable_script_static_compile=true` · `enable_refresh_decimation=true`

#### P5-5 bench12k

| 时间 | 事件 | 结果 |
|------|------|------|
| 23:29+ | spawn bench12k | log `script static compile: bench12k refresh points=12000` |
| 稳态 | perf | `refresh=12000pt path=refresh-gpu`（**非** `billboard=12000`） |
| cpuTick | — | **≈0 ms**（无后续 Python emit） |

#### P5-4 sphere3 远距抽稀

| 距 spawn | perf refresh | 备注 |
|----------|--------------|------|
| 近距 <48 | **240 pt** | refresh-gpu |
| 远距 >48 | **≈120 pt** | stride=2 halve |

**P5-5 / P5-4 首验：✅**

---

### 会话 J — P5-4 近→远→近恢复（2026-07-02 23:35–23:36）

log `latest.log` · jar **1.4.5** · sphere3 @ `(276.5, 65.5, -41.5)`

| 阶段 | refresh pt | 备注 |
|------|------------|------|
| 近距 | **240** | 稳态 |
| 远距后退 | **120** | decimation 生效 |
| 飞回近距 | **240** | 恢复 full count |

**P5-4 往返恢复：✅**

---

### 会话 K — P5-7 首测失败（2026-07-02 23:43–23:46）

log `latest.log` · jar **1.4.5**（motion preset 初版，**未**含 orbit 坐标 / localT 修复）

| 命令 | 视觉 | log |
|------|------|-----|
| `@motion:orbit_y` | ❌ 不可见 | `billboard=1` 但位置错误 |
| — | — | WARN `all motion expressions empty` |
| — | — | WARN `formula compile failed`（`linear_drift` 使用 `t` 非 `localT`） |
| gpu_audit | — | `gpuSimSingles=1`（sim 在跑，draw 位置错） |

**归因：** `orbit_y` 写局部偏移字面量被当世界坐标；`linear_drift` 用非法变量 `t`。

---

### 会话 L — P5-7 orbit_y 修复后（2026-07-03 00:13–00:19）

log `latest.log` · jar **1.4.5**（坐标语义 + `localT` 修复；角速度默认仍偏大）

| 时间 | 事件 | gpuSim | billboard | 备注 |
|------|------|--------|-----------|------|
| 00:17:24 | `@motion:orbit_y` spawn | 1 | 1 | `zeroReadback OK` |
| 00:17:34 | bench12k static compile | — | — | refresh=12000 refresh-gpu |
| 00:17:42–00:18:14 | 单粒子续跑 | 1→0 | 1 | maxAge=600 tick 自然消失 |
| 公式/motion WARN | — | — | — | **无** |

**视觉：** 可见但轨迹呈 **六边形**（`orbitRotSpeedY=1.0 rad/tick` 步长过粗）。

**hotfix：** 默认改为 `speedScale × 0.05 rad/tick`（同 jar 链后续构建）。

---

### 会话 M — P5-7 正式验收（2026-07-03 00:25–00:27）

log `latest.log` · jar **1.4.5**（含角速度 hotfix）

#### `@motion:linear_drift`

| 时间 | 事件 | 结果 |
|------|------|------|
| 00:26:55 | 命令块设置 | `"@motion:linear_drift"` |
| 00:26:57 | spawn | `gpuSimSingles=1` `liveSingles=1` |
| 00:26:57–00:27:27 | 稳态 ~30 s | `billboard=1` `attribute-instanced` |
| 00:27:27 | 到期 | `gpuSimSingles=0` |
| WARN/ERROR | — | **无** formula/motion 错误 |

**视觉：** ✅ 自 spawn 点沿 +Y 缓慢上浮（用户确认）。

#### `@motion:orbit_y`（会话 L + hotfix，交叉引用）

| 检查 | 结果 |
|------|------|
| 圆轨视觉 | ✅ 用户确认正常（hotfix 后） |
| gpu_audit | ✅ violations=0 |

**P5-7 正式验收：✅**（orbit_y + linear_drift）

---

### P5 汇总表

| 版本 | 场景 | cpuTick | vram 观测 | 状态 |
|------|------|---------|-----------|------|
| 1.4.5 | bench12k 单点 | 0.00 ms | 2 MB | ✅ 会话 F/G |
| 1.4.5 | sphere3 refresh-gpu | draw 0.03 ms | — | ✅ |
| 1.4.5 | 点云+single 混场 | 0.68 ms | gpu_audit OK | ✅ 会话 F |
| 1.4.5 | 双点 24k | 0.00 ms | **4 MB** | ✅ 会话 G |
| 1.4.5 | sphere3+bench12k | 0.00 ms | 2 MB | ✅ 会话 G |
| 1.4.5 | P5-3 距离 LOD | 0.00 ms | 2 MB | ✅ 会话 H |
| 1.4.5 | P5-5 static compile | ≈0 ms | refresh=12000 | ✅ 会话 I |
| 1.4.5 | P5-4 decimation 240↔120 | — | — | ✅ 会话 I/J |
| 1.4.5 | P5-7 motion preset | draw-sync OK | — | ✅ 会话 M（K 失败已修） |

**P5 正式封板：✅**（2026-07-03 全项游戏内验收完成）

---

## P6 压测 — draw-sync 削减 + L6 完善（1.4.6）

> **对照：** P5 会话 M — `@motion:linear_drift` · `drawSync=604` calls/30s · `readback bytes=106304` · `violations=0`  
> **目标：** P6-1 实现后 `drawSync` bytes ↓≥90% 或 calls=0；bench12k cpuTick 无 >10% 回归。  
> **流程：** 见 `计划/P6-测试.md`

### 会话 N — P6 正式验收（2026-07-03 22:08–22:09）

log `latest.log` · jar **1.4.6** · 配置 `zeroReadback=true` `gpuDrawSsbo=true` `pingPong=true`

#### N-1 `@motion:orbit_y` single（Sodium，关光影）

| 检查 | 1.4.5 基线 | 1.4.6 实测 | 结果 |
|------|------------|------------|------|
| `drawSync` calls | ~1×activeSlots/tick | **0** | ✅ ↓100% |
| readback bytes | ~176/slot | **0** | ✅ |
| `violations` | 0 | **0** | ✅ |
| path | attribute-instanced + readback | **SSBO draw** (`drawRead=1051`) | ✅ P6-1 |
| 视觉 | 圆轨 | 圆轨 | ✅ 用户确认 |

代表性 gpu_audit（22:08:49）：

```
readback: calls=0 bytes=0 violations=0 drawSync=0
zeroReadback: OK (no particle SSBO glGetBufferSubData)
pingPong compute: OK
```

#### N-2 bench12k static compile（Sodium 基线继承 P5）

| 检查 | 1.4.5 | 1.4.6 | 结果 |
|------|-------|-------|------|
| static compile | refresh=12000 | `bench12k refresh points=12000` | ✅ |
| cpuTick | 0.00 ms | **0.00 ms**（perf 稳态） | ✅ 无 >10% 回归 |
| path | refresh-gpu | refresh-gpu（Script 路径不变） | ✅ |

> 注：会话 N 主测 orbit_y drawSync；bench12k 正式数字见 **会话 O**（23:27 同 jar 复验）。

#### N-3 混场 bench12k + 循环 single（Iris Legacy，22:09）

| 检查 | 预期 | 实测 | 结果 |
|------|------|------|------|
| bench12k compile | 12000 pt | `refresh points=12000` | ✅ |
| 混场 liveSingles | 可见 | `liveSingles=240` `highWater=240` | ✅ |
| Iris path | legacy + draw-sync | `drawSync=1394`（Legacy 预期 readback） | ✅ 文档化 |
| 视觉 | single 与 refresh 共存 | 用户验收 ✅ 顺畅 | ✅ |

Iris 下 `drawSync>0` 为 Legacy attribute 路径**预期行为**（P6-1 DoD 针对 Sodium SSBO draw）；混场稳定性由 hotfix 链（spawn flush / Legacy readback 移至 draw 前）保证。

#### N-4 clear + shrink + 命令块循环（用户验收）

| 检查 | 结果 |
|------|------|
| 24–240 粒子循环 spawn | 无概率飞走 / 无批量消失 |
| >64 粒子 | 无 GL_INVALID indirect 崩溃 |
| Iris 数万 mixed | 命令块 single 无明显断续 |
| 视觉总评 | ✅ **均正确且顺畅**（用户 2026-07-03 确认） |

---

### 会话 O — Sodium bench12k 正式压测（2026-07-03 23:26–23:27）

log `latest.log` · jar **1.4.6** · **关光影**（23:26:56 `enableShaders=false`）· P6-2/P6-4 代码包

#### O-1 bench12k refresh-gpu 稳态

| 时间 | refresh | path | cpuTick | draw | pmb | triple | route |
|------|---------|------|---------|------|-----|--------|-------|
| 23:27:07 | 12000 | refresh-gpu | **0.00 ms** | 0.09 ms | true | true | post-world |
| 23:27:17 | 12000 | refresh-gpu | **0.00 ms** | 0.05 ms | true | true | post-world |
| 23:27:27 | 12000 | refresh-gpu | **0.00 ms** | 0.06 ms | true | true | post-world |

| 检查 | 结果 |
|------|------|
| static compile | `bench12k refresh points=12000` ✅ |
| pack / upload | 0.01–0.07 ms / 0.04–0.07 ms |
| 相对 P5 0.00 ms cpuTick | **无回归** ✅ |
| GL 错误 | 无 ✅ |

#### O-2 gpu_audit（bench12k 稳态，无 live single）

| 时间 | drawSync | violations | syncBarrier | bufferPool |
|------|----------|------------|-------------|------------|
| 23:27:18 | **0** | 0 | sim=0 refresh=4146 cull=0 | hits=3 misses=6 |
| 23:27:23 | **0** | 0 | refresh=5399 | 同左 |
| 23:27:27 | **0** | 0 | refresh=6359 | 同左 |

```
zeroReadback: OK (no particle SSBO glGetBufferSubData)
tripleFence: wait=0 immediate=0 timeout=0
```

> `syncBarrier refresh=N` 为 Refresh GPU 每帧 barrier 会话累计；`sim=0` 因未 spawn 公式 single。

---

### 会话 P — Iris 复核 + P6 审计行（2026-07-03 23:06–23:07）

log `latest.log`（同日前段）· jar **1.4.6** · **Iris ON**

| 场景 | path | cpuTick | draw | drawSync | 备注 |
|------|------|---------|------|----------|------|
| bench12k ×1 | refresh-buffer | 0.00 ms | 1.95–2.42 ms | — | Iris 禁用 refresh instancing |
| bench12k + 1 single | legacy | — | — | **2**（352 B） | SSBO draw unavailable |
| bench12k only（clear 后 audit） | refresh-buffer | 0.00 ms | ~2 ms | **194†** | †会话累计，非 live 194 粒子 |

gpu_audit 新行（23:06:24）：

```
bufferPool: hits=2 misses=7 floatHits=0 intHits=0
syncBarrier: sim=3 refresh=0 cull=0
draw: attribute-instanced + draw-sync (SSBO draw unavailable)
```

Iris Legacy drawSync **预期**；与 Sodium `drawSync=0` 对照完整。

### P6 记录表

| 版本 | 场景 | drawSync bytes/tick | cpuTick | draw | violations | 状态 |
|------|------|---------------------|---------|------|------------|------|
| 1.4.5 | orbit_y single（基线） | ~176×1 | 0.01 ms | — | 0 | ✅ 会话 M |
| 1.4.5 | linear_drift 30s | 106304 total | 0.01 ms | — | 0 | ✅ 会话 M |
| 1.4.5 | bench12k refresh-gpu | N/A | 0.00 ms | — | 0 | ✅ 会话 F/G |
| 1.4.6 | orbit_y single Sodium | **0** | 0.00 ms | SSBO | 0 | ✅ 会话 N |
| 1.4.6 | bench12k refresh-gpu Sodium | **0** | **0.00 ms** | **0.05–0.09 ms** | 0 | ✅ **会话 O** |
| 1.4.6 | bench12k Iris refresh-buffer | Legacy 预期 | 0.00 ms | ~2 ms | 0 | ✅ 会话 P |
| 1.4.6 | 混场 Iris Legacy 240 single | Legacy 预期 | 峰值 6.25 ms‡ | — | 0 | ✅ 会话 N |

### P6 DoD 核对

| 项 | 状态 |
|----|------|
| Sodium drawSync ↓≥90%（或 =0） | ✅ 176→0（100%） |
| bench12k cpuTick 无 >10% 回归 | ✅ 0.00 ms |
| 混场 lone single + static compile | ✅ |
| benchmarks §P6 ≥2 场景数字 | ✅ |
| clear/shrink 无 GL OOM | ✅ |
| P6-2 DirectBuffer 池扩展 | ✅ 代码 |
| P6-4 syncBarrier + tripleFence 审计 | ✅ gpu_audit |
| P6-6 Iris PMB | ⬜ 延后（非 DoD 阻塞） |

‡混场含 12810 refresh + 14000 billboard + Iris Legacy draw；稳态 single 场景 cpuTick≈0。

**P6 正式封板：✅**（2026-07-03；会话 N/O/P 归档完成）

---

## P7 压测 — LOD 文档定稿 + preset v2（1.4.7）

> **流程：** 见 `计划/P7-测试.md`  
> **文档：** `P7-LOD参考.md` · `P7-effect作者指南.md` · `P7-架构白皮书.md`

### 会话 Q — P7-4 首测（2026-07-03 23:49–23:52）

log `latest.log` · jar **1.4.7** · Sodium 关光影 · `quality_preset=balanced` · D₁/D₂=96/160

#### Q-1 bench12k refresh-gpu（ACTIVE 近距）

| 时间 | refresh | path | cpuTick | draw | lodSim | lodFrozen |
|------|---------|------|---------|------|--------|-----------|
| 23:49:57 | 12000 | refresh-gpu | **0.00 ms** | 0.06–0.12 ms | 0 | 0 |
| 23:50:57 | 12000 | refresh-gpu | **0.00 ms** | 0.07 ms | 0 | 0 |

| 检查 | 结果 |
|------|------|
| static compile | `bench12k refresh points=12000` ✅ |
| pmb/triple | true/true ✅ |
| clear shrink | 23:51:42 `shrink after clear` ✅ |
| 相对 1.4.6 会话 O | 无回归 ✅ |

#### Q-2 `@motion:spiral_xy`（P7-8）

| 时间 | 检查 | 结果 |
|------|------|------|
| 23:51:56 | spawn | `gpuSimSingles=1` `liveSingles=1` ✅ |
| 23:51:56 | gpu_audit | `drawSync=0` `violations=0` ✅ |
| 23:51:56 | pingPong | `drawRead=999` `computeWrite=1027` ✅ |
| 23:51:57 | perf path | `billboard=1 path=ssbo` ✅ |
| 23:52:07 | 稳态 ~11s | `dispatches=216` `drawSync=0` ✅ |
| 23:52:07 | audit 文案 | `pingPong draw: OK` ✅ |

gpu_audit（23:52:07）：

```
readback: calls=0 bytes=0 violations=0 drawSync=0
zeroReadback: OK (no particle SSBO glGetBufferSubData)
pingPong draw: OK (draw reads post-compute write buffer)
```

#### Q-3 LOD 三档（P7-1 待补 → 见会话 R）

| 档位 | 日志 | 状态 |
|------|------|------|
| ACTIVE ≤96m | bench12k 可见，`lodSim=0` | ✅ 会话 Q |
| SIM_ONLY 96–160m | — | ⬜ → **会话 R** |
| FROZEN >160m | — | ⬜ → **会话 R** |

### 会话 R — LOD 三档 + bench12k 回归（2026-07-03 23:54–23:58）

log `latest.log` · jar **1.4.7** · Sodium · `effectLod=true` · D₁/D₂=96/160  
emitter `bench12k` @ **(275.5, 66.5, -49.5)**

#### R-1 ACTIVE（≤96m）

| 时间 | refresh | path | draw | lodSim | lodFrozen |
|------|---------|------|------|--------|-----------|
| 23:55:31 | 12000 | refresh-gpu | 0.07 ms | 0 | 0 |
| 23:58:21† | 12000 | refresh-gpu | 0.08 ms | 0 | 0 |

† 从 FROZEN 回传至 z≈-53.5（距 emitter ~4 m）后恢复全量 draw。

#### R-2 SIM_ONLY（96–160m）

| 时间 | 操作 | refresh | lodSim | lodFrozen |
|------|------|---------|--------|-----------|
| 23:56:16 | TP → z=-149.5（~100 m） | — | — | — |
| 23:56:21 | 稳态 | **0 pt** path=none | **1** | 0 |
| 23:56:43 | gpu_audit | drawSync=0 | — | — |
| 23:57:42 | 自 FROZEN 回传同点 | — | — | — |
| 23:57:51 | 稳态 | 0 pt | **1** | 0 |

#### R-3 FROZEN（>160m）

| 时间 | 操作 | refresh | lodSim | lodFrozen |
|------|------|---------|--------|-----------|
| 23:57:04 | TP → z=-213.5（~164 m） | — | — | — |
| 23:57:11 | 稳态 | **0 pt** draw=0.00 ms | 0 | **1** |
| 23:57:26 | gpu_audit | drawSync=0 violations=0 | — | — |

#### R-4 收尾

| 检查 | 结果 |
|------|------|
| 三档切换 | ACTIVE↔SIM_ONLY↔FROZEN 均有对应 perf 行 ✅ |
| 回近距恢复 | 23:58:21 `refresh=12000pt` ✅ |
| clear shrink | 23:58:51 `shrink after clear` ✅ |
| drawSync | 全程 0 ✅ |

### P7 记录表

| 版本 | 场景 | 关键指标 | 状态 |
|------|------|----------|------|
| 1.4.7 | bench12k refresh-gpu Sodium | cpuTick=0.00 ms draw≈0.07 ms | ✅ 会话 Q/R |
| 1.4.7 | `@motion:spiral_xy` Sodium | drawSync=0 path=ssbo | ✅ 会话 Q |
| 1.4.7 | LOD 三档 bench12k | lodSim=1 / lodFrozen=1 | ✅ 会话 R |
| 1.4.7 | quality high/ultra 切换 | D₁/D₂ 128/192 | ⬜ 选测 |

### P7 DoD 核对

| 项 | 状态 |
|----|------|
| 三份 P7 文档 | ✅ |
| spiral_xy 代码 + gpu_audit | ✅ 会话 Q |
| bench12k 1.4.7 回归 | ✅ 会话 Q/R |
| LOD 三档 log 归档 | ✅ 会话 R |
| P7 正式封板 | ✅ **2026-07-03** |

**P7 正式封板：✅**（会话 Q + R；1.4.7 release 候选）

