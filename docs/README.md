# 开发文档

- [快速开始](../README.zh.md#快速开始)介绍 macOS 和 Android 上的安装与运行方式。
- [架构](architecture.md)说明应用、转换包与 C 的边界，以及 NCM 解析、格式校验和导出流程。
- [Android 音乐库决策](adr/0001-android-music-library.md)说明手动导出选择固定音乐目录的原因。
- [Android 文件夹同步决策](adr/0002-android-folder-sync.md)说明同步为何只授权源文件夹、沿用音乐库并按文件内容去重。
- [开发指南](development.md)介绍[自动检查与 Git hooks](development.md#自动检查与-git-hooks)、[Android 验证](development.md#android-音乐库)、回归测试和性能基准。
- [提交规范](commits.md)列出提交格式、可选范围和示例。
- [术语表](../GLOSSARY.md)定义 NCM 导出的领域术语。
