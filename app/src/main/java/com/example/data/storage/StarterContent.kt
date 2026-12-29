package com.example.data.storage

data class StarterNote(
    val relativePath: String,
    val content: String
)

object StarterContent {

    fun starterNotesFor(vaultName: String): List<StarterNote> = listOf(
        StarterNote(
            relativePath = "Welcome.md",
            content = """
                # Welcome to $vaultName

                This vault stores plain Markdown files locally on your device.

                ## Quick ideas
                - Link notes with [[Vault Guide]] to see connections grow in Graph View.
                - Add `#tags` anywhere to organize ideas without rigid folders.
                - Open **Vaults** from the sidebar footer to switch vaults or import an existing Obsidian vault.

                > [!tip] Offline-first
                > Your notes, folders, tags, Trash, and version history stay isolated per vault.
            """.trimIndent()
        ),
        StarterNote(
            relativePath = "Guides/Vault Guide.md",
            content = """
                # Vault Guide

                Connect this note back to [[Welcome]] and try switching between Write and Read modes.

                ## What each vault isolates
                - Notes & folders
                - Tags & graph links
                - Trash & version snapshots
                - Sync folder settings

                #guide #getting-started
            """.trimIndent()
        )
    )
}
