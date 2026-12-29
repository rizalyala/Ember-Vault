package com.example.data.storage

import java.io.File
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class BackupExportResult(
    val noteCount: Int,
    val attachmentCount: Int,
    val totalFiles: Int
)

/**
 * Pure JVM ZIP exporter for a single vault.
 * Includes Markdown notes, folders, and local attachments,
 * while excluding `.trash`, `.history`, and temporary sync metadata.
 */
object VaultBackupExporter {

    private val EXCLUDED_ROOT_DOT_DIRS = setOf(".trash", ".history")

    fun exportVaultToZip(
        vaultRoot: File,
        outputStream: OutputStream
    ): BackupExportResult {
        var noteCount = 0
        var attachmentCount = 0
        var totalFiles = 0
        val writtenEntries = mutableSetOf<String>()

        ZipOutputStream(outputStream.buffered()).use { zip ->
            if (vaultRoot.exists()) {
                val rootPath = vaultRoot.canonicalFile
                vaultRoot.walkTopDown()
                    .onEnter { dir ->
                        if (dir == vaultRoot) return@onEnter true
                        dir.name !in EXCLUDED_ROOT_DOT_DIRS && dir.name != ".ember_snippets"
                    }
                    .filter { it.isFile && !it.name.startsWith(".ember_pending_deletes") }
                    .sortedBy { it.relativeTo(vaultRoot).path.lowercase() }
                    .forEach { file ->
                        val rel = file.canonicalFile.relativeTo(rootPath).path.replace(File.separatorChar, '/')
                        if (rel.isNotEmpty() && !rel.startsWith("..") && writtenEntries.add(rel)) {
                            writeFileEntry(zip, rel, file)
                            totalFiles++
                            when {
                                file.extension.equals("md", ignoreCase = true) -> noteCount++
                                rel.startsWith("attachments/", ignoreCase = true) -> attachmentCount++
                            }
                        }
                    }
            }
        }

        return BackupExportResult(
            noteCount = noteCount,
            attachmentCount = attachmentCount,
            totalFiles = totalFiles
        )
    }

    private fun writeFileEntry(zip: ZipOutputStream, entryName: String, file: File) {
        val entry = ZipEntry(entryName).apply {
            time = file.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis()
        }
        zip.putNextEntry(entry)
        file.inputStream().buffered().use { it.copyTo(zip) }
        zip.closeEntry()
    }
}
