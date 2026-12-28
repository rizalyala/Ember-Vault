package com.example

import com.example.data.storage.SyncMode
import com.example.data.storage.SyncSettings
import com.example.data.storage.VaultProfile
import com.example.data.storage.VaultRegistryStore
import com.example.data.storage.VaultStorageMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import kotlin.io.path.createTempDirectory

@RunWith(RobolectricTestRunner::class)
class VaultRegistryTest {

    private fun tempRegistryFile(): File {
        val dir = createTempDirectory("ember_vault_registry_test").toFile()
        return File(dir, "vault_registry.json")
    }

    @Test
    fun loadOrMigrate_createsDefaultPrivateVaultWhenLegacyUnlinked() {
        val file = tempRegistryFile()
        val store = VaultRegistryStore(file)

        val migrated = store.loadOrMigrate(
            legacySyncSettings = SyncSettings(),
            initialNoteCount = 7,
            initialSnippetCount = 4
        )

        assertEquals(VaultRegistryStore.DEFAULT_VAULT_ID, migrated.id)
        assertEquals("My Vault", migrated.name)
        assertEquals(VaultStorageMode.PRIVATE, migrated.storageMode)
        assertTrue(migrated.usesLegacyRoot)
        assertEquals(7, migrated.noteCount)
        assertEquals(4, migrated.snippetCount)
        assertTrue(file.exists())
    }

    @Test
    fun loadOrMigrate_preservesLegacyLinkedFolderSettings() {
        val file = tempRegistryFile()
        val store = VaultRegistryStore(file)
        val legacy = SyncSettings(
            folderUri = "content://com.android.externalstorage.documents/tree/primary%3AObsidian",
            folderName = "Obsidian",
            syncMode = SyncMode.PUSH_ONLY,
            autoSyncEnabled = false,
            lockedVaultId = "marker-123",
            lastSyncTime = 42_000L,
            lastSyncSummary = "3 pushed"
        )

        val migrated = store.loadOrMigrate(legacy, initialNoteCount = 12, initialSnippetCount = 2)

        assertEquals("Obsidian", migrated.name)
        assertEquals(VaultStorageMode.LINKED_FOLDER, migrated.storageMode)
        assertTrue(migrated.isLinked)
        assertEquals(legacy.folderUri, migrated.syncTreeUri)
        assertEquals(SyncMode.PUSH_ONLY, migrated.syncMode)
        assertEquals("marker-123", migrated.lockedVaultMarkerId)
        assertEquals(legacy.folderUri, migrated.toSyncSettings().folderUri)
        assertEquals(SyncMode.PUSH_ONLY, migrated.toSyncSettings().syncMode)
    }

    @Test
    fun addSwitchUpdateRenameAndPersistAcrossReload() {
        val file = tempRegistryFile()
        val store = VaultRegistryStore(file)
        store.loadOrMigrate(SyncSettings(), initialNoteCount = 3, initialSnippetCount = 4)

        val research = VaultProfile(
            id = store.generateVaultId(),
            name = "Research Notes",
            storageMode = VaultStorageMode.LINKED_FOLDER,
            usesLegacyRoot = false,
            syncTreeUri = "content://tree/research",
            syncDisplayName = "Research",
            noteCount = 18,
            snippetCount = 2
        )
        store.addProfile(research, makeActive = true)

        assertEquals(2, store.profilesFlow.value.size)
        assertEquals(research.id, store.activeVaultIdFlow.value)
        assertEquals(research.id, store.findByTreeUri("content://tree/research")?.id)

        store.updateProfile(research.id) { it.copy(name = "Lab Archive") }

        val reloaded = VaultRegistryStore(file)
        val activeAfterReload = reloaded.loadOrMigrate(SyncSettings(), 0, 0)
        assertEquals(research.id, activeAfterReload.id)
        assertEquals("Lab Archive", activeAfterReload.name)
        assertEquals(2, reloaded.profilesFlow.value.size)
    }

    @Test
    fun removeProfile_switchesToRemainingMostRecentVault() {
        val file = tempRegistryFile()
        val store = VaultRegistryStore(file)
        val first = store.loadOrMigrate(SyncSettings(), initialNoteCount = 2, initialSnippetCount = 1)
        val second = VaultProfile(
            id = "v_second",
            name = "Second Vault",
            lastOpenedAt = first.lastOpenedAt + 5_000L
        )
        store.addProfile(second, makeActive = true)

        val next = store.removeProfile(second.id)
        assertNotNull(next)
        assertEquals(first.id, next?.id)
        assertEquals(first.id, store.activeVaultIdFlow.value)

        val noneLeft = store.removeProfile(first.id)
        assertNull(noneLeft)
        assertTrue(store.profilesFlow.value.isEmpty())
    }

    @Test
    fun initials_handlesSingleMultiAndBlankNames() {
        assertEquals("UT", VaultProfile(id = "1", name = "   ").initials())
        assertEquals("RE", VaultProfile(id = "2", name = "Research").initials())
        assertEquals("PN", VaultProfile(id = "3", name = "Personal Notes").initials())
        assertEquals("DW", VaultProfile(id = "4", name = "Daily Writing Log").initials())
    }
}
