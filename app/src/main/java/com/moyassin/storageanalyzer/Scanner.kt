package com.moyassin.storageanalyzer

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.util.ArrayDeque
import java.util.Locale

data class StorageFile(val uri: Uri, val name: String, val path: String, val bytes: Long, val mime: String, val modified: Long) {
    val kind: String get() = category(mime, name)
}
data class ScanResult(val files: List<StorageFile>, val duplicates: List<List<StorageFile>>, val skipped: Int)
fun category(mime: String, name: String): String {
    val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
    return when {
        mime.startsWith("image/") || ext in setOf("jpg","jpeg","png","webp","gif","heic") -> "Images"
        mime.startsWith("video/") || ext in setOf("mp4","mkv","mov","avi","webm") -> "Videos"
        mime.startsWith("audio/") || ext in setOf("mp3","wav","m4a","ogg","flac") -> "Audio"
        ext == "apk" -> "APK"
        ext in setOf("zip","rar","7z","gz","tar") -> "Archives"
        ext in setOf("pdf","doc","docx","txt","xlsx","pptx","csv") -> "Documents"
        else -> "Other"
    }
}
fun formatBytes(n: Long): String {
    val units = listOf("B","KB","MB","GB","TB")
    var x = n.coerceAtLeast(0).toDouble()
    var i = 0
    while (x >= 1024 && i < units.lastIndex) { x /= 1024; i++ }
    return if (i == 0) "${x.toLong()} B" else String.format(Locale.ROOT, "%.1f %s", x, units[i])
}
class Scanner(private val context: Context) {
    suspend fun scan(root: Uri, progress: suspend (Int, String) -> Unit): ScanResult = scan(listOf(root),progress)
    suspend fun scan(roots: List<Uri>, progress: suspend (Int, String) -> Unit): ScanResult = withContext(Dispatchers.IO) {
        val stack = ArrayDeque<Pair<DocumentFile,String>>()
        var inaccessible=0
        for(root in roots){val doc=runCatching{DocumentFile.fromTreeUri(context,root)?.takeIf{it.isDirectory&&it.canRead()}}.getOrNull();if(doc==null)inaccessible++ else stack.add(doc to (doc.name?:"Folder"))}
        require(stack.isNotEmpty()){"No readable folders"}
        val visited = HashSet<String>()
        val files = mutableListOf<StorageFile>()
        var skipped = inaccessible
        while (stack.isNotEmpty()) {
            ensureActive()
            val (doc, path) = stack.removeLast()
            val identity=runCatching{doc.uri.authority+":"+android.provider.DocumentsContract.getDocumentId(doc.uri)}.getOrDefault(doc.uri.toString())
            if (!visited.add(identity)) continue
            try {
                if (doc.isDirectory) {
                    doc.listFiles().forEach { stack.add(it to (path + "/" + (it.name ?: "File"))) }
                } else if (doc.isFile && doc.canRead()) {
                    files.add(StorageFile(doc.uri, doc.name ?: "File", path, doc.length(), doc.type ?: "", doc.lastModified()))
                    if (files.size % 25 == 0) progress(files.size,"Scanning")
                } else skipped++
            } catch (e: SecurityException) { skipped++ }
        }
        val duplicates = mutableListOf<List<StorageFile>>()
        val candidates = files.filter { it.bytes > 0 }.groupBy { it.bytes }.values.filter { it.size > 1 }
        var checked = 0
        val candidateCount=candidates.sumOf{it.size}
        for (group in candidates) {
            val hashes = mutableMapOf<String, MutableList<StorageFile>>()
            for (file in group) {
                ensureActive()
                try {
                    val digest = MessageDigest.getInstance("SHA-256")
                    val input = context.contentResolver.openInputStream(file.uri) ?: error("Cannot read")
                    input.use { stream ->
                        val buffer = ByteArray(65536)
                        var read = 0
                        while (stream.read(buffer).also { read = it } != -1) {
                            ensureActive()
                            digest.update(buffer,0,read)
                        }
                    }
                    val key = digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
                    hashes.getOrPut(key) { mutableListOf() }.add(file)
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: Exception) { skipped++ }
                progress(++checked, "Checking duplicates $checked/$candidateCount")
            }
            duplicates += hashes.values.filter { it.size > 1 }
        }
        ScanResult(files.sortedByDescending { it.bytes }, duplicates, skipped)
    }
}
