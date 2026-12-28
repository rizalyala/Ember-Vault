package com.example.data.storage

import java.io.File
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class BackupExportResult(
    val noteCount: Int,
    val attachmentCount: Int,
    val snippetCount: Int,
    val totalFiles: Int
)

/**
 * Pure JVM ZIP exporter for a single vault.
 * Includes Markdown notes, folders, local attachments, and CSS snippets + manifest.json,
 * while excluding `.trash`, `.history`, and temporary sync metadata.
 */
object VaultBackupExporter {

    private val EXCLUDED_ROOT_DOT_DIRS = setOf(".trash", ".history")

    fun exportVaultToZip(
        vaultRoot: File,
        snippetsRoot: File,
        outputStream: OutputStream
    ): BackupExportResult {
        var noteCount = 0
        var attachmentCount = 0
        var snippetCount = 0
        var totalFiles = 0
        val writtenEntries = mutableSetOf<String>()

        ZipOutputStream(outputStream.buffered()).use { zip ->
            if (vaultRoot.exists()) {
                val rootPath = vaultRoot.canonicalFile
                vaultRoot.walkTopDown()
                    .onEnter { dir ->
                        if (dir == vaultRoot) return@onEnter true
                        val name = dir.name
                        // Skip Trash, History, and hidden snippet folder (we add snippetsRoot explicitly)
                        name !in EXCLUDED_ROOT_DOT_DIRS && name != VaultFileManager.SNIPPETS_DIR_NAME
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

            if (snippetsRoot.exists()) {
                val snipRootPath = snippetsRoot.canonicalFile
                snippetsRoot.walkTopDown()
                    .filter { it.isFile }
                    .sortedBy { it.name.lowercase() }
                    .forEach { file ->
                        val relInSnip = file.canonicalFile.relativeTo(snipRootPath).path.replace(File.separatorChar, '/')
                        val entryName = ".obsidian_snippets/$relInSnip"
                        if (writtenEntries.add(entryName)) {
                            writeFileEntry(zip, entryName, file)
                            totalFiles++
                            if (file.extension.equals("css", ignoreCase = true)) {
                                snippetCount++
                            }
                        }
                    }
            }
        }

        return BackupExportResult(
            noteCount = noteCount,
            attachmentCount = attachmentCount,
            snippetCount = snippetCount,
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
