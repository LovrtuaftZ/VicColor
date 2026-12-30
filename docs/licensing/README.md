# VicColor · 授权与作品使用

**VicColor 2.0.0 采用分层授权。** 模组程序使用 [GNU GPL 第 3 版（仅本版）](../../LICENSE)，含 [Minecraft 链接例外](Minecraft-linking-exception.txt)。内置作品、教学示例和品牌素材按各自条款使用。

本次修订保留原版本号。可用[发布页](https://github.com/LovrtuaftZ/VicColor/releases/tag/v2.0.0)的 SHA-256 核对安装包，新包根目录有 GPLv3 全文和 `docs/licensing/NOTICE.md`。此前按 [MIT](https://github.com/LovrtuaftZ/VicColor/blob/47113a2536430b189e4bd3502336e72dbd6e1cfc/LICENSE) 取得的副本继续适用其原有许可，原版权及许可声明保留在 [MIT.txt](MIT.txt)。

[English distribution notice](NOTICE.md) · [Minecraft 链接例外原文](Minecraft-linking-exception.txt) · [第三方声明](THIRD-PARTY.md) · [维护者发布清单](RELEASE.md)

## 我用 VicColor 做了作品

**从空白工程做出的原创特效、地图、脚本、演出和视频，可以自行决定如何发布和授权。** 只因使用了编辑器，无需公开工程源文件。使用他人的音乐、材质、地图、角色或脚本时，仍要遵守相应的许可。

| 你的做法 | 公开分享时如何处理 |
| --- | --- |
| 从空白工程录制演出，自己编排光轨与关键帧 | 原创部分由你决定授权。欢迎标注工具名 |
| 从内置「银河双星」另存，调整颜色后公开分享 | 保留原作者、来源和 CC BY 4.0 链接，说明改动。可写在工程说明、视频简介或片尾 |
| 复制教程中的 Python 示例或分发跟练工程 | 随副本或实质性部分保留 MIT 版权及许可声明 |
| 在整合包中分发 VicColor | 保留随包许可和声明，并让下载者可取得该构建的完整对应源码。独立模组仅因一同分发不会自动改用 GPL |
| 修改编辑器、渲染器或运行核心后发布 JAR | 受覆盖的衍生程序继续用 GPLv3，保留声明，标记修改与日期，并按 GPL 第 6 条提供对应源码 |
| 仅在本机修改使用，或仅在自己的服务器上运行且没有分发副本 | 通常不需要公开改动。若另向玩家提供修改后的客户端或服务端文件，应按分发处理 |

### 可以直接使用的作品署名

> 《银河双星》 · Lovic / [VicColor](https://github.com/LovrtuaftZ/VicColor) · [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) · 改编了星云颜色与出场时间。

请换成实际作品名、原始来源与改动。原样分享可写“未修改”。若作品原本附有其他作者、修改记录或许可说明，也请保留。一次性分享整套素材可在清单中统一标注。CC BY 4.0 允许你为自己的新增创作选择许可。原素材的署名要求和其他权利人的条件仍然适用。

## 文件对应哪份许可

下表按源码路径和打包路径划分。`data/`、`assets/` 也指各模块 `src/main/resources/` 下的同名内容。

| 范围 | 许可和边界 |
| --- | --- |
| `common/`、`shared/`、`fabric/`、`forge/` 的模组实现，含着色器、时间轴、编辑器、脚本宿主和网络同步 | [GPL-3.0-only](GPL-3.0-only.txt)。标有附加许可的部分另有 [Minecraft 链接例外](Minecraft-linking-exception.txt) |
| `data/viccolor/effects/` 中 5 个随包示例，`examples/projects/local/` 下的教学工程，教程中的原创代码与命令片段 | [MIT](MIT.txt)。跟练工程的这一授权包含其中由项目方提供的改编内容，不扩大到原内置作品库 |
| 独立发布并明确标为 MIT 的 API 文件 | [MIT](MIT.txt)。当前没有独立 Java API 模块。`common`、公开类及脚本绑定实现属于程序层 |
| `data/viccolor/projects/studio/` 的 46 个工程，`data/viccolor/presets/builtin/` 的预设和索引，4 场合演的编排数据 | [CC BY 4.0](CC-BY-4.0.txt)。合演的项目选择、位置与时序可单独复用。`FxShow.java` 的执行逻辑仍属程序层 |
| `assets/viccolor/sequences/demo/`、`textures/gui/projects/` 和 `textures/gui/pvic_thumb/` 中的原创素材 | [CC BY 4.0](CC-BY-4.0.txt)。纹理路径相对 `assets/viccolor/` |
| 独立的站点代码、原创技术说明 | [MIT](MIT.txt)。图鉴内的作品数据随作品许可，图片与宣传内容另见下文 |
| 第三方库、加载器、构建工具 | 遵循[各自条款](THIRD-PARTY.md)。BCB 是独立的可选联动模组，继续使用 [MIT](https://github.com/LovrtuaftZ/lovicsbettercommandblock/blob/main/LICENSE) |

## 分叉与 Minecraft 链接例外

项目选择 GNU GPL 第 3 版，限定本版。发布分叉时，源码可以放在自己的仓库或下载页，无需向原仓库提交 PR。对外提供二进制下载时，建议在同一下载位置附上该版本完整源码、构建脚本和必要的依赖源码，并保留原始版权及许可文本。

[附加许可](Minecraft-linking-exception.txt)依据 GPL 第 7 条，允许在相应权利范围内将程序同 Minecraft Java 版、Fabric Loader、Fabric API、Minecraft Forge 及必要的加载组件链接、组合。下游可按第 7 条移除附加许可。向修改版延续例外时，请确认每一部分都有相应授权。该例外不免除 VicColor 衍生程序的开源义务，也不许可分发游戏本体、修改版客户端或服务端。另请遵守 [Minecraft EULA](https://www.minecraft.net/en-us/eula)。

## 品牌与宣传资料

在项目方有权许可的范围内，可以随模组及整合包保留原图标，在启动器、介绍、评测及文档中用名称和图标准确标识 VicColor。分叉可移除或替换独立品牌素材。建议为非官方版本使用易于辨认的名称和标志。

VC 方标、VicColor 字标、宣传片、海报、截图和配乐不因随仓库出现就自动适用程序或预设许可。项目未授予商标权或官方背书，已有许可和法律允许的使用不受影响。单独复用宣传素材前请确认素材自身的权利来源，特别是游戏画面和音乐。

以上是使用指引。完整授权范围以 [分发声明](NOTICE.md)、相关许可原文和有效的附加授权为准。
