# P7 LOD 完整档参考（1.4.7）

> **用途：** 策划 / 程序 / 压测统一口径。对应 `VicEffectLodGate`、`VicRefreshDecimation`、`VicGpuComputeConfig.applyQualityPreset`。  
> **配置：** `config/viccolor_gpu.properties`

---

## 1. 距离 LOD 三档（特效级 · Script 发射器）

**生效条件：** `enable_effect_lod=true`（`quality_preset=balanced|high|ultra` 默认开；`low` 关）

**距离计算：** `adjustedDist = max(0, dist(camera, emitterOrigin) - boundsRadius)`  
`boundsRadius` 来自 `effect_lod_bounds_radius`（默认 8）或发射器 AABB 推导。

| 档位 | 枚举 | 条件 | draw | sim（Python emit / Refresh 变换） |
|------|------|------|------|-----------------------------------|
| **ACTIVE** | `ACTIVE` | adjustedDist ≤ **D₁** 且（可选）在相机前方 | ✅ | ✅ |
| **SIM_ONLY** | `SIM_ONLY` | D₁ < adjustedDist ≤ **D₂**，或背对相机* | ❌ | ✅ |
| **FROZEN** | `FROZEN` | adjustedDist > **D₂** | ❌ | ❌ |

\*背对剔除：`enable_emitter_frustum_cull=true` 时，draw 路径用 `beginFrameDraw` 判定；sim 路径不用矩阵视锥（避免 post-world 误杀）。

### 1.1 各 quality_preset 默认 D₁ / D₂

| preset | D₁ `effect_lod_draw_distance` | D₂ `effect_lod_sim_distance` | 典型场景 |
|--------|--------------------------------|--------------------------------|----------|
| **low** | —（LOD 关） | — | 低配全活 |
| **balanced** | **96** | **160** | 笔记本默认 |
| **high** | **128** | **192** | 台式推荐 |
| **ultra** | **160** | **256** | 大场景多特效 |

**手动覆盖（properties）：**

```properties
effect_lod_draw_distance=96
effect_lod_sim_distance=160
effect_lod_bounds_radius=8
enable_emitter_frustum_cull=true
```

**perf 观测：** `lodSim=N` `lodFrozen=M`（每 10s perf 行）

---

## 2. Refresh 点密度 LOD（decimation）

**生效条件：** `enable_refresh_decimation=true`（balanced+ 默认开）

| preset | 触发距离 `refresh_decimation_distance` | stride | 效果 |
|--------|----------------------------------------|--------|------|
| balanced | **48** | **2** | 远距点数 ≈ 1/2（240→120 实测 ✅） |
| high | **64** | 2 | 更远才 decimate |
| ultra | **80** | 2 | 更远才 decimate |
| low | —（decimation 关） | — | 全点数 |

**路径：** GPU Refresh transform 读 decimated index；近距恢复全点数（会话 I/J 往返验收）。

---

## 3. 分路径 LOD 行为矩阵（P7 定稿）

| 粒子路径 | 距离 LOD | 视锥 / GPU cull | Iris 下 | 备注 |
|----------|----------|-----------------|---------|------|
| **Script REFRESH**（bench12k/sphere3） | 发射器 D₁/D₂ | Refresh draw 受 LOD；Sodium 可走 refresh-gpu | Iris → refresh-buffer Legacy | static compile 后 cpuTick≈0 |
| **Script SIMULATED billboard** | 发射器 D₁/D₂ | `enable_gpu_cull` + frustum（Sodium） | Legacy BufferBuilder | Worker sim 20Hz |
| **公式 GPU single** | 无发射器* | SSBO draw + optional attribute cull | Legacy draw-sync readback | `@motion:*` preset |
| **shape/text/model 组** | 组 AABB（P3-5 部分） | CPU billboard + GPU cull | Legacy | 非 preset 高频公式 |
| **点云 pointcloud** | 同 Refresh 云 | 同上 | 同上 | PLY 一次上传 |

\*单粒子可用 `tierAt(x,y,z,radius)` 做点级 LOD（API 已有；默认 radius=0）。

---

## 4. quality_preset 全开关映射表

| 开关 | low | balanced | high | ultra |
|------|-----|----------|------|-------|
| `enable_gpu_cull` | false | true | true | true |
| `enable_indirect_draw` | false | true | true | true |
| `enable_triple_buffer` | false | true | true | true |
| `enable_frustum_cull_sodium` | false | false | true | true |
| `enable_refresh_gpu_transform` | false | true | true | true |
| `enable_effect_lod` | false | true | true | true |
| `enable_emitter_frustum_cull` | false | true | true | true |
| `enable_refresh_decimation` | false | true | true | true |
| `enable_script_static_compile` | false | true | true | true |
| `enable_sim_zero_readback` | — | true | true | true |
| `enable_sim_ping_pong` | — | true | true | true |
| `enable_gpu_draw_ssbo_sample` | — | true | true | true |
| `enable_attribute_cull_ssbo_input` | — | true | true | true |
| `vram_budget_mb` | 128 | **256** | 384 | 512 |

> 单项 `enable_*` 在 preset 之后解析，可覆盖 preset。

---

## 5. VRAM 与 sim 槽位

| 项 | 行为 |
|----|------|
| `vram_budget_mb` | 扩容前 `VicGpuMemoryManager.beforeBufferGrowth` 检查 |
| 超预算 | evict 最旧发射器 / shrink on clear |
| perf | `vram=NMB` 每 10s |
| GPU sim slots | `maxSlotsFromVramBudget()` 随预算缩放 |

---

## 6. 推荐调参流程

1. 笔记本默认 **`quality_preset=balanced`**，不改 D₁/D₂。
2. 同存档固定坐标跑 bench12k → 走远/走近 → 看 `lodSim` / `lodFrozen` / 视觉。
3. 多特效混场 OOM → 降 preset 或减 `vram_budget_mb`。
4. Iris 开光影 → 预期 refresh-buffer / legacy；**不以 refresh-gpu 验收 Iris**。
5. 公式 single 压测 → Sodium 关光影 + `/viccolor gpu_audit`（`drawSync=0` 为 P6 DoD）。

---

## 7. 与 benchmarks 交叉引用

| 场景 | 文档 |
|------|------|
| P5 距离 LOD 三档 | `benchmarks.md` 会话 H |
| decimation 240↔120 | 会话 I/J |
| bench12k refresh-gpu | 会话 O |
| drawSync=0 | 会话 N/O |

**P7 填表：** 见 `计划/P7-测试.md` §2（LOD 三档 + preset 切换回归）。
