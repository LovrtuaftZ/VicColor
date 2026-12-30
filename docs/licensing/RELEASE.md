# VicColor 2.1.0 · 授权切换与发布核对

供维护者使用。项目主页的下载链接在正式发布前仍指向 2.0.0。**准备这些文件不会改变已经发布的 MIT 副本。** 2.1.0 首次切换时，三个目标共用一套程序源码和根许可，需同时切换。需要维护 2.0.x 时从对应的旧版本继续。

[中文使用说明](README.md) · [英文分发声明](NOTICE.md) · [附加许可](Minecraft-linking-exception.txt) · [依赖清单](THIRD-PARTY.md)

## 1. 先核对授权范围

- [ ] 查看历史授权、贡献记录和引入的代码。保留 [MIT 原文](MIT.txt) 中的原版权行。对仅有旧 MIT 授权的部分继续遵守其条件。核实有权对新程序使用 GPLv3，并只对有权授予附加许可的部分授予 Minecraft 链接例外。不要以通用许可覆盖第三方代码。
- [ ] 对新增贡献核对 GPL 第 7 条附加许可。若有第三方代码不能适用该例外，先取得适当许可、替换或拆分相关部分，再决定能否随包分发。对外部贡献和修订保留来源及日期。
- [ ] 逐项核对内置作品、合演编排、演示帧、缩略图及教程的作者和素材授权。只对有权授权的内容使用 CC BY 4.0 或 MIT。未经许可的游戏素材、品牌、配乐和他人作品不随之改授。
- [ ] 检查 [NOTICE.md](NOTICE.md) 所列路径与实际内容。独立 API 须有明确的 MIT 声明。BCB 仍是独立 MIT 项目。保留版权人信息并复核宣传素材权限。
- [ ] 复核并确认项目自拟的 Minecraft 链接例外。它依据 [GPLv3 第 7 条](https://www.gnu.org/licenses/gpl-3.0.html#section7) 授予附加许可，不改变 [Minecraft EULA](https://www.minecraft.net/en-us/eula) 或加载器自身条款。涉及不确定权利时请由熟悉开源许可的专业人士核对。

程序采用 `GPL-3.0-only`，不含自动升级到后续 GPL 版本的选项。元数据用项目自定义标识 `LicenseRef-VicColor-GPL-3.0-only-Minecraft` 指向完整组合。不要把链接例外写成另一份可供任选的许可证，也不要套用第三方库的 Classpath 例外。

## 2. 在独立工作副本中预演

从项目根目录运行，需 Python 3.11 或更新版本。以下两条命令均为只读。

```sh
python tools/check_licenses.py
python tools/prepare_v21_licenses.py
```

完成权利审查、保留干净的旧版快照后，才在计划切换的 2.0.0 工作副本执行一次以下命令。

```sh
python tools/prepare_v21_licenses.py --apply
python tools/check_licenses.py
git diff --stat
git diff --check
```

迁移脚本校验旧许可及版本，替换根目录与 26.1.2 模块的 `LICENSE`，同步三端版本和加载器标识，并给当前的 VicColor Java 源码与着色器加上例外位置说明。GLSL 的 `#version` 保持首行。脚本不改动用户工程、预设、Python 示例、BCB 或历史标签，不执行提交、推送或发布。若路径、权利或基线有变化，请先复核脚本覆盖的文件。

## 3. 构建与检查

依照[各平台构建入口](../architecture/repository-overview.md#构建入口)全量构建。使用目标版本的最终文件，示例如下。

```sh
python tools/check_licenses.py fabric/mc-26.1.2/build/libs/VicColor-26.1.2-fabric-2.1.0.jar fabric/mc-26.1.2/build/libs/VicColor-26.1.2-fabric-2.1.0-sources.jar
python tools/check_licenses.py fabric/mc-1.20.1/build/libs/VicColor-1.20.1-fabric-2.1.0.jar fabric/mc-1.20.1/build/libs/VicColor-1.20.1-fabric-2.1.0-sources.jar
python tools/check_licenses.py forge/mc-1.20.1/build/libs/viccolor-2.1.0-all.jar
python tools/check_viccolor.py fabric/mc-1.20.1/build/libs/VicColor-1.20.1-fabric-2.1.0.jar forge/mc-1.20.1/build/libs/viccolor-2.1.0-all.jar
```

- [ ] 检查每个安装包根目录的 `LICENSE`、加载器元数据以及 `docs/licensing/` 下的分发声明、例外、MIT、GPL、CC BY 和第三方文本。检查依赖版本和内嵌内容与清单一致。Forge 分发 `-all.jar`。
- [ ] 确认文件清单和资源使用范围没有漂移。`tools/check_licenses.py` 校验版本、许可、源码标头及包内文本，不负责判断权属或依赖兼容性。
- [ ] 对准备提交的索引运行 `python tools/check_privacy.py`。另查图片、二进制和压缩包。验证启动、编辑器、预设、联动、重连及退出。

## 4. 将二进制和对应源码放在一起

| 发布物 | 应随下载提供的材料 |
| --- | --- |
| 三端所有 2.1.0 安装包 | 按 [GPLv3 第 6 条](https://www.gnu.org/licenses/gpl-3.0.html#section6)提供与二进制精确匹配的完整对应源码。建议同一下载页免费提供固定版本源代码包，包括 `common`、`shared`、加载器实现、接口、着色器、构建与安装脚本、必要依赖及声明。保留可复现版本信息和修改记录 |
| 包含 `profiler-tool` 的版本 | 本次基线为 26.1.2 Fabric 和 1.20.1 Forge。另备 [GraalVM 24.1.2 对应源树](https://github.com/oracle/graal/tree/vm-24.1.2)，包含 `tools/src/com.oracle.truffle.tools.profiler`、`tools/mx.tools`、相关构建定义、所需脚本及本地改动，保留 [GPLv2 与 Classpath 例外](third-party/Profiler-GPL2-Classpath.txt)。对照[上游源代码包](https://repo.maven.apache.org/maven2/org/graalvm/tools/profiler-tool/24.1.2/profiler-tool-24.1.2-sources.jar)核实版本 |
| 其他独立项目及素材 | 依[第三方声明](THIRD-PARTY.md)逐项保留版权、许可和必要的源码。只提供合法可再分发内容。游戏与加载器使用独立安装渠道 |

单独一个 `-sources.jar` 可能缺共享模块和构建脚本。仅指向滚动的 `main` 分支也无法保证源码匹配。发布前从干净目录解压源码，依文档构建并确认可取得。下载地址如需迁移，应继续维护对应源码的可访问性。

- [ ] 更新项目主页版本、工程目录说明、安装文档、变更记录和下载目标。同步移除 README、授权指南和子站中的预告标记，更新子站三端文件名、链接和图鉴版本。逐个平台核实许可展示，支持自定义条款时附上分发声明、例外与源码链接。确认材料齐全后再发布。
- [ ] 在正式发布说明中列出版本、变更日期和实际源码下载入口。下列中英文段落可用于授权说明。

> 自 VicColor 2.1.0 起，模组程序采用 GNU GPL 第 3 版（仅本版），附 Minecraft 链接例外。内置原创工程、预设与合演编排采用 CC BY 4.0，随附教学示例采用 MIT。你可以自行决定原创作品的授权方式。2.0.0 和独立的 Better Command Block 继续适用 MIT。完整条款与第三方声明见包内 `docs/licensing/NOTICE.md`。

> Starting with VicColor 2.1.0, the mod is available under GPL-3.0-only with the VicColor Minecraft Linking Exception. Original built-in projects, presets and show arrangements use CC BY 4.0. Bundled teaching examples use MIT. You choose the terms for your original creations. VicColor 2.0.0 and the separate Better Command Block project retain their MIT licenses. See `docs/licensing/NOTICE.md` for the full scope and third-party notices.

## 许可文本来源

[GNU GPLv3 原文](https://www.gnu.org/licenses/gpl-3.0.txt) · [CC BY 4.0 法律文本](https://creativecommons.org/licenses/by/4.0/legalcode.en) · [Creative Commons 纯文本](https://github.com/creativecommons/cc-legal-tools-data/blob/main/docs/licenses/by/4.0/legalcode.txt) · [MIT 历史版本](https://github.com/LovrtuaftZ/VicColor/blob/v2.0.0/LICENSE)

GPL 与 CC BY 原文不作修改。Minecraft 链接例外由 VicColor 项目单独拟定。复核后若更新例外，请同步其版本、元数据说明和校验脚本中的文本摘要。
