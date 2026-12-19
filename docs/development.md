# 开发指南

环境要求见[快速开始](../README.zh.md#快速开始)。编辑 `.asuka` 文件前运行 `asuka guide`，遇到诊断时用 `asuka explain <code>` 查询。Asuka 按包运行测试，在仓库根目录分别运行[应用和 `converter` 包的检查与测试](../README.zh.md#开发和构建)。日常迭代可复用 `asuka test` 的成功结果缓存。完整回归加 `--no-cache`，确保重新执行文件 I/O 和排他发布等用例。

## 回归测试

转换测试在代码中构造容器、音频帧和标签。按改动选择相关测试，在项目根目录运行。

| 改动 | 测试覆盖 |
| --- | --- |
| NCM 解析和解密 | [`ncm_test.asuka`](../converter/ncm_test.asuka) 覆盖 AES、填充、段截断和任意切分时的密钥流对齐。[`audio_source_test.asuka`](../converter/audio_source_test.asuka) 用独立固定密文覆盖非零起点、密钥流回绕、跨分块、短尾和越界复制。 |
| 音频校验和标签 | [`audio_validation_test.asuka`](../converter/audio_validation_test.asuka) 覆盖音频边界与截断，并通过 worker 按字节检查带页脚的 ID3v2.4 原样保留、ID3v2.3 标题合并、损坏标签修复、FLAC 注释与图片迁移，以及压缩帧的完整性。测试也核对导出警告。[`music_metadata_test.asuka`](../converter/music_metadata_test.asuka) 覆盖歌手字段、重复 `artist` 的末值为 `null` 时清空歌手列表，以及 ID3v2.3 文本编码。 |
| 流式 I/O 和文件发布 | [`stream_io_test.asuka`](../converter/stream_io_test.asuka) 覆盖带 ID3 的 MP3 从非零音频偏移开始解密、连续完整块和末尾短块、带预留空间的跨窗口封面，以及源文件变化、目标发布失败和 FLAC 标签写入中途失败。失败回归检查错误类型、已有导出文件和临时文件清理。 |
| 批量调度 | [`batch_export_test.asuka`](../converter/batch_export_test.asuka) 用固定完成时刻覆盖采样阈值、旧档收尾和失败样本。通过异步派发和测试宿主的虚拟时间验证实际并发从两路升到四路、慢档回退、扩容后取消，以及进度与结果顺序。真实 worker 用例覆盖单项失败和重名发布。 |
| 工作区流程 | [`app_test.asuka`](../app_test.asuka) 和 [`app_desktop_test.asuka`](../app_desktop_test.asuka) 覆盖读取时拒绝新打开请求、读取完成后恢复导出、通过系统打开切换曲目、导入区的拖入提示、同名进度项、取消目录选择和单曲保存、批量结果及返回原曲目、换曲读取失败，以及系统打开无效文件后仍可访问成功批次的导出目录。批量重试覆盖只处理失败项、原目录复用（含整批失败）、本轮进度、原顺序合并、重复路径、更新失败原因、异常退出恢复和全成功后隐藏入口。单曲导出还覆盖后缀错误、目标写入失败、源文件变更的恢复提示，以及重新导入后导出。 |
| Android 音乐库 | [`app_android_test.asuka`](../app_android_test.asuka) 验证单曲、取消选曲、混合批量、重试前副本丢失、清理范围和进度。[`music_export_test.asuka`](../converter/music_export_test.asuka) 验证 MP3 和 FLAC 参数、同名并发、超长文件名、延迟发布、取消、暂存写入失败与清理失败。 |

在 macOS 上单独验证流式和批量导出时，可以按测试名称筛选。

```sh
asuka test -t mac --json --no-cache --run 'NCM worker' converter
asuka test -t mac --json --no-cache --run 'Batch export' converter
asuka test -t mac --json --no-cache --run 'Batch progress'
asuka test -t mac --json --no-cache --run 'Batch export UI'
asuka test -t mac --json --no-cache --run 'Single export offers recovery'
```

在 macOS 运行 `asuka test --gui -t mac` 会启动原生应用，执行 [`flows/import.flow`](../flows/import.flow)，确认初始导入说明可见且文件选择和批量导出按钮可用。

修改界面时，可用 `asuka dev -t mac` 检查工作区。将窗口缩到 320 点宽，分别查看导入、曲目和批量结果，确认底部按钮换行后仍可操作，长文件名和反馈可滚动查看。用 Tab 检查底部按钮的焦点轮廓，用空格、回车和文件菜单验证操作，拖入 NCM 文件确认导入区高亮和提示。在系统浅色、深色和减少动态效果设置下分别检查工作区。

### Android 音乐库

默认的 `asuka test` 按 iOS 目标编译。分别运行以下命令，覆盖 Android 以及桌面专用的文件选择和拖放用例。

```sh
asuka check -t android --json
asuka test -t android --json --no-cache
asuka test -t android --json --no-cache converter
asuka test -t mac --json --no-cache
asuka test -t mac --json --no-cache converter
```

从根目录使用 `./scripts/android dev` 启动，也可加 `-d <设备序列号>`。更新平台依赖后先退出原开发会话再启动。准备好本地发布签名配置后，用 `./scripts/android build --apk` 打包。脚本只为当前命令设置最低 API 29。用 Android SDK 的 `aapt2 dump badging dist/nnam.apk` 验证 `minSdkVersion`。不要提交签名文件或口令。

自动化测试将音乐库调用替换为可控的保存函数。在 Android 10 和 Android 16 上核对播放器可见性、标签、封面、重名处理和低空间重试。中断后确认已保存的歌曲仍在，重启不会自动重复导出。测试宿主不能验证系统文件选择器和 MediaStore 的真实行为。

### 样本核对

选取有权处理的 NCM 与对应的参考 FLAC，用批量导出保存到新文件名。对参考和导出文件分别运行以下命令，比较歌名、歌手、专辑，以及压缩音频和 JPEG 封面的 SHA-256。样本应带有内嵌 JPEG 封面。

```sh
file='/path/to/track.flac'
ffprobe -v error -show_entries format_tags -of json "$file"
ffmpeg -v error -i "$file" -map 0:a:0 -c:a copy -f hash -hash sha256 -
ffmpeg -v error -i "$file" -map 0:v:0 -c:v copy -f hash -hash sha256 -
```

## 属性测试与基准

属性测试覆盖 NCM 段截断和不同切分点下的解密一致性。分块解密基准测量 64 KiB 音频块。

```sh
asuka test --fuzz --fuzztime 10s converter
asuka test --bench --json --run '64 KiB' converter
```

### Asuka 0.2.14 批量读入对照

在 Apple M5 Pro 的内置 SSD 上，用 6 个约 17.3 MiB 的合成 FLAC NCM 和 6 个约 11.4 MiB 的合成 MP3 NCM 做批量导出对照，每种格式使用同一源文件的副本。两组都由 0.2.14 编译，通过临时命令行入口调用 `exportNcmBatch`。每轮预热输入，写入新的目录，交替运行七轮，实际峰值并发均为 2。

C 侧的 Base64 编码只为末尾不足三个字节的分组判断填充，整批耗时中位数从 0.256 秒降到 0.248 秒，约减少 3%。计时结束后逐个校验压缩音频，所有输出的 SHA-256 都与对应参考音频一致。预热轮和最后一轮还核对了歌名、专辑，并确认重复 `artist` 末值为 `null` 时歌手标签被清空。

### Asuka 0.2.12 性能对照

以下微基准来自 Apple M5 Pro，使用 `asuka test --bench` 将测试编译为原生代码。耗时只涵盖内存中的解密或标签重写。

| 对照 | 单次耗时 |
| --- | --- |
| 64 KiB 解密，Asuka 0.2.11 → 0.2.12 | 约 0.42 ms → 0.24 ms |
| 重写含 4,096 条原有注释的 Vorbis Comment，逐条拼接 → `std/encoding.Writer` | 约 28–29 ms → 0.82–0.92 ms |

解密对照使用同一份基准和相同的音频解密逻辑。注释对照使用临时构造的输入，两组都在 0.2.12 上运行。另测了同一个解密缓冲区连续处理 16 个完整块的情况。使用 `[u8]` 时，每轮累计分配量从约 2.00 MiB 降至 1.13 MiB，耗时从约 2.14 ms 增至 2.30 ms。流式解密继续使用 `[int]` 缓冲区。

批量对照用同一份约 10 MiB 的合成 MP3 负载生成 6 个 NCM 文件，在同一台机器的本地 SSD 上预热输入缓存。分别用 0.2.11 编译升级前的代码，以及用 0.2.12 编译升级后的代码，通过临时命令行入口调用 `exportNcmBatch`。每组交替运行三轮，批量耗时中位数从 0.258 秒降至 0.093 秒。36 个导出文件的 SHA-256 均与原始 MP3 一致。

### 批量导出实测

以下结果来自 Apple M5 Pro、内置 SSD 和 Asuka 0.2.11。测试用同一份约 43 MiB、内含 FLAC 的 NCM 样本制作多个不同文件名的输入，通过临时命令行入口调用 `exportNcmBatch`，交替运行各版本并取三轮中位数。每轮写入一个新的本地目录。

| 对照 | 条件 | 批量耗时中位数 |
| --- | --- | --- |
| 解密缓冲区复用前 → 后 | 12 个热缓存样本，固定 2 并发 | 3.59 秒 → 2.92 秒，耗时减少约 19% |
| 固定并发与动态并发 | 32 个热缓存样本，均启用缓冲区复用 | 固定 2 并发 7.75 秒，动态 2–4 并发 4.91 秒，固定 4 并发 4.02 秒 |

临时微基准对照了每块重新分配的旧实现和预热后的复用缓冲区。单个完整 64 KiB 块从 17 次分配、累计约 1.06 MiB 降到 1 次分配、约 64 KiB。

32 文件批次的动态并发在三轮热缓存测试中都升至 4，耗时比固定 2 并发低约 37%。未主动预热输入的单轮对照为 5.20 秒和 7.86 秒，6 文件批次保持 2 并发。外置盘尚待验证。样本导出的歌曲标签、JPEG 封面和压缩音频均与参考 FLAC 核对一致。
