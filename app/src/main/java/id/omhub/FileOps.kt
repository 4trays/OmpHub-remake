package id.omphub

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.OpenableColumns
import java.io.IOException
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

fun Context.asActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

object FileOps {
    private val DOUBLE_EXT = listOf(".tar.gz", ".tar.xz", ".tar.bz2")

    fun uniqueTarget(dir: File, name: String): File {
        var t = File(dir, name)
        if (!t.exists()) return t
        val dbl = DOUBLE_EXT.firstOrNull { name.endsWith(it, ignoreCase = true) }
        val dot = name.lastIndexOf('.')
        val base: String
        val ext: String
        when {
            dbl != null -> { base = name.dropLast(dbl.length); ext = name.takeLast(dbl.length) }
            dot > 0 -> { base = name.substring(0, dot); ext = name.substring(dot) }
            else -> { base = name; ext = "" }
        }
        var i = 1
        while (true) {
            t = File(dir, "$base ($i)$ext")
            if (!t.exists()) return t
            i++
        }
    }

    fun isInside(child: File, parent: File): Boolean {
        val c = child.canonicalFile.path
        val p = parent.canonicalFile.path
        return c == p || c.startsWith(p + File.separator)
    }

    fun copyInto(src: File, dir: File): File {
        val target = uniqueTarget(dir, src.name)
        if (src.isDirectory) {
            check(!isInside(dir, src)) { "Folder tidak bisa disalin ke dalam dirinya sendiri" }
            src.copyRecursively(target, overwrite = false)
        } else {
            src.copyTo(target, overwrite = false)
        }
        return target
    }

    fun moveInto(src: File, dir: File): File {
        if (src.parentFile?.canonicalPath == dir.canonicalPath) return src // tujuan sama, tidak ada yang berubah
        check(!(src.isDirectory && isInside(dir, src))) { "Folder tidak bisa dipindah ke dalam dirinya sendiri" }
        val target = uniqueTarget(dir, src.name)
        if (!src.renameTo(target)) {
            if (src.isDirectory) src.copyRecursively(target, overwrite = false) else src.copyTo(target, overwrite = false)
            deleteTree(src)
        }
        return target
    }

    fun zip(items: List<File>, dest: File) {
        val destPath = dest.canonicalPath
        ZipOutputStream(BufferedOutputStream(FileOutputStream(dest))).use { z ->
            fun add(f: File, prefix: String) {
                if (f.canonicalPath == destPath) return
                val name = prefix + f.name
                if (f.isDirectory) {
                    z.putNextEntry(ZipEntry("$name/").apply { time = f.lastModified() })
                    z.closeEntry()
                    f.listFiles()?.sortedBy { it.name }?.forEach { add(it, "$name/") }
                } else {
                    z.putNextEntry(ZipEntry(name).apply { time = f.lastModified() })
                    f.inputStream().use { it.copyTo(z) }
                    z.closeEntry()
                }
            }
            items.forEach { add(it, "") }
        }
    }

    fun uriName(ctx: Context, uri: Uri): String {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0)?.let { return it }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "file"
    }

    fun isDirectoryUri(ctx: Context, uri: Uri): Boolean =
        runCatching { ctx.contentResolver.getType(uri) == Document.MIME_TYPE_DIR }.getOrDefault(false)

    private fun safeName(n: String?): String? {
        val s = n?.replace('/', '_')?.replace('\\', '_')?.trim()
        return if (s.isNullOrEmpty() || s == "." || s == "..") null else s
    }

    private fun copyChildren(ctx: Context, authority: String, tree: Uri?, parentId: String, outDir: File) {
        val resolver = ctx.contentResolver
        val childrenUri = if (tree != null) DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId)
        else DocumentsContract.buildChildDocumentsUri(authority, parentId)
        val cursor = resolver.query(
            childrenUri,
            arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE),
            null, null, null
        ) ?: throw IOException("Isi folder tidak bisa dibaca")
        cursor.use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0) ?: continue
                val name = safeName(c.getString(1)) ?: continue
                val mime = c.getString(2)
                if (mime == Document.MIME_TYPE_DIR) {
                    val sub = uniqueTarget(outDir, name)
                    sub.mkdirs()
                    copyChildren(ctx, authority, tree, id, sub)
                } else {
                    val docUri = if (tree != null) DocumentsContract.buildDocumentUriUsingTree(tree, id)
                    else DocumentsContract.buildDocumentUri(authority, id)
                    val target = uniqueTarget(outDir, name)
                    resolver.openInputStream(docUri)?.use { i -> target.outputStream().use { o -> i.copyTo(o) } }
                }
            }
        }
    }

    fun copyDocumentDirInto(ctx: Context, uri: Uri, dir: File): File {
        val authority = uri.authority ?: throw IOException("URI folder tidak dikenal")
        val docId = DocumentsContract.getDocumentId(uri)
        val target = uniqueTarget(dir, safeName(uriName(ctx, uri)) ?: "folder")
        target.mkdirs()
        try {
            copyChildren(ctx, authority, null, docId, target)
        } catch (e: Exception) {
            deleteTree(target)
            throw e
        }
        return target
    }

    fun copyTreeInto(ctx: Context, tree: Uri, dir: File): File {
        val authority = tree.authority ?: throw IOException("URI folder tidak dikenal")
        val rootId = DocumentsContract.getTreeDocumentId(tree)
        val rootUri = DocumentsContract.buildDocumentUriUsingTree(tree, rootId)
        val target = uniqueTarget(dir, safeName(uriName(ctx, rootUri)) ?: "folder")
        target.mkdirs()
        try {
            copyChildren(ctx, authority, tree, rootId, target)
        } catch (e: Exception) {
            deleteTree(target)
            throw e
        }
        return target
    }

    fun copyUriInto(ctx: Context, uri: Uri, dir: File): File? {
        val name = uriName(ctx, uri).replace('/', '_').replace('\\', '_').ifBlank { "file" }
        val target = uniqueTarget(dir, name)
        val input = ctx.contentResolver.openInputStream(uri) ?: return null
        input.use { i -> target.outputStream().use { o -> i.copyTo(o) } }
        return target
    }
}
