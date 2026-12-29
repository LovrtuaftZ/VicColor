# Image sequence video（1080p 贴图面片）

`/particlevic image sequence` 播放 PNG 帧序列，以**单张贴图面片**在世界坐标显示（不是每像素一颗粒子）。目标分辨率：**最高 1920×1080**。

## 用法

```mcfunction
/particlevic image sequence <sequenceId> [fps] [loop]
/particlevic image sequence scale 2 demo 24 1
```

- `scale`：相对默认屏宽 **16 格** 的倍率（`scale 1` → 宽 16，高按帧宽高比）
- `fps`：目标帧率（默认 24；按客户端 20 TPS 累积推进）
- `loop`：`1` 循环，`0` 播完移除
- 默认 `maxAge=0` 表示不因寿命停止（循环一直播，直到 `/particlevic clear` 或 `loop=0` 播完）

## 资源位置（二选一）

### 1. 配置目录（本地 / 联机各方需自备相同文件）

```
.minecraft/config/viccolor/sequences/<sequenceId>/
  sequence.json          # 可选
  0001.png
  0002.png
  ...
```

### 2. 资源包 / 模组 jar

```
assets/<namespace>/sequences/<id>/
  sequence.json
  0001.png
  ...
```

命令里写 `namespace:id`（例如内置演示 `viccolor:demo`），或仅 `id`（默认命名空间 `viccolor`）。

**优先**读 config；找不到再读资源包。

## sequence.json

```json
{
  "fps": 24,
  "loop": true,
  "frames": ["0001.png", "0002.png"]
}
```

无 manifest 时，目录内图像按文件名排序自动作为帧。

## 1080p 导出建议

1. 用 ffmpeg 把视频拆成 PNG 序列（保持 ≤1920×1080）：

```bash
ffmpeg -i input.mp4 -vf scale=1920:1080 -start_number 1 %04d.png
```

2. 放入 `config/viccolor/sequences/myvideo/`
3. 可选写 `sequence.json` 指定 `fps`
4. 游戏内：`/particlevic image sequence myvideo 24 1`

内存：客户端**只常驻当前帧纹理**（1080p RGBA ≈ 8MB），切帧时流式解码上传，不会把整段视频一次载入 VRAM。

## 与 sprite / icon 的区别

| 子命令 | 渲染 | 分辨率 |
|--------|------|--------|
| `image sprite` / `icon` | 像素 → 着色粒子点云 | 大图很贵 |
| `image sequence` | 一整张贴图面片逐帧切换 | **为 1080p 视频设计** |
