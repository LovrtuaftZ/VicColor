# 巨构、法阵与批量演出

[首页](../../README.md) · [46 项工程手册](viccolor-2.md) · [性能实测](viccolor-2-validation.md)

适用于 VicColor 2.0.0 的 Fabric 26.1.2 和 [Fabric / Forge 1.20.1](viccolor-1201.md)。早期同号测试包缺少 v4 播放通道。多人演出前，请让服务端和观众安装同一份 JAR。

## 先在本机试演

输入 `/vicpreview show`，或在编辑器里点「打开 → 合演」。选择顶部的舞台。左拖旋转，右拖平移，滚轮缩放，按 R 回到初始视角。按空格暂停或继续。可拖动底部时间轴、用左右方向键逐刻检查或按 Home 回到开头。点右侧分项能打开单个工程。修改后用「另存」创建独立作品。

![游戏中查看银河双星，右侧可以打开组成演出的每个工程](../assets/v2/rehearse.webp)

试演台直接使用世界演出的布局和时间，只有自己能看到。重复出现的左右两组会合并为一个编辑入口。另存的副本可以独立播放，四场内置合演仍引用原来的作品。

| 演出 | 推荐场景 | 实例数 | 总时长 | 本机试演 |
| --- | --- | ---: | ---: | --- |
| 日曜神殿 | 传送、首领出场 | 6 | 13.05 s | `/vicpreview show oracle` |
| 银河双星 | 天幕、开幕远景 | 6 | 14.1 s | `/vicpreview show celestial` |
| 虹夜花火 | 水上庆典、闭幕烟花 | 7 | 13.25 s | `/vicpreview show fiesta` |
| 霓虹未来 | 城市地标、电子舞台 | 6 | 13.2 s | `/vicpreview show metropolis` |

## 让观众看到

在允许命令的世界里，朝向开阔处，稍微抬头。试演台中的「复制合演指令」或 Ctrl+C 只会复制文本。粘贴到聊天栏，回车后才会起播。下面每条命令分开执行。一场正常播放结束后实例会被清理。

```mcfunction
/particlevic show oracle
/particlevic pause tag=show_oracle
/particlevic seek tag=show_oracle time=111t
/particlevic resume tag=show_oracle
/particlevic stop tag=show_oracle
```

不指定位置时，舞台会按玩家的水平方向展开。固定坐标用 `at x y z`，观众站在舞台北侧，朝南看。下例将整场放在同一个名为 `evening` 的标签下，便于定位和收场。建议先从距离舞台中心约 220 格、比地面高 80 格的位置取景。

```mcfunction
/particlevic show celestial at 0.5 124 10.5 tag=evening
/particlevic pause tag=evening
/particlevic seek tag=evening time=130t
/particlevic stop tag=evening
```

每个分项在同一刻开始，内部动画会错峰展开。未指定标签时默认是 `show_演出ID`。需要反复触发同一场时，每场指定不同的标签。只控制本人在当前维度创建的实例。组内有一个实例无法跳到目标时刻时，整组保留原位置。合演持续时间按最后一个分项结束计算，接近收尾时，短一些的分项可能已经结束。

## 在试演台调节画质

点右侧「画质」切到本机选项，点「分项」返回。镜头角度、播放位置和时间轴保留。下面的选择只影响自己，关闭游戏后恢复。使用相同的指令可以在聊天栏切换，其他人可以保留自己的设置。

![试演台画质面板，限制为 262144 个星点并选择直绘](../assets/v2/display.webp)

| 需要的效果 | 画质面板 | 指令 |
| --- | --- | --- |
| 完整显示星场 | 完整 | `/vicpreview budget full` |
| 限制在 1,048,576 点 | 104 万 | `/vicpreview budget 1048576` |
| 限制在 262,144 点 | 26 万 | `/vicpreview budget 262144` |
| 限制在 65,536 点 | 6.5 万 | `/vicpreview budget 65536` |
| 让光带和法阵参与光影包的调色与泛光 | 融合 | `/vicpreview lighting world` |
| 在世界合成后画出光带和法阵 | 直绘 | `/vicpreview lighting stage` |

星点上限会直接改变试演台的画面。也可用 `/vicpreview budget 数值` 输入 4,096 到 3,145,728 的整数。最大值为世界和单个本地工程的预算之和。没有额外本地预览时，世界内的星场总预算仍为 2,097,152。降低上限时，渲染器按可见星场的点数分配份额，保留每层的起始种子并补偿部分亮度。

世界光效要进入世界后才能看到差异。默认融合会受光影包的雾、云层和泛光影响。大范围演出时，如果轮廓发白或光轨被光影云遮住，试试直绘。它使用主画面的深度测试，普通实心方块仍能挡住后方的光效。原版末地烛粒子保持原版绘制流程。GPU 星场在 Iris 环境下本就单独合成。水面反射和透明方块的表现随光影包变化。

| 融合 · 喷泉参与泛光 | 直绘 · 保留虹桥分色 |
| :---: | :---: |
| ![光影融合的虹夜花火](../assets/v2/fiesta.webp) | ![相同场景和时刻下的直绘](../assets/v2/fiesta-stage.webp) |

## 从一个圆环做出一面墙

1. 输入 `/vicpreview ring count=48 plane=xy radius=1 life=10s`。
2. 选「参数 → 阵列」，把数量改为 64，选择「竖墙」，间距填 3，依次延时填 `1t`。一行 8 个圆环，最后一个比第一个晚 3.15 秒出现。
3. 在时间轴上查看 94t，换颜色、材质或关键帧。另存为 `local:wall`，或直接复制指令。

![编辑器中的圆环墙和阵列参数](../assets/v2/array.webp)

同一结果也可直接预览。

```mcfunction
/vicpreview ring count=48 plane=xy radius=1 life=10s copies=64 layout=wall spacing=3 stagger=1t
```

| 参数 | 作用 |
| --- | --- |
| `copies` | 1 至 256。设为 1 表示单个效果。 |
| `layout` | `ring` 圆环、`line` 横列、`grid` 地面网格、`wall` 竖墙、`spiral` 盘旋、`column` 立柱。 |
| `spacing` | 间距 0.05 至 64 格。圆环按邻点距离排布。 |
| `stagger` | 相邻副本相差 0 至 600 刻。20 刻等于 1 秒。 |

阵列复制的是当前图层。间距、布局和延时都在数量大于 1 时生效。数量和错峰时间还要满足总点数与时长限制。实体轨迹、星场、仍有遮罩的裂隙不能直接阵列。阵列里的线条会独立起笔，不会把相邻副本连起来。

## 从空白设计

以下指令都只打开本机工作台。每次先试一条，再用参数面板尝试其他形状。

```mcfunction
/vicpreview sigil shape=mandala plane=xy radius=9 lobes=12 runes=48 life=12s reveal=1s
/vicpreview weave shape=tesseract radius=10 count=256 life=12s
/vicpreview field shape=galaxy count=1048576 radius=82 depth=8 arms=5 noise=0.16 life=14s
```

- `sigil` 有星盘 `compass`、月蚀 `eclipse`、花纹 `mandala` 和契印 `covenant`。试着把 `plane` 换成 `xz` 让法阵铺在地上，分别调节 `spin` 和 `flow`。
- `weave` 新增超立方体 `tesseract`、拱桥 `arch`、塔身 `spire`、莫比乌斯环 `mobius` 和天际线 `skyline`。
- `field` 用 GPU 批量绘制星点，可选 `galaxy`、`vortex`、`torus`、`shell`、`helix`、`curtain`、`prominence` 和 `bloom`。星点由种子和时刻确定，支持材质参数与关键帧。它们不生成同等数量的原版粒子对象，也没有逐点实体碰撞。

## 给演出留出余量

一个工程最多 12 层、7,200 刻。普通图层的采样峰值预算是每工程 32,768，世界同屏合计 131,072。星场单独计算，每工程最多 1,048,576 点，世界播放总预算 2,097,152 点。两项检查都通过才启动一场合演。光晕、曲面等可能产生额外的绘制图元，采样点数不能直接当成实际四边形数。

- 低配置先试 `/vicpreview budget 262144` 或 `/vicpreview budget 65536`，用 `/vicpreview budget` 查询，用 `/vicpreview budget full` 恢复。此设置只影响本机本次启动，按可见星场分配，工程和其他观众保持原样。
- `quality=half` 在源工程层面减少采样。与本机上限分开计算。GPU 星场不可用时，单层会回退到最多 4,096 个采样点，密度与 GPU 路径不同。
- 先在空场和正式机位各运行 `/vicpreview profile 30`。需要提前结束时用 `/vicpreview profile stop`。用[本地分析器](../../tools/frame-inspector/index.html)打开日志，查看 P95、P99、最长等待、星场绘制次数与四边形复用。光影、分辨率、视角和其他程序都会影响整帧时间。

### 连演时的实测选择

如果需要排练走位和出场节奏，可以先关闭光影并把游戏上限设为 60 帧。想看光影又觉得不流畅，可先试 `/vicpreview budget 262144`。本机在 1080p、120 帧上限及光影融合下，交替播放八次「银河双星」，全量时超过 33.3 毫秒的帧占 8.23%，限额后占 1.64%。星点会变稀，最终取景前用 `/vicpreview budget full` 看一次完整效果。[查看测试条件、每档帧耗时及复测命令](viccolor-2-validation.md#在同一局交替改变星点密度)
