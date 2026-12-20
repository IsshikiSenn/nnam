// Compiled into the disposable emulator APK only. No screen coordinates or global Back.
package folders

import android.animation.ValueAnimator
import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.provider.DocumentsContract
import android.view.Window
import android.view.accessibility.AccessibilityNodeInfo as Node
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

// Stop the workspace without bringing another installed application to the front.
class Cover : Activity()

class WorkspaceQA : Instrumentation() {
    private lateinit var step: String
    private val app get() = targetContext.packageName
    private val token get() = app.substringAfterLast(".q")
    private val folder get() = "nnam-qa-$token"
    private val picker by lazy {
        val component = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).resolveActivity(targetContext.packageManager)
        val name = component?.packageName
        check(name == "com.google.android.documentsui" || name == "com.android.documentsui") {
            "Expected system DocumentsUI, got $name"
        }
        name!!
    }

    override fun onCreate(arguments: Bundle) {
        super.onCreate(arguments)
        step = arguments.getString("step") ?: ""
        start()
    }

    override fun onStart() {
        val result = Bundle()
        try {
            check(app.matches(Regex("com[.]isshikisenn[.]nnam[.]qa[.]q[a-f0-9]{12}")))
            // Only set the initial location. The system picker issues the real grant.
            addMonitor(object : ActivityMonitor() {
                override fun onStartActivity(intent: Intent): ActivityResult? {
                    if (intent.action == Intent.ACTION_OPEN_DOCUMENT_TREE) {
                        intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI,
                            DocumentsContract.buildDocumentUri("com.android.externalstorage.documents",
                                "primary:Download/$folder"))
                    }
                    return null
                }
            })
            val launch = checkNotNull(targetContext.packageManager.getLaunchIntentForPackage(app))
            val activity = startActivitySync(launch)
            waitForIdleSync()
            val config = activity.resources.configuration
            val night = config.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
            val scale = if (Build.VERSION.SDK_INT >= 33) ValueAnimator.getDurationScale().toString()
                else if (ValueAnimator.areAnimatorsEnabled()) "on" else "off"
            result.putString("device", "$scale $night")
            when (step) {
                "probe" -> Unit
                "enroll" -> enroll()
                "restart" -> {
                    counts(0, 0, 3)
                    for (skipped in listOf(2, 3)) {
                        click("设置")
                        click("包含子文件夹")
                        click("完整检查")
                        click("完成")
                        counts(0, 0, skipped)
                    }
                }
                "upgrade" -> upgrade()
                "cleanup" -> cleanup()
                "protected" -> {
                    dialog()
                    click("确认删除")
                    expect("部分旧版未能核实或删除，请重新同步后检查。")
                }
                "light", "dark", "narrow", "landscape" -> {
                    check(night == (step == "dark"))
                    expect("NCM 音乐导出")
                    if (step == "narrow") check(config.screenWidthDp in 318..322)
                    if (step == "landscape") check(config.orientation == Configuration.ORIENTATION_LANDSCAPE)
                    screenshot(step)
                    if (step == "landscape") {
                        val scroll = find("workspace scroll") { it.isScrollable }
                        action(scroll, app, Node.ACTION_SCROLL_FORWARD)
                        expect("文件夹同步")
                        screenshot("landscape-sync")
                    }
                    if (step == "light") {
                        click("设置")
                        expect("同步设置")
                        screenshot("settings")
                    }
                }
                "motion", "reduced" -> result.putInt("frames", motion(activity))
                else -> error("Unknown QA step $step")
            }
            result.putString("passed", step)
            finish(Activity.RESULT_OK, result)
        } catch (e: Throwable) {
            result.putString("failure", "$step: $e")
            finish(Activity.RESULT_CANCELED, result)
        }
    }

    private fun nodes(root: Node): Sequence<Node> = sequence {
        yield(root)
        for (i in 0 until root.childCount) root.getChild(i)?.let { yieldAll(nodes(it)) }
    }

    // Re-read the focused window and act only on a node belonging to it.
    private fun find(label: String, owner: String = app, match: (Node) -> Boolean): Node {
        val deadline = SystemClock.uptimeMillis() + 8000
        var last = ""
        do {
            val root = uiAutomation.rootInActiveWindow
            last = root?.packageName.toString()
            if (last == owner) {
                nodes(root).firstOrNull { it.packageName == owner && it.isVisibleToUser && match(it) }
                    ?.let { return it }
            }
            SystemClock.sleep(80)
        } while (SystemClock.uptimeMillis() < deadline)
        error("Missing '$label' in $owner (focused $last)")
    }

    private fun expect(text: String, owner: String = app) =
        find(text, owner) { it.text?.toString() == text || it.contentDescription?.toString() == text }

    private fun active(node: Node, owner: String): Boolean {
        val root = uiAutomation.rootInActiveWindow ?: return false
        return root.packageName == owner && root.windowId == node.windowId &&
            node.packageName == owner && node.refresh() && node.isEnabled && node.isVisibleToUser
    }

    private fun action(node: Node, owner: String, action: Int) {
        check(active(node, owner)) { "Inactive control in $owner" }
        check(node.performAction(action)) { "Action rejected by $owner" }
        SystemClock.sleep(320)
    }

    private fun press(node: Node, owner: String = app) {
        action(generateSequence(node) { it.parent }.first { it.isClickable }, owner, Node.ACTION_CLICK)
    }

    private fun click(text: String) = press(expect(text))

    private fun enroll() {
        repeat(2) { attempt ->
            val choose = expect("选择源文件夹…")
            press(choose)
            expect(folder, picker)
            check(!active(choose, app)) { "Background workspace accepted input" }
            press(find("use folder", picker) {
                it.viewIdResourceName?.endsWith(":id/action_menu_select") == true ||
                    it.text?.toString()?.lowercase() in listOf("use this folder", "使用此文件夹")
            }, picker)
            val allow = find("allow", picker) {
                it.text?.toString()?.lowercase() in listOf("allow", "允许")
            }
            find("permission for $folder", picker) { it.text?.contains(folder) == true }
            press(allow, picker)
            expect(folder)
            click(if (attempt == 0) "取消" else "启用并立即同步")
        }
        counts(2, 0, 1)
    }

    private fun upgrade() {
        counts(0, 0, 3)
        val cover = startActivitySync(Intent(targetContext, Cover::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        SystemClock.sleep(500)
        check(cover.hasWindowFocus())
        val dir = "/sdcard/Download/$folder"
        val command = "mv $dir/next.bin $dir/qa$token-a.ncm"
        ParcelFileDescriptor.AutoCloseInputStream(uiAutomation.executeShellCommand(command)).use {
            check(it.readBytes().isEmpty())
        }
        runOnMainSync { cover.finish() }
        counts(0, 1, 2)
    }

    private fun counts(saved: Int, updated: Int, skipped: Int) {
        expect("新增 $saved")
        expect("更新 $updated")
        expect("跳过 $skipped")
        expect("失败 1")
        expect(folder)
    }

    private fun dialog() {
        click("查看详情")
        expect("可清理的旧版")
        press(find("old version") { it.isCheckable && it.contentDescription?.contains("qa$token-a") == true })
        click("清理旧版")
        expect("永久删除 1 份旧音频？")
    }

    private fun cleanup() {
        dialog()
        click("确认删除")
        expect("已清理所选旧版。")
    }

    private fun screenshot(name: String) {
        SystemClock.sleep(400)
        check(uiAutomation.rootInActiveWindow?.packageName == app)
        val bitmap = checkNotNull(uiAutomation.takeScreenshot())
        check(uiAutomation.rootInActiveWindow?.packageName == app)
        File(targetContext.getExternalFilesDir(null), "$name.png").outputStream().use {
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
        bitmap.recycle()
    }

    private fun motion(activity: Activity): Int {
        check(ValueAnimator.areAnimatorsEnabled() == (step == "motion"))
        expect("设置")
        val frames = AtomicInteger()
        val listener = Window.OnFrameMetricsAvailableListener { _, _, _ -> frames.incrementAndGet() }
        activity.window.addOnFrameMetricsAvailableListener(listener, Handler(Looper.getMainLooper()))
        val dir = checkNotNull(targetContext.getExternalFilesDir(null))
        val recording = uiAutomation.executeShellCommand(
            "screenrecord --bit-rate 6000000 --time-limit 7 $dir/$step.mp4")
        ParcelFileDescriptor.AutoCloseInputStream(recording).use {
            SystemClock.sleep(650)
            click("设置")
            SystemClock.sleep(500)
            click("完成")
            SystemClock.sleep(500)
            dialog()
            SystemClock.sleep(600)
            click("取消")
            SystemClock.sleep(450)
            click("收起详情")
            expect("设置")
            check(it.readBytes().isEmpty()) { "screenrecord failed" }
        }
        check(uiAutomation.rootInActiveWindow?.packageName == app)
        activity.window.removeOnFrameMetricsAvailableListener(listener)
        return frames.get()
    }
}
