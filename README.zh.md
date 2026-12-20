# nnam

<img src="assets/nnam-logo.svg" alt="NNAM — not NCM anymore!" width="480">

[English](README.md) · 简体中文

用 [Asuka](https://asuka.egoist.dev/zh/docs.md) 编写的网易云音乐 NCM 导出工具，支持 macOS 和 Android 10 及以上版本。nnam 在本地解密 `.ncm` 文件，保留其中的 FLAC 或 MP3 压缩音频帧，无需重新编码。

<img src="assets/screenshots/import.png" alt="nnam 浅色导入页，显示 NCM 拖放区、文件选择和批量导出按钮" width="600">

nnam 是独立的第三方工具，与网易云音乐无关联。请尊重音乐及封面版权，仅处理你依法有权解密和导出的本地文件，并遵守适用法律及相关服务条款。请勿未经授权复制、分享或分发导出内容。使用者应自行确认所需权限，并对解密、导出及后续使用行为负责。

## 功能

- 预览歌名、歌手、专辑和音频格式，导出时迁移可用标签及内嵌的 JPEG 或 PNG 封面。
- 支持系统文件选择器和「打开方式」。macOS 还支持 Finder 拖放。
- Android 支持文件夹自动同步。单曲、批量和同步结果全部保存到系统音乐库的 `Music/nnam/`。
- 批量导出显示实时进度，保留目标目录中的已有文件，并逐项报告成功、失败和标签警告。

## 快速开始

在 macOS Apple Silicon 上从源码运行需要 Asuka 0.3.3 和 Xcode 命令行工具。可用 `xcode-select --install` 安装命令行工具。下载或克隆仓库后，在项目根目录运行以下命令。

```sh
curl -fsSL https://asuka.egoist.dev/install.sh | ASUKA_VERSION=0.3.3 sh
asuka dev
```

## Android 10 及以上

安装 Asuka、Android Studio、Android SDK 和 NDK。打开手机的 USB 调试并连接电脑，在仓库根目录运行以下命令。连接多台设备时可在第二条命令后加 `-d <设备序列号>`。

```sh
asuka doctor -t android
./scripts/android dev
```

- 通过「选择 NCM 文件…」或系统「打开方式」预览曲目，点击「导出 MP3」或「导出 FLAC」即可保存。点「返回导入」或按系统返回键关闭预览。Android 不接收拖放。
- 「批量导出…」选完文件后直接开始。单曲和批量都保存到系统音乐库的 `Music/nnam/`。同名时保留原文件，由系统为新文件命名。保存位置显示在顶部，结果列表逐项标记成功、警告和失败原因。
- 只统计选择器成功交给应用的文件。系统保存成功后才计为导出成功。选错文件类型或输入副本已丢失时需重新选择，这些条目仍计为失败。「重试失败项」只重新转换其余失败项。
- 请为选曲副本和暂存音频预留空间。手动批量任务只在本次运行内处理，应用重启后不会自动续传。

### 文件夹同步

1. 在首页点「选择源文件夹…」，在系统选择器里授权一个可以读取的音乐文件夹。默认扫描子文件夹。点「启用并立即同步」，所有音频直接存入 `Music/nnam/`，同名文件由系统另行命名。
2. 打开应用或返回前台时自动检查。离开应用后不再启动新项，已开始的项目可以收尾。关闭「自动同步」仍可点「立即同步」。从「设置」更换来源、调整子文件夹范围或执行「完整检查」。
3. 首页分别统计新增、更新、跳过和失败的文件。点「查看详情」检查结果。暂时无法读取的文件会在下一轮重试。损坏的文件等内容变化或点「重试失败项」后再处理。权限失效时请重新选择来源，空间不足时请先清理空间。

同步按完整文件内容去重。复制、改名和更换来源后，相同内容仍会跳过。日常检查会复用标识、大小和修改时间都没变的文件指纹。如果替换后这三项都没变，用「完整检查」重新核对。手动导出不记录为已同步，首次同步可能另存一份。删除导出不会自动补回，清除应用数据会丢失本机同步历史。

网易云音乐替换同名文件后，nnam 会导出发现的新版本并保留旧版。在详情中勾选旧版，点「清理旧版」并确认才会删除。清理只针对由同步生成、内容未变的旧音频，不删除原始 NCM 或手动导出的歌曲。

## macOS 使用方法

- **单文件。** 点击 **选择 NCM 文件…**（⌘O）。确认曲目信息后，点击 **导出 FLAC…** 或 **导出 MP3…**（⌘S）并选择保存位置。导出后可以在 Finder 中显示文件。

  <img src="assets/screenshots/track.png" alt="示例曲目详情，显示歌名、歌手、专辑、内嵌封面状态和导出 FLAC 按钮" width="600">

- **批量。** 点击 **批量导出…**（⌘B）或拖入多个 `.ncm` 文件，再选择输出目录。「正在批量导出」显示已处理数、成功与失败数，以及当前处理的文件。失败也计入已处理数，带标签警告的导出计为成功。完成后按选取顺序显示结果，重名时会追加 ` (2)`、` (3)` 等后缀。有失败时，点击 **重试失败项** 可在原目录重新处理失败文件，无需重新选择。重试进度只统计本轮文件，完成后更新原列表和整批汇总，不会重新导出已成功的文件。

  <img src="assets/screenshots/batch.png" alt="深色批量导出结果，显示一项成功、一项成功但缺少歌曲信息，以及一项失败" width="600">

支持 NCM 中的 FLAC 和标准码率的 CBR、VBR MP3。无法识别格式或确认音频边界时会显示错误。歌曲信息缺失或无法读取时，只要音频通过校验，仍可导出音频和可用封面。详见[格式校验与标签写入](docs/architecture.md#格式校验与标签写入)。

## 开发和构建

自动检查使用 Asuka、Git 和 macOS 自带的 Shell 工具。Git hooks 的启用方式和分平台命令见[开发指南](docs/development.md#自动检查与-git-hooks)。Android 验证需要 SDK、NDK 和 JDK，使用临时签名构建 APK，无需连接手机或准备发布密钥。

```sh
./scripts/check --full
./scripts/verify-android
asuka test --gui -t mac
asuka build -t mac
```

macOS Apple Silicon 构建在 `dist/darwin-arm64/` 下生成应用、ZIP 和 DMG。模块职责、回归测试和性能基准见[开发文档](docs/README.md)。

## 贡献

欢迎提交 Issue 或 Pull Request。报告问题时请附上操作系统和 Asuka 版本、复现步骤及完整错误信息。请勿在 Issue 或 Pull Request 中上传无权分发的音频或封面。提交代码前请运行与改动相关的[回归测试](docs/development.md#回归测试)。

## 致谢

nnam 的原生 macOS 界面、系统文件对话框和 Finder 拖放功能基于 [egoist 开发的 Asuka 框架](https://github.com/egoist/asuka)。

nnam 的 Android 工作区与桌面导入页在配色、排版和控件样式上参考了 [AstraFoundry 的 Sunbeam 设计系统](https://github.com/AstraFoundry/design)。

## 许可证

本项目采用 [MIT 许可证](LICENSE)。
