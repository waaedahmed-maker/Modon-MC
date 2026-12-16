package com.modonmc.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.modonmc.app.data.HandoffResult
import com.modonmc.app.data.ImportError
import com.modonmc.app.data.ExportError
import com.modonmc.app.data.ExportResult
import com.modonmc.app.data.ImportOutcome
import com.modonmc.app.data.LinkDownloader
import com.modonmc.app.data.LibraryStore
import com.modonmc.app.data.PackContent
import com.modonmc.app.data.PackImporter
import com.modonmc.app.data.PackItem
import com.modonmc.app.data.PackRequest
import com.modonmc.app.data.SettingsStore
import com.modonmc.app.data.WorldExporter
import com.modonmc.app.data.toImportError
import com.modonmc.app.ui.HelpDialog
import com.modonmc.app.ui.ImportScreen
import com.modonmc.app.ui.ImportUiState
import com.modonmc.app.ui.LibraryScreen
import com.modonmc.app.ui.REPO_URL
import com.modonmc.app.ui.SettingsScreen
import com.modonmc.app.ui.WorldsScreen
import com.modonmc.app.ui.theme.ModonTheme
import java.io.File
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

private enum class AppScreen { LIBRARY, WORLDS, IMPORT, SETTINGS }

class MainActivity : ComponentActivity() {

    private lateinit var store: LibraryStore
    private lateinit var settings: SettingsStore

    private var screen by mutableStateOf(AppScreen.LIBRARY)
    private var packs by mutableStateOf<List<PackItem>>(emptyList())
    private var importState by mutableStateOf<ImportUiState>(ImportUiState.Idle)
    private var themeMode by mutableStateOf(SettingsStore.DEFAULT_THEME)
    private var languageMode by mutableStateOf(SettingsStore.DEFAULT_LANGUAGE)
    private var storageBytes by mutableStateOf(0L)
    private var storageFiles by mutableStateOf(0)
    private var missingFiles by mutableStateOf<Set<String>>(emptySet())
    private var showHelp by mutableStateOf(false)
    private var message by mutableStateOf<String?>(null)

    /** Library rows imported in a batch that Minecraft has not been given yet. */
    private var queuedIds by mutableStateOf<List<String>>(emptyList())

    /** Which world is open in the Worlds tab; null means the list. */
    private var selectedWorld by mutableStateOf<PackItem?>(null)

    /** The world being copied out, while its export runs. */
    private var exportingId by mutableStateOf<String?>(null)

    /** Set when the storage permission is requested before an export. */
    private var pendingExportWorld: PackItem? = null

    /** Which entry point opened the picker, so the result can be compared to it. */
    private var pendingRequest = PackRequest.ADDON

    /** Set while a download runs; the downloader polls it between chunks. */
    private var downloadCancel: AtomicBoolean? = null
    private var downloadThread: Thread? = null

    /**
     * Multi-select on purpose: OpenMultipleDocuments sends ACTION_OPEN_DOCUMENT
     * with EXTRA_ALLOW_MULTIPLE, so the user can pick a whole batch at once. A
     * single pick arrives as a list of one and goes through the same import.
     */
    private val pickFiles =
        registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            if (uris.isNotEmpty()) startImport(pendingRequest, uris)
        }

    /**
     * Only used on Android 8 and 9. From Android 10 the world copy goes out
     * through MediaStore, which needs no permission at all.
     */
    private val requestStoragePermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val world = pendingExportWorld
            pendingExportWorld = null
            if (world == null) return@registerForActivityResult
            if (granted) {
                startExport(world)
            } else {
                message = getString(R.string.world_export_permission)
            }
        }

    /**
     * Applies the saved language before the activity builds its resources, so
     * the whole UI (and the layout direction) follows the setting.
     */
    override fun attachBaseContext(newBase: Context) {
        val prefs = newBase.getSharedPreferences(SettingsStore.PREFS, Context.MODE_PRIVATE)
        val language = prefs.getString(SettingsStore.KEY_LANGUAGE, SettingsStore.DEFAULT_LANGUAGE)
            ?: SettingsStore.DEFAULT_LANGUAGE
        if (language == SettingsStore.SYSTEM) {
            super.attachBaseContext(newBase)
            return
        }
        val locale = Locale(language)
        Locale.setDefault(locale)
        val configuration = Configuration(newBase.resources.configuration)
        configuration.setLocale(locale)
        configuration.setLayoutDirection(locale)
        super.attachBaseContext(newBase.createConfigurationContext(configuration))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = LibraryStore(applicationContext)
        settings = SettingsStore(applicationContext)
        themeMode = settings.theme()
        languageMode = settings.language()
        packs = store.load()
        refreshStorage()

        setContent {
            ModonTheme(themeMode = themeMode) {
                AppRoot(
                    screen = screen,
                    packs = packs,
                    importState = importState,
                    themeMode = themeMode,
                    languageMode = languageMode,
                    storageBytes = storageBytes,
                    storageFiles = storageFiles,
                    missingFiles = missingFiles,
                    showHelp = showHelp,
                    message = message,
                    onScreen = { screen = it },
                    onPick = { request -> launchPicker(request) },
                    onDownload = { link -> startDownload(link) },
                    onCancelDownload = { cancelDownload() },
                    onOpen = { openPack(it) },
                    onDelete = { deletePack(it) },
                    iconPath = { item -> if (item.hasIcon) store.iconFileFor(item).absolutePath else null },
                    selectedWorld = selectedWorld,
                    exportingId = exportingId,
                    onSelectWorld = { selectedWorld = it },
                    onExportWorld = { exportWorld(it) },
                    onResetImport = { importState = ImportUiState.Idle },
                    queuedIds = queuedIds.toSet(),
                    queuedCount = queuedIds.size,
                    onSendNext = { sendNextQueued() },
                    onLanguage = { changeLanguage(it) },
                    onTheme = { changeTheme(it) },
                    onClearFiles = { clearFiles() },
                    onShowHelp = { showHelp = true },
                    onCloseHelp = { showHelp = false },
                    onOpenRepo = { openRepo() },
                    onMessageShown = { message = null }
                )
            }
        }

        // A share or an "open with" that launched the app.
        handleIncoming(intent)
    }

    /** singleTop in the manifest: a second share arrives here, not in onCreate. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncoming(intent)
    }

    override fun onDestroy() {
        downloadCancel?.set(true)
        super.onDestroy()
    }

    /**
     * One place for both share-sheet shapes the manifest accepts:
     *
     *  - ACTION_SEND with EXTRA_STREAM is a file shared from another app
     *    (a browser download, a file manager, a chat). It goes straight into the
     *    normal import path, so it lands in the library exactly like a picked
     *    file.
     *  - ACTION_SEND with only EXTRA_TEXT is a link shared from a browser or a
     *    chat. The link is pulled out of the text and downloaded.
     *  - ACTION_VIEW with a content:// or file:// URI is "open with". An http
     *    link is downloaded; anything else is treated as a file.
     */
    private fun handleIncoming(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            // Several files shared at once: a file manager or a browser can
            // hand over a batch, and every stream in it is imported.
            Intent.ACTION_SEND_MULTIPLE -> {
                val streams: List<Uri> = IntentCompat
                    .getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                    .orEmpty()
                if (streams.isNotEmpty()) {
                    startImport(PackRequest.ADDON, streams)
                } else {
                    screen = AppScreen.IMPORT
                    importState = ImportUiState.Failure(ImportError.NOT_A_LINK)
                }
            }

            Intent.ACTION_SEND -> {
                val stream: Uri? =
                    IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                if (stream != null) {
                    startImport(PackRequest.ADDON, listOf(stream))
                    return
                }
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                if (text.isNullOrBlank()) {
                    screen = AppScreen.IMPORT
                    importState = ImportUiState.Failure(ImportError.NOT_A_LINK)
                } else {
                    startDownload(text)
                }
            }

            Intent.ACTION_VIEW -> {
                val uri = intent.data
                if (uri == null) {
                    screen = AppScreen.IMPORT
                    importState = ImportUiState.Failure(ImportError.NOT_A_LINK)
                    return
                }
                val scheme = uri.scheme?.lowercase()
                if (scheme == "http" || scheme == "https") {
                    startDownload(uri.toString())
                } else {
                    startImport(PackRequest.ADDON, listOf(uri))
                }
            }

            else -> Unit
        }
    }

    /**
     * Downloads a link on a background thread, then runs the downloaded file
     * through the same import and handoff as a picked one.
     */
    private fun startDownload(raw: String) {
        screen = AppScreen.IMPORT

        val link = LinkDownloader.extractLink(raw)
        if (link == null) {
            importState = ImportUiState.Failure(ImportError.NOT_A_LINK)
            return
        }

        // Only one download at a time; a second one cancels the first.
        downloadCancel?.set(true)
        val token = AtomicBoolean(false)
        downloadCancel = token
        importState = ImportUiState.Downloading(-1)

        val tempDir = File(cacheDir, "downloads")

        downloadThread = Thread {
            val result = LinkDownloader.download(
                rawUrl = link,
                tempDir = tempDir,
                onProgress = { progress ->
                    runOnUiThread {
                        if (importState is ImportUiState.Downloading) {
                            importState = ImportUiState.Downloading(
                                percent = progress.percent,
                                downloadedBytes = progress.downloadedBytes,
                                totalBytes = progress.totalBytes,
                                bytesPerSecond = progress.bytesPerSecond
                            )
                        }
                    }
                },
                cancelled = token
            )

            when (result) {
                is LinkDownloader.Result.Success -> {
                    val outcome = PackImporter.importDownloaded(
                        applicationContext,
                        result.file,
                        result.fileName,
                        store
                    )
                    runOnUiThread { finishSingleImport(PackRequest.ADDON, outcome) }
                }

                is LinkDownloader.Result.Failure -> runOnUiThread {
                    if (token.get()) {
                        importState = ImportUiState.Failure(ImportError.CANCELLED)
                    } else {
                        importState = ImportUiState.Failure(result.error.toImportError())
                    }
                }

                LinkDownloader.Result.Cancelled -> runOnUiThread {
                    importState = ImportUiState.Failure(ImportError.CANCELLED)
                }
            }
        }.also { it.start() }
    }

    private fun cancelDownload() {
        downloadCancel?.set(true)
        importState = ImportUiState.Failure(ImportError.CANCELLED)
    }

    /**
     * The picker is opened with the wildcard MIME type on purpose. Android has
     * no reliable MIME type for .mcpack and .mcaddon: the system files them as
     * application/octet-stream or application/zip depending on where they came
     * from, so filtering on a type would grey out the exact files we want. The
     * button sets the expectation and the file is routed by its manifest.
     */
    private fun launchPicker(request: PackRequest) {
        pendingRequest = request
        pickFiles.launch(arrayOf("*/*"))
    }

    /**
     * Imports every selected file in one pass, off the UI thread.
     *
     * Each file is copied, inspected and recorded exactly like a single import,
     * so a batch leaves the library in the same state a series of one-at-a-time
     * imports would have left it in.
     */
    private fun startImport(request: PackRequest, uris: List<Uri>) {
        screen = AppScreen.IMPORT
        importState = ImportUiState.Copying
        val targets = uris.distinct()
        Thread {
            val imported = mutableListOf<PackItem>()
            var failed = 0
            targets.forEach { uri ->
                when (val outcome = PackImporter.import(applicationContext, uri, store)) {
                    is ImportOutcome.Success -> imported.add(outcome.item)
                    is ImportOutcome.Failure -> failed += 1
                }
            }
            runOnUiThread { finishImport(request, imported, failed) }
        }.start()
    }

    /** A download is always a single file. */
    private fun finishSingleImport(request: PackRequest, outcome: ImportOutcome) {
        when (outcome) {
            is ImportOutcome.Failure -> importState = ImportUiState.Failure(outcome.error)
            is ImportOutcome.Success -> finishImport(request, listOf(outcome.item), 0)
        }
    }

    /**
     * Ends a batch: the first file goes to Minecraft, the rest wait in the
     * library.
     *
     * Minecraft takes one file per ACTION_VIEW intent, so firing an intent per
     * file would open the game several times over and lose most of them. One
     * handoff now, the rest queued and sendable one at a time from the library,
     * is the honest version of "import all of them".
     */
    private fun finishImport(request: PackRequest, imported: List<PackItem>, failed: Int) {
        if (imported.isEmpty()) {
            importState = ImportUiState.Failure(ImportError.WRONG_TYPE)
            packs = store.load()
            refreshStorage()
            return
        }

        // Runs on the UI thread with the Activity: this is the part that used
        // to fail silently on the application context.
        val first = imported.first()
        val handoff = PackImporter.handToMinecraft(this, store.fileFor(first))
        val item = if (handoff is HandoffResult.Launched) {
            store.markDelivered(first.id)
            first.copy(deliveredAt = System.currentTimeMillis())
        } else {
            first
        }

        val waiting = imported.drop(1)
        if (waiting.isNotEmpty()) store.enqueue(waiting.map { it.id })

        importState = ImportUiState.Success(
            item = item,
            handoff = handoff,
            request = request,
            mismatch = isMismatch(request, item),
            importedCount = imported.size,
            failedCount = failed,
            waiting = store.queuedIds().size
        )
        packs = store.load()
        refreshStorage()
    }

    /**
     * Hands the next waiting file to Minecraft, one at a time.
     *
     * Rows whose copy is gone are dropped from the queue instead of blocking it,
     * and a refusal keeps the file queued so nothing is lost.
     */
    private fun sendNextQueued() {
        val queue = store.queuedIds()
        if (queue.isEmpty()) {
            message = getString(R.string.queue_empty)
            return
        }

        val byId = store.load().associateBy { it.id }
        var sentTitle: String? = null
        for (id in queue) {
            val queued = byId[id]
            if (queued == null) {
                store.dequeue(id)
                continue
            }
            when (PackImporter.handToMinecraft(this, store.fileFor(queued))) {
                is HandoffResult.Launched -> {
                    store.markDelivered(queued.id)
                    store.dequeue(queued.id)
                    sentTitle = queued.title
                }

                // Nothing to send: drop it so the queue can move on.
                is HandoffResult.FileMissing -> {
                    store.dequeue(id)
                    continue
                }

                else -> {
                    message = getString(R.string.queue_send_failed)
                }
            }
            break
        }

        packs = store.load()
        refreshStorage()
        val remaining = store.queuedIds().size
        val title = sentTitle
        if (title != null) {
            message = if (remaining > 0) {
                getString(R.string.queue_sent_more, title, remaining)
            } else {
                getString(R.string.queue_sent_last, title)
            }
        }
    }

    /**
     * True when the file's real content is not what the tapped button promised.
     * It is only ever a note: the pack still goes to Minecraft.
     */
    private fun isMismatch(request: PackRequest, item: PackItem): Boolean = when (request) {
        PackRequest.RESOURCE ->
            item.content == PackContent.ADDON_BUNDLE ||
                item.content == PackContent.BEHAVIOR ||
                item.content == PackContent.WORLD

        PackRequest.ADDON ->
            item.content == PackContent.RESOURCE || item.content == PackContent.WORLD

        PackRequest.WORLD ->
            item.content != PackContent.WORLD && item.content != PackContent.UNKNOWN
    }

    private fun openPack(item: PackItem) {
        when (PackImporter.openFromLibrary(this, store, item)) {
            is HandoffResult.Launched -> {
                packs = store.load()
                selectedWorld?.let { current ->
                    selectedWorld = packs.firstOrNull { it.id == current.id }
                }
            }

            is HandoffResult.NotInstalled -> {
                message = getString(R.string.error_no_minecraft_title)
            }

            is HandoffResult.FileMissing -> {
                message = getString(R.string.library_missing_file)
            }

            is HandoffResult.NoHandler -> {
                message = getString(R.string.error_no_handler_title)
            }

            is HandoffResult.Failed -> {
                message = getString(R.string.error_launch_failed)
            }
        }
    }

    private fun deletePack(item: PackItem) {
        packs = store.delete(item)
        if (selectedWorld?.id == item.id) selectedWorld = null
        refreshStorage()
    }

    /**
     * Copies a world out to the phone's Downloads folder.
     *
     * Android 10 and later write through MediaStore with no permission. Android
     * 8 and 9 need WRITE_EXTERNAL_STORAGE for the public Downloads directory, so
     * it is requested first and the export runs once it is granted.
     */
    private fun exportWorld(world: PackItem) {
        val needsPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) != PackageManager.PERMISSION_GRANTED
        if (needsPermission) {
            pendingExportWorld = world
            requestStoragePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            return
        }
        startExport(world)
    }

    private fun startExport(world: PackItem) {
        exportingId = world.id
        val file = store.fileFor(world)
        val name = world.title
        Thread {
            val result = WorldExporter.export(applicationContext, file, name)
            runOnUiThread {
                exportingId = null
                message = when (result) {
                    is ExportResult.Saved -> getString(R.string.world_export_saved, result.location)
                    is ExportResult.Failed -> when (result.error) {
                        ExportError.PERMISSION -> getString(R.string.world_export_permission)
                        ExportError.SOURCE_MISSING -> getString(R.string.world_export_missing)
                        ExportError.FAILED -> getString(R.string.world_export_failed)
                    }
                }
            }
        }.start()
    }

    private fun clearFiles() {
        // Keeps the rows and deletes the copies, which is what the label, the
        // description and the confirmation all say.
        packs = store.clearCopies()
        refreshStorage()
    }

    private fun changeLanguage(value: String) {
        settings.setLanguage(value)
        languageMode = value
        recreate()
    }

    private fun changeTheme(value: String) {
        settings.setTheme(value)
        themeMode = value
    }

    private fun openRepo() {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(REPO_URL)))
        } catch (e: Exception) {
            message = getString(R.string.settings_repo)
        }
    }

    private fun refreshStorage() {
        storageBytes = store.storageBytes()
        storageFiles = store.storageFileCount()
        missingFiles = store.missingFileIds()
        queuedIds = store.queuedIds()
    }
}

@Composable
private fun AppRoot(
    screen: AppScreen,
    packs: List<PackItem>,
    importState: ImportUiState,
    themeMode: String,
    languageMode: String,
    storageBytes: Long,
    storageFiles: Int,
    missingFiles: Set<String>,
    showHelp: Boolean,
    message: String?,
    onScreen: (AppScreen) -> Unit,
    onPick: (PackRequest) -> Unit,
    onDownload: (String) -> Unit,
    onCancelDownload: () -> Unit,
    onOpen: (PackItem) -> Unit,
    onDelete: (PackItem) -> Unit,
    iconPath: (PackItem) -> String?,
    selectedWorld: PackItem?,
    exportingId: String?,
    onSelectWorld: (PackItem?) -> Unit,
    onExportWorld: (PackItem) -> Unit,
    onResetImport: () -> Unit,
    queuedIds: Set<String>,
    queuedCount: Int,
    onSendNext: () -> Unit,
    onLanguage: (String) -> Unit,
    onTheme: (String) -> Unit,
    onClearFiles: () -> Unit,
    onShowHelp: () -> Unit,
    onCloseHelp: () -> Unit,
    onOpenRepo: () -> Unit,
    onMessageShown: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(message) {
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            onMessageShown()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = screen == AppScreen.LIBRARY,
                    onClick = { onScreen(AppScreen.LIBRARY) },
                    icon = { Icon(Icons.Filled.Home, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_library)) }
                )
                NavigationBarItem(
                    selected = screen == AppScreen.WORLDS,
                    onClick = { onScreen(AppScreen.WORLDS) },
                    icon = { Icon(Icons.Filled.Place, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_worlds)) }
                )
                NavigationBarItem(
                    selected = screen == AppScreen.IMPORT,
                    onClick = { onScreen(AppScreen.IMPORT) },
                    icon = { Icon(Icons.Filled.AddCircle, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_import)) }
                )
                NavigationBarItem(
                    selected = screen == AppScreen.SETTINGS,
                    onClick = { onScreen(AppScreen.SETTINGS) },
                    icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_settings)) }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (screen) {
                AppScreen.LIBRARY -> LibraryScreen(
                    packs = packs.filterNot { it.isWorld },
                    missingFiles = missingFiles,
                    iconPath = iconPath,
                    queuedIds = queuedIds,
                    queuedCount = queuedCount,
                    onSendNext = onSendNext,
                    onImport = { onScreen(AppScreen.IMPORT) },
                    onOpen = onOpen,
                    onDelete = onDelete,
                    onShowHelp = onShowHelp
                )

                AppScreen.WORLDS -> WorldsScreen(
                    worlds = packs.filter { it.isWorld },
                    selected = selectedWorld,
                    missingFiles = missingFiles,
                    exportingId = exportingId,
                    iconPath = iconPath,
                    queuedIds = queuedIds,
                    queuedCount = queuedCount,
                    onSendNext = onSendNext,
                    onSelect = onSelectWorld,
                    onOpen = onOpen,
                    onExport = onExportWorld,
                    onDelete = onDelete,
                    onImport = { onScreen(AppScreen.IMPORT) }
                )

                AppScreen.IMPORT -> ImportScreen(
                    state = importState,
                    onPick = onPick,
                    onDownload = onDownload,
                    onCancelDownload = onCancelDownload,
                    onOpen = onOpen,
                    onSendNext = onSendNext,
                    onReset = onResetImport
                )

                AppScreen.SETTINGS -> SettingsScreen(
                    language = languageMode,
                    theme = themeMode,
                    storageBytes = storageBytes,
                    storageFiles = storageFiles,
                    onLanguageChange = onLanguage,
                    onThemeChange = onTheme,
                    onClearFiles = onClearFiles,
                    onShowHelp = onShowHelp,
                    onOpenRepo = onOpenRepo
                )
            }
        }
    }

    if (showHelp) {
        HelpDialog(onDismiss = onCloseHelp)
    }
}
