# VicColor Effect 作者指南（P7 · 1.4.7）

> 面向特效作者：选路径、写脚本、用 GPU preset、避坑。  
> 当前版本请参阅[公式与预设指令](../development/viccolor-particles.md)和[游戏内创作手册](../development/viccolor-2.md)。

---

## 1. 三条主路径怎么选

| 需求 | 推荐路径 | 命令 | sim | draw（Sodium） |
|------|----------|------|-----|----------------|
| 上万静态/旋转点阵 | **Script REFRESH** | `/particlevic effect bench12k` | Python 首帧 / static compile | **refresh-gpu** |
| 少量轨迹粒子、命令块循环 | **公式 GPU single + preset** | `/particlevic single ... @motion:*` | GPU compute | **SSBO draw** |
| 复杂逻辑、分支、读世界 | **Script SIMULATED** | `/particlevic effect heart` | GraalVM Worker 20Hz | attribute-instanced |
| 外部模型/文字/点云 | **shape/text/pointcloud** | 见 README | CPU | instanced / refresh |

**原则：** 能 REFRESH 不 SIMULATED；能 preset 不写任意 sin(localT) 公式。

---

## 2. Python REFRESH 特效（bench12k 范式）

### 2.1 最小结构

```python
def emit(ctx):
    # lifetime=1 → Refresh 点云，非 billboard 模拟
    for i in range(12000):
        ctx.spawn_refresh(x, y, z, r, g, b, a, size)
```

### 2.2 static compile（P5-5）

- 条件：`enable_script_static_compile=true` + 纯静态 spawn 脚本
- log：`VicColor script static compile: bench12k refresh points=12000`
- 效果：后续 tick **无 Python emit**，Refresh GPU transform 每帧跑
- 压测：`cpuTick≈0`，`path=refresh-gpu`（Sodium）

### 2.3 作者建议

- 旋转/缩放写在 Refresh 模板 + GPU transform，不要每帧 Python 改坐标
- 大点云先 `pointcloud` 导入 PLY，effect 里引用
- 多发射器注意 `effect_lod_sim_distance`，远距会 FROZEN

---

## 3. 公式 GPU single + motion preset

### 3.1 命令模板

```mcfunction
/particlevic clear
/particlevic single minecraft:end_rod ~ ~1 ~ ~2 ~1 ~ "@motion:orbit_y" - - 600 1
```

motion 写在 **exprCurrentX** 第一通道；Y/Z 用 `-` 占位。

### 3.2 preset 一览（P7-8）

| Token | 视觉 | 默认参数 | GPU sim |
|-------|------|----------|---------|
| `@motion:orbit_y` | 水平绕 Y 圆轨 | `orbitRotSpeedY ≈ speedScale×0.05` rad/tick | ✅ literal |
| `@motion:linear_drift` | 匀速漂移（默认 +Y） | `wholeVelY ≈ speedScale×0.05` | ✅ literal |
| `@motion:spiral_xy` | XY 平面绕 Z 转 + 缓升 | `orbitRotSpeedZ ≈ speedScale×0.05`，`wholeVelY ≈ speedScale×0.02` | ✅ literal |

**自定义角速度/速度：** 在命令里填 `orbitRotSpeed*` / `wholeVel*` 覆盖默认值。

**验收（Sodium）：**

```
/viccolor gpu_audit
# drawSync=0  violations=0  gpuSimSingles=1
```

### 3.3 何时不用 preset

- 需要 `sin(localT)` 非标准轨道 → expr compute（仍 GPU，但非 preset）
- Iris 开光影 → Legacy draw-sync，视觉可接受但 `drawSync>0` 预期

---

## 4. Script SIMULATED（heart / spiral 等）

```mcfunction
/particlevic effect heart minecraft:end_rod ~ ~1 ~
```

- sim：`script_sim_hz=20`（`viccolor_script.properties`）
- 每 tick Worker 跑 Python；**不要**与 12k REFRESH 混用同 tick 重逻辑
- 颜色/透明度时间曲线在脚本内；draw 走 billboard instancing

---

## 5. 配置文件速查

| 文件 | 用途 |
|------|------|
| `config/viccolor_gpu.properties` | quality_preset、LOD、GPU 开关 |
| `config/viccolor_script.properties` | sim_hz、warmup、pending spawns |
| `config/viccolor_cpu.properties` | 并行阈值 |
| `config/viccolor/effects/*.py` | Python 特效 |

**balanced 起点：**

```properties
quality_preset=balanced
enable_sim_zero_readback=true
enable_gpu_draw_ssbo_sample=true
enable_refresh_gpu_transform=true
enable_script_static_compile=true
```

---

## 6. 诊断命令

| 命令 | 用途 |
|------|------|
| `/viccolor gpu_audit` | drawSync、bufferPool、syncBarrier、pingPong |
| `/viccolor stats` | cull visible/culled/indirect |
| perf log（10s） | `VicColor perf:` refresh/path/cpuTick/vram/lodSim |

**路径对照：**

| log path | 含义 |
|----------|------|
| `refresh-gpu` | Sodium Refresh GPU ✅ |
| `refresh-buffer` | Iris 或 fallback |
| `attribute-instanced` | Billboard GPU cull |
| `ssbo` | 公式 single SSBO draw |
| `legacy` | Iris BufferBuilder |

---

## 7. 常见坑

| 现象 | 原因 | 处理 |
|------|------|------|
| bench12k cpuTick 高 | static compile 未触发 / Iris refresh-buffer | 关光影看 log；检查脚本是否纯静态 |
| orbit 六边形 | `orbitRotSpeedY=1.0` 过大 | 用 preset 默认或 ≤0.05 rad/tick |
| 混场 single 不可见 | LOD FROZEN / Legacy cull | 走近；Sodium 测 SSBO |
| gpu_audit drawSync 累计 | 会话计数不随 clear 清零 | 以 liveSingles>0 时为准 |
| Graal engine.Cache WARN | JVM 无磁盘 cache | 可忽略 |

---

## 8. 发布检查清单

- [ ] Sodium：bench12k `refresh-gpu` + cpuTick≈0
- [ ] Sodium：preset single 60s + `drawSync=0`
- [ ] 目标光影下视觉可接受（Iris 允许 legacy）
- [ ] `/particlevic clear` 后 vram 下降
- [ ] 填 `benchmarks.md` 对应会话
