# VicColor 粒子创作入门

Fabric 26.1.2 · [构建与安装](build-fabric-mc-26.1.2.md) · [修复和实机数据](viccolor-stage1.md)

从 **1.6.0** 起，可用 `/vicpreview studio:star_gate` 先在本机试做。`/particlevic play` 支持圆环、爆炸、喷泉、拖尾、星门和多层工程。参阅[实时创作、命名参数和实例管理](viccolor-stage2.md)。本页继续说明原有预设、脚本和兼容语法。

## 先播放一个效果

在允许使用命令的世界里按默认键 `\` 打开预设。可以在按键设置中搜索 VicColor 改键。选中「VicColor文本」这一行的「播放」，文字会出现在前方 5 格。点击名称会领取放置用的物品，领取和放置需要创造模式及命令方块权限。

也可以逐行在聊天框执行下列指令。第一条把圆环放在视线前方，第二条在命令执行点播放内置预设，第三条清空当前 VicColor 效果。联机时播放和清场都会影响其他玩家。

```mcfunction
/execute positioned ^ ^ ^5 run particlevic orbit circle
/particlevic preset play 正弦动画
/particlevic clear
```

## 从短指令开始

输入 `/particlevic help`，点击分类并按回车，选择示例后按回车播放。要先看参数，输入 `/particlevic help orbit circle`。尖括号表示必填项，方括号列出可选项和默认值，输入时省略括号。以下每行都能单独使用。

```mcfunction
/particlevic orbit circle
/particlevic explosion sphere
/particlevic emitter fountain
/particlevic trail ribbon
/particlevic hud text "VicColor"
/particlevic hud damage_number 123
```

效果的位置以执行者为基准。想从旁边观察，向后走几步或用 `/execute positioned ^ ^ ^5 run …` 改变执行点。表里的英文词就是 Tab 补全时使用的名称。

| 分类 | 可选样式 |
| --- | --- |
| `orbit` 轨道 | `circle`、`orbit`、`galaxy`、`dna`、`helix`、`infinity` |
| `explosion` 爆炸 | `sphere`、`ring`、`heart`、`cube`、`star`、`random` |
| `trail` 拖尾 | `ribbon`、`smoke`、`magic`、`laser`、`beam`、`lightning` |
| `plane` 平面 | `shockwave`、`magic_circle`、`wave`、`disk`、`rune` |
| `curve` 曲线 | `line`、`arc`、`bezier`、`spline`、`polyline` |
| `emitter` 发射 | `point`、`linear`、`projectile`、`fountain`、`cone`、`sphere`、`box`、`cylinder` |
| `hud` 文字 | `text`、`floating_text`、`damage_number`、`subtitle` |
| `model` 模型 | `static`、`animated`、`voxel`、`mesh` |
| `pointcloud` 点云 | `file`、`ply`、`xyz` |
| `image` 图像 | `sprite`、`icon`、`sequence` |

本阶段保留原样式算法和默认参数。部分样式仍共用同一种运动，部分参数仍无可见效果，详见[基线记录](../architecture/viccolor-evidence.md)。同一效果可以同时改动哪些参数，以具体样式帮助和实际预览为准。

## 例子　反向画出 64 点圆环

面向世界坐标的正 Z 方向，执行下面一行。圆环位于眼睛高度附近，距执行点 7 格。

```mcfunction
/particlevic orbit circle minecraft:end_rod ~ ~1.62 ~7 1|0.08|0.06|1|_|_|_|_ 1 -10 0 120 1.3 64 xy
```

| 输入 | 含义 |
| --- | --- |
| `minecraft:end_rod` | 粒子种类。只支持无需额外参数的简单粒子，可用 `-` 选择默认末地烛 |
| `~ ~1.62 ~7` | 与执行点的相对坐标 |
| `1\|0.08\|0.06\|1\|_\|_\|_\|_` | 前四段是逐点 RGBA，后四段是全局 RGBA。`_` 取默认值。整段也可写 `default` |
| `1` | 总缩放 |
| `-10 0 120` | 反向显现 10 刻，淡出 0 刻，总寿命 120 刻。改成 `10 0 120` 可正向画出 |
| `1.3 64 xy` | 半径、采样点数、所在平面 |

表中竖线是颜色字段的分隔符，直接输入即可。按 Tab 逐段填写完整指令。有必填资源名或文本的样式，可以直接写资源或文字。需要指定粒子和坐标时，把两者写全。文字中有空格，或与粒子名相同，优先使用英文双引号。

## 例子　渐变双环和文字

站在平地，面向世界坐标的负 Z 方向，向上看约 13 度。依次执行三条命令。两圈分别采样 144 和 96 点，`t_sample` 控制沿圆周变化的颜色。最后一条把内置文字移到圆心附近。演示结束后执行 `/particlevic clear`。

```mcfunction
/particlevic orbit circle minecraft:end_rod ~ ~3.5 ~-8 0.52+0.45*cos(t_sample)|0.54+0.38*sin(t_sample)|1|1|_|_|_|_ 1 14 0 300 3.35 144 xy
/particlevic orbit circle minecraft:end_rod ~ ~3.5 ~-8 0.47+0.43*cos(t_sample)|0.50+0.46*sin(t_sample)|1|1|_|_|_|_ 0.92 -14 0 300 3.32 96 xy
/execute positioned ~ ~1.5 ~-8 run particlevic preset play VicColor文本
```

## 改一个预设并重新播放

1. 在菜单点击「编辑」，保留原指令、标签、物品图标与命令方块设置，默认名称加「副本」。
2. 可以把上面的圆环命令粘贴进指令框，改半径或颜色。想做全新效果时用「新建预设」。
3. 「保存到本地」写入 `config/viccolor/custom/` 并返回菜单。文件已存在时，先确认是否覆盖。用「导出到…」选择其他目录。一个预设只放一条指令，长公式用编辑框，避免聊天栏长度限制。
4. 单机重新打开菜单能看到新条目。联机菜单使用服务器同步的预设，本地保存不会上传。将需要的文件放入服务器同一相对目录，使用 `/particlevic preset reload` 刷新，再用 `/particlevic preset play 预设名` 播放。
5. 若要放入世界，点击名称领取物品，右键地面放置。在允许命令方块的世界里，默认脉冲模式用红石触发。选择常开或循环前先确认效果的粒子数量和寿命。

`.pvic` 是 UTF-8 JSON。自定义缩略图可用与文件同名的 PNG，缺图时显示所选物品。下例保存为 `小圆环.pvic`。

```json
{
  "name": "小圆环",
  "command": "/particlevic orbit circle",
  "blockType": "pulse",
  "icon": "minecraft:end_rod",
  "tag": "pattern",
  "conditional": false,
  "alwaysActive": false
}
```

## 现有公式和外部素材

- 公式入口为 `/particlevic legacy single`、`shape`、`text`。旧入口仍保留。单粒子用四段颜色，形状和文字用八段。旧公式的 `drawDuration:10` 要与颜色空一格，样式指令使用上表的数值时序。
- `preset play` 只接受单条生成粒子的 `/particlevic` 指令，拒绝递归播放、清场或其他命令。完整指令上限为 32,500 个 UTF-16 单元，单条表达式仍为 2,048。
- 图像、序列、字体、模型、点云和脚本需要各客户端准备对应素材。文件目录分别为 `config/viccolor/` 下的 `images`、`sequences`、`fonts`、`models`、`pointclouds`、`effects`。服务器也需具备服务端检查所用的脚本 ID。缺文件时先看聊天提示中的素材名和目录。
- 例如有素材时可输入 `/particlevic image sprite sprite.png` 或 `/particlevic image sequence demo`。后者绘制一张播放帧序列的面片，参见[序列视频说明](image-sequence-video.md)。
