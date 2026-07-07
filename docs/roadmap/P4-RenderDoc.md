# P4 RenderDoc — Ping-Pong SSBO + 零 readback 验收

> **版本：** 1.4.4（P4 封板） · **场景：** 公式 GPU single（`usesGpuSim()`）  
> **代码审计：** `VicGpuSimReadbackAudit` + `/viccolor gpu_audit`（无 RenderDoc 时的等价验收）

---

## 0. 配置

`config/viccolor_gpu.properties`：

```properties
enable_sim_zero_readback=true
enable_sim_ping_pong=true          # 零读回时自动 true
enable_sim_debug_audit=true        # 或 debug=true
enable_gpu_shrink_on_clear=true    # 大场景后 clear 释放峰值显存
enable_frustum_cull_sodium=false   # 单粒子验收时关 cull，便于看 draw 路径
```

**注意：** Sodium 下公式 single 默认走 **attribute-instanced**（非 SSBO VS draw）。RenderDoc 仍可验证 **compute ping-pong**；SSBO draw 区间仅在无 Sodium 或 SSBO shader 就绪时出现。

验收命令：

```
/particlevic clear
/particlevic single minecraft:end_rod ~ ~2 ~ ~ ~2 ~ startX startY startZ+localT*0.05 200 1|0|0|1 drawDuration:1 1 -
```

等待 10 s 后（单人/集成服聊天框执行，与 `/viccolor stats` 相同）：

```
/viccolor gpu_audit
```

> 命令在**服务端**与**客户端**均已注册；单人存档走服务端 → 客户端包，无需 OP。

---

## 1. 无 RenderDoc — `/viccolor gpu_audit` 通过标准

### 1.1 通用（Vanilla / 无 Sodium）

| 字段 | 预期 |
|------|------|
| `zeroReadback=true` `pingPong=true` | 配置正确 |
| `computeRead` ≠ `computeWrite` | 两块 SSBO A/B 分离 |
| `readback: violations=0` | 无违规 readback |
| 行尾 `zeroReadback: OK` | P4-1 通过 |
| 行尾 `pingPong compute: OK` | P4-2 通过 |

### 1.2 Sodium（主测试环境）

| 字段 | 预期 |
|------|------|
| `computeRead` ≠ `computeWrite` | ping-pong compute ✅ |
| `readback: violations=0` | **必须** 为 0 |
| `readback: drawSync=N`（N>0） | **预期** — attribute 路径 draw-sync readback |
| 行尾 `zeroReadback: sim OK; draw-sync readback …` | P4-1 Sodium 口径通过 |
| 行尾 `draw: attribute-instanced + draw-sync` | draw 路径正确 |
| `drawRead=-1` | 正常（未走 SSBO bindForDraw） |

**失败条件：** `violations>0`、log 出现 `ERROR ... readback while zeroReadback=true`、或 `GL_INVALID_VALUE: Offset and/or size is out of range`（ping-pong write 缓冲未分配，1.4.4 已修）。

log 示例（Sodium，1.4.4 封板）：

```
VicColor GPU sim audit
  config: zeroReadback=true pingPong=true audit=true
  pingPong: readIndex=0 swaps=74 computeRead=691 computeWrite=690 drawRead=-1
  readback: calls=74 bytes=13024 violations=0 drawSync=74
  zeroReadback: sim OK; draw-sync readback 74 calls (Sodium attribute path, P4-1 expected)
  pingPong compute: OK (binding 0/4 use different buffers)
  draw: attribute-instanced + draw-sync (Sodium; SSBO draw N/A)
```

---

## 2. RenderDoc 抓帧步骤

1. 安装 [RenderDoc](https://renderdoc.org/)，启动 MC **经 RenderDoc Launch**（或 Inject）。
2. 按 §0 配置 + spawn **1 条** formula single。
3. 在 RenderDoc 中 **Capture Frame**（F12 或触发键）。
4. 打开 capture → **Event Browser**。

### 2.1 Compute ping-pong（P4-2）

在 Debug Group **`VicColor sim compute`** 内查找：

| 检查 | 预期 |
|------|------|
| `glDispatchCompute` | 存在（`vic_particle_compute`） |
| `glBindBufferBase` **binding 0** | 缓冲名 **VicColor particle SSBO A** 或 **B**（读） |
| `glBindBufferBase` **binding 4** | **另一块**缓冲（写） |
| binding 0 与 4 的 Buffer ID | **必须不同**（ping-pong） |

Shader：`layout(binding=0) readonly` + `layout(binding=4) buffer`（见 `vic_particle_compute.comp`）。

### 2.2 零 readback（P4-1）

**Vanilla SSBO draw 路径：** tick END → Render 之间 **无** particle SSBO `glGetBufferSubData`。

**Sodium attribute 路径：** tick END **有** 小量 readback（activeSlots × 176 B）用于 instance sync — 与 §1.2 `drawSync` 一致，**不视为 P4-1 失败**。

| 检查 | 预期 |
|------|------|
| `glGetBufferSubData` on cull `visibleCounter` / indirect | 允许（stats/debug） |

### 2.3 Draw 读 swap 后缓冲（P4-2，SSBO draw 路径）

在 Debug Group **`VicColor sim draw SSBO`** 内（仅 SSBO instanced 路径）：

| 检查 | 预期 |
|------|------|
| `glBindBufferBase` binding 0 | Buffer ID = compute 阶段 **binding 4** 的写缓冲（swap 后变读） |

Sodium + attribute-instanced 时本节 **不出现**；以 §1.2 `gpu_audit` 为准。

---

## 3. 对照：legacy readback 路径

`enable_sim_zero_readback=false` + `enable_sim_ping_pong=true`：

| 项 | 预期 |
|----|------|
| compute binding 0/4 | 仍分离 |
| `tickEndAndSync` 后 | **有** `glGetBufferSubData` on 读缓冲（legacy） |
| `/viccolor gpu_audit` | `readback: calls>0`，`zeroReadback=false` |

用于确认 ping-pong 在 legacy 模式下 swap 后 download 读的是 **sim 输出**。

---

## 4. 验收清单（P4 封板）

- [x] `/viccolor gpu_audit` → Sodium：`violations=0` + `drawSync>0` + `pingPong compute: OK`
- [x] log 无 `ERROR ... readback while zeroReadback=true`
- [x] 无 ping-pong readback GL 越界
- [x] 公式 single 视觉验收（用户确认）
- [ ]（可选）RenderDoc：compute binding 0 ≠ 4
- [ ]（可选）RenderDoc：Vanilla 无 particle SSBO `GetBufferSubData`

结果见 `benchmarks.md` §P4 会话 E。
