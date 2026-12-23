# nnam

<img src="assets/nnam-logo.svg" alt="NNAM — not NCM anymore!" width="480">

English · [简体中文](README.zh.md)

nnam is a macOS and Android app for exporting NetEase Cloud Music NCM files, built with [Asuka](https://github.com/egoist/asuka). It decrypts `.ncm` files locally and exports their original FLAC or MP3 audio without re-encoding.

<img src="assets/screenshots/import.png" alt="Light-mode nnam import screen showing the NCM drop area, file picker button, and batch export button" width="600">

nnam is an independent third-party tool with no affiliation with NetEase Cloud Music. Please respect the copyright of music and cover art. Only process local files that you are legally permitted to decrypt and export, and follow applicable laws and terms of service. Copying, sharing, or distributing exported content requires authorization. You are responsible for confirming that you have the necessary permissions and for how you decrypt, export, and use the resulting files.

## Features

- Preview the track title, artist, album, and audio format. Export available tags and embedded JPEG or PNG cover art.
- Select files with the system picker or **Open With**. On macOS you can also drag files from Finder.
- On Android 10 and later, save tracks directly to `Music/nnam/` in the system music library.
- Track batch exports in real time, preserve existing files in the destination, and see which files succeeded, failed, or had tag warnings.

## Quick start

Running from source on macOS with Apple silicon requires Asuka 0.3.5 and the Xcode Command Line Tools. Install the command-line tools with `xcode-select --install`. Download or clone this repository, then run the following commands from its root.

```sh
curl -fsSL https://asuka.egoist.dev/install.sh | ASUKA_VERSION=0.3.5 sh
asuka dev
```

## Android 10 and later

Install Android Studio, the Android SDK and the NDK. After installing Asuka, enable USB debugging and connect the phone. From the project root, run the following commands. The second command also accepts `-d <serial>`.

```sh
asuka doctor -t android
./scripts/android dev
```

Choose a file or open it with nnam to preview a track. Tap **导出 MP3** or **导出 FLAC** to save it. Tap **返回导入** or use Android Back to close the preview. **批量导出…** starts immediately after selection. Both save to `Music/nnam/`. Android keeps existing files and handles duplicate names. The header shows the save location. The results list shows each source file and its outcome. Drag and drop is disabled on Android.

Batch results appear 30 at a time. Tap **显示更多** to see the next 30. For larger batches with both successes and failures, tap **仅看失败** to see failed files with their original numbers. **重试失败项** retries eligible files from the entire batch, including rows you haven't expanded.

Only files received from the picker count toward a batch. An invalid extension or a missing input requires a new selection. A track counts as successful once the music library accepts it. Allow room for temporary copies. Interrupted manual batches do not resume after restarting the app.

### Folder sync

Tap **选择源文件夹…** to grant read access to one source folder, then **启用并立即同步**. Subfolders are included by default. All songs go directly into `Music/nnam/`. The app scans when opened or brought to the foreground and stops starting new items in the background. You can disable automatic sync and use **立即同步** to run it manually.

Sync remembers successful NCM content across renames, copies and changes of source folder. A quick scan reuses fingerprints for unchanged file IDs, sizes and timestamps. Use **设置 → 完整检查** to detect replacements that preserve all three. Earlier manual exports may be duplicated on the first sync. Removing an output does not cause it to reappear. Clearing app data removes the history.

The home screen shows counts for new, updated, skipped and failed files. A replacement NCM gets a new export. In **查看详情**, you can retry failures or select old sync outputs and confirm **清理旧版**. Cleanup checks the audio before deletion and leaves source files and manual exports alone.

## macOS usage

- **Single file.** Click **选择 NCM 文件…** (Open NCM File, ⌘O). Review the track details, then click **导出 FLAC…** or **导出 MP3…** (Export FLAC or MP3, ⌘S) and choose where to save the file. You can reveal the exported file in Finder.

  <img src="assets/screenshots/track.png" alt="Example track details showing the title, artist, album, embedded cover status, and Export FLAC button" width="600">

- **Batch export.** Click **批量导出…** (Batch Export, ⌘B) or drag in multiple `.ncm` files, then choose a destination folder. The progress panel shows the processed, successful, and failed counts, along with the files currently being processed. Failed files count toward the processed total, and exports with tag warnings count as successful. Results appear in selection order. If a filename is already taken, nnam tries suffixes such as ` (2)` and ` (3)`.
- **Review and retry.** Results appear 30 at a time. Click **显示更多** (Show More) to expand the list. For batches over 30 with both successes and failures, switch between **仅看失败** (Failures Only) and **查看全部** (Show All). Each switch resets the list to its first 30 entries. **重试失败项** (Retry Failed Items) retries eligible files in the original folder, including those you haven't expanded. Progress counts only the current retry, then the original results and totals update without re-exporting successful files.

  <img src="assets/screenshots/batch.png" alt="Dark-mode batch results showing a successful export, an export with a missing metadata warning, and a failed file" width="600">

nnam supports FLAC and CBR or VBR MP3 with standard MPEG bitrates inside NCM files. It reports an error if it cannot identify the format or confirm the audio boundaries. If track metadata is missing or unreadable, nnam can still export valid audio and any available cover art. See [format validation and tag writing](docs/architecture.md#格式校验与标签写入) (Chinese).

## Development and build

The checks use Asuka, Git and the shell tools included with macOS. See the [developer guide](docs/development.md#自动检查与-git-hooks) for setting up Git hooks and running individual targets. The Android verification command needs the Android SDK, NDK and JDK. It builds a disposable APK without a phone or release credentials.

```sh
./scripts/check --full
./scripts/verify-android
asuka test --gui -t mac
asuka build -t mac
```

macOS builds for Apple silicon produce an app, ZIP, and DMG in `dist/darwin-arm64/`. See the [developer documentation](docs/README.md) (Chinese) for module responsibilities, regression tests, and benchmarks.

## Contributing

Issues and pull requests are welcome. Bug reports should include your OS and Asuka versions, steps to reproduce, and the full error message. Please only attach audio or cover art that you have permission to distribute. Before opening a pull request, run the relevant [regression tests](docs/development.md#回归测试) (Chinese).

## Acknowledgments

nnam’s native macOS interface, system file dialogs, and Finder drag and drop are built with [Asuka by egoist](https://github.com/egoist/asuka).

The import screen and bottom action bar adapt the color palette and button styles from [Sunbeam, AstraFoundry’s design system](https://github.com/AstraFoundry/design).

## License

This project is licensed under the [MIT License](LICENSE).
