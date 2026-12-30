# VicColor-星芒 · 子站首页与作品图鉴

[页面入口](viccolor/index.html)在本地可以直接双击。浏览器会从同一目录加载作品数据、图片和视频。在 GitHub 上查看 HTML 只会显示源码。

## 群星入境

首页左上角保留一处 VicColor 字标，首屏用「群星入境」作标题。方形 VC 图标用于浏览器标签页和页脚。页面依次展示「仙女座星海」「日冕天仪」「云端誓约」「天穹之树」和「日曜神殿」五组实机画面。点击作品名可打开详情并复制游戏指令，点击「观看宣传片」播放《群星入境》。

- 画面每 8 秒自动切换。下一张图解码完成后再交叉淡入，网络慢时保留当前画面。点击进度条、方向按钮、在画面上横滑，或聚焦轮播控件后按左右键，都能手动选图。手动切换后，按播放键恢复轮播。
- 切到后台、滚出首页或打开弹窗时，轮播和粒子波纹自动暂停。键盘焦点进入轮播控件时暂停，方便阅读和选择。系统开启「减少动态效果」或浏览器启用节省流量模式时，默认手动切换。
- [实机演示](viccolor/index.html#showcase) · [作品图鉴](viccolor/index.html#works) · [创作教程](viccolor/index.html#studio) · [创作与授权](viccolor/index.html#license) · [版本与安装](viccolor/index.html#versions)

## 星芒放映室

| 定位 | 片名 | 时长 | 内容 |
| --- | --- | --- | --- |
| 先导预告 | [花与光](viccolor/media/bloom.mp4) | 30 秒 | 从水庭的锦鲤到樱树间的烟火 |
| 正式宣传片 | [群星入境](viccolor/media/stage.mp4) | 61 秒 | 法阵创作、巨构和四场合演 |
| 使用导览 | [星芒图鉴](viccolor/media/tour.mp4) | 61 秒 | 选作品、试演、定位、选择安装包 |

首页的播放按钮固定打开《群星入境》。网页版本为 1280 × 720、30 fps 的无声 MP4。进入页面只会显示海报。点击放映室的卡片打开播放器，按 Esc 或点击关闭按钮结束播放。浏览器不支持弹窗时，链接可直接打开影片。

## 搬到 LovicHome

1. 保持 `viccolor/` 目录完整，复制到站点的静态文件目录。它可以放在 `/viccolor/` 或 `/projects/viccolor/` 这样的子路径下。所有站内资源使用相对路径，无需编译、数据库、外部字体或 CDN。
2. 优先使用显式入口 `viccolor/index.html`，可加 `#license`、`#versions` 或 `#work-celestial`。如果要启用短网址，请将不带尾斜线的入口重定向到带斜线的目录，让服务器以 `index.html` 作为默认页。若主站有统一的路由回退，先让这个目录直接返回静态文件。可在主站导航添加一条指向该目录的链接。
3. 为 HTML、JavaScript、CSS、文本、WebP 和 MP4 返回正确的 MIME 类型，让视频服务器支持字节范围请求。保留 HTTPS 以使用系统剪贴板。浏览器禁止复制时，仍可手动选取指令。
4. 用手机和电脑各检查一次。以 `/projects/viccolor/#work-celestial` 直达「银河双星」，检查视频播放与拖动、卡片筛选、时间定位指令和「版本与安装」。发布更新时一起刷新 HTML、样式、脚本和媒体缓存。

只需部署 `viccolor/`。安装包、用户预设、存档、测试记录、高清母版和配乐不随站点分发。版本区列出 26.1.2 Fabric、1.20.1 Forge 和 1.20.1 Fabric 各自的 JAR 文件名和依赖。三个入口均指向 [v2.0.0 正式发布页](https://github.com/LovrtuaftZ/VicColor/releases/tag/v2.0.0)。2.1.0 尚未发布。请在实际发布新版本时再更新首页、下载链接、安装包文件名、目录版本与授权提示。

若作为 Halo 主题子页接入，建议将整个 `viccolor/` 放入 `templates/assets/lovic-home/theme-pages/`。从主站导航以普通链接打开独立的 `viccolor/index.html`，使用主题自己的资源路径生成方式。保留相对路径和 `MIT.txt`。不要把子站整段 HTML、脚本或样式注入主站页面。主题授权和模组授权相互独立。

## 本地预览和维护

在仓库根目录执行以下命令，在浏览器中打开 [本地预览](http://127.0.0.1:8090/viccolor/)。

```sh
python -m http.server 8090 --directory site --bind 127.0.0.1
```

- 改动脚本或样式后，同步更新 `index.html` 对应引用的 `?v=` 缓存版本。检查子路径下的 `#license`、`#versions` 和作品深链接，确认浏览器能直接打开 `MIT.txt`。
- `catalog.js` 记录 46 个工程和 4 场合演。名称与游戏翻译一致。每件作品有稳定的 ID，详情链接格式为 `#work-<id>`。
- `works/<id>.jpg` 是作品静帧。`media/` 保存图标、教程、海报、4 段精选实机演示和 3 支放映室短片。首页不会自动加载视频。
- `home.js` 和 `home.css` 控制首页轮播、粒子波纹与曲线分栏。轮播按进度条动画计时。两层星尘在尺寸变化时重绘，平时只做位移。`media/home/` 内保留两种宽度的实机图。换图时同步更新页面的 `data-scene`、作品名、首图链接和说明，保留与 `catalog.js` 一致的工程 ID。
- 修改内置工程后，重新在游戏里打开作品并复制完整指令，检查版本、校验值、图层数与合适的定位刻，再更新目录数据。单项的 `source` 取 UTF-8、LF 换行的原工程文件 SHA-256 前 16 位，和播放指令中的游戏校验值用途不同。修改合演时，检查两套 `FxShow` 的实例、子项顺序和时长。
- 在仓库根目录用 Python 3.11 或更新版本执行 `python tools/check_viccolor.py`。也可追加两个 1.20.1 成品 JAR 路径来比对内置资源、加载器元数据和依赖。如果已安装 `ffprobe`，检查还会验证放映室影片的分辨率、时长和无声视频轨。实际预览、回放与重连仍需在游戏内验证。

## 展示素材与授权

- 当前下载的 VicColor 2.0.0 与独立站点代码适用 [MIT](viccolor/MIT.txt)。单独部署时请保留此文件。
- [创作与授权](viccolor/index.html#license)区分现版和下一版。2.1.0 起，程序按 GPL-3.0-only 加 Minecraft 链接例外分发，原创内置工程、预设与合演编排采用 [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)，随包示例及教学工程适用 MIT。独立原创作品由创作者决定许可。
- 署名工具用现有图鉴演示 2.1.0 的格式。选作品、填改动后再复制。页面在本地生成文字，输入内容不上传、不持久保存。复制不可用时可手动选取文本。关闭 JavaScript 仍能查阅许可和静态署名示例。
- 名称和原图标可用于准确标识项目。字标、截图、宣传片、背景图与配乐另有权利边界。详见[授权与品牌规则](https://github.com/LovrtuaftZ/VicColor/blob/main/docs/licensing/README.md)和[第三方声明](https://github.com/LovrtuaftZ/VicColor/blob/main/docs/licensing/THIRD-PARTY.md)。
