package folders

import android.content.ContentResolver
import android.content.ContentValues
import android.net.Uri
import android.provider.MediaStore
import android.provider.MediaStore.MediaColumns
import android.util.Base64
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest

internal fun InputStream.copyAndHash(output: OutputStream? = null): String {
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(65536)
    while (true) {
        val count = read(buffer)
        if (count < 0) break
        digest.update(buffer, 0, count)
        output?.write(buffer, 0, count)
    }
    return Base64.encodeToString(digest.digest(), Base64.NO_WRAP)
}

// Split reservation from publication so Asuka can durably record the URI
// *before* a completed item can become visible to a player.
internal class SyncMusic(private val resolver: ContentResolver) {
    private val collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    private val folder = "Music/nnam/"

    fun reserve(name: String, mime: String, file: File): Media {
        val digest = file.inputStream().use { it.copyAndHash() }
        val values = ContentValues().apply {
            put(MediaColumns.DISPLAY_NAME, name)
            put(MediaColumns.RELATIVE_PATH, folder)
            put(MediaColumns.MIME_TYPE, mime)
            put(MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection, values) ?: error("无法创建音乐库条目")
        return Media(uri.toString(), name, digest, file.length())
    }

    private data class Row(val name: String, val pending: Boolean, val size: Long)

    private fun row(uri: Uri): Row {
        check(uri.toString().startsWith("$collection/") && uri.lastPathSegment?.toLongOrNull() != null)
        val fields = arrayOf(MediaColumns.DISPLAY_NAME, MediaColumns.RELATIVE_PATH, MediaColumns.IS_PENDING, MediaColumns.SIZE)
        return resolver.query(uri, fields, null, null, null)?.use {
            check(it.moveToFirst() && it.getString(1).trimEnd('/') == folder.trimEnd('/'))
            Row(it.getString(0), it.getInt(2) != 0, it.getLong(3))
        } ?: error("无法核对音乐库条目")
    }

    fun publish(item: Media, file: File): Media {
        val uri = Uri.parse(item.uri)
        check(row(uri).pending)
        val output = resolver.openOutputStream(uri) ?: error("无法写入音乐库")
        output.use { out -> file.inputStream().use { it.copyTo(out, 65536) } }
        // Verify the closed destination, not a second read of the staged copy.
        val written = resolver.openInputStream(uri) ?: error("无法核对写入的音频")
        check(written.use { it.copyAndHash() } == item.digest)
        val values = ContentValues().apply { put(MediaColumns.IS_PENDING, 0) }
        check(resolver.update(uri, values, null, null) == 1)
        val saved = row(uri)
        check(!saved.pending)
        return item.copy(name = saved.name)
    }

    private fun verified(item: Media, current: Row): Media {
        val input = resolver.openInputStream(Uri.parse(item.uri)) ?: error("无法复查音频")
        check(input.use { !current.pending && it.copyAndHash() == item.digest })
        return item.copy(name = current.name)
    }

    private fun matches(item: Media): Boolean {
        val current = row(Uri.parse(item.uri))
        return !current.pending && current.name == item.name && current.size == item.size
    }

    // Cheap metadata check before offering a pair. Re-read both streams
    // after confirmation, immediately before deleting the original URI.
    fun eligible(old: Media, replacement: Media): Boolean =
        old.uri != replacement.uri && matches(old) && matches(replacement)

    fun remove(old: Media, replacement: Media) {
        val uri = Uri.parse(old.uri)
        check(old.uri != replacement.uri)
        check(verified(replacement, row(Uri.parse(replacement.uri))) == replacement)
        check(verified(old, row(uri)) == old)
        check(resolver.delete(uri,
            "is_pending = 0 AND _display_name = ? AND relative_path = ? AND _size = ?",
            arrayOf(old.name, folder, old.size.toString())) == 1)
    }

    fun recover(item: Media): Media? {
        val uri = Uri.parse(item.uri)
        val current = row(uri)
        if (!current.pending) return verified(item, current)
        check(resolver.delete(uri, "is_pending = 1", null) == 1)
        return null
    }
}
