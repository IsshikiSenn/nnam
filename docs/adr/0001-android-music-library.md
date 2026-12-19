# Android 直接保存到系统音乐库

首版面向 Android 10 及以上，单曲和批量导出统一使用 Asuka 的 `platform/library` 向 `Music/nnam/` 新增歌曲。Asuka 的[保存和目录选择对话框](https://asuka.egoist.dev/zh/docs/desktop)在手机上不可用，使用[音乐库](https://asuka.egoist.dev/zh/docs/device)能让播放器发现歌曲，也能让每次重试沿用同一位置。

## 取舍

接入 Android [存储访问框架](https://developer.android.com/training/data-storage/shared/documents-files?hl=zh-cn)可以让用户逐次指定文件或目录，同时需要维护原生选择器、目录授权和重试时的授权状态。首版选择固定位置，接受用户暂时不能自选目录和应用无法从保存结果得知最终文件名的限制。相同歌曲再次导出时保留两份，由系统处理重名。

## 影响

转换器仍要使用本地文件进行临时写入和重命名。系统保存成功后才能提交导出结果，批量进度也必须等待这一步。结果需要区分本地路径和音乐库返回的 URI。具体流程见[导入与导出](../architecture.md#导入与导出)。
