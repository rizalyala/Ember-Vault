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

class VaultFileManager(private val context: Context) {
    val legacyVaultRoot: File = File(context.filesDir, "vault").apply { mkdirs() }
    val managedVaultsRoot: File = File(context.filesDir, "vaults").apply { mkdirs() }

    @Volatile
    var activeVaultId: String = VaultRegistryStore.DEFAULT_VAULT_ID
        private set

    @Volatile
    var vaultRoot: File = legacyVaultRoot
        private set

    fun vaultRootFor(profile: VaultProfile): File {
        return if (profile.usesLegacyRoot) {
            legacyVaultRoot
        } else {
            File(managedVaultsRoot, sanitizeVaultId(profile.id))
        }
    }

    fun switchToVault(profile: VaultProfile) {
        activeVaultId = profile.id
        vaultRoot = vaultRootFor(profile).apply { mkdirs() }
    }

    fun ensureVaultDirectories(profile: VaultProfile) {
        vaultRootFor(profile).mkdirs()
    }

    fun deleteVaultFiles(profile: VaultProfile): Boolean {
        return runCatching {
            val target = vaultRootFor(profile)
            if (target.exists()) target.deleteRecursively() else true
        }.getOrDefault(false)
    }

    fun writeNoteFor(profile: VaultProfile, relativePath: String, content: String, modifiedAt: Long? = null): File {
        val targetRoot = vaultRootFor(profile).apply { mkdirs() }
        val file = safeResolve(targetRoot, relativePath)
            ?: throw IllegalArgumentException("Invalid vault path: $relativePath")
        file.parentFile?.mkdirs()
        file.writeText(content, Charsets.UTF_8)
        if (modifiedAt != null && modifiedAt > 0L) {
            file.setLastModified(modifiedAt)
        }
        return file
    }

    fun ensureFolderFor(profile: VaultProfile, folderPath: String): Boolean {
        val clean = normalizeRelativePath(folderPath)
        if (clean.isEmpty()) return true
        val targetRoot = vaultRootFor(profile).apply { mkdirs() }
        val dir = safeResolve(targetRoot, clean) ?: return false
        return dir.mkdirs() || dir.isDirectory
    }

    fun listAllMarkdownFiles(): List<DiskNoteFile> {
        val root = vaultRoot
        if (!root.exists()) return emptyList()
        return root.walkTopDown()
            .onEnter { dir -> dir == root || !dir.name.startsWith(".") }
            .filter { it.isFile && it.extension.equals("md", ignoreCase = true) }
            .map { file ->
                val relative = file.toRelativeString(root).replace(File.separatorChar, '/')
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
        val root = vaultRoot
        if (!root.exists()) return emptyList()
        return root.walkTopDown()
            .onEnter { dir -> dir == root || !dir.name.startsWith(".") }
            .filter { it.isDirectory && it != root }
            .map { it.toRelativeString(root).replace(File.separatorChar, '/') }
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

    fun saveAttachmentFromBytes(
        bytes: ByteArray,
        extension: String,
        preferredName: String? = null
    ): String {
        val cleanExt = extension.lowercase()
            .removePrefix(".")
            .replace(Regex("""[^a-z0-9]"""), "")
            .ifBlank { "jpg" }
        val attachmentsDir = File(vaultRoot, ATTACHMENTS_DIR_NAME).apply { mkdirs() }
        val baseRaw = preferredName
            ?.substringBeforeLast('.')
            ?.replace(Regex("""[^A-Za-z0-9_-]"""), "-")
            ?.trim('-')
            ?.take(40)
            ?.takeIf { it.isNotBlank() }
            ?: "img-${System.currentTimeMillis()}"
        var fileName = "$baseRaw.$cleanExt"
        var target = File(attachmentsDir, fileName)
        var counter = 1
        while (target.exists()) {
            fileName = "$baseRaw-$counter.$cleanExt"
            target = File(attachmentsDir, fileName)
            counter++
        }
        target.writeBytes(bytes)
        return "$ATTACHMENTS_DIR_NAME/$fileName"
    }

    fun resolveAttachmentFile(rawRef: String): File? {
        val cleaned = rawRef
            .substringBefore('|')
            .trim()
            .removePrefix("./")
            .replace('\\', '/')
        if (cleaned.isEmpty()) return null
        if (cleaned.startsWith("http://", ignoreCase = true) ||
            cleaned.startsWith("https://", ignoreCase = true)
        ) return null

        val direct = safeResolve(vaultRoot, cleaned)
        if (direct != null && direct.isFile) return direct

        val inAttachments = safeResolve(vaultRoot, "$ATTACHMENTS_DIR_NAME/$cleaned")
        if (inAttachments != null && inAttachments.isFile) return inAttachments

        val baseName = cleaned.substringAfterLast('/')
        if (baseName.isNotEmpty() && baseName != cleaned) {
            val byName = safeResolve(vaultRoot, "$ATTACHMENTS_DIR_NAME/$baseName")
            if (byName != null && byName.isFile) return byName
        }
        return null
    }

    fun listAttachments(): List<File> {
        val dir = File(vaultRoot, ATTACHMENTS_DIR_NAME)
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        return dir.listFiles()
            ?.filter { it.isFile }
            ?.sortedBy { it.name.lowercase() }
            .orEmpty()
    }

    fun normalizeRelativePath(path: String): String {
        return path.replace('\\', '/')
            .split('/')
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != "." && it != ".." }
            .joinToString("/")
    }

    private fun sanitizeVaultId(id: String): String =
        id.replace(Regex("""[^A-Za-z0-9_-]"""), "_").ifBlank { "vault" }

    private fun safeResolve(root: File, relativePath: String): File? {
        val clean = normalizeRelativePath(relativePath)
        if (clean.isEmpty()) return null
        val target = File(root, clean).canonicalFile
        val canonicalRoot = root.canonicalFile
        return if (target.path.startsWith(canonicalRoot.path + File.separator)) target else null
    }

    companion object {
        const val ATTACHMENTS_DIR_NAME = "attachments"
    }
}
