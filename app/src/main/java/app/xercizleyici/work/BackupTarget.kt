package app.xercizleyici.work

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.io.IOException
import java.io.OutputStream

/** Where weekly backups go: a folder holding `xerc-izleyici-YYYY-MM-DD.json` files. */
interface BackupTarget {
    /** Names of the backup files currently in the folder. */
    fun list(): List<String>

    /** Writes [name] (replacing a file of the same name). @throws IOException when the folder is unusable. */
    fun write(name: String, writer: (OutputStream) -> Unit)

    fun delete(name: String)
}

/** Plain directory; used by tests. */
class FileBackupTarget(private val dir: File) : BackupTarget {
    override fun list(): List<String> = dir.list()?.toList().orEmpty()

    override fun write(name: String, writer: (OutputStream) -> Unit) {
        if (!dir.isDirectory) throw IOException("Backup folder missing")
        File(dir, name).outputStream().use(writer)
    }

    override fun delete(name: String) {
        File(dir, name).delete()
    }
}

/** A folder picked with `OpenDocumentTree` (persisted tree permission). */
class DocumentTreeBackupTarget(private val context: Context, treeUri: Uri) : BackupTarget {
    private val tree: DocumentFile? = DocumentFile.fromTreeUri(context, treeUri)

    private fun folder(): DocumentFile {
        val t = tree
        if (t == null || !t.exists() || !t.isDirectory || !t.canWrite()) throw IOException("Backup folder unavailable")
        return t
    }

    override fun list(): List<String> = folder().listFiles().mapNotNull { it.name }

    override fun write(name: String, writer: (OutputStream) -> Unit) {
        val dir = folder()
        dir.findFile(name)?.delete()
        val file = dir.createFile("application/json", name) ?: throw IOException("Cannot create $name")
        val out = context.contentResolver.openOutputStream(file.uri) ?: throw IOException("Cannot open $name")
        try {
            out.use(writer)
        } catch (e: Exception) {
            file.delete()
            throw e
        }
    }

    override fun delete(name: String) {
        folder().findFile(name)?.delete()
    }
}
