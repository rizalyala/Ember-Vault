package com.example.mcp

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.MainActivity
import com.example.R
import com.example.data.local.BacklinkRow
import com.example.data.local.NoteEntity
import com.example.data.local.TagCount
import com.example.data.local.VaultDatabase
import com.example.data.repository.SearchResultItem
import com.example.data.repository.VaultRepository
import com.example.data.storage.McpPreferences
import com.example.data.storage.SyncPreferences
import com.example.data.storage.VaultFileManager
import com.example.data.storage.VaultRegistryStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.concurrent.atomic.AtomicReference

/**
 * Foreground Service hosting Uteku's local Wi-Fi Streamable HTTP MCP server.
 * Runs as a non-exported `dataSync` service with a persistent notification and Stop action.
 */
class McpForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var server: McpHttpServer? = null
    private var prefsWatchJob: Job? = null
    private val currentTokenRef = AtomicReference("")

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopServerAndService(persistDisabled = true)
            return START_NOT_STICKY
        }

        // Immediately enter foreground mode to satisfy Android 8+/14+ startForeground timing rules
        val initialPort = intent?.getIntExtra(EXTRA_PORT, McpPreferences.DEFAULT_MCP_PORT)
            ?: McpPreferences.DEFAULT_MCP_PORT
        startForegroundSafely(buildNotification("Starting on port $initialPort…"))

        serviceScope.launch {
            startOrRestartServer(overridePort = intent?.getIntExtra(EXTRA_PORT, -1)?.takeIf { it > 0 })
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        prefsWatchJob?.cancel()
        prefsWatchJob = null
        server?.stop()
        server = null
        if (McpServerStateHolder.state.value.isRunning) {
            McpServerStateHolder.setStopped()
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    private suspend fun startOrRestartServer(overridePort: Int?) {
        val syncPrefs = SyncPreferences(applicationContext)
        val mcpPrefs = syncPrefs.mcpPreferencesFlow.first()
        val token = syncPrefs.ensureMcpToken()
        currentTokenRef.set(token)

        val desiredPort = (overridePort ?: mcpPrefs.port)
            .coerceIn(McpPreferences.MIN_MCP_PORT, McpPreferences.MAX_MCP_PORT)

        server?.stop()
        server = null

        val gateway = ActiveVaultMcpGateway(applicationContext)
        val executor = McpToolExecutor(gateway)
        val protocolHandler = McpProtocolHandler(
            toolExecutor = executor,
            serverVersion = BuildConfig.VERSION_NAME,
            onActivity = { toolName, statusLabel, isError ->
                McpServerStateHolder.recordRequest(toolName, statusLabel, isError)
            }
        )

        val httpServer = McpHttpServer(
            port = desiredPort,
            bindAddress = null, // Binds all local interfaces so Wi-Fi LAN & loopback both work
            protocolHandler = protocolHandler,
            apiTokenProvider = { currentTokenRef.get() }
        )

        val startResult = runCatching { httpServer.start() }
        if (startResult.isFailure) {
            val reason = startResult.exceptionOrNull()?.localizedMessage
                ?: "Could not bind port $desiredPort"
            McpServerStateHolder.setStopped(errorMessage = "Port $desiredPort unavailable: $reason")
            syncPrefs.setMcpEnabled(false)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }

        server = httpServer
        val actualPort = httpServer.boundPort
        val lanIp = resolveLanIpv4Address() ?: "127.0.0.1"
        val bindUrl = "http://$lanIp:$actualPort/mcp"
        val loopbackUrl = "http://127.0.0.1:$actualPort/mcp"
        val activeVaultName = runCatching { gateway.getActiveVaultName() }.getOrNull()

        McpServerStateHolder.setRunning(
            bindUrl = bindUrl,
            loopbackUrl = loopbackUrl,
            port = actualPort,
            activeVaultName = activeVaultName
        )
        syncPrefs.setMcpEnabled(true)
        updateNotification("Listening on $bindUrl")

        // Keep API token live-synced so rotating the token in Settings invalidates old callers immediately
        prefsWatchJob?.cancel()
        prefsWatchJob = serviceScope.launch {
            syncPrefs.mcpPreferencesFlow.collect { updated ->
                if (updated.apiToken.isNotBlank()) {
                    currentTokenRef.set(updated.apiToken)
                }
            }
        }
    }

    private fun stopServerAndService(persistDisabled: Boolean) {
        prefsWatchJob?.cancel()
        prefsWatchJob = null
        server?.stop()
        server = null
        McpServerStateHolder.setStopped()
        if (persistDisabled) {
            serviceScope.launch {
                SyncPreferences(applicationContext).setMcpEnabled(false)
            }
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startForegroundSafely(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(contentText: String) {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.notify(NOTIFICATION_ID, buildNotification(contentText))
    }

    private fun buildNotification(contentText: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, McpForegroundService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.mcp_notification_title))
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openPending)
            .addAction(
                0,
                getString(R.string.mcp_notification_stop),
                stopPending
            )
            .build()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.mcp_notification_channel),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows when Uteku's local Wi-Fi MCP server is running."
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    /**
     * Resolves the active vault dynamically on each call so switching vaults in Uteku
     * immediately directs external MCP agents to the new active vault.
     */
    private class ActiveVaultMcpGateway(private val context: Context) : McpVaultGateway {
        private val database = VaultDatabase.getInstance(context)
        private val dao = database.vaultDao()
        private val fileManager = VaultFileManager(context)
        private val repo = VaultRepository(dao, fileManager)
        private val registry = VaultRegistryStore(context)
        private val syncPrefs = SyncPreferences(context)

        private suspend fun syncActiveVaultRoot(): String {
            val legacy = syncPrefs.settingsFlow.first()
            val count = dao.countNotes()
            val active = registry.loadOrMigrate(legacy, count)
            fileManager.switchToVault(active)
            McpServerStateHolder.updateActiveVaultName(active.name)
            return active.name
        }

        override suspend fun getActiveVaultName(): String = syncActiveVaultRoot()

        override suspend fun listNotes(): List<NoteEntity> {
            syncActiveVaultRoot()
            return dao.getAllNotes()
        }

        override suspend fun getNoteTagsMap(): Map<String, Set<String>> {
            val rows = dao.observeAllNoteTags().first()
            val map = mutableMapOf<String, MutableSet<String>>()
            for (row in rows) {
                map.getOrPut(row.noteId) { mutableSetOf() }.add(row.tag)
            }
            return map
        }

        override suspend fun searchNotes(query: String): List<SearchResultItem> {
            syncActiveVaultRoot()
            return repo.searchFullText(query)
        }

        override suspend fun readNoteContent(relativePath: String): String {
            syncActiveVaultRoot()
            return repo.readNoteContent(relativePath)
        }

        override suspend fun listTags(): List<TagCount> = dao.observeTagCounts().first()

        override suspend fun getBacklinks(noteId: String, normalizedTitle: String): List<BacklinkRow> =
            dao.observeBacklinks(noteId, normalizedTitle).first()

        override suspend fun createNote(title: String, folderPath: String, content: String): NoteEntity {
            syncActiveVaultRoot()
            return repo.createNote(rawTitle = title, folderPath = folderPath, initialContent = content)
        }

        override suspend fun saveNoteContent(note: NoteEntity, content: String): NoteEntity {
            syncActiveVaultRoot()
            return repo.saveNoteContent(note, content)
        }
    }

    companion object {
        private const val CHANNEL_ID = "uteku_mcp_server"
        private const val NOTIFICATION_ID = 4107
        private const val ACTION_START = "com.example.mcp.ACTION_START"
        private const val ACTION_STOP = "com.example.mcp.ACTION_STOP"
        private const val EXTRA_PORT = "extra_port"

        fun start(context: Context, port: Int) {
            val intent = Intent(context, McpForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_PORT, port)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, McpForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
                .onFailure { context.stopService(Intent(context, McpForegroundService::class.java)) }
        }

        fun resolveLanIpv4Address(): String? {
            return runCatching {
                val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
                val candidates = mutableListOf<String>()
                for (ni in interfaces) {
                    if (!ni.isUp || ni.isLoopback || ni.isVirtual) continue
                    for (addr in ni.inetAddresses.toList()) {
                        if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                            candidates.add(addr.hostAddress ?: continue)
                        }
                    }
                }
                candidates.firstOrNull { it.startsWith("192.168.") }
                    ?: candidates.firstOrNull { it.startsWith("10.") }
                    ?: candidates.firstOrNull()
            }.getOrNull()
        }
    }
}
