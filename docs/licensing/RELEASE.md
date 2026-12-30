# VicColor · 许可与发布核对

VicColor 2.0.0 的许可修订同时适用于 Fabric 26.1.2、Fabric 1.20.1 和 Forge 1.20.1。旧副本已获得的授权继续有效。同一版本号可能对应不同构建，请用发布提交、文件摘要和随包声明核对。

[中文使用说明](README.md) · [英文分发声明](NOTICE.md) · [Minecraft 链接例外](Minecraft-linking-exception.txt) · [第三方声明](THIRD-PARTY.md)

## 1. 维护授权范围

- [ ] 检查贡献来源、修改记录和授权。保留 [MIT 原始声明](MIT.txt)及其他适用的版权和许可。新增模组代码应有权采用 GPL-3.0-only，并在需要时授予 [GPL 第 7 条](https://www.gnu.org/licenses/gpl-3.0.html#section7)附加许可。第三方代码、品牌、宣传素材和游戏资产各自遵守原有条款。
- [ ] 运行核心、编辑器及渲染器适用 [GPLv3（仅本版）](../../LICENSE)。保留 Java 和着色器中指向例外原文的两行标头，GLSL 仍以 `#version` 开头。例外不替代 [Minecraft EULA](https://www.minecraft.net/en-us/eula) 或其他组件的许可。
- [ ] 根目录和 26.1.2 模块的 `LICENSE` 使用相同的完整 GPLv3 文本。加载器元数据中的 `LicenseRef-VicColor-GPL-3.0-only-Minecraft` 指向本项目的组合许可，具体范围见 [NOTICE.md](NOTICE.md)。加载器不一定能自动解析自定义标识。
- [ ] 对照实际文件核对内置素材的 CC BY 4.0 署名、合演数据和 MIT 教学示例。独立站点代码沿用 MIT。Better Command Block 为独立 MIT 模组。

## 2. 检查源码和成品

使用 Python 3.11 或更新版本。在仓库根目录执行 `python tools/check_licenses.py`，然后按[构建入口](../architecture/repository-overview.md#构建入口)在干净目录构建。以下命令以 2.0.0 为例。

```sh
python tools/check_licenses.py fabric/mc-26.1.2/build/libs/VicColor-26.1.2-fabric-2.0.0.jar fabric/mc-26.1.2/build/libs/VicColor-26.1.2-fabric-2.0.0-sources.jar
python tools/check_licenses.py fabric/mc-1.20.1/build/libs/VicColor-1.20.1-fabric-2.0.0.jar fabric/mc-1.20.1/build/libs/VicColor-1.20.1-fabric-2.0.0-sources.jar
python tools/check_licenses.py forge/mc-1.20.1/build/libs/viccolor-2.0.0-all.jar
python tools/check_viccolor.py fabric/mc-1.20.1/build/libs/VicColor-1.20.1-fabric-2.0.0.jar forge/mc-1.20.1/build/libs/viccolor-2.0.0-all.jar
```

Forge 发布时只把 `viccolor-2.0.0-all.jar` 复制为 `VicColor-1.20.1-forge-2.0.0.jar`。不要上传没有嵌入依赖的中间包。将三份最终安装包再次传给 `check_licenses.py`，再计算 SHA-256。每份安装包应有根 `LICENSE`、`docs/licensing/NOTICE.md`、例外原文及相关许可。

## 3. 一并交付源码

| 发布物 | 应随下载提供的材料 |
| --- | --- |
| 三端安装包 | 按 [GPLv3 第 6 条](https://www.gnu.org/licenses/gpl-3.0.html#section6)提供与二进制精确匹配的完整对应源码。建议同一下载页免费提供固定版本源代码包，包括 `common`、`shared`、加载器实现、接口、着色器、构建与安装脚本、必要依赖及声明。保留可复现版本信息和修改记录 |
| 包含 `profiler-tool` 的版本 | 本次基线为 26.1.2 Fabric 和 1.20.1 Forge。另备 [GraalVM 24.1.2 对应源树](https://github.com/oracle/graal/tree/vm-24.1.2)，包含 `tools/src/com.oracle.truffle.tools.profiler`、`tools/mx.tools`、相关构建定义、所需脚本及本地改动，保留 [GPLv2 与 Classpath 例外](third-party/Profiler-GPL2-Classpath.txt)。对照[上游源代码包](https://repo.maven.apache.org/maven2/org/graalvm/tools/profiler-tool/24.1.2/profiler-tool-24.1.2-sources.jar)核实版本 |
| 其他独立项目及素材 | 依[第三方声明](THIRD-PARTY.md)逐项保留版权、许可和必要的源码。只提供合法可再分发内容。游戏与加载器使用独立安装渠道 |

单独一个 `-sources.jar` 可能缺共享模块和构建脚本。仅指向滚动的 `main` 分支也无法保证源码匹配。发布前从干净目录解压源码，依文档构建并确认可取得。下载地址如需迁移，应继续维护对应源码的可访问性。

## 4. 发布后复核

- [ ] 以固定提交或对应标签提供完整源码，保留构建脚本及源文件标头。核实压缩包能从干净环境按上述步骤重建。保留项目和所需依赖来源的记录。
- [ ] 更新项目主页、安装说明、变更记录和发布页。列明修订日期、准确的下载名、校验值、适用条款及对应源码入口。若更换同名构建，明确说明新旧文件如何区分。
- [ ] 从公开页面复查每一个下载入口，用实际文件核对版本、校验值、许可、源码和第三方声明。保留已发出的旧副本所适用的授权记录。

## 许可文本来源

[GNU GPLv3 原文](https://www.gnu.org/licenses/gpl-3.0.txt) · [CC BY 4.0 法律文本](https://creativecommons.org/licenses/by/4.0/legalcode.en) · [Creative Commons 纯文本](https://github.com/creativecommons/cc-legal-tools-data/blob/main/docs/licenses/by/4.0/legalcode.txt) · [MIT 历史版本](https://github.com/LovrtuaftZ/VicColor/blob/47113a2536430b189e4bd3502336e72dbd6e1cfc/LICENSE)

GPL 与 CC BY 原文不作修改。Minecraft 链接例外由 VicColor 项目单独拟定。复核后若更新例外，请同步其版本、元数据说明和校验脚本中的文本摘要。
