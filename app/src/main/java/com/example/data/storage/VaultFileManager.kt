package com.example.data.storage

import android.content.Context
import java.io.File

data class DiskNoteFile(
    val relativePath: String,
    val title: String,
    val folderPath: String,
    val content: String,
    val lastModified: Long
)

class VaultFileManager(context: Context) {
    val vaultRoot: File = File(context.filesDir, "vault").apply { mkdirs() }
    val snippetsRoot: File = File(context.filesDir, "snippets").apply { mkdirs() }

    fun listAllMarkdownFiles(): List<DiskNoteFile> {
        if (!vaultRoot.exists()) return emptyList()
        return vaultRoot.walkTopDown()
            .onEnter { dir -> dir == vaultRoot || !dir.name.startsWith(".") }
            .filter { it.isFile && it.extension.equals("md", ignoreCase = true) }
            .map { file ->
                val relative = file.toRelativeString(vaultRoot).replace(File.separatorChar, '/')
                val folder = relative.substringBeforeLast('/', "")
                val title = file.nameWithoutExtension
                DiskNoteFile(
                    relativePath = relative,
                    title = title,
                    folderPath = folder,
                    content = runCatching { file.readText(Charsets.UTF_8) }.getOrDefault(""),
                    lastModified = file.lastModified()
                )
            }
            .sortedBy { it.relativePath.lowercase() }
            .toList()
    }

    fun listFolders(): List<String> {
        if (!vaultRoot.exists()) return emptyList()
        return vaultRoot.walkTopDown()
            .onEnter { dir -> dir == vaultRoot || !dir.name.startsWith(".") }
            .filter { it.isDirectory && it != vaultRoot }
            .map { it.toRelativeString(vaultRoot).replace(File.separatorChar, '/') }
            .sortedBy { it.lowercase() }
            .toList()
    }

    fun ensureFolder(folderPath: String): Boolean {
        val clean = normalizeRelativePath(folderPath)
        if (clean.isEmpty()) return true
        val dir = safeResolve(vaultRoot, clean) ?: return false
        return dir.mkdirs() || dir.isDirectory
    }

    fun readNote(relativePath: String): String {
        val file = safeResolve(vaultRoot, relativePath) ?: return ""
        return if (file.exists()) {
            runCatching { file.readText(Charsets.UTF_8) }.getOrDefault("")
        } else {
            ""
        }
    }

    fun writeNote(relativePath: String, content: String, modifiedAt: Long? = null): File {
        val file = safeResolve(vaultRoot, relativePath)
            ?: throw IllegalArgumentException("Invalid vault path: $relativePath")
        file.parentFile?.mkdirs()
        file.writeText(content, Charsets.UTF_8)
        if (modifiedAt != null && modifiedAt > 0L) {
            file.setLastModified(modifiedAt)
        }
        return file
    }

    fun deleteNote(relativePath: String): Boolean {
        val file = safeResolve(vaultRoot, relativePath) ?: return false
        return if (file.exists()) file.delete() else false
    }

    fun renameNote(oldRelativePath: String, newRelativePath: String): Boolean {
        val oldFile = safeResolve(vaultRoot, oldRelativePath) ?: return false
        val newFile = safeResolve(vaultRoot, newRelativePath) ?: return false
        if (!oldFile.exists()) return false
        newFile.parentFile?.mkdirs()
        return oldFile.renameTo(newFile)
    }

    fun renameFolder(oldFolderPath: String, newFolderPath: String): Boolean {
        val oldDir = safeResolve(vaultRoot, oldFolderPath) ?: return false
        val newDir = safeResolve(vaultRoot, newFolderPath) ?: return false
        if (!oldDir.exists() || !oldDir.isDirectory) return false
        if (newDir.exists()) return false
        newDir.parentFile?.mkdirs()
        return oldDir.renameTo(newDir)
    }

    fun deleteFolder(folderPath: String): Boolean {
        val dir = safeResolve(vaultRoot, folderPath) ?: return false
        if (!dir.exists()) return true
        return if (dir.isDirectory) dir.deleteRecursively() else false
    }

    fun exists(relativePath: String): Boolean {
        val file = safeResolve(vaultRoot, relativePath) ?: return false
        return file.exists()
    }

    fun writeSnippet(fileName: String, cssContent: String): File {
        val cleanName = if (fileName.endsWith(".css")) fileName else "$fileName.css"
        val file = safeResolve(snippetsRoot, cleanName)
            ?: throw IllegalArgumentException("Invalid snippet name: $fileName")
        file.parentFile?.mkdirs()
        file.writeText(cssContent, Charsets.UTF_8)
        return file
    }

    fun deleteSnippet(fileName: String): Boolean {
        val file = safeResolve(snippetsRoot, fileName) ?: return false
        return if (file.exists()) file.delete() else false
    }

    fun normalizeRelativePath(path: String): String {
        return path.replace('\\', '/')
            .split('/')
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != "." && it != ".." }
            .joinToString("/")
    }

    private fun safeResolve(root: File, relativePath: String): File? {
        val clean = normalizeRelativePath(relativePath)
        if (clean.isEmpty()) return null
        val target = File(root, clean).canonicalFile
        val canonicalRoot = root.canonicalFile
        return if (target.path.startsWith(canonicalRoot.path + File.separator)) target else null
    }
}
