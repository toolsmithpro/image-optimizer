
# Web 图片优化器 (Image Optimizer)

一个轻量、高效且带有图形界面的 Web 图片格式转换与压缩工具。支持将图片批量转换为 WebP 或 AVIF 格式，或使用 TinyPNG 级别的算法进行 PNG 量化压缩，帮助网站和开发者大幅提升加载速度，节省带宽。

## ✨ 功能特性

*   **多格式支持**：支持输入 JPEG 和 PNG 格式的图片。
*   **现代化输出**：
    *   转换为 **WebP**：广泛兼容，体积显著减小。
    *   转换为 **AVIF**：下一代图像格式，极致压缩率。
*   **深度压缩**：内置 PNG 量化压缩（参考 TinyPNG 技术），画质几乎无损的同时大幅减小体积。
*   **批量处理**：支持拖拽文件夹或多选文件，一键批量转换。
*   **桌面级体验**：直观的 GUI 界面，支持深色主题，转换后可直接打开输出目录。
*   **隐私安全**：完全本地运行，图片不上传任何服务器。

## 📸 界面预览

![Senyux Web 图片转换器 界面截图](./screenshot.avif)



## 🚀 快速开始


### 安装与运行
*   直接从本页的[Releases](https://github.com/toolsmithpro/image-optimizer/releases)中下载可执行文件 (macOS/Windows/Linux)

## 🛠️ 使用方法

1.  **添加文件**：将图片或文件夹直接拖拽到虚线框内，或点击右侧的“添加文件/添加目录”按钮。
2.  **设置输出目录**：点击“选择文件夹..”指定转换后图片的保存位置。
3.  **选择转换选项**：
    *   `JPEG/PNG 转 WebP 格式`
    *   `JPEG/PNG 转 AVIF 格式`
    *   `PNG 量化压缩 (TinyPNG)`
4.  **开始转换**：点击底部的“开始转换”按钮，等待进度条走完即可。勾选“转换后打开输出目录”可快速查看结果。


## 🤝 特别感谢

本项目用到了以下开源项目/代码。

1. Apache-2.0 license：https://github.com/HTTP-RPC/Sierra (`Declarative UI for Java Swing`)
2. Apache-2.0 license：https://github.com/Valkryst/JPathList (`Swing component designed to drag files and directories into the list`)
3. BSD-3-Clause license：https://github.com/haraldk/TwelveMonkeys (`Additional plug-ins and extensions for Java's ImageIO`)
4. MIT license：https://github.com/teletha/imagify (`AVIF, WebP and JPEG are encoded and decoded by native libraries`)
5. LGPL 3.0 license：https://mvnrepository.com/artifact/org.jpedal/OpenViewerFX/6.6.14 (`PNG进行类似TinyPNG的量化压缩`)

## 📄 开源协议

本项目基于 [Apache-2.0 license](LICENSE) 协议开源。

---
*如果你觉得这个工具对你有帮助，欢迎给个 Star ⭐️！*
