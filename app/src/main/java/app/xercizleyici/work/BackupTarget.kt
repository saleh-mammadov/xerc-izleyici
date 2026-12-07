package app.xercizleyici.work

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Suffix of the file a backup is written to before it replaces the real one. */
private const val TMP_SUFFIX = ".tmp"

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
        // Write aside, then replace: a failed write keeps the old same-day file.
        val tmp = File(dir, "$name$TMP_SUFFIX")
        try {
            tmp.outputStream().use(writer)
            Files.move(tmp.toPath(), File(dir, name).toPath(), StandardCopyOption.REPLACE_EXISTING)
        } catch (e: Exception) {
            tmp.delete()
            throw e
        }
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
        // Write aside, then replace: a failed write keeps the old same-day file.
        val tmpName = "$name$TMP_SUFFIX"
        dir.findFile(tmpName)?.delete()
        val file = dir.createFile("application/octet-stream", tmpName) ?: throw IOException("Cannot create $name")
        try {
            val out = context.contentResolver.openOutputStream(file.uri) ?: throw IOException("Cannot open $name")
            out.use(writer)
            dir.findFile(name)?.delete()
            if (!file.renameTo(name)) throw IOException("Cannot rename to $name")
        } catch (e: Exception) {
            file.delete()
            throw e
        }
    }

    override fun delete(name: String) {
        folder().findFile(name)?.delete()
    }
}
