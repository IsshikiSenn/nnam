package folders

import android.content.Context
import android.database.Cursor
import android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import androidx.activity.result.contract.ActivityResultContracts
import dev.asuka.AsukaModules
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun makeDocuments(): Documents = FolderAccess(AsukaModules.context)

private class FolderAccess(private val app: Context) : Documents {
    private val resolver = app.contentResolver
    private val library = SyncMusic(resolver)

    override suspend fun choose(): Tree? {
        val uri = AsukaModules.launch(ActivityResultContracts.OpenDocumentTree(), null) ?: return null
        return withContext(Dispatchers.IO) {
            val root = DocumentsContract.buildDocumentUriUsingTree(uri, DocumentsContract.getTreeDocumentId(uri))
            val name = resolver.query(root, arrayOf(Document.COLUMN_DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            } ?: error("无法读取文件夹")
            Tree(uri.toString(), name)
        }
    }

    // Only make the read grant durable after the user accepts this tree.
    override suspend fun grant(uri: String) = withContext(Dispatchers.IO) {
        val tree = Uri.parse(uri)
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val cursor = resolver.query(children, arrayOf(Document.COLUMN_DOCUMENT_ID), null, null, null)
            ?: error("无法读取源文件夹")
        cursor.use {
            it.moveToFirst()
            check(!it.extras.getBoolean(DocumentsContract.EXTRA_LOADING))
            check(it.extras.getString(DocumentsContract.EXTRA_ERROR) == null)
        }
        resolver.takePersistableUriPermission(tree, FLAG_GRANT_READ_URI_PERMISSION)
    }

    override suspend fun releaseOthers(active: String) = withContext(Dispatchers.IO) {
        // Folder sync is the app's only persistent document-tree consumer.
        // This also finishes a source switch interrupted by process death.
        for (permission in resolver.persistedUriPermissions) {
            val uri = permission.uri
            if (uri.toString() != active && permission.isReadPermission && !permission.isWritePermission &&
                DocumentsContract.isTreeUri(uri)) {
                resolver.releasePersistableUriPermission(uri, FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }

    override suspend fun scan(root: String, recursive: Boolean) = withContext(Dispatchers.IO) {
        val tree = Uri.parse(root)
        val todo = ArrayDeque<Pair<String, String>>()
        val visited = mutableSetOf<String>()
        val results = mutableListOf<Source>()
        todo.add(DocumentsContract.getTreeDocumentId(tree) to "")
        while (todo.isNotEmpty()) {
            val (parent, prefix) = todo.removeFirst()
            if (!visited.add(parent)) continue
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parent)
            val fields = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME,
                Document.COLUMN_MIME_TYPE, Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED)
            val rows = resolver.query(children, fields, null, null, null) ?: error("无法列出文件夹")
            rows.use { cursor ->
                check(!cursor.extras.getBoolean(DocumentsContract.EXTRA_LOADING)) { "目录尚未就绪" }
                check(cursor.extras.getString(DocumentsContract.EXTRA_ERROR) == null) { "目录读取失败" }
                while (cursor.moveToNext()) {
                    val id = cursor.getString(0) ?: continue
                    val name = cursor.getString(1) ?: continue
                    // A relative name is only a label, never a local filesystem path.
                    if (name.contains('/') || name == "." || name == "..") continue
                    if (cursor.getString(2) == Document.MIME_TYPE_DIR) {
                        if (recursive) todo.add(id to "$prefix$name/")
                    } else if (name.endsWith(".ncm", ignoreCase = true)) {
                        val uri = DocumentsContract.buildDocumentUriUsingTree(tree, id)
                        results.add(Source(uri.toString(), prefix + name, cursor.number(3), cursor.number(4)))
                    }
                }
            }
        }
        results.sortedWith(compareBy({ it.relative }, { it.uri }))
    }

    private fun Cursor.number(index: Int) = if (isNull(index)) -1L else getLong(index)

    private fun unchanged(source: Source) {
        val fields = arrayOf(Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED, Document.COLUMN_FLAGS)
        resolver.query(Uri.parse(source.uri), fields, null, null, null)?.use { cursor ->
            check(cursor.moveToFirst() && cursor.number(0) == source.size &&
                cursor.number(1) == source.modified && cursor.getInt(2) and Document.FLAG_PARTIAL == 0) {
                "源文件正在变化"
            }
        } ?: error("无法读取源文件")
    }

    override suspend fun copy(source: Source, path: String) = withContext(Dispatchers.IO) {
        unchanged(source)
        val file = File(path)
        val input = resolver.openInputStream(Uri.parse(source.uri)) ?: error("无法读取源文件")
        val digest = input.use { stream -> file.outputStream().use { stream.copyAndHash(it) } }
        check(source.size < 0 || source.size == file.length()) { "源文件正在变化" }
        unchanged(source)
        digest
    }

    override suspend fun reserve(name: String, mime: String, path: String) =
        withContext(Dispatchers.IO) { library.reserve(name, mime, File(path)) }

    override suspend fun publish(item: Media, path: String) =
        withContext(Dispatchers.IO) { library.publish(item, File(path)) }

    override suspend fun eligible(old: Media, replacement: Media) =
        withContext(Dispatchers.IO) { library.eligible(old, replacement) }

    override suspend fun remove(old: Media, replacement: Media) =
        withContext(Dispatchers.IO) { library.remove(old, replacement) }

    override suspend fun recover(item: Media) =
        withContext(Dispatchers.IO) { library.recover(item) }
}
