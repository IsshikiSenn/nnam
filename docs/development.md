# 开发指南

环境要求见[快速开始](../README.zh.md#快速开始)。仓库脚本使用系统 Shell、Git 和 Asuka。编辑 `.asuka` 文件前运行 `asuka guide`，遇到诊断时用 `asuka explain <code>` 查询。

## 自动检查与 Git hooks

在项目根目录运行 [`scripts/check`](../scripts/check)。日常检查复用应用和转换包的测试缓存，`--full` 会给每个测试命令加上 `--no-cache`。

| 命令 | 范围 |
| --- | --- |
| `./scripts/check` | 全目标类型检查，运行默认 iOS、Android 和 macOS 的应用与转换包测试，以及仓库工具测试 |
| `./scripts/check android` | Kotlin 生成文件核对、Android 类型检查和两个包的测试 |
| `./scripts/check mac` | macOS 类型检查和两个包的测试 |
| `./scripts/check --full` | 完整回归。也可以组合成 `./scripts/check android --full` |

每次检查还会验证项目内的 Asuka 格式、Markdown 本地文件和标题链接，包括尚未提交的新文件，跳过 Git 忽略的临时材料。格式有差异时用 `asuka fmt -w <文件>` 修复。汇总按目标分别计数，同一个跨平台用例在不同目标各计一次。失败时可复制输出中的命令单独复现。原生界面测试和 APK 构建单独执行。

首次克隆后，先用 `git config --get core.hooksPath` 查看已有配置。没有自定义 hooks 时，可为当前仓库启用两个检查。

```sh
git config --local core.hooksPath .githooks
```

- [pre-commit](../.githooks/pre-commit) 读取暂存区的 Asuka 文件。它不会改写工作区或重新暂存文件。部分暂存时，格式化后请重新确认所选改动。
- [commit-msg](../.githooks/commit-msg) 检查[标题、范围和正文前的空行](commits.md)。类型是否符合改动、是否需要标注破坏性变更由审查确认。
- 如需恢复 Git 默认设置，执行 `git config --local --unset core.hooksPath`。若原来用过其他 hooks，请恢复原配置。

Shell 入口确定检查范围，独立的 [Asuka 工具包](../scripts/tools) 解析测试结果、Markdown 链接和 Android 清单。可单独运行 `./scripts/check-links` 检查文档，或运行 `asuka test -t mac --no-cache scripts/tools` 验证工具。工具测试会在临时 Git 仓库里检查 hooks，使用样例验证 APK 规则。由于 Shell 文件不参与 Asuka 测试缓存判断，工具测试始终禁用缓存。

[GitHub Actions](../.github/workflows/check.yml) 在推送和 Pull Request 时使用 macOS 运行 `./scripts/check --full`。全目标和 Android 检查都会先执行 [`scripts/check-folders`](../scripts/check-folders)。它先检查平台声明是否过期，再在空目录生成 Kotlin 文件并逐字节比较，能发现保留原文件头的手改。检查不会改写工作区，不需要设备、Android SDK 或发布签名。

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

Android 文件夹同步的回归入口是 [`sync_android_test.asuka`](../sync_android_test.asuka)。用 `asuka test -t android --run 'Folder sync'` 检查设置、跨来源去重、发布中断、坏文件、完整检查、暂停和旧版清理。测试替换系统存储边界，使用本机 SQLite 和转换 worker。修改 [平台声明](../folders/folders.asuka) 后运行 `asuka platform generate folders` 并提交生成的 Kotlin 文件。用 `./scripts/check-folders` 单独核对生成结果。

在 macOS 上单独验证流式和批量导出时，可以按测试名称筛选。

```sh
asuka test -t mac --json --no-cache --run 'NCM worker' converter
asuka test -t mac --json --no-cache --run 'Batch export' converter
asuka test -t mac --json --no-cache --run 'Batch progress'
asuka test -t mac --json --no-cache --run 'Batch export UI'
asuka test -t mac --json --no-cache --run 'Single export offers recovery'
```

用 `asuka test -t mac --run 'Desktop batch pages'` 检查桌面批量结果的第 31 条和第 61 条、筛选切换时的显示数量、重复路径、标签警告和未展开条目的重试。用 `asuka test -t mac --run 'Batch export UI'` 核对小批次不显示筛选和展开按钮，以及重试后的文件与汇总。

在 macOS 运行 `asuka test --gui -t mac` 会启动原生应用，执行 [`flows/import.flow`](../flows/import.flow)，确认初始导入说明可见且文件选择和批量导出按钮可用。

修改界面时，可用 `asuka dev -t mac` 检查工作区。将窗口缩到 320 点宽，分别查看导入、曲目和批量结果，确认底部按钮换行后仍可操作，长文件名和反馈可滚动查看。用 Tab 检查底部按钮的焦点轮廓，用空格、回车和文件菜单验证操作，拖入 NCM 文件确认导入区高亮和提示。在系统浅色、深色和减少动态效果设置下分别检查工作区。

## Android 音乐库

| 目的 | 命令 |
| --- | --- |
| 测试宿主中的 Android 回归 | `./scripts/check android --full` |
| 临时签名构建和清单检查 | [`./scripts/verify-android`](../scripts/verify-android) |
| 隔离模拟器验收 | [`./scripts/android-qa all`](../scripts/android-qa)，详见[模拟器验收](#模拟器验收) |
| 真机调试 | `./scripts/android dev`，可加 `-d <设备序列号>` |
| 使用本地发布签名构建 APK | `./scripts/android build --apk` |

`scripts/verify-android` 通过 `asuka doctor -t android --json` 定位 SDK、NDK 和 JDK。它在临时目录复制构建输入（包括 folders 平台包），创建一次性签名，调用相同的 [Android 构建入口](../scripts/android)，再通过 SDK Build-Tools 的 `apksigner` 和 `aapt2` 核验签名与清单。最低 API 必须为 29，目标 API 为 36。旧存储权限只能覆盖 API 28 及以下，支持范围内不应申请全盘存储或读取其他应用音频的权限。成功和失败退出都会清理临时目录。脚本不安装应用，不更改项目签名配置或现有 `dist/`。首次构建可能下载工具链依赖。

使用项目的 Android 入口可将最低 API 限定为 29，直接执行 `asuka dev -t android` 会绕过该设置。更新平台依赖后先退出原开发会话再启动。升级 Asuka 时请重新核对 Android 宿主的 Gradle 属性和目标 API。不要提交签名文件或口令。

### Asuka 平台差异

- 默认 `asuka test` 以 iOS 为目标。带 `_android_test.asuka` 和 `_desktop_test.asuka` 后缀的用例需要对应目标。Asuka 按包运行测试。
- 0.3.5 仍会检查 `@target` 分支内引用的名字。在平台专用文件里提供同名入口，例如 [Android](../music_android.asuka) 和[桌面](../music_desktop.asuka) 的 `exportBindings()`。
- worker 方法内部不能等待异步平台调用。让 worker 完成本地写入，由外层异步函数等待系统保存，见 [`exportMusic`](../converter/music_export.asuka)。
- Android 文件选择器返回缓存副本，系统「打开方式」可能指向原件。只清理能确认属于本次选择的副本。
- Android 不支持 `dialog.save` 和 `dialog.chooseFolder`。`dialog.fake()` 可以模拟两者成功，因此测试还需断言没有请求这些对话框。

### 模拟器验收

启动并解锁 Android Studio 手机模拟器，使用主用户、系统文件选择器和中文或英文界面。运行期间请保持模拟器空闲，尤其是录屏时。脚本会临时修改整个模拟器的显示尺寸、深色模式和动画倍率。只连接一台在线模拟器时可省略设备参数，多台时在子命令后加 `-d emulator-5554`。USB 真机不会被选中。

| 命令 | 验收内容 |
| --- | --- |
| `./scripts/android-qa all` | 一次构建跑完同步、布局、动效和清理验证 |
| `./scripts/android-qa sync` | 目录授权、取消与启用、重复与坏文件、冷启动、递归开关、完整检查、回前台更新、旧版误删保护与确认删除 |
| `./scripts/android-qa layout` | 浅色、深色、设置、320 dp 窄屏、横屏和滚动后截图 |
| `./scripts/android-qa motion` | 用 1 倍和关闭动画两种设置录制设置、详情和清理弹框，比较工作区绘制帧数 |
| `./scripts/android-qa clean` | 设备断连或进程意外退出后，在原模拟器重试恢复和清理 |

[模拟器脚本](../scripts/lib/qa-device.sh) 从选定的模拟器读取 `ro.product.cpu.abilist`，按设备顺序取 Asuka 支持的第一个 ABI（`arm64-v8a`、`armeabi-v7a` 或 `x86_64`），用 `--apk --abi` 只构建该架构。读取失败、列表为空或没有匹配项时回退到全架构。`./scripts/verify-android` 和 `./scripts/android build --apk` 仍默认构建全部架构。

每轮复用 [临时 APK 构建步骤](../scripts/lib/android.sh)，只在副本中设置随机包名、加入 [验收驱动](../scripts/qa/WorkspaceQA.kt)。脚本从应用测试读取合成单帧样本，在 `Download/nnam-qa-<编号>` 创建来源，检查 `Music/nnam/` 中带本轮编号的输出。布局和动效也会先建立这份同步记录。驱动按前台包名、窗口和控件执行操作，只有授权步骤允许系统文件选择器接收操作。正式应用不包含验收驱动。

产物保存在 `.scratch/android-qa/<编号>/`。帧数比较能发现整段动画消失，文字重叠、裁切和过渡节奏仍需按[工作区验收](#android-工作区验收)查看截图和录屏。

正常退出、失败或收到中断信号时，脚本恢复显示设置，核对系统读数和应用实际读取的动画、深色状态，再卸载测试包并清理样本。恢复未完成时会保留 `.scratch/android-qa/<设备序列号>/`，请保留该目录，重新连接原模拟器后运行 `clean`。该命令不删除本地截图和录屏。

### 设备验收

自动化测试将音乐库调用替换为可控的保存函数。在 Android 10 和 Android 16 上核对播放器可见性、标签、封面、重名处理和低空间重试。中断后确认已保存的歌曲仍在，重启不会自动重复导出。测试宿主不能验证系统文件选择器和 MediaStore 的真实行为。

### Android 工作区验收

在浅色和深色下分别查看首页、同步设置、详情、单曲预览和批量结果。以 320 dp 宽度和横屏核对长文件名换行、按钮可达性和滚动。检查批量导出的叠层图标、路径旁的文件夹图标、同步设置和删除按钮图标是否可见、对齐，确认顶部波形和唱片插图保持原样。用 Tab 检查焦点，用空格切换自动同步。开启减少动态效果后不应有按压缩放。打开同步详情后，返回键应先收起详情。离开曲目页时，检查系统打开的源文件仍在。

用 `asuka test -t android --run 'Android phone preview'` 检查选择器副本回收与系统原件保留。用 `asuka test -t android --run 'Folder sync asks'` 验证快速切换详情、设置和返回时不会重复扫描。清理旧版时还要在设备上分别检查取消和确认的结果。

用 `asuka test -t android --run 'Android batch pages'` 检查第 31 条和第 61 条结果、重复路径、失败筛选和整批重试范围。用 `asuka test -t android --run 'Folder sync looks'` 检查多个旧版共用一次新版查询，以及受保护、已清理和待发布版本的处理。

在系统动画倍率为 1 倍时，来回切换首页、同步设置和详情，检查顶部标识和保存路径保持稳定。在过渡结束前返回，确认旧内容消失且按钮仍然可用。检查单曲预览、批量进度和结果的切换，进度数字变化时整页不应再次入场。打开并取消清理确认框，确认遮罩随弹框一起消失。开启系统「移除动画」后重复操作，页面和弹框应直接显示最终状态。

### 文件夹同步验收

1. 用隔离测试目录准备一份有权使用的 NCM、一份改名副本、一份同名不同内容的 NCM 和一个损坏文件，放在不同子目录。选择目录后先取消，再启用。核对音乐库直属目录里只有两个新增结果和一个失败提示。
2. 强制结束并重启应用，确认授权仍有效、已导出项不增加。关闭包含子文件夹后检查本层，重新开启后执行完整检查。切到后台，用新内容替换其中一份无副本的文件，返回前台核对新旧版并存。
3. 只在隔离样本上测试清理。改动旧音频后确认删除应被阻止。确认删除一份仍未修改的旧版后，检查新版、源文件和已有手动导出都在。
4. 检查撤销授权、低空间、中断后恢复及音乐播放器可见性。清理本次验证创建的临时文件。模拟器不能覆盖所有文档提供方和厂商播放器。

## 样本核对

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
