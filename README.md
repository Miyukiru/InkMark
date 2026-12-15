# 墨印 InkMark

> 给照片添上一枚安静的水印。

[![Android](https://img.shields.io/badge/Android-10%20--%2017-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.5.0-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-1.13.0-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Miuix](https://img.shields.io/badge/UI-Miuix%200.9.5--rc06-3482FF)](https://github.com/compose-miuix-ui/miuix)
[![License](https://img.shields.io/badge/License-Apache--2.0-blue.svg)](LICENSE)
[![GitHub stars](https://img.shields.io/github/stars/Miyukiru/InkMark?logo=github&label=Stars)](https://github.com/Miyukiru/InkMark/stargazers)
[![GitHub release](https://img.shields.io/github/v/release/Miyukiru/InkMark?display_name=tag&logo=github&label=Release)](https://github.com/Miyukiru/InkMark/releases)

## 关于墨印

快门按下之后，画面里总有些东西值得被记住：一次远行、一场相逢、某个下午落在窗台上的光。墨印是一款为 Android 打造的本地照片水印工具。它不喧宾夺主，只在你希望的位置，以你选择的字体与语气，为照片落下一行注脚。

界面基于社区开源的 Miuix 组件库构建，沿用 HyperOS 的圆角、留白与克制的动效；界面字体固定为 MiSans，水印字体则可自由选择内置字重或导入自己的 TTF、OTF 字体。所有图像处理都在设备本地完成，应用不申请网络权限，也不包含任何广告或统计组件。

## 功能特性

- **十组内置预设**：经典署名、胶片时间、极简留白、居中题字、标签底片、影棚落款、防伪平铺、角落注脚、朱印落款、电影字幕，覆盖日常记录与作品展示的常见场景。
- **完整的自定义能力**：可调整水印文字、多行内容、字体、字号、字距、旋转角度、不透明度、颜色、九宫格位置、画面边距，以及文字阴影、底衬标签与平铺重复。
- **动态文本变量**：在水印文字中使用 `{date}`、`{time}`、`{datetime}`、`{year}`、`{model}`，导出时自动替换为当前日期、时间或设备型号。
- **MiSans 与自定义字体**：内置 MiSans 常规、中等、粗体三种字重；支持导入 TTF 与 OTF 字体文件，并可为水印单独指定字体。
- **隐形水印**：保存时可选择在图像亮度通道中写入肉眼不可见的来源信息，支持自定义隐形水印文字与 `{date}` 等变量；基于 8×8 DCT 中频系数扩频调制与 Hamming 纠错，按画面纹理自适应调整幅度，经过 JPEG 压缩、裁切、局部遮挡、噪声与常见滤镜后仍可检测；设置页提供“检测隐形水印”工具，可在本机读取并显示写入内容与置信度。
- **本地导出**：按照片原始分辨率绘制水印，结果保存到系统相册的 `Pictures/InkMark` 目录，不覆盖原图。
- **隐私优先**：不申请网络、相机、位置、通讯录等权限；不收集、不上传任何个人信息。
- **主题模式**：支持跟随系统、浅色与深色三种外观。
- **开源声明与隐私政策**：首次启动展示开源声明，应用内可随时查阅开发者信息、隐私政策与第三方组件说明。

## 界面与交互

应用由三个主页面组成，底部为 Miuix 导航栏：

| 页面 | 说明 |
| --- | --- |
| 编辑 | 照片预览、选择照片、保存图片、预设快捷切换，以及水印内容、字体、样式、位置、边距与隐形水印开关的完整调节 |
| 预设 | 以卡片列表展示全部预设及其适用场景，点击即可应用并返回编辑页 |
| 设置 | 主题模式、字体管理、隐形水印检测、关于墨印、隐私政策与开源声明入口 |

## 下载与安装

前往 [Releases](https://github.com/Miyukiru/InkMark/releases) 下载最新 APK，在 Android 10 至 Android 17 的设备上安装即可。应用不依赖 Google 服务，照片选择与字体导入均使用系统提供的文件选择器。

也可以从源码构建：

```bash
git clone https://github.com/Miyukiru/InkMark.git
cd InkMark
# 在 local.properties 中写入 sdk.dir=/path/to/android-sdk
./gradlew :app:assembleRelease
```

构建环境需要 JDK 17 或更高版本、Android SDK Platform 37.2 与 Build-Tools 37.0.0。

## 使用说明

1. 在编辑页点击“选择照片”，从系统照片选择器中挑选一张图片。
2. 在“预设”卡片中挑选喜欢的风格，或继续调整水印内容、字体、样式与位置。
3. 如需写入不可见的来源信息，在编辑页打开“嵌入隐形水印”开关；默认写入 `InkMark · 作者 · 日期`，也可在下方填写自定义文字（支持 `{date}` 等变量，留空使用默认内容）。
4. 点击“保存图片”，水印会按照片原始分辨率绘制，并保存到相册的 `Pictures/InkMark` 目录。
5. 在“设置”页进入“检测隐形水印”，选择一张由墨印保存的照片，即可在本机读取其中写入的内容与置信度。隐形水印适合来源标记与初步溯源，经过旋转、大幅缩放、重绘或刻意去除后可能无法恢复。

### 水印变量

| 变量 | 含义 | 示例 |
| --- | --- | --- |
| `{date}` | 当前日期 | `2026.12.15` |
| `{time}` | 当前时间 | `19:40` |
| `{datetime}` | 日期与时间 | `2026.12.15 19:40` |
| `{year}` | 当前年份 | `2026` |
| `{model}` | 设备型号 | `Xiaomi 15` |

### 自定义字体

在编辑页的“水印字体”区域或设置页的“字体”区域点击“导入字体”，选择本地的 TTF 或 OTF 文件即可。导入的字体保存在应用私有目录，仅用于水印渲染；可随时在设置页删除。删除字体不会影响已经导出的照片。

## 隐私与权限

墨印是一款离线工具。照片仅在本机内存中解码与绘制，导出通过 MediaStore 写入系统相册；导入的字体与主题偏好仅保存在应用私有目录。应用不声明网络权限，不包含广告、埋点或第三方分析 SDK。完整说明见 [PRIVACY.md](PRIVACY.md)。

## 项目结构

```text
InkMark/
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── kotlin/io/github/miyukiru/inkmark/
│       │   ├── MainActivity.kt
│       │   ├── data/          # 水印配置、渲染、隐形水印、字体与相册读写
│       │   └── ui/            # 编辑、预设、设置、关于、隐私与隐形水印检测页面
│       └── res/
│           ├── font/          # MiSans 字体资源
│           ├── drawable/      # 自适应图标
│           └── values/        # 应用名称与主题
├── gradle/libs.versions.toml
├── LICENSE
└── README.md
```

## 开源声明

墨印 InkMark 是一款开源免费的本地照片水印工具，源代码以 Apache License 2.0 协议公开于 GitHub。任何个人或组织都可以免费下载、使用、学习、修改和分发本软件，但请遵守以下约定。

1. **禁止商用与倒卖**：本软件禁止用于任何形式的商业用途，包括但不限于付费分发、捆绑销售、以本软件名义收取费用，以及将本软件或其修改版本进行倒卖。
2. **尊重他人劳动成果**：转载、二次开发或分发本软件时，请保留原作者署名、版权信息、本声明以及原始仓库链接，不得删除或篡改上述内容，也不得将他人的劳动成果据为己有。
3. **免责声明**：本软件按“现状”提供，不附带任何明示或默示的担保。因使用或无法使用本软件而产生的任何损失，作者不承担责任。
4. **隐私与数据**：照片水印的绘制与导出全部在本机完成，本软件不申请网络权限，不上传照片，不收集任何个人信息。

如果墨印恰好帮到了你，欢迎前往 [GitHub 仓库](https://github.com/Miyukiru/InkMark) 点亮一颗 Star。你的每一次 Star、每一条 Issue 与每一个 Pull Request，都是让这个项目继续走下去的理由。

## 联系作者

- 开发者：Evelyn
- QQ：3633190269
- 邮箱：evelynrose520@sina.com
- GitHub：https://github.com/Miyukiru

## 致谢

- [Miuix](https://github.com/compose-miuix-ui/miuix)：社区开源的 HyperOS 风格 Compose 组件库，Apache-2.0 许可。
- MiSans：小米字体，版权归小米所有，依据小米字体许可协议使用。
- [AndroidX](https://developer.android.com/jetpack/androidx) 与 Jetpack Compose：Apache-2.0 许可。

## 许可证

本项目以 [Apache License 2.0](LICENSE) 开源。
