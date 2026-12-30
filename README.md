<h1 align="center">
  <img src="docs/assets/v2/VicColor-wordmark.png" width="432" alt="VicColor">
</h1>

<p align="center"><strong>在 Minecraft 里从一枚法阵开始，编排一场可以走进的粒子演出。</strong></p>
<p align="center">VicColor 2.0.0 · Minecraft Java · Fabric 26.1.2 / 1.20.1 · Forge 1.20.1</p>

<p align="center"><a href="https://github.com/LovrtuaftZ/VicColor/releases/tag/v2.0.0">下载模组</a> · <a href="docs/development/viccolor-1201.md">1.20.1 安装与迁移</a> · <a href="site/README.md">作品图鉴与放映室</a> · <a href="#授权与作品使用">创作与授权</a></p>

![在游戏内预演整场演出，并选取图层工程继续修改](docs/assets/v2/rehearse.webp)

| 双锦游 · 山海奇景 | 云端誓约 · 庆典舞台 | 引力坍缩 · 战斗瞬间 |
| :---: | :---: | :---: |
| ![两尾发光的锦鲤沿水面错身而过](docs/assets/v2/koi.webp) | ![七层粒子与光翼组成的粉金双心](docs/assets/v2/vow.webp) | ![紫色轨道向中心收束](docs/assets/v2/gravity.webp) |
| `/vicpreview studio:twin_koi` | `/vicpreview studio:vow` | `/vicpreview studio:gravity` |

上方工作台与游戏画面均为实拍，三张世界截图开启了 Complementary Reimagined。模组自带粒子、光轨和动态曲面，**不依赖光影包**。[查看原生画面和全部 46 个工程](docs/development/viccolor-2.md) · [可视化编辑](docs/development/viccolor-stage3.md) · [更新记录](CHANGELOG.md)

## 在自己的屏幕上试演

输入 `/vicpreview show`，也能在「实时创作 → 打开 → 合演」进入。拖动时间轴、旋转视角，或点右侧任一作品单独编辑。想在世界中播放时，点「复制合演指令」，回到允许命令的世界，向开阔处稍微抬头再粘贴回车。

| 日曜神殿 · 6 个实例 | 银河双星 · 6 个实例 | 虹夜花火 · 7 个实例 | 霓虹未来 · 6 个实例 |
| :---: | :---: | :---: | :---: |
| ![日冕、花窗与两重月阵](docs/assets/v2/oracle.webp) | ![两颗戴森星冕与螺旋星系](docs/assets/v2/celestial.webp) | ![沿虹桥升起的花火和喷泉](docs/assets/v2/fiesta.webp) | ![数字天际线与四维回廊](docs/assets/v2/metropolis.webp) |
| `/vicpreview show oracle` | `/vicpreview show celestial` | `/vicpreview show fiesta` | `/vicpreview show metropolis` |

「银河双星」在第 130 刻可同时提交 2,030,096 个 GPU 星点。点试演台右侧的**画质**就能切换星点上限。光影下看不清远处的法阵时，可以把「世界光效」改为「直绘」。也可用 `/vicpreview budget 262144` 限制本机绘制量，用 `/vicpreview budget full` 恢复。场景、硬件与光影都会影响实际帧率。[合演控制、阵列和魔法阵](docs/development/viccolor-shows.md) · [本机帧时间与测试边界](docs/development/viccolor-2-validation.md)

## 跟着宣传片做一个法阵

1. 输入 `/vicpreview studio:solstice`，或从「法阵铭刻」打开「日冕天仪」。
2. 点「材质 → 晶莹」，再点「关键帧 → 快速动画 → 呼吸缩放」。
3. 在「编排」检查七层的出场时间，另存为 `local:dial`。可[查看跟练成品](examples/projects/local/dial.vfx.json)。
4. 想让同一层成片出现，可以从 `/vicpreview ring count=48 radius=1 plane=xy` 开始，在「参数 → 阵列」选竖墙，数量填 64，间距填 3，依次延时填 `1t`。

<a name="从小作品练习关键帧"></a>

## 安装与第一次创作

在 **26.1.2** 上使用 Java 25、Fabric Loader 0.19.0 或更高版本及匹配的 Fabric API。在 **1.20.1** 上使用 Java 17 或更高版本，选择 Forge 47.x 或 Fabric Loader 0.15.0 及以上版本。Fabric 还需要匹配的 Fabric API。[1.20.1 安装与快捷键](docs/development/viccolor-1201.md)

将 [Releases](https://github.com/LovrtuaftZ/VicColor/releases) 中与游戏版本和加载器匹配的 VicColor 模组 JAR 放入当前实例的 `mods`，同一实例只保留一份 VicColor。下方[版本表](#版本与加载器)列出了各自的构建指南。

1. 进入世界按 `\` 打开粒子编辑器。联装 Better Command Block 时，在「指令预设」顶部点「粒子编辑器」。也可直接输入 `/vicpreview`。
2. 点「打开 → 内置示例 → 随身小景 → 怦然」。直接输入 `/vicpreview studio:blush` 也可以。
3. 选中「心跳」图层，在「材质」点「晶莹」。进入「关键帧 → 快速动画 → 呼吸缩放」。
4. 拖动时间轴检查大小变化。在「编排」里可以拖动片段，调整各层出现的时刻。
5. 点「另存」，输入 `local:rose`。点「复制指令」，回到允许使用命令的单人世界，把完整指令粘贴到聊天栏并回车。

跟练全程在游戏内完成，无需手写 JSON。[打开本次跟练成品](examples/projects/local/rose.vfx.json) · [保存、分享与多人播放](docs/development/viccolor-2.md#分享给其他人)

![怦然的缩放关键帧、图层属性和时间轴](docs/assets/v2/curves.webp)

## 按场景选作品

打开或插入工程时，可按系列、范围、名称或 ID 筛选。选中缩略图前先看用途和层数。在工程里增添另一件作品时，要给它留出足够的图层。

| 系列 | 内置作品 | 可以从这里开始 |
| --- | --- | --- |
| 法阵铭刻 | 日冕天仪、潮汐月契、蔷薇花窗、裁决之门 | `/vicpreview studio:solstice` |
| 深空天象 | 仙女座星海、临界黑洞、戴森星冕、天穹之树 | `/vicpreview studio:andromeda` |
| 幻光巨构 | 第四维回廊、天河虹桥、九霄浮屠、无尽之环 | `/vicpreview studio:hypercube` |
| 群星演出 | 七彩喷泉剧场、万灯长明、霓虹不夜城、万花终章 | `/vicpreview studio:fanfare` |
| 随身小景 | 怦然、许愿星、眠月、萤灯 | `/vicpreview studio:moondew` |
| 冒险路标 | 引路标、治愈之泉、琉璃结界、熔芯预警 | `/vicpreview studio:aegis` |
| 战斗瞬间 | 绯刃、霜棘、引力坍缩、天罚 | `/vicpreview studio:sundercut` |
| 山海奇景 | 双锦游、浮海、银河瀑、花信风 | `/vicpreview studio:medusa` |
| 庆典舞台 | 丹霞折扇、鎏金星环、花火大会、云端誓约 | `/vicpreview studio:hanabi` |
| 典藏舞台 | 星潮莲华、月蝶、风暴之眼、极夜帷幕 | `/vicpreview studio:morpho` |
| 基础练习 | 蓝色星火、穹光星门、日冕、翡翠喷泉、彗尾、双星彩焰 | `/vicpreview studio:star_gate` |

## 在世界里播放

本地预览仅自己可见。世界播放需要命令权限。建议站在开阔处平视。下面的指令把光翼放在前方约 38 格，暂停后可以走近看细节。播放结束前可以用同一标签暂停、定位、继续或停止。

```mcfunction
/particlevic play studio:vow at ^ ^11 ^38 tag=show
/particlevic pause tag=show
/particlevic seek tag=show time=81t
/particlevic resume tag=show
/particlevic stop tag=show
```

多人世界中，安装相同版本的 VicColor 可看到完整效果。自定义工程须先放在服务端对应目录，访客无需手动复制。原来的 v1、v2、v3 工程可以继续使用。阵列、巨构、星场、法阵和整场合演采用 v4 格式，早期同号测试包无法接收。升级前建议备份 `config/viccolor`。

## Quick start in English

For **Minecraft Java 26.1.2**, install Java 25, Fabric Loader, Fabric API and the matching mod JAR. For **Minecraft Java 1.20.1**, use Java 17 or newer with Forge 47.x or Fabric Loader 0.15+ and Fabric API. See the [migration and test guide](docs/development/viccolor-1201.md) for dependencies. Type `/vicpreview show celestial` to rehearse a six-cue show without broadcasting. Select any project on the right to edit it, or explore the 46 built-ins with `/vicpreview`. The new v4 effects need matching builds on both sides. Edit a layer, apply a material, move keys, then save a copy. Use the copied command with game master permissions to play it in the world. For shared playback, install custom projects on the server first.

## 版本与加载器

[下载对应版本的 JAR 和 SHA-256 校验文件](https://github.com/LovrtuaftZ/VicColor/releases/tag/v2.0.0)。三个构建的版本号和文件名沿用 2.0.0。更新时请关闭游戏，替换旧文件，并用发布页的 SHA-256 核对。多人游戏请同步更新客户端与服务端。

| Minecraft Java | Fabric | Forge |
| --- | --- | --- |
| **26.1.2** | [2.0.0](docs/development/build-fabric-mc-26.1.2.md) | 计划适配，暂无安装包 |
| **1.20.1** | [2.0.0](docs/development/build-fabric-mc-1.20.1.md) | [2.0.0](forge/mc-1.20.1/编译与导出.md) |

三条已实现的版本线共享 2.0 创作工作台、46 个工程和 4 场合演。请按游戏版本和加载器分别安装。默认按 `\` 打开工作台，输入 `/vicpreview menu` 查看粒子预设。三个版本均支持与 [Better Command Block 1.2.0](https://github.com/LovrtuaftZ/lovicsbettercommandblock/releases/tag/v1.2.0) 可选联动，两个模组共用一个按键。[版本差异与迁移](docs/development/viccolor-1201.md) · [Fabric 公式参考](fabric/mc-1.20.1/README-cn.md) · [Forge 公式参考](forge/mc-1.20.1/README-cn.md)

## 外部 Python 脚本与隐私

内置工程、时间轴和随包示例可直接使用。额外放入 `config/viccolor/effects/` 的 Python 脚本在加载时就可能执行代码。首次加载或修改后，请核对弹窗中的文件名和内容摘要，只允许自己信任的脚本。不确定时选「拒绝」或按 Esc。

默认选择只在本次连接中有效。勾选「对此版本不再显示」后，会在本机记住对这一份脚本的允许或拒绝。文件名、脚本内容或实例目录变更后会重新询问。输入 `/vcscript reset` 可清除当前实例的选择并重新检查脚本。联机时每位玩家独立决定。

反馈问题请只提供脱敏的报错片段。请勿附上启动器报告、玩家资料、存档或完整日志。

**External scripts** can run code when loaded. Review each file before allowing it. Decline or press Esc to keep using built-in effects. Saving a choice applies to the same file and content in this instance. Use `/vcscript reset` to clear these local choices.

## 构建与文档

在仓库根目录使用 JDK 25。Windows 可运行 `.\scripts\build-fabric-mc-26.1.2.bat`，Linux 和 macOS 可运行以下命令。

```sh
sh ./gradlew :fabric:mc-26.1.2:build :common:test
```

- [Fabric 26.1.2 构建与安装](docs/development/build-fabric-mc-26.1.2.md) · [2.0 工程目录与兼容性](docs/development/viccolor-2.md)
- [播放、参数与模板](docs/development/viccolor-stage2.md) · [原有粒子与预设指令](docs/development/viccolor-particles.md) · [Python 示例](docs/development/effects-README.md)
- [2.0 实机帧时间与联机验证](docs/development/viccolor-2-validation.md) · [仓库结构](docs/architecture/repository-overview.md) · [参与贡献](CONTRIBUTING.md)

根构建只编译 `common` 与 `fabric/mc-26.1.2`，并将 Java 17 共享核心打入模组。两个 1.20.1 模块各自使用 JDK 17 和独立的 Gradle Wrapper。

## 授权与作品使用

**VicColor 2.0.0 的模组程序采用 [GPLv3（仅第 3 版）](LICENSE)，附 [Minecraft 链接例外](docs/licensing/Minecraft-linking-exception.txt)。** 你用编辑器从零创作的特效、地图和视频，原创部分由你决定如何授权。

| 你想做什么 | 分享或发布时怎么做 |
| --- | --- |
| 修改编辑器、渲染器或其他模组代码 | 分发受许可覆盖的修改版时沿用 GPLv3，保留声明，注明改动和日期。分发 JAR 时提供该构建的完整对应源码 |
| 在整合包里分发 VicColor | 保留随包声明，并按 GPLv3 提供对应源码。独立模组各自保留原许可 |
| 改编内置工程、预设或合演编排 | 按 [CC BY 4.0](docs/licensing/CC-BY-4.0.txt) 署名，附来源和许可链接，说明改动 |
| 复用示例脚本、跟练工程或独立站点代码 | 遵循 [MIT](docs/licensing/MIT.txt)，保留版权和许可声明 |

[作品署名示例与品牌使用](docs/licensing/README.md) · [第三方声明](docs/licensing/THIRD-PARTY.md) · [分发源码清单](docs/licensing/RELEASE.md) · [Better Command Block 仍采用 MIT](https://github.com/LovrtuaftZ/lovicsbettercommandblock/blob/main/LICENSE)

本次许可修订沿用版本号 2.0.0。请以所持副本的 `LICENSE` 和随包声明识别许可。此前按 [MIT](https://github.com/LovrtuaftZ/VicColor/blob/47113a2536430b189e4bd3502336e72dbd6e1cfc/LICENSE) 取得的副本继续享有原授权。

**Licensing** · This VicColor 2.0.0 revision uses GPL-3.0-only with the Minecraft linking exception. Original creations are yours to license. See the [licensing notice](docs/licensing/NOTICE.md) for built-ins, examples, artwork and earlier MIT copies.
