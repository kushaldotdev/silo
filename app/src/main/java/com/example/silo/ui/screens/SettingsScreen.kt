package com.example.silo.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.silo.BuildConfig
import com.example.silo.R
import com.example.silo.data.preferences.CollectionsPreferences
import com.example.silo.data.preferences.DownloadPreferences
import com.example.silo.data.preferences.PlaybackPreferences
import com.example.silo.data.preferences.SubscriptionsPreferences
import com.example.silo.data.preferences.ThemePreferences
import com.example.silo.ui.theme.SiloThemeOption
import com.example.silo.data.sync.SyncLogEntry
import com.example.silo.data.sync.SyncState
import com.example.silo.ui.components.GlassCard
import com.example.silo.ui.components.SiloButton
import com.example.silo.ui.components.SiloButtonSize
import com.example.silo.ui.components.SiloButtonVariant
import com.example.silo.ui.components.SiloChip
import com.example.silo.ui.components.SiloIconButton
import com.example.silo.ui.components.SiloIconButtonSize
import com.example.silo.ui.components.SiloSnackbarHost
import com.example.silo.ui.components.SiloTopAppBar
import com.example.silo.ui.components.SiloSwitch
import com.example.silo.ui.components.NotificationBellAction
import com.example.silo.ui.components.MnNoteBox
import com.example.silo.ui.components.NoteBoxVariant
import com.example.silo.ui.theme.SiloColors
import com.example.silo.ui.theme.SiloIconSize
import com.example.silo.ui.theme.SiloShapes
import com.example.silo.ui.theme.SiloSizes
import com.example.silo.ui.theme.SiloSpacing
import com.example.silo.ui.theme.tabular
import com.example.silo.ui.utils.UiUtils
import com.example.silo.data.backup.BackupJobState
import com.example.silo.data.backup.ExportImportState
import com.example.silo.data.backup.ImportInspectionState
import com.example.silo.data.backup.LibraryRepairUiState
import com.example.silo.data.backup.MigrationState
import com.example.silo.data.backup.MissingDownloadAction
import com.example.silo.data.backup.OrphanFile
import com.example.silo.service.BackupService
import com.example.silo.ui.viewmodel.ExportImportViewModel
import com.example.silo.ui.viewmodel.LocalBackupInfo
import com.example.silo.updates.UpdateState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: ExportImportViewModel = hiltViewModel(),
    reselectCount: Int = 0,
    onNavigateToStatistics: () -> Unit = {},
    onNavigateToNotifications: () -> Unit = {}
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val backupJobState by viewModel.backupJobState.collectAsStateWithLifecycle()
    val exportOptions by viewModel.exportOptions.collectAsStateWithLifecycle()
    val backupPreview by viewModel.backupPreview.collectAsStateWithLifecycle()
    val existingLibrary by viewModel.existingLibrary.collectAsStateWithLifecycle()
    val repairUiState by viewModel.repairUiState.collectAsStateWithLifecycle()
    val importInspection by viewModel.importInspection.collectAsStateWithLifecycle()
    val isBackupBusy = state is ExportImportState.InProgress ||
        backupJobState is BackupJobState.InProgress ||
        importInspection is ImportInspectionState.Inspecting
    val context = LocalContext.current
    val applicationContext = context.applicationContext
    val downloadPreferences = remember { DownloadPreferences(applicationContext) }
    val subscriptionsPreferences = remember { SubscriptionsPreferences(applicationContext) }
    val collectionsPreferences = remember { CollectionsPreferences(applicationContext) }
    val playbackPreferences = remember { PlaybackPreferences(applicationContext) }
    val themePreferences = remember { ThemePreferences(applicationContext) }
    val activeTheme by themePreferences.themeOption.collectAsStateWithLifecycle(
        initialValue = ThemePreferences.DEFAULT_THEME
    )
    val scrollState = rememberScrollState()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    val downloadFolder by viewModel.downloadFolder.collectAsStateWithLifecycle()
    val migrationState by viewModel.migrationState.collectAsStateWithLifecycle()
    val orphanFiles by viewModel.orphanFiles.collectAsStateWithLifecycle()
    val isScanningOrphans by viewModel.isScanningOrphans.collectAsStateWithLifecycle()
    var hasScannedOrphans by remember { mutableStateOf(false) }
    var showBrokenFilesDialog by remember { mutableStateOf(false) }

    LaunchedEffect(migrationState) {
        when (val s = migrationState) {
            is MigrationState.Success -> {
                if (s.movedCount > 0) {
                    snackbarHostState.showSnackbar("Download folder migrated: moved ${s.movedCount} files")
                } else {
                    snackbarHostState.showSnackbar("Download location updated successfully")
                }
                viewModel.resetMigrationState()
            }
            is MigrationState.Error -> {
                snackbarHostState.showSnackbar("Migration failed: ${s.message}")
                viewModel.resetMigrationState()
            }
            else -> {}
        }
    }

    val defaultDownloadsPath = remember {
        try {
            File(
                android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS),
                "Silo"
            ).absolutePath
        } catch (_: Exception) {
            File(context.getExternalFilesDir(null) ?: context.filesDir, "Silo").absolutePath
        }
    }

    var customInput by remember(downloadFolder) {
        mutableStateOf(downloadFolder.ifEmpty { defaultDownloadsPath })
    }

    var showUnsupportedPathDialog by remember { mutableStateOf(false) }
    var unsupportedPathMessage by remember { mutableStateOf("") }

    var showRepairDetailsDialog by remember { mutableStateOf(false) }

    var showLocalRestoreDialog by remember { mutableStateOf(false) }
    var localRestoreIncludeMedia by remember { mutableStateOf(false) }
    var localBackupToRestore by remember { mutableStateOf<LocalBackupInfo?>(null) }

    var showLocalDeleteDialog by remember { mutableStateOf(false) }
    var localBackupToDelete by remember { mutableStateOf<LocalBackupInfo?>(null) }

    var showStoragePermissionDialog by remember { mutableStateOf(false) }
    var pendingStorageAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME &&
                showStoragePermissionDialog &&
                !requiresAllFilesAccess(context, downloadFolder)
            ) {
                showStoragePermissionDialog = false
                val action = pendingStorageAction
                pendingStorageAction = null
                action?.invoke()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun runWithStoragePermission(action: () -> Unit) {
        if (requiresAllFilesAccess(context, downloadFolder)) {
            pendingStorageAction = action
            showStoragePermissionDialog = true
        } else {
            action()
        }
    }

    var lastHandledReselectCount by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(reselectCount) {
        if (reselectCount > lastHandledReselectCount) {
            lastHandledReselectCount = reselectCount
            focusManager.clearFocus()
            showBrokenFilesDialog = false
            showUnsupportedPathDialog = false
            showRepairDetailsDialog = false
            showLocalRestoreDialog = false
            showLocalDeleteDialog = false
            showStoragePermissionDialog = false
            pendingStorageAction = null
            if (scrollState.value > 0) {
                scrollState.animateScrollTo(0)
            }
        }
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        uri?.let {
            val path = getPathFromUri(context, it)
            if (path != null) {
                customInput = path
            } else {
                unsupportedPathMessage = "Could not resolve absolute path from selected folder. Please enter it manually."
                showUnsupportedPathDialog = true
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri: Uri? ->
        uri?.let {
            viewModel.exportToFile(it)
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            viewModel.inspectImportFile(it)
        }
    }

    Scaffold(
        topBar = {
            SiloTopAppBar(
                title = "Settings",
                subtitle = "App preferences & data management",
                actions = {
                    NotificationBellAction(onClick = onNavigateToNotifications)
                }
            )
        },
        snackbarHost = { SiloSnackbarHost(snackbarHostState) },
        containerColor = SiloColors.Background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    focusManager.clearFocus()
                }
                .verticalScroll(scrollState)
                .padding(
                    horizontal = SiloSpacing.ScreenHorizontal,
                    vertical = SiloSpacing.md
                ),
            verticalArrangement = Arrangement.spacedBy(SiloSpacing.GroupGap)
        ) {
            // =========================================================================
            // 0. APPEARANCE (THEME & LIVE PREVIEW)
            // =========================================================================
            SettingsSectionHeader(
                title = "Appearance",
                iconRes = R.drawable.ic_mn_sliders,
                subtitle = "Theme palette & live preview"
            )

            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(SiloSpacing.CardPadding),
                    verticalArrangement = Arrangement.spacedBy(SiloSpacing.md)
                ) {
                    ThemeLivePreviewCard(theme = activeTheme)

                    Column(verticalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap)) {
                        SiloThemeOption.entries.forEach { option ->
                            ThemeOptionRow(
                                option = option,
                                selected = option == activeTheme,
                                onSelect = {
                                    coroutineScope.launch {
                                        themePreferences.setTheme(option)
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // =========================================================================
            // 1. DOWNLOADS & NETWORK
            // =========================================================================
            SettingsSectionHeader(
                title = "Downloads & Network",
                iconRes = R.drawable.ic_mn_download,
                subtitle = "Storage directory, resolution defaults & concurrency"
            )

            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(SiloSpacing.CardPadding),
                    verticalArrangement = Arrangement.spacedBy(SiloSpacing.md)
                ) {
                    MnNoteBox(
                        title = "Downloads & Storage Rules",
                        variant = NoteBoxVariant.STANDARD,
                        iconPainter = painterResource(R.drawable.ic_mn_download)
                    ) {
                        Text(
                            "Configure storage destination, stream resolution defaults, and background network concurrency limits."
                        )
                    }

                    // Download Storage Location
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mn_folder),
                            contentDescription = null,
                            tint = SiloColors.Accent,
                            modifier = Modifier.size(SiloIconSize.Default)
                        )
                        Spacer(Modifier.width(SiloSpacing.InlineGap))
                        Text(
                            "Download Location",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = SiloColors.TextPrimary
                        )
                    }

                    Text(
                        "Directory where video and audio files are stored locally.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SiloColors.TextSecondary
                    )

                    OutlinedTextField(
                        value = customInput,
                        onValueChange = { customInput = it },
                        label = { Text("Storage Directory") },
                        singleLine = true,
                        trailingIcon = {
                            IconButton(onClick = { folderPickerLauncher.launch(null) }) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_folder_add),
                                    contentDescription = "Choose Folder",
                                    tint = SiloColors.Accent,
                                    modifier = Modifier.size(SiloIconSize.Action)
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = customTextFieldColors(),
                        shape = SiloShapes.Card
                    )

                    SiloButton(
                        text = "Apply Location",
                        onClick = {
                            val targetDir = File(customInput)
                            var isSupported = false
                            try {
                                if (!targetDir.exists()) {
                                    targetDir.mkdirs()
                                }
                                isSupported = targetDir.exists() && targetDir.canWrite()
                                if (isSupported) {
                                    val testFile = File(targetDir, ".tmp_write_test")
                                    if (testFile.createNewFile()) {
                                        testFile.delete()
                                    } else {
                                        isSupported = false
                                    }
                                }
                            } catch (_: Exception) {
                                isSupported = false
                            }

                            if (isSupported) {
                                viewModel.startDownloadFolderMigration(customInput)
                            } else {
                                unsupportedPathMessage = "The folder path '$customInput' is not writable or supported. On Android 10+ (API 29+), writing to public system directories is restricted. Please select an app-accessible directory."
                                showUnsupportedPathDialog = true
                            }
                        },
                        variant = SiloButtonVariant.Primary,
                        size = SiloButtonSize.Standard,
                        fullWidth = true
                    )

                    HorizontalDivider(color = SiloColors.Border, thickness = 1.dp)

                    // Default Quality Dropdown
                    val defaultResolution by downloadPreferences.defaultResolution.collectAsStateWithLifecycle(
                        initialValue = DownloadPreferences.DEFAULT_RESOLUTION
                    )
                    val resolutionOptions = listOf("1080p", "720p", "480p", "360p", "Audio")
                    var resolutionExpanded by remember { mutableStateOf(false) }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mn_video),
                            contentDescription = null,
                            tint = SiloColors.Accent,
                            modifier = Modifier.size(SiloIconSize.Default)
                        )
                        Spacer(Modifier.width(SiloSpacing.InlineGap))
                        Text(
                            "Default Download Quality",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = SiloColors.TextPrimary
                        )
                    }

                    ExposedDropdownMenuBox(
                        expanded = resolutionExpanded,
                        onExpandedChange = { resolutionExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = defaultResolution,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Quality Preset") },
                            trailingIcon = {
                                Icon(
                                    painter = painterResource(if (resolutionExpanded) R.drawable.ic_mn_chevron_up else R.drawable.ic_mn_chevron_down),
                                    contentDescription = null,
                                    tint = SiloColors.TextSecondary,
                                    modifier = Modifier.size(SiloIconSize.Small)
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(
                                    ExposedDropdownMenuAnchorType.PrimaryNotEditable,
                                    enabled = true
                                ),
                            colors = customTextFieldColors(),
                            shape = SiloShapes.Card,
                            singleLine = true
                        )
                        ExposedDropdownMenu(
                            expanded = resolutionExpanded,
                            onDismissRequest = { resolutionExpanded = false },
                            containerColor = SiloColors.Card
                        ) {
                            resolutionOptions.forEach { option ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            option,
                                            color = if (option == defaultResolution) SiloColors.Accent else SiloColors.TextPrimary
                                        )
                                    },
                                    onClick = {
                                        coroutineScope.launch {
                                            downloadPreferences.setDefaultResolution(option)
                                        }
                                        resolutionExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = SiloColors.Border, thickness = 1.dp)

                    // Max Concurrent Downloads Control (1-5)
                    val maxConcurrent by downloadPreferences.maxConcurrentDownloads.collectAsStateWithLifecycle(
                        initialValue = DownloadPreferences.DEFAULT_MAX
                    )
                    val maxConcurrentOptions = listOf(1, 2, 3, 4, 5)
                    var maxConcurrentExpanded by remember { mutableStateOf(false) }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mn_sliders),
                            contentDescription = null,
                            tint = SiloColors.Accent,
                            modifier = Modifier.size(SiloIconSize.Default)
                        )
                        Spacer(Modifier.width(SiloSpacing.InlineGap))
                        Text(
                            "Max Concurrent Downloads",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = SiloColors.TextPrimary
                        )
                    }

                    Text(
                        "Number of simultaneous background network download streams (1–5).",
                        style = MaterialTheme.typography.bodySmall,
                        color = SiloColors.TextSecondary
                    )

                    ExposedDropdownMenuBox(
                        expanded = maxConcurrentExpanded,
                        onExpandedChange = { maxConcurrentExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = when (maxConcurrent) {
                                1 -> "1 stream (Minimal bandwidth)"
                                2 -> "2 parallel (Default)"
                                5 -> "5 parallel (Maximum)"
                                else -> "$maxConcurrent parallel streams"
                            },
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Concurrency Limit") },
                            trailingIcon = {
                                Icon(
                                    painter = painterResource(if (maxConcurrentExpanded) R.drawable.ic_mn_chevron_up else R.drawable.ic_mn_chevron_down),
                                    contentDescription = null,
                                    tint = SiloColors.TextSecondary,
                                    modifier = Modifier.size(SiloIconSize.Small)
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(
                                    ExposedDropdownMenuAnchorType.PrimaryNotEditable,
                                    enabled = true
                                ),
                            colors = customTextFieldColors(),
                            shape = SiloShapes.Card,
                            singleLine = true
                        )
                        ExposedDropdownMenu(
                            expanded = maxConcurrentExpanded,
                            onDismissRequest = { maxConcurrentExpanded = false },
                            containerColor = SiloColors.Card
                        ) {
                            maxConcurrentOptions.forEach { option ->
                                val label = when (option) {
                                    1 -> "1 stream (Minimal bandwidth)"
                                    2 -> "2 parallel (Default)"
                                    3 -> "3 parallel streams"
                                    4 -> "4 parallel streams"
                                    5 -> "5 parallel (Maximum)"
                                    else -> "$option parallel"
                                }
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            label,
                                            color = if (option == maxConcurrent) SiloColors.Accent else SiloColors.TextPrimary
                                        )
                                    },
                                    onClick = {
                                        coroutineScope.launch {
                                            downloadPreferences.setMaxConcurrentDownloads(option)
                                        }
                                        maxConcurrentExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // =========================================================================
            // 2. PREFERENCES
            // =========================================================================
            SettingsSectionHeader(
                title = "Preferences",
                iconRes = R.drawable.ic_mn_sliders,
                subtitle = "Shorts filtering, collections layout & playback rules"
            )

            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(SiloSpacing.CardPadding),
                    verticalArrangement = Arrangement.spacedBy(SiloSpacing.md)
                ) {
                    MnNoteBox(
                        title = "Display & Playback Preferences",
                        variant = NoteBoxVariant.STANDARD,
                        iconPainter = painterResource(R.drawable.ic_mn_sliders)
                    ) {
                        Text(
                            "Customize feed content filtering, default collection layouts, and video playback thresholds."
                        )
                    }

                    // Show Shorts toggle
                    val showShorts by subscriptionsPreferences.showShorts.collectAsStateWithLifecycle(
                        initialValue = SubscriptionsPreferences.DEFAULT_SHOW_SHORTS
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                coroutineScope.launch {
                                    subscriptionsPreferences.setShowShorts(!showShorts)
                                }
                            },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_youtube),
                                    contentDescription = null,
                                    tint = SiloColors.Accent,
                                    modifier = Modifier.size(SiloIconSize.Default)
                                )
                                Spacer(Modifier.width(SiloSpacing.InlineGap))
                                Text(
                                    "Show YouTube Shorts",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = SiloColors.TextPrimary
                                )
                            }
                            Spacer(Modifier.height(SiloSpacing.xxs))
                            Text(
                                "Include short-form videos in subscriptions and channel feeds",
                                style = MaterialTheme.typography.bodySmall,
                                color = SiloColors.TextSecondary
                            )
                        }
                        Spacer(Modifier.width(SiloSpacing.md))
                        SiloSwitch(
                            checked = showShorts,
                            onCheckedChange = { checked ->
                                coroutineScope.launch {
                                    subscriptionsPreferences.setShowShorts(checked)
                                }
                            },
                            modifier = Modifier,
                            label = "Show YouTube Shorts"
                        )
                    }

                    HorizontalDivider(color = SiloColors.Border, thickness = 1.dp)

                    // Collections View Mode toggle
                    val collectionsViewMode by collectionsPreferences.viewMode.collectAsStateWithLifecycle(
                        initialValue = CollectionsPreferences.DEFAULT_VIEW_MODE
                    )
                    val isGrid = collectionsViewMode.equals("GRID", ignoreCase = true)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    painter = painterResource(if (isGrid) R.drawable.ic_mn_grid else R.drawable.ic_mn_list),
                                    contentDescription = null,
                                    tint = SiloColors.Accent,
                                    modifier = Modifier.size(SiloIconSize.Default)
                                )
                                Spacer(Modifier.width(SiloSpacing.InlineGap))
                                Text(
                                    "Collections Layout",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = SiloColors.TextPrimary
                                )
                            }
                            Spacer(Modifier.height(SiloSpacing.xxs))
                            Text(
                                "Default view for media collections (${if (isGrid) "Grid" else "List"})",
                                style = MaterialTheme.typography.bodySmall,
                                color = SiloColors.TextSecondary
                            )
                        }

                        Spacer(Modifier.width(SiloSpacing.md))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.sm)
                        ) {
                            SiloChip(
                                label = "Grid",
                                selected = isGrid,
                                onClick = {
                                    coroutineScope.launch {
                                        collectionsPreferences.setViewMode("GRID")
                                    }
                                }
                            )
                            SiloChip(
                                label = "List",
                                selected = !isGrid,
                                onClick = {
                                    coroutineScope.launch {
                                        collectionsPreferences.setViewMode("LIST")
                                    }
                                }
                            )
                        }
                    }

                    HorizontalDivider(color = SiloColors.Border, thickness = 1.dp)

                    // Show Full Titles toggle
                    val fullTitles by collectionsPreferences.fullTitles.collectAsStateWithLifecycle(
                        initialValue = CollectionsPreferences.DEFAULT_FULL_TITLES
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                coroutineScope.launch {
                                    collectionsPreferences.setFullTitles(!fullTitles)
                                }
                            },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_video),
                                    contentDescription = null,
                                    tint = SiloColors.Accent,
                                    modifier = Modifier.size(SiloIconSize.Default)
                                )
                                Spacer(Modifier.width(SiloSpacing.InlineGap))
                                Text(
                                    "Always Show Full Titles",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = SiloColors.TextPrimary
                                )
                            }
                            Spacer(Modifier.height(SiloSpacing.xxs))
                            Text(
                                "Display complete video titles without 2-line truncation",
                                style = MaterialTheme.typography.bodySmall,
                                color = SiloColors.TextSecondary
                            )
                        }

                        Spacer(Modifier.width(SiloSpacing.md))

                        SiloSwitch(
                            checked = fullTitles,
                            onCheckedChange = { checked ->
                                coroutineScope.launch {
                                    collectionsPreferences.setFullTitles(checked)
                                }
                            },
                            modifier = Modifier,
                            label = "Always Show Full Titles"
                        )
                    }

                    HorizontalDivider(color = SiloColors.Border, thickness = 1.dp)

                    // Auto-mark as Watched switch
                    val autoMarkWatched by playbackPreferences.autoMarkWatched.collectAsStateWithLifecycle(
                        initialValue = PlaybackPreferences.DEFAULT_AUTO_MARK_WATCHED
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                coroutineScope.launch {
                                    playbackPreferences.setAutoMarkWatched(!autoMarkWatched)
                                }
                            },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_watched),
                                    contentDescription = null,
                                    tint = SiloColors.Accent,
                                    modifier = Modifier.size(SiloIconSize.Default)
                                )
                                Spacer(Modifier.width(SiloSpacing.InlineGap))
                                Text(
                                    "Auto-mark as Watched",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = SiloColors.TextPrimary
                                )
                            }
                            Spacer(Modifier.height(SiloSpacing.xxs))
                            Text(
                                "Automatically mark videos as watched when ≤ 2 minutes remain (at least 80% for short videos).",
                                style = MaterialTheme.typography.bodySmall,
                                color = SiloColors.TextSecondary
                            )
                        }
                        Spacer(Modifier.width(SiloSpacing.md))
                        SiloSwitch(
                            checked = autoMarkWatched,
                            onCheckedChange = { checked ->
                                coroutineScope.launch {
                                    playbackPreferences.setAutoMarkWatched(checked)
                                }
                            },
                            modifier = Modifier,
                            label = "Auto-mark as Watched"
                        )
                    }

                }
            }

            // =========================================================================
            // 3. DATA MANAGEMENT & STORAGE
            // =========================================================================
            SettingsSectionHeader(
                title = "Data Management & Storage",
                iconRes = R.drawable.ic_mn_file,
                subtitle = "Backups, library repair, broken files & statistics"
            )

            // App Statistics Quick Entry Card
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = onNavigateToStatistics
            ) {
                Row(
                    modifier = Modifier.padding(SiloSpacing.CardPadding),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(SiloSizes.RowDefault)
                                .clip(SiloShapes.Control)
                                .background(SiloColors.AccentDeep),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_mn_chart),
                                contentDescription = null,
                                tint = SiloColors.Accent,
                                modifier = Modifier.size(SiloIconSize.Action)
                            )
                        }
                        Spacer(Modifier.width(SiloSpacing.md))
                        Column {
                            Text(
                                "App Statistics",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = SiloColors.TextPrimary
                            )
                            Text(
                                "Storage usage meters, watch metrics & library breakdown",
                                style = MaterialTheme.typography.bodySmall,
                                color = SiloColors.TextSecondary
                            )
                        }
                    }

                    Icon(
                        painter = painterResource(R.drawable.ic_mn_chevron_right),
                        contentDescription = "Navigate",
                        tint = SiloColors.TextSecondary,
                        modifier = Modifier.size(SiloIconSize.Default)
                    )
                }
            }

            // Backup & Restore Card
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(SiloSpacing.CardPadding),
                    verticalArrangement = Arrangement.spacedBy(SiloSpacing.md)
                ) {
                    Text(
                        "Backup & Restore",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = SiloColors.TextPrimary
                    )

                    Text(
                        "Export complete database records and media files into a ZIP archive, or restore from a previously exported archive.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SiloColors.TextSecondary
                    )

                    MnNoteBox(
                        title = "Backup & Restore Explanations",
                        variant = NoteBoxVariant.STANDARD,
                        iconPainter = painterResource(R.drawable.ic_mn_file)
                    ) {
                        Text("• Export runs in the background with a persistent notification so it won't stop if you minimize the app.")
                        Spacer(Modifier.height(4.dp))
                        Text("• If you turn off 'Downloaded Videos & Audio', only your download list & URLs are exported so you can re-download them from the internet later.")
                        Spacer(Modifier.height(4.dp))
                        Text("• Import warns before overwriting existing data and restores records & media.")
                    }

                    // Inline Export Contents Preview & Toggles (no popup on click)
                    Surface(
                        shape = SiloShapes.Control,
                        color = SiloColors.Raised,
                        border = BorderStroke(SiloSizes.Hairline, SiloColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(SiloSpacing.CardPaddingCompact),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                "What will be exported",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = SiloColors.TextPrimary
                            )

                            // Mandatory item: Core Library & Download List
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        "Library & Download List",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = SiloColors.TextPrimary
                                    )
                                    val coreText = backupPreview?.let {
                                        "${it.videoCount} videos, ${it.downloadCount} download records (re-downloadable from internet)"
                                    } ?: "Videos, URLs & download list (re-downloadable)"
                                    Text(
                                        coreText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SiloColors.TextSecondary
                                    )
                                }
                                Surface(
                                    shape = SiloShapes.Keycap,
                                    color = SiloColors.Accent.copy(alpha = 0.15f),
                                    border = BorderStroke(SiloSizes.Hairline, SiloColors.Accent.copy(alpha = 0.4f))
                                ) {
                                    Text(
                                        "Mandatory",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = SiloColors.Accent,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            HorizontalDivider(color = SiloColors.Border.copy(alpha = 0.5f), thickness = 1.dp)

                            // Toggle 1: Downloaded Videos & Audio
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !isBackupBusy) {
                                        viewModel.setExportIncludeMedia(!exportOptions.includeMedia)
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        "Downloaded Videos & Audio",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = SiloColors.TextPrimary
                                    )
                                    val mediaSub = backupPreview?.let { p ->
                                        if (exportOptions.includeMedia) {
                                            "${p.mediaFileCount} files • ${BackupService.formatBytes(p.mediaSizeBytes)}"
                                        } else {
                                            "Off: Only download list exported (can re-download from internet)"
                                        }
                                    } ?: "Include actual video & audio files"
                                    Text(
                                        mediaSub,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (exportOptions.includeMedia) SiloColors.Accent else SiloColors.TextSecondary
                                    )
                                }
                                SiloSwitch(
                                    checked = exportOptions.includeMedia,
                                    onCheckedChange = { viewModel.setExportIncludeMedia(it) },
                                    enabled = !isBackupBusy,
                                    label = "Include downloaded videos and audio"
                                )
                            }

                            // Toggle 2: Watch History & Stats
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !isBackupBusy) {
                                        viewModel.setExportIncludeHistory(!exportOptions.includeHistory)
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        "Watch History & Statistics",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = SiloColors.TextPrimary
                                    )
                                    Text(
                                        backupPreview?.let { "${it.historyCount} history entries & watch sessions" } ?: "Resume positions & stats",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SiloColors.TextSecondary
                                    )
                                }
                                SiloSwitch(
                                    checked = exportOptions.includeHistory,
                                    onCheckedChange = { viewModel.setExportIncludeHistory(it) },
                                    enabled = !isBackupBusy,
                                    label = "Include watch history and statistics"
                                )
                            }

                            // Toggle 3: Folders & Playlists
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !isBackupBusy) {
                                        viewModel.setExportIncludeFoldersAndPlaylists(!exportOptions.includeFoldersAndPlaylists)
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        "Folders & Playlists",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = SiloColors.TextPrimary
                                    )
                                    Text(
                                        backupPreview?.let { "${it.folderCount} folders, ${it.playlistCount} playlists" } ?: "Custom folders & playlists",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SiloColors.TextSecondary
                                    )
                                }
                                SiloSwitch(
                                    checked = exportOptions.includeFoldersAndPlaylists,
                                    onCheckedChange = { viewModel.setExportIncludeFoldersAndPlaylists(it) },
                                    enabled = !isBackupBusy,
                                    label = "Include folders and playlists"
                                )
                            }

                            // Toggle 4: Subscriptions
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !isBackupBusy) {
                                        viewModel.setExportIncludeSubscriptions(!exportOptions.includeSubscriptions)
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        "Subscriptions",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = SiloColors.TextPrimary
                                    )
                                    Text(
                                        backupPreview?.let { "${it.subscriptionCount} channels & playlists" } ?: "Channel & playlist subscriptions",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SiloColors.TextSecondary
                                    )
                                }
                                SiloSwitch(
                                    checked = exportOptions.includeSubscriptions,
                                    onCheckedChange = { viewModel.setExportIncludeSubscriptions(it) },
                                    enabled = !isBackupBusy,
                                    label = "Include subscriptions"
                                )
                            }

                            // Toggle 5: App Preferences & Link History
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !isBackupBusy) {
                                        viewModel.setExportIncludePreferencesAndLinks(!exportOptions.includePreferencesAndLinks)
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        "Preferences & Link History",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = SiloColors.TextPrimary
                                    )
                                    Text(
                                        backupPreview?.let { "${it.linkHistoryCount} extracted links & app settings" } ?: "Playback & download preferences",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SiloColors.TextSecondary
                                    )
                                }
                                SiloSwitch(
                                    checked = exportOptions.includePreferencesAndLinks,
                                    onCheckedChange = { viewModel.setExportIncludePreferencesAndLinks(it) },
                                    enabled = !isBackupBusy,
                                    label = "Include preferences and link history"
                                )
                            }

                            HorizontalDivider(color = SiloColors.Border.copy(alpha = 0.5f), thickness = 1.dp)

                            val estimatedTotal = remember(backupPreview, exportOptions.includeMedia) {
                                val preview = backupPreview
                                if (preview == null) {
                                    "Calculating..."
                                } else {
                                    val total = preview.estimatedMetadataBytes + if (exportOptions.includeMedia) preview.mediaSizeBytes else 0L
                                    "~${BackupService.formatBytes(total)}"
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Estimated Export Size",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SiloColors.TextSecondary
                                )
                                Text(
                                    estimatedTotal,
                                    style = MaterialTheme.typography.labelMedium.tabular().copy(fontWeight = FontWeight.SemiBold),
                                    color = SiloColors.Accent
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SiloButton(
                            text = "Export Backup",
                            onClick = {
                                val fileName = if (exportOptions.includeMedia) "Silo_Backup.zip" else "Silo_Metadata_Backup.zip"
                                exportLauncher.launch(fileName)
                            },
                            enabled = !isBackupBusy,
                            variant = SiloButtonVariant.Primary,
                            size = SiloButtonSize.Small,
                            modifier = Modifier.weight(1f),
                            leadingIcon = {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_cloud_up),
                                    contentDescription = null,
                                    modifier = Modifier.size(SiloIconSize.Small)
                                )
                            }
                        )

                        SiloButton(
                            text = "Import Backup",
                            onClick = {
                                runWithStoragePermission {
                                    importLauncher.launch(arrayOf("application/zip"))
                                }
                            },
                            enabled = !isBackupBusy,
                            variant = SiloButtonVariant.Secondary,
                            size = SiloButtonSize.Small,
                            modifier = Modifier.weight(1f),
                            leadingIcon = {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_cloud_down),
                                    contentDescription = null,
                                    modifier = Modifier.size(SiloIconSize.Small)
                                )
                            }
                        )
                    }

                    // Quick 1-tap Local Backup button when download folder is configured
                    if (downloadFolder.isNotEmpty()) {
                        SiloButton(
                            text = "Quick Save to Local Backup Folder",
                            onClick = {
                                runWithStoragePermission {
                                    viewModel.createLocalBackup()
                                }
                            },
                            enabled = !isBackupBusy,
                            variant = SiloButtonVariant.Secondary,
                            size = SiloButtonSize.Small,
                            fullWidth = true,
                            leadingIcon = {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_file),
                                    contentDescription = null,
                                    modifier = Modifier.size(SiloIconSize.Small)
                                )
                            }
                        )
                    }

                    // Persistent Background Backup & Restore Progress / Feedback
                    when (val jobState = backupJobState) {
                        is BackupJobState.InProgress -> {
                            val p = jobState.progress
                            val percent = (p.progress * 100).toInt().coerceIn(0, 100)
                            Spacer(Modifier.height(4.dp))
                            Surface(
                                shape = SiloShapes.Control,
                                color = SiloColors.Raised,
                                border = BorderStroke(SiloSizes.Hairline, SiloColors.Accent.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(SiloSpacing.CardPaddingCompact),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            p.stage,
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                            color = SiloColors.Accent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                                        )
                                        Text(
                                            "$percent%",
                                            style = MaterialTheme.typography.bodySmall.tabular().copy(fontWeight = FontWeight.SemiBold),
                                            color = SiloColors.Accent
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { p.progress },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(SiloSpacing.sm)
                                            .clip(SiloShapes.Keycap),
                                        color = SiloColors.Accent,
                                        trackColor = SiloColors.ProgressTrack
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val dataText = if (p.totalBytes > 0L) {
                                            "${BackupService.formatBytes(p.bytesProcessed)} / ${BackupService.formatBytes(p.totalBytes)} processed"
                                        } else {
                                            "Preparing..."
                                        }
                                        Text(
                                            dataText,
                                            style = MaterialTheme.typography.labelSmall.tabular(),
                                            color = SiloColors.TextSecondary
                                        )
                                        TextButton(
                                            onClick = { viewModel.cancelBackupJob() },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                        ) {
                                            Text("Cancel", style = MaterialTheme.typography.labelSmall, color = SiloColors.Destructive)
                                        }
                                    }
                                }
                            }
                        }
                        is BackupJobState.Success -> {
                            Surface(
                                shape = SiloShapes.Control,
                                color = SiloColors.Raised,
                                border = BorderStroke(SiloSizes.Hairline, SiloColors.Success.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(SiloSpacing.CardPaddingCompact),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_mn_check_circle),
                                        contentDescription = null,
                                        tint = SiloColors.Success,
                                        modifier = Modifier.size(SiloIconSize.Default)
                                    )
                                    Spacer(Modifier.width(SiloSpacing.InlineGap))
                                    Text(
                                        jobState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SiloColors.TextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { viewModel.resetBackupJobState() },
                                        modifier = Modifier.size(SiloSizes.IconBox)
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_mn_close),
                                            contentDescription = "Close",
                                            tint = SiloColors.TextSecondary,
                                            modifier = Modifier.size(SiloIconSize.Small)
                                        )
                                    }
                                }
                            }
                        }
                        is BackupJobState.Error -> {
                            Surface(
                                shape = SiloShapes.Control,
                                color = SiloColors.Raised,
                                border = BorderStroke(SiloSizes.Hairline, SiloColors.Destructive.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(SiloSpacing.CardPaddingCompact),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_mn_warning),
                                        contentDescription = null,
                                        tint = SiloColors.Destructive,
                                        modifier = Modifier.size(SiloIconSize.Default)
                                    )
                                    Spacer(Modifier.width(SiloSpacing.InlineGap))
                                    Text(
                                        jobState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SiloColors.Destructive,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { viewModel.resetBackupJobState() },
                                        modifier = Modifier.size(SiloSizes.IconBox)
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_mn_close),
                                            contentDescription = "Close",
                                            tint = SiloColors.Destructive,
                                            modifier = Modifier.size(SiloIconSize.Small)
                                        )
                                    }
                                }
                            }
                        }
                        BackupJobState.Idle -> {
                            if (importInspection is ImportInspectionState.Inspecting) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = SiloColors.Accent
                                    )
                                    Text(
                                        "Inspecting backup archive...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SiloColors.Accent
                                    )
                                }
                            } else if (importInspection is ImportInspectionState.Error) {
                                Text(
                                    (importInspection as ImportInspectionState.Error).message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SiloColors.Destructive
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = SiloColors.Border, thickness = 1.dp)

                    // Auto-Backup Settings
                    Text(
                        "Auto-Backup Settings",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = SiloColors.TextPrimary
                    )

                    MnNoteBox(
                        title = "Metadata & Download List Only",
                        variant = NoteBoxVariant.STANDARD,
                        iconPainter = painterResource(R.drawable.ic_mn_file)
                    ) {
                        Text("Auto-backup only saves small metadata files (your library, download list & URLs, history, folders, playlists, subscriptions, and settings) so it won't fill up your phone's storage. Downloaded video & audio files are excluded and can be re-downloaded from the internet if needed.")
                    }

                    val autoInterval by viewModel.autoBackupIntervalHours.collectAsStateWithLifecycle()
                    val autoIntervalOptions = listOf(0, 6, 12, 24, 168)
                    var autoIntervalExpanded by remember { mutableStateOf(false) }

                    ExposedDropdownMenuBox(
                        expanded = autoIntervalExpanded,
                        onExpandedChange = { autoIntervalExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = when (autoInterval) {
                                0 -> "Disabled (Off)"
                                168 -> "Every 7 days"
                                else -> "Every $autoInterval hours"
                            },
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Auto-backup interval") },
                            trailingIcon = {
                                Icon(
                                    painter = painterResource(if (autoIntervalExpanded) R.drawable.ic_mn_chevron_up else R.drawable.ic_mn_chevron_down),
                                    contentDescription = null,
                                    tint = SiloColors.TextSecondary,
                                    modifier = Modifier.size(SiloIconSize.Small)
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(
                                    ExposedDropdownMenuAnchorType.PrimaryNotEditable,
                                    enabled = true
                                ),
                            colors = customTextFieldColors(),
                            shape = SiloShapes.Card,
                            singleLine = true
                        )
                        ExposedDropdownMenu(
                            expanded = autoIntervalExpanded,
                            onDismissRequest = { autoIntervalExpanded = false },
                            containerColor = SiloColors.Card
                        ) {
                            autoIntervalOptions.forEach { option ->
                                val text = when (option) {
                                    0 -> "Disabled (Off)"
                                    168 -> "Every 7 days"
                                    else -> "Every $option hours"
                                }
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text,
                                            color = if (option == autoInterval) SiloColors.Accent else SiloColors.TextPrimary
                                        )
                                    },
                                    onClick = {
                                        viewModel.setAutoBackupIntervalHours(option)
                                        autoIntervalExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    val nextBackupTime by viewModel.nextBackupTime.collectAsStateWithLifecycle(initialValue = null)
                    var countdownText by remember { mutableStateOf("") }

                    if (autoInterval > 0) {
                        LaunchedEffect(nextBackupTime) {
                            while (true) {
                                val nextTime = nextBackupTime
                                if (nextTime != null && nextTime > 0) {
                                    val diff = nextTime - System.currentTimeMillis()
                                    if (diff <= 0) {
                                        countdownText = "Imminent / Running"
                                    } else {
                                        countdownText = UiUtils.formatDuration(diff / 1000)
                                    }
                                } else {
                                    countdownText = "Disabled"
                                }
                                delay(1000)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = CircleShape,
                                    color = SiloColors.Success,
                                    modifier = Modifier.size(SiloSpacing.sm)
                                ) {}
                                Spacer(Modifier.width(SiloSpacing.InlineGap))
                                Text(
                                    "Auto-Backup: Active",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = SiloColors.Success
                                )
                            }
                            if (nextBackupTime != null && nextBackupTime!! > 0) {
                                Text(
                                    "Next: in $countdownText",
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = SiloColors.TextSecondary
                                )
                            }
                        }
                    }

                    // Local Backups List
                    val localBackups by viewModel.localBackups.collectAsStateWithLifecycle()
                    if (localBackups.isNotEmpty()) {
                        Spacer(Modifier.height(SiloSpacing.xs))
                        Text(
                            "Local Backups Log (Max 3 retained):",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = SiloColors.TextPrimary
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap)) {
                            localBackups.forEach { backup ->
                                val isFull = backup.name.startsWith("backup_full_")
                                val backupType = if (isFull) "Full Backup" else "Metadata"
                                Surface(
                                    shape = SiloShapes.Control,
                                    color = SiloColors.Raised,
                                    border = BorderStroke(SiloSizes.Hairline, SiloColors.Border),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(SiloSpacing.CardPaddingCompact),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            painter = painterResource(if (isFull) R.drawable.ic_mn_video else R.drawable.ic_mn_file),
                                            contentDescription = null,
                                            tint = SiloColors.Accent,
                                            modifier = Modifier.size(SiloIconSize.Action)
                                        )
                                        Spacer(Modifier.width(SiloSpacing.md))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = backup.name,
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                                color = SiloColors.TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val formattedTime = remember(backup.lastModified) {
                                                SimpleDateFormat("MMM d, yyyy, h:mm a", Locale.getDefault()).format(Date(backup.lastModified))
                                            }
                                            Text(
                                                text = "$formattedTime • $backupType • ${viewModel.formatSize(backup.sizeBytes)}",
                                                style = MaterialTheme.typography.labelSmall.tabular(),
                                                color = SiloColors.TextSecondary
                                            )
                                        }
                                        SiloIconButton(
                                            onClick = {
                                                localBackupToRestore = backup
                                                localRestoreIncludeMedia = isFull
                                                showLocalRestoreDialog = true
                                            },
                                            size = SiloIconButtonSize.Small,
                                            enabled = !isBackupBusy,
                                            contentDescription = "Restore backup"
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_mn_history),
                                                contentDescription = null,
                                                tint = SiloColors.Accent,
                                                modifier = Modifier.size(SiloIconSize.Small)
                                            )
                                        }
                                        SiloIconButton(
                                            onClick = {
                                                localBackupToDelete = backup
                                                showLocalDeleteDialog = true
                                            },
                                            size = SiloIconButtonSize.Small,
                                            enabled = !isBackupBusy,
                                            contentDescription = "Delete backup"
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_mn_trash),
                                                contentDescription = null,
                                                tint = SiloColors.Destructive,
                                                modifier = Modifier.size(SiloIconSize.Small)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Unified Library Health & Repair Card (Step-by-Step)
            val missingCount by viewModel.missingDownloadsCount.collectAsStateWithLifecycle()
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                var showRepairHelp by remember { mutableStateOf(false) }
                var showReviewTechnicalDetails by remember { mutableStateOf(false) }
                var showOrphanFileList by remember { mutableStateOf(false) }

                val currentStep = when (repairUiState) {
                    is LibraryRepairUiState.Idle, is LibraryRepairUiState.Checking, is LibraryRepairUiState.Error -> 1
                    is LibraryRepairUiState.Review -> 2
                    is LibraryRepairUiState.Applying, is LibraryRepairUiState.Done -> 3
                }

                Column(
                    modifier = Modifier.padding(SiloSpacing.CardPadding),
                    verticalArrangement = Arrangement.spacedBy(SiloSpacing.md)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                painter = painterResource(R.drawable.ic_mn_repair),
                                contentDescription = null,
                                tint = SiloColors.Accent,
                                modifier = Modifier.size(SiloIconSize.Default)
                            )
                            Spacer(Modifier.width(SiloSpacing.InlineGap))
                            Text(
                                "Library Health & Repair",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = SiloColors.TextPrimary
                            )
                        }
                        Surface(
                            shape = SiloShapes.Keycap,
                            color = SiloColors.Accent.copy(alpha = 0.14f),
                            border = BorderStroke(SiloSizes.Hairline, SiloColors.Accent.copy(alpha = 0.35f))
                        ) {
                            Text(
                                "Step $currentStep of 3",
                                style = MaterialTheme.typography.labelSmall.tabular().copy(fontWeight = FontWeight.SemiBold),
                                color = SiloColors.Accent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Text(
                        "Missing files, moved folders, or leftover files taking up space? Check everything in one place — nothing changes until you confirm.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SiloColors.TextSecondary
                    )

                    // Step indicator bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("1. Check", "2. Choose", "3. Done").forEachIndexed { idx, label ->
                            val stepNum = idx + 1
                            val isActive = currentStep == stepNum
                            val isDone = currentStep > stepNum
                            Surface(
                                shape = SiloShapes.Keycap,
                                color = when {
                                    isActive -> SiloColors.Accent.copy(alpha = 0.18f)
                                    isDone -> SiloColors.Success.copy(alpha = 0.14f)
                                    else -> SiloColors.Raised
                                },
                                border = BorderStroke(
                                    SiloSizes.Hairline,
                                    when {
                                        isActive -> SiloColors.Accent
                                        isDone -> SiloColors.Success.copy(alpha = 0.5f)
                                        else -> SiloColors.Border
                                    }
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal
                                    ),
                                    color = when {
                                        isActive -> SiloColors.Accent
                                        isDone -> SiloColors.Success
                                        else -> SiloColors.TextSecondary
                                    },
                                    modifier = Modifier.padding(vertical = 6.dp, horizontal = 8.dp)
                                )
                            }
                        }
                    }

                    when (val rState = repairUiState) {
                        is LibraryRepairUiState.Idle -> {
                            if (missingCount > 0) {
                                MnNoteBox(
                                    title = "$missingCount Missing File(s) Detected",
                                    variant = NoteBoxVariant.WARNING,
                                    iconPainter = painterResource(R.drawable.ic_mn_warning)
                                ) {
                                    Text("$missingCount downloaded video(s) don't have files on storage. Tap below to re-download or clean them up.")
                                }
                            }

                            SiloButton(
                                text = "Check Library Health",
                                onClick = {
                                    showReviewTechnicalDetails = false
                                    showOrphanFileList = false
                                    viewModel.checkLibraryHealth()
                                },
                                enabled = !isBackupBusy,
                                variant = SiloButtonVariant.Deep,
                                fullWidth = true,
                                leadingIcon = {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_mn_repair),
                                        contentDescription = null,
                                        modifier = Modifier.size(SiloIconSize.Small)
                                    )
                                }
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showRepairHelp = !showRepairHelp }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "How does this work?",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SiloColors.TextSecondary
                                )
                                Icon(
                                    painter = painterResource(if (showRepairHelp) R.drawable.ic_mn_chevron_up else R.drawable.ic_mn_chevron_down),
                                    contentDescription = null,
                                    tint = SiloColors.TextSecondary,
                                    modifier = Modifier.size(SiloIconSize.Small)
                                )
                            }

                            if (showRepairHelp) {
                                MnNoteBox(
                                    title = "What Library Health Checks",
                                    variant = NoteBoxVariant.STANDARD,
                                    iconPainter = painterResource(R.drawable.ic_mn_info)
                                ) {
                                    Text("1. Check: Scans your library and storage folders without changing anything.")
                                    Spacer(Modifier.height(4.dp))
                                    Text("2. Choose: Shows missing downloads, moved files, or leftover files so you pick how to handle each.")
                                    Spacer(Modifier.height(4.dp))
                                    Text("3. Done: Applies only the fixes you selected.")
                                }
                            }
                        }

                        is LibraryRepairUiState.Checking -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "Checking your library & storage...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SiloColors.Accent
                                )
                                Text(
                                    "${(rState.progress * 100).toInt()}%",
                                    style = MaterialTheme.typography.bodySmall.tabular().copy(fontWeight = FontWeight.SemiBold),
                                    color = SiloColors.Accent
                                )
                            }
                            LinearProgressIndicator(
                                progress = { rState.progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(SiloSpacing.sm)
                                    .clip(SiloShapes.Keycap),
                                color = SiloColors.Accent,
                                trackColor = SiloColors.ProgressTrack
                            )
                        }

                        is LibraryRepairUiState.Review -> {
                            val diagnosis = rState.diagnosis
                            val selection = rState.selection

                            if (!diagnosis.hasIssues) {
                                Surface(
                                    shape = SiloShapes.Control,
                                    color = SiloColors.Raised,
                                    border = BorderStroke(SiloSizes.Hairline, SiloColors.Success.copy(alpha = 0.5f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(SiloSpacing.CardPaddingCompact),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_mn_check_circle),
                                            contentDescription = null,
                                            tint = SiloColors.Success,
                                            modifier = Modifier.size(SiloIconSize.Default)
                                        )
                                        Spacer(Modifier.width(SiloSpacing.InlineGap))
                                        Text(
                                            "Everything looks good! Scanned ${diagnosis.filesFound} file(s) — no issues found.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SiloColors.TextPrimary
                                        )
                                    }
                                }
                                SiloButton(
                                    text = "Done",
                                    onClick = { viewModel.resetRepairFlow() },
                                    variant = SiloButtonVariant.Secondary,
                                    fullWidth = true
                                )
                            } else {
                                Text(
                                    "Choose how to fix the issues found:",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = SiloColors.TextPrimary
                                )

                                // 1. Missing downloaded files (re-download or mark online-only)
                                if (diagnosis.missingDownloads.isNotEmpty()) {
                                    Surface(
                                        shape = SiloShapes.Control,
                                        color = SiloColors.Raised,
                                        border = BorderStroke(SiloSizes.Hairline, SiloColors.Accent.copy(alpha = 0.35f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(SiloSpacing.CardPaddingCompact),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                "Missing downloaded files (${diagnosis.missingDownloads.size})",
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = SiloColors.TextPrimary
                                            )
                                            Text(
                                                "These videos are in your download list, but the files are missing from storage.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SiloColors.TextSecondary
                                            )
                                            listOf(
                                                Triple(
                                                    MissingDownloadAction.REDOWNLOAD,
                                                    "Re-download from internet",
                                                    "Queues missing videos to download in the background so you can play them offline again."
                                                ),
                                                Triple(
                                                    MissingDownloadAction.MARK_ONLINE_ONLY,
                                                    "Mark as online-only (don't download)",
                                                    "Keeps your videos & download list intact (marked Canceled so you can re-download later) and clears this warning."
                                                )
                                            ).forEach { (action, label, subtitle) ->
                                                val selected = selection.missingDownloadAction == action
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable {
                                                            viewModel.updateRepairSelection(
                                                                selection.copy(missingDownloadAction = action)
                                                            )
                                                        }
                                                        .padding(vertical = 4.dp),
                                                    verticalAlignment = Alignment.Top
                                                ) {
                                                    RadioButton(
                                                        selected = selected,
                                                        onClick = {
                                                            viewModel.updateRepairSelection(
                                                                selection.copy(missingDownloadAction = action)
                                                            )
                                                        },
                                                        colors = RadioButtonDefaults.colors(
                                                            selectedColor = SiloColors.Accent,
                                                            unselectedColor = SiloColors.TextSecondary
                                                        ),
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                    Spacer(Modifier.width(8.dp))
                                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                        Text(
                                                            label,
                                                            style = MaterialTheme.typography.bodySmall.copy(
                                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                                            ),
                                                            color = if (selected) SiloColors.TextPrimary else SiloColors.TextSecondary
                                                        )
                                                        Text(
                                                            subtitle,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = SiloColors.TextSecondary
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // 2. Moved videos
                                if (diagnosis.reconnectableVideos.isNotEmpty()) {
                                    Surface(
                                        shape = SiloShapes.Control,
                                        color = SiloColors.Raised,
                                        border = BorderStroke(SiloSizes.Hairline, SiloColors.Border),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                viewModel.updateRepairSelection(
                                                    selection.copy(fixMovedPaths = !selection.fixMovedPaths)
                                                )
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(SiloSpacing.CardPaddingCompact),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                Text(
                                                    "Reconnect moved videos (${diagnosis.reconnectableVideos.size})",
                                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                                    color = SiloColors.TextPrimary
                                                )
                                                Text(
                                                    "Found these files on your phone — relink them so they play offline again.",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = SiloColors.TextSecondary
                                                )
                                            }
                                            SiloSwitch(
                                                checked = selection.fixMovedPaths,
                                                onCheckedChange = {
                                                    viewModel.updateRepairSelection(selection.copy(fixMovedPaths = it))
                                                },
                                                label = "Reconnect moved videos"
                                            )
                                        }
                                    }
                                }

                                // 3. Stale offline badges (non-download videos)
                                val staleCountTotal = diagnosis.missingPathVideos.size + diagnosis.missingPathDownloads.size
                                if (staleCountTotal > 0) {
                                    Surface(
                                        shape = SiloShapes.Control,
                                        color = SiloColors.Raised,
                                        border = BorderStroke(SiloSizes.Hairline, SiloColors.Border),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                viewModel.updateRepairSelection(
                                                    selection.copy(clearMissingOffline = !selection.clearMissingOffline)
                                                )
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(SiloSpacing.CardPaddingCompact),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                Text(
                                                    "Clear stale offline badges ($staleCountTotal)",
                                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                                    color = SiloColors.TextPrimary
                                                )
                                                Text(
                                                    "Files are no longer on storage. Clearing removes the broken offline badge.",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = SiloColors.TextSecondary
                                                )
                                            }
                                            SiloSwitch(
                                                checked = selection.clearMissingOffline,
                                                onCheckedChange = {
                                                    viewModel.updateRepairSelection(selection.copy(clearMissingOffline = it))
                                                },
                                                label = "Clear stale offline badges"
                                            )
                                        }
                                    }
                                }

                                // 4. Leftover / unlinked files (replaces Broken Media Cleaner)
                                if (diagnosis.orphanFiles.isNotEmpty()) {
                                    Surface(
                                        shape = SiloShapes.Control,
                                        color = SiloColors.Raised,
                                        border = BorderStroke(SiloSizes.Hairline, SiloColors.Destructive.copy(alpha = 0.35f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(SiloSpacing.CardPaddingCompact),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        viewModel.updateRepairSelection(
                                                            selection.copy(removeOrphanFiles = !selection.removeOrphanFiles)
                                                        )
                                                    },
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                    Text(
                                                        "Delete leftover unlinked files (${diagnosis.orphanFiles.size})",
                                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                                        color = SiloColors.Destructive
                                                    )
                                                    Text(
                                                        "Frees ${BackupService.formatBytes(diagnosis.orphanBytes)} of unused files not in your library.",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = SiloColors.TextSecondary
                                                    )
                                                }
                                                SiloSwitch(
                                                    checked = selection.removeOrphanFiles,
                                                    onCheckedChange = {
                                                        viewModel.updateRepairSelection(selection.copy(removeOrphanFiles = it))
                                                    },
                                                    label = "Delete leftover unlinked files"
                                                )
                                            }

                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable { showOrphanFileList = !showOrphanFileList },
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    if (showOrphanFileList) "Hide leftover files" else "Inspect leftover files",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = SiloColors.TextSecondary
                                                )
                                                Icon(
                                                    painter = painterResource(if (showOrphanFileList) R.drawable.ic_mn_chevron_up else R.drawable.ic_mn_chevron_down),
                                                    contentDescription = null,
                                                    tint = SiloColors.TextSecondary,
                                                    modifier = Modifier.size(SiloIconSize.Small)
                                                )
                                            }

                                            if (showOrphanFileList) {
                                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    diagnosis.orphanFiles.forEach { file ->
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.SpaceBetween
                                                        ) {
                                                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                                Text(
                                                                    file.name,
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = SiloColors.TextPrimary,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                                Text(
                                                                    BackupService.formatBytes(file.length()),
                                                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                                                    color = SiloColors.TextSecondary
                                                                )
                                                            }
                                                            SiloIconButton(
                                                                onClick = { viewModel.deleteSingleRepairOrphan(file.absolutePath) },
                                                                size = SiloIconButtonSize.Small,
                                                                contentDescription = "Delete file"
                                                            ) {
                                                                Icon(
                                                                    painter = painterResource(R.drawable.ic_mn_trash),
                                                                    contentDescription = null,
                                                                    tint = SiloColors.Destructive,
                                                                    modifier = Modifier.size(SiloIconSize.Small)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // Hidden-by-default technical details
                                if (diagnosis.details.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { showReviewTechnicalDetails = !showReviewTechnicalDetails }
                                            .padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            if (showReviewTechnicalDetails) "Hide technical details" else "Show technical details",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SiloColors.TextSecondary
                                        )
                                        Icon(
                                            painter = painterResource(if (showReviewTechnicalDetails) R.drawable.ic_mn_chevron_up else R.drawable.ic_mn_chevron_down),
                                            contentDescription = null,
                                            tint = SiloColors.TextSecondary,
                                            modifier = Modifier.size(SiloIconSize.Small)
                                        )
                                    }

                                    if (showReviewTechnicalDetails) {
                                        Surface(
                                            shape = SiloShapes.Control,
                                            color = SiloColors.Raised,
                                            border = BorderStroke(SiloSizes.Hairline, SiloColors.Border),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(SiloSpacing.CardPaddingCompact),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                diagnosis.details.take(25).forEach { line ->
                                                    if (line.isNotEmpty()) {
                                                        Text(
                                                            line,
                                                            style = MaterialTheme.typography.labelSmall.tabular(),
                                                            color = SiloColors.TextSecondary
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                val hasAnySelected = (selection.fixMovedPaths && diagnosis.reconnectableVideos.isNotEmpty()) ||
                                    (selection.missingDownloadAction != MissingDownloadAction.SKIP && diagnosis.missingDownloads.isNotEmpty()) ||
                                    (selection.clearMissingOffline && staleCountTotal > 0) ||
                                    (selection.removeOrphanFiles && diagnosis.orphanFiles.isNotEmpty())

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SiloButton(
                                        text = "Cancel",
                                        onClick = { viewModel.resetRepairFlow() },
                                        variant = SiloButtonVariant.Secondary,
                                        size = SiloButtonSize.Small,
                                        modifier = Modifier.weight(1f)
                                    )
                                    SiloButton(
                                        text = "Apply Selected Fixes",
                                        onClick = { viewModel.applySelectedRepairs() },
                                        enabled = hasAnySelected,
                                        variant = SiloButtonVariant.Primary,
                                        size = SiloButtonSize.Small,
                                        modifier = Modifier.weight(1.4f)
                                    )
                                }
                            }
                        }

                        is LibraryRepairUiState.Applying -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "Applying selected fixes...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SiloColors.Accent
                                )
                                Text(
                                    "${(rState.progress * 100).toInt()}%",
                                    style = MaterialTheme.typography.bodySmall.tabular().copy(fontWeight = FontWeight.SemiBold),
                                    color = SiloColors.Accent
                                )
                            }
                            LinearProgressIndicator(
                                progress = { rState.progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(SiloSpacing.sm)
                                    .clip(SiloShapes.Keycap),
                                color = SiloColors.Accent,
                                trackColor = SiloColors.ProgressTrack
                            )
                        }

                        is LibraryRepairUiState.Done -> {
                            val res = rState.result
                            Surface(
                                shape = SiloShapes.Control,
                                color = SiloColors.Raised,
                                border = BorderStroke(SiloSizes.Hairline, SiloColors.Success.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(SiloSpacing.CardPaddingCompact),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_mn_check_circle),
                                            contentDescription = null,
                                            tint = SiloColors.Success,
                                            modifier = Modifier.size(SiloIconSize.Default)
                                        )
                                        Spacer(Modifier.width(SiloSpacing.InlineGap))
                                        Text(
                                            "Repair Complete",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = SiloColors.TextPrimary
                                        )
                                    }
                                    Text(
                                        "Reconnected ${res.pathsFixed} • Queued ${res.redownloadsQueued} re-download(s) • Cleared ${res.pathsCleared} • Removed ${res.orphansRemoved} leftover file(s)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SiloColors.TextSecondary
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        SiloButton(
                                            text = "Technical Log",
                                            onClick = { showRepairDetailsDialog = true },
                                            variant = SiloButtonVariant.Secondary,
                                            size = SiloButtonSize.Small,
                                            leadingIcon = {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_mn_file),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(SiloIconSize.Small)
                                                )
                                            }
                                        )
                                        SiloButton(
                                            text = "Done",
                                            onClick = { viewModel.resetRepairFlow() },
                                            variant = SiloButtonVariant.Secondary,
                                            size = SiloButtonSize.Small
                                        )
                                    }
                                }
                            }
                        }

                        is LibraryRepairUiState.Error -> {
                            Surface(
                                shape = SiloShapes.Control,
                                color = SiloColors.Raised,
                                border = BorderStroke(SiloSizes.Hairline, SiloColors.Destructive.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(SiloSpacing.CardPaddingCompact),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_mn_warning),
                                        contentDescription = null,
                                        tint = SiloColors.Destructive,
                                        modifier = Modifier.size(SiloIconSize.Default)
                                    )
                                    Spacer(Modifier.width(SiloSpacing.InlineGap))
                                    Text(
                                        rState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SiloColors.Destructive,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = { viewModel.resetRepairFlow() }) {
                                        Text("Retry", color = SiloColors.Accent)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // =========================================================================
            // 4. ABOUT & UPDATES
            // =========================================================================
            SettingsSectionHeader(
                title = "About & Updates",
                iconRes = R.drawable.ic_mn_info,
                subtitle = "App information, notifications & releases"
            )

            val updateState by viewModel.updateState.collectAsStateWithLifecycle()
            val currentAppVersion = remember {
                try {
                    "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})"
                } catch (_: Exception) {
                    try {
                        val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
                        "v${pInfo.versionName ?: "1.0.9"} (Build ${pInfo.longVersionCode})"
                    } catch (_: Exception) {
                        "v1.0.9 (Build 9)"
                    }
                }
            }

            // About Silo Info Card
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(SiloSpacing.CardPadding),
                    verticalArrangement = Arrangement.spacedBy(SiloSpacing.md)
                ) {
                    MnNoteBox(
                        title = "About Silo",
                        variant = NoteBoxVariant.STANDARD,
                        iconPainter = painterResource(R.drawable.ic_mn_info)
                    ) {
                        Text(
                            "A premium offline-first media manager and subscription player designed to organize, save, and stream your favorite content seamlessly."
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(SiloSizes.RowDefault)
                                .clip(SiloShapes.Control)
                                .background(SiloColors.AccentDeep),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_mn_info),
                                contentDescription = null,
                                tint = SiloColors.Accent,
                                modifier = Modifier.size(SiloIconSize.Action)
                            )
                        }
                        Spacer(Modifier.width(SiloSpacing.md))
                        Column {
                            Text(
                                "Silo",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = SiloColors.TextPrimary
                            )
                            Text(
                                "Version $currentAppVersion • By Kushal",
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                color = SiloColors.Accent
                            )
                        }
                    }

                    HorizontalDivider(color = SiloColors.Border, thickness = SiloSizes.Hairline)

                    // In-App Notifications Hub Nav Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(SiloShapes.Control)
                            .clickable(onClick = onNavigateToNotifications)
                            .padding(vertical = SiloSpacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(SiloSizes.RowDefault)
                                    .clip(SiloShapes.Control)
                                    .background(SiloColors.AccentDeep),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_bell),
                                    contentDescription = null,
                                    tint = SiloColors.Accent,
                                    modifier = Modifier.size(SiloIconSize.Action)
                                )
                            }
                            Spacer(Modifier.width(SiloSpacing.md))
                            Column {
                                Text(
                                    "In-App Notifications",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = SiloColors.TextPrimary
                                )
                                Text(
                                    "Download completions, background sync alerts & updates",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SiloColors.TextSecondary
                                )
                            }
                        }

                        Icon(
                            painter = painterResource(R.drawable.ic_mn_chevron_right),
                            contentDescription = "Navigate",
                            tint = SiloColors.TextSecondary,
                            modifier = Modifier.size(SiloIconSize.Default)
                        )
                    }
                }
            }

            // App Updates Card
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(SiloSpacing.CardPadding),
                    verticalArrangement = Arrangement.spacedBy(SiloSpacing.md)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mn_refresh),
                            contentDescription = null,
                            tint = SiloColors.Accent,
                            modifier = Modifier.size(SiloIconSize.Default)
                        )
                        Spacer(Modifier.width(SiloSpacing.InlineGap))
                        Text(
                            "Software Updates",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = SiloColors.TextPrimary
                        )
                    }

                    val autoCheckInterval by viewModel.autoCheckIntervalHours.collectAsStateWithLifecycle()
                    val autoCheckOptions = listOf(0, 24, 168)
                    var autoCheckExpanded by remember { mutableStateOf(false) }

                    ExposedDropdownMenuBox(
                        expanded = autoCheckExpanded,
                        onExpandedChange = { autoCheckExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = when (autoCheckInterval) {
                                0 -> "Off (Manual only)"
                                168 -> "Every 7 days"
                                else -> "Every 24 hours (daily)"
                            },
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Auto-check for updates") },
                            trailingIcon = {
                                Icon(
                                    painter = painterResource(if (autoCheckExpanded) R.drawable.ic_mn_chevron_up else R.drawable.ic_mn_chevron_down),
                                    contentDescription = null,
                                    tint = SiloColors.TextSecondary,
                                    modifier = Modifier.size(SiloIconSize.Small)
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(
                                    ExposedDropdownMenuAnchorType.PrimaryNotEditable,
                                    enabled = true
                                ),
                            colors = customTextFieldColors(),
                            shape = SiloShapes.Card,
                            singleLine = true
                        )
                        ExposedDropdownMenu(
                            expanded = autoCheckExpanded,
                            onDismissRequest = { autoCheckExpanded = false },
                            containerColor = SiloColors.Card
                        ) {
                            autoCheckOptions.forEach { option ->
                                val text = when (option) {
                                    0 -> "Off (Manual only)"
                                    168 -> "Every 7 days"
                                    else -> "Every 24 hours (daily)"
                                }
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text,
                                            color = if (option == autoCheckInterval) SiloColors.Accent else SiloColors.TextPrimary
                                        )
                                    },
                                    onClick = {
                                        viewModel.setAutoCheckIntervalHours(option)
                                        autoCheckExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    val isChecking = updateState is UpdateState.Checking
                    val isBusy = updateState is UpdateState.Downloading || updateState is UpdateState.ReadyToInstall

                    SiloButton(
                        text = "Check for Updates",
                        onClick = { viewModel.checkForUpdates() },
                        enabled = !isChecking && !isBusy,
                        variant = SiloButtonVariant.Primary,
                        fullWidth = true,
                        leadingIcon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_mn_refresh),
                                contentDescription = null,
                                modifier = Modifier.size(SiloIconSize.Small)
                            )
                        }
                    )

                    when (val s = updateState) {
                        is UpdateState.Idle -> {
                            Text(
                                text = if (autoCheckInterval > 0) {
                                    "Updates are checked automatically, and you can check manually anytime."
                                } else {
                                    "Auto-check is off. Check manually anytime."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = SiloColors.TextSecondary
                            )
                        }
                        is UpdateState.Checking -> {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = SiloSpacing.xs),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(SiloIconSize.Default),
                                    color = SiloColors.Accent,
                                    strokeWidth = SiloSpacing.xxs
                                )
                                Spacer(Modifier.width(SiloSpacing.md))
                                Text(
                                    "Checking GitHub releases...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SiloColors.Accent
                                )
                            }
                        }
                        is UpdateState.UpdateAvailable -> {
                            Surface(
                                shape = SiloShapes.Control,
                                color = SiloColors.Raised,
                                border = BorderStroke(SiloSizes.Hairline, SiloColors.Accent),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(SiloSpacing.CardPaddingCompact)) {
                                    Text(
                                        "New Version Available: v${s.latestVersion}",
                                        style = MaterialTheme.typography.titleSmall.tabular().copy(fontWeight = FontWeight.SemiBold),
                                        color = SiloColors.Accent
                                    )
                                    Spacer(Modifier.height(SiloSpacing.xs))
                                    Text(
                                        s.changelog,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SiloColors.TextSecondary,
                                        maxLines = 5,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(SiloSpacing.sm))
                                    if (BuildConfig.DEBUG) {
                                        Text(
                                            text = "Debug build active: Updates cannot be auto-installed. Please update via Android Studio / Gradle.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SiloColors.TextSecondary
                                        )
                                        Spacer(Modifier.height(SiloSpacing.sm))
                                        TextButton(
                                            onClick = { viewModel.resetUpdateState() },
                                            modifier = Modifier.align(Alignment.End)
                                        ) {
                                            Text("Dismiss", color = SiloColors.Accent)
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap)
                                        ) {
                                            SiloButton(
                                                text = "Download & Install",
                                                onClick = { viewModel.downloadAndInstallUpdate(s.downloadUrl) },
                                                variant = SiloButtonVariant.Primary,
                                                modifier = Modifier.weight(1.5f)
                                            )
                                            SiloButton(
                                                text = "Cancel",
                                                onClick = { viewModel.resetUpdateState() },
                                                variant = SiloButtonVariant.Ghost,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        is UpdateState.NoUpdateAvailable -> {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = SiloSpacing.xs),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_check_circle),
                                    contentDescription = null,
                                    tint = SiloColors.Success,
                                    modifier = Modifier.size(SiloIconSize.Default)
                                )
                                Spacer(Modifier.width(SiloSpacing.InlineGap))
                                Text(
                                    "You are on the latest version.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SiloColors.Success
                                )
                                Spacer(Modifier.weight(1f))
                                TextButton(onClick = { viewModel.resetUpdateState() }) {
                                    Text(
                                        "Dismiss",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SiloColors.TextSecondary
                                    )
                                }
                            }
                        }
                        is UpdateState.Downloading -> {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                val progressPercent = (s.progress * 100).toInt()
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Downloading update...", style = MaterialTheme.typography.bodySmall, color = SiloColors.Accent)
                                    Text(
                                        "$progressPercent%",
                                        style = MaterialTheme.typography.bodySmall.tabular().copy(fontWeight = FontWeight.SemiBold),
                                        color = SiloColors.Accent
                                    )
                                }
                                Spacer(Modifier.height(SiloSpacing.sm))
                                LinearProgressIndicator(
                                    progress = { s.progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(SiloSpacing.sm)
                                        .clip(SiloShapes.Keycap),
                                    color = SiloColors.Accent,
                                    trackColor = SiloColors.ProgressTrack
                                )
                                Spacer(Modifier.height(SiloSpacing.sm))
                                TextButton(
                                    onClick = { viewModel.cancelUpdateDownload() },
                                    modifier = Modifier.align(Alignment.End)
                                ) {
                                    Text(
                                        "Cancel Download",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SiloColors.Destructive
                                    )
                                }
                            }
                        }
                        is UpdateState.ReadyToInstall -> {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    "Update downloaded and ready to install.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SiloColors.Success
                                )
                                Spacer(Modifier.height(SiloSpacing.sm))
                                SiloButton(
                                    text = "Install Update",
                                    onClick = { viewModel.installUpdate() },
                                    variant = SiloButtonVariant.Primary,
                                    fullWidth = true
                                )
                                Spacer(Modifier.height(SiloSpacing.xs))
                                TextButton(
                                    onClick = { viewModel.resetUpdateState() },
                                    modifier = Modifier.align(Alignment.CenterHorizontally)
                                ) {
                                    Text("Dismiss", color = SiloColors.TextSecondary)
                                }
                            }
                        }
                        is UpdateState.Error -> {
                            Surface(
                                shape = SiloShapes.Control,
                                color = SiloColors.Raised,
                                border = BorderStroke(SiloSizes.Hairline, SiloColors.Destructive.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(SiloSpacing.CardPaddingCompact)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_mn_warning),
                                            contentDescription = null,
                                            tint = SiloColors.Destructive,
                                            modifier = Modifier.size(SiloIconSize.Default)
                                        )
                                        Spacer(Modifier.width(SiloSpacing.InlineGap))
                                        Text(
                                            "Update check failed",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = SiloColors.Destructive
                                        )
                                    }
                                    Spacer(Modifier.height(SiloSpacing.xs))
                                    Text(
                                        s.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SiloColors.TextSecondary
                                    )
                                    Spacer(Modifier.height(SiloSpacing.sm))
                                    SiloButton(
                                        text = "Try Again",
                                        onClick = { viewModel.checkForUpdates() },
                                        variant = SiloButtonVariant.Deep,
                                        size = SiloButtonSize.Small,
                                        fullWidth = true
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // =========================================================================
            // 5. VPS SYNC & CLOUD
            // =========================================================================
            SettingsSectionHeader(
                title = "VPS Sync & Cloud",
                iconRes = R.drawable.ic_mn_cloud,
                subtitle = "Cross-device synchronization (Beta — coming soon)",
                badge = "Beta · Coming soon"
            )

            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(SiloSpacing.CardPadding),
                    verticalArrangement = Arrangement.spacedBy(SiloSpacing.md)
                ) {
                    MnNoteBox(
                        title = "VPS Cloud Sync · Beta (Coming Soon)",
                        variant = NoteBoxVariant.WARNING,
                        iconPainter = painterResource(R.drawable.ic_mn_cloud)
                    ) {
                        Text(
                            "Coming soon (Beta): This feature has not been fully tested and may not work properly yet. Cross-device synchronization of watch history, favorites, custom folders, playlists, and subscriptions via a self-hosted VPS server will be enabled in a future update."
                        )
                    }

                    val serverUrl by viewModel.serverUrl.collectAsStateWithLifecycle()
                    val apiKey by viewModel.apiKey.collectAsStateWithLifecycle()

                    OutlinedTextField(
                        value = serverUrl,
                        onValueChange = { viewModel.setServerUrl(it) },
                        enabled = false,
                        label = { Text("VPS Server URL") },
                        placeholder = { Text("https://your-vps-ip:8000") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = customTextFieldColors(),
                        shape = SiloShapes.Card
                    )

                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { viewModel.setApiKey(it) },
                        enabled = false,
                        label = { Text("API Key") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                        colors = customTextFieldColors(),
                        shape = SiloShapes.Card
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SiloButton(
                            text = "Register Device",
                            onClick = { viewModel.registerDevice(serverUrl) },
                            enabled = false,
                            variant = SiloButtonVariant.Deep,
                            size = SiloButtonSize.Small,
                            modifier = Modifier.weight(1f),
                            leadingIcon = {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_device),
                                    contentDescription = null,
                                    modifier = Modifier.size(SiloIconSize.Small)
                                )
                            }
                        )

                        SiloButton(
                            text = "Sync Now",
                            onClick = { viewModel.triggerSync() },
                            enabled = false,
                            variant = SiloButtonVariant.Primary,
                            size = SiloButtonSize.Small,
                            modifier = Modifier.weight(1f),
                            leadingIcon = {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_cloud_up),
                                    contentDescription = null,
                                    modifier = Modifier.size(SiloIconSize.Small)
                                )
                            }
                        )
                    }

                    // Auto-sync interval dropdown
                    val interval by viewModel.syncIntervalHours.collectAsStateWithLifecycle()
                    val intervalOptions = listOf(0, 1, 2, 6, 12, 24)
                    var intervalExpanded by remember { mutableStateOf(false) }

                    ExposedDropdownMenuBox(
                        expanded = intervalExpanded,
                        onExpandedChange = {}
                    ) {
                        OutlinedTextField(
                            value = when (interval) {
                                0 -> "Manual only"
                                1 -> "Every 1 hour"
                                else -> "Every $interval hours"
                            },
                            onValueChange = {},
                            readOnly = true,
                            enabled = false,
                            label = { Text("Auto-sync interval") },
                            trailingIcon = {
                                Icon(
                                    painter = painterResource(if (intervalExpanded) R.drawable.ic_mn_chevron_up else R.drawable.ic_mn_chevron_down),
                                    contentDescription = null,
                                    tint = SiloColors.TextSecondary,
                                    modifier = Modifier.size(SiloIconSize.Small)
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(
                                    ExposedDropdownMenuAnchorType.PrimaryNotEditable,
                                    enabled = false
                                ),
                            colors = customTextFieldColors(),
                            shape = SiloShapes.Card,
                            singleLine = true
                        )
                        ExposedDropdownMenu(
                            expanded = intervalExpanded,
                            onDismissRequest = { intervalExpanded = false },
                            containerColor = SiloColors.Card
                        ) {
                            intervalOptions.forEach { option ->
                                val label = when (option) {
                                    0 -> "Manual only"
                                    1 -> "Every 1 hour"
                                    else -> "Every $option hours"
                                }
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            label,
                                            color = if (option == interval) SiloColors.Accent else SiloColors.TextPrimary
                                        )
                                    },
                                    onClick = {
                                        viewModel.setSyncIntervalHours(option)
                                        intervalExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    // Sync State Feedback
                    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
                    LaunchedEffect(syncState) {
                        if (syncState is SyncState.Success || syncState is SyncState.Error) {
                            delay(3000)
                            viewModel.resetSyncState()
                        }
                    }

                    when (val s = syncState) {
                        is SyncState.Syncing -> {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(SiloIconSize.Small),
                                        color = SiloColors.Accent,
                                        strokeWidth = SiloSpacing.xxs
                                    )
                                    Spacer(Modifier.width(SiloSpacing.InlineGap))
                                    Text(
                                        "Syncing with VPS...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SiloColors.Accent
                                    )
                                }
                                Spacer(Modifier.height(SiloSpacing.sm))
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(SiloSpacing.xs)
                                        .clip(SiloShapes.Keycap),
                                    color = SiloColors.Accent,
                                    trackColor = SiloColors.ProgressTrack
                                )
                            }
                        }
                        is SyncState.Success -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_check_circle),
                                    contentDescription = null,
                                    tint = SiloColors.Success,
                                    modifier = Modifier.size(SiloIconSize.Small)
                                )
                                Spacer(Modifier.width(SiloSpacing.InlineGap))
                                Text(
                                    s.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SiloColors.Success
                                )
                            }
                        }
                        is SyncState.Error -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_warning),
                                    contentDescription = null,
                                    tint = SiloColors.Destructive,
                                    modifier = Modifier.size(SiloIconSize.Small)
                                )
                                Spacer(Modifier.width(SiloSpacing.InlineGap))
                                Text(
                                    s.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SiloColors.Destructive
                                )
                            }
                        }
                        else -> {}
                    }

                    // Metadata details (Last sync, Device ID with copy button)
                    val lastSyncAt by viewModel.lastSyncAt.collectAsStateWithLifecycle()
                    if (lastSyncAt > 0) {
                        val date = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(lastSyncAt))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                painter = painterResource(R.drawable.ic_mn_history),
                                contentDescription = null,
                                modifier = Modifier.size(SiloIconSize.Small),
                                tint = SiloColors.TextSecondary
                            )
                            Spacer(modifier = Modifier.width(SiloSpacing.InlineGap))
                            Text(
                                "Last synced: $date",
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                color = SiloColors.TextSecondary
                            )
                        }
                    }

                    val deviceId by viewModel.deviceId.collectAsStateWithLifecycle()
                    if (deviceId.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_device),
                                    contentDescription = null,
                                    modifier = Modifier.size(SiloIconSize.Small),
                                    tint = SiloColors.TextSecondary
                                )
                                Spacer(modifier = Modifier.width(SiloSpacing.InlineGap))
                                Column {
                                    Text(
                                        "Device ID",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = SiloColors.TextPrimary
                                    )
                                    Text(
                                        deviceId,
                                        style = MaterialTheme.typography.labelSmall.tabular(),
                                        color = SiloColors.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            SiloIconButton(
                                onClick = {
                                    try {
                                        val clipboardManager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        val clip = ClipData.newPlainText("Device ID", deviceId)
                                        clipboardManager.setPrimaryClip(clip)
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar("Device ID copied to clipboard")
                                        }
                                    } catch (_: Exception) {
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar("Failed to copy Device ID")
                                        }
                                    }
                                },
                                size = SiloIconButtonSize.Small,
                                contentDescription = "Copy Device ID"
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mn_copy),
                                    contentDescription = null,
                                    tint = SiloColors.Accent,
                                    modifier = Modifier.size(SiloIconSize.Small)
                                )
                            }
                        }
                    }
                }
            }

            // VPS Sync Activity Log Card
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(SiloSpacing.CardPadding)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                painter = painterResource(R.drawable.ic_mn_history),
                                contentDescription = null,
                                tint = SiloColors.TextSecondary,
                                modifier = Modifier.size(SiloIconSize.Small)
                            )
                            Spacer(Modifier.width(SiloSpacing.InlineGap))
                            Text(
                                "Sync Activity Log",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = SiloColors.TextSecondary
                            )
                        }

                        TextButton(
                            onClick = {},
                            enabled = false
                        ) {
                            Text(
                                "Show",
                                style = MaterialTheme.typography.bodySmall,
                                color = SiloColors.TextSecondary
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(SiloSpacing.ListBottomClearance))
        }
    }

    // =========================================================================
    // DIALOGS & OVERLAYS (Design 2.0 Styled)
    // =========================================================================

    if (showUnsupportedPathDialog) {
        AlertDialog(
            onDismissRequest = { showUnsupportedPathDialog = false },
            containerColor = SiloColors.Card,
            titleContentColor = SiloColors.TextPrimary,
            textContentColor = SiloColors.TextSecondary,
            shape = SiloShapes.Hero,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mn_warning),
                        contentDescription = null,
                        tint = SiloColors.Destructive,
                        modifier = Modifier.size(SiloIconSize.Nav)
                    )
                    Spacer(Modifier.width(SiloSpacing.InlineGap))
                    Text("Unsupported Location")
                }
            },
            text = { Text(unsupportedPathMessage, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = { showUnsupportedPathDialog = false }) {
                    Text("OK", color = SiloColors.Accent)
                }
            }
        )
    }

    if (importInspection is ImportInspectionState.NeedsConfirmation) {
        val confirmation = importInspection as ImportInspectionState.NeedsConfirmation
        val uri = confirmation.uri
        val preview = confirmation.preview
        var restoreMedia by remember(uri) { mutableStateOf(preview.hasMedia) }

        AlertDialog(
            onDismissRequest = { viewModel.resetImportInspection() },
            containerColor = SiloColors.Card,
            titleContentColor = SiloColors.TextPrimary,
            textContentColor = SiloColors.TextSecondary,
            shape = SiloShapes.Hero,
            title = { Text("Confirm Backup Import") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val meta = preview.metadata
                    if (meta != null) {
                        Text(
                            "Archive contains ${meta.videoCount} videos, ${meta.downloadCount} download records" +
                                if (preview.hasMedia) ", and ${preview.mediaFileCount} media files." else " (metadata & download list only).",
                            style = MaterialTheme.typography.bodySmall,
                            color = SiloColors.TextPrimary
                        )
                    } else {
                        Text(
                            if (preview.hasMedia) "Archive contains ${preview.mediaFileCount} media files." else "Archive contains library metadata.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SiloColors.TextPrimary
                        )
                    }

                    if (preview.existingLibrary.hasAnyData) {
                        MnNoteBox(
                            title = "Overwrite Warning",
                            variant = NoteBoxVariant.WARNING,
                            iconPainter = painterResource(R.drawable.ic_mn_warning)
                        ) {
                            val ex = preview.existingLibrary
                            Text(
                                "Existing data detected (${ex.videoCount} videos, ${ex.downloadCount} downloads, ${ex.playlistCount} playlists, ${ex.subscriptionCount} subscriptions). Importing will overwrite existing records included in this backup."
                            )
                        }
                    }

                    if (preview.hasMedia) {
                        Surface(
                            shape = SiloShapes.Control,
                            color = SiloColors.Raised,
                            border = BorderStroke(SiloSizes.Hairline, SiloColors.Border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { restoreMedia = !restoreMedia }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        "Extract Video & Audio Files",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = SiloColors.TextPrimary
                                    )
                                    Text(
                                        if (restoreMedia) "Restores media files from archive" else "Skips media; you can re-download missing files from internet",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SiloColors.TextSecondary
                                    )
                                }
                                SiloSwitch(
                                    checked = restoreMedia,
                                    onCheckedChange = { restoreMedia = it },
                                    label = "Extract video and audio files"
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.restoreFromFile(uri, restoreMedia = restoreMedia)
                        viewModel.resetImportInspection()
                    }
                ) {
                    Text(
                        if (preview.existingLibrary.hasAnyData) "Overwrite & Restore" else "Restore",
                        color = if (preview.existingLibrary.hasAnyData) SiloColors.Destructive else SiloColors.Accent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.resetImportInspection() }) {
                    Text("Cancel", color = SiloColors.TextSecondary)
                }
            }
        )
    }

    if (migrationState is MigrationState.InProgress) {
        val s = migrationState as MigrationState.InProgress
        AlertDialog(
            onDismissRequest = { },
            containerColor = SiloColors.Card,
            titleContentColor = SiloColors.TextPrimary,
            textContentColor = SiloColors.TextSecondary,
            shape = SiloShapes.Hero,
            title = { Text("Moving Downloaded Files") },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text("Relocating files to new storage directory. Please do not exit.", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(SiloSpacing.md))
                    Text("Current file: ${s.currentFile}", style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = SiloColors.TextSecondary)
                    Spacer(Modifier.height(SiloSpacing.sm))
                    LinearProgressIndicator(
                        progress = { s.progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(SiloSpacing.sm)
                            .clip(SiloShapes.Keycap),
                        color = SiloColors.Accent,
                        trackColor = SiloColors.ProgressTrack
                    )
                    Spacer(Modifier.height(SiloSpacing.sm))
                    Text("Moved ${s.movedCount} of ${s.totalCount} files", style = MaterialTheme.typography.bodySmall.tabular(), color = SiloColors.Accent)
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.cancelMigration() }) {
                    Text("Cancel", color = SiloColors.Destructive)
                }
            }
        )
    }

    if (showLocalRestoreDialog && localBackupToRestore != null) {
        val backup = localBackupToRestore!!
        val isFullBackup = backup.name.startsWith("backup_full_")
        var restoreMedia by remember { mutableStateOf(isFullBackup) }
        AlertDialog(
            onDismissRequest = { showLocalRestoreDialog = false },
            containerColor = SiloColors.Card,
            titleContentColor = SiloColors.TextPrimary,
            textContentColor = SiloColors.TextSecondary,
            shape = SiloShapes.Hero,
            title = { Text("Restore Local Backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Restore library records from ${backup.name}?")
                    if (existingLibrary.hasAnyData) {
                        MnNoteBox(
                            title = "Overwrite Warning",
                            variant = NoteBoxVariant.WARNING,
                            iconPainter = painterResource(R.drawable.ic_mn_warning)
                        ) {
                            Text(
                                "Existing data detected (${existingLibrary.videoCount} videos, ${existingLibrary.downloadCount} downloads, ${existingLibrary.playlistCount} playlists). Restoring will overwrite existing database records."
                            )
                        }
                    } else {
                        Text("This operation will overwrite current library database records.", style = MaterialTheme.typography.bodySmall, color = SiloColors.Destructive)
                    }
                    if (isFullBackup) {
                        Spacer(Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { restoreMedia = !restoreMedia }
                        ) {
                            Checkbox(
                                checked = restoreMedia,
                                onCheckedChange = { restoreMedia = it },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = SiloColors.Accent,
                                    checkmarkColor = SiloColors.OnAccent,
                                    uncheckedColor = SiloColors.Border
                                )
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Restore and overwrite media files", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLocalRestoreDialog = false
                        runWithStoragePermission {
                            viewModel.restoreFromLocalBackup(backup, restoreMedia)
                        }
                    }
                ) {
                    Text("Restore", color = SiloColors.Accent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLocalRestoreDialog = false }) {
                    Text("Cancel", color = SiloColors.TextSecondary)
                }
            }
        )
    }

    if (showStoragePermissionDialog) {
        AlertDialog(
            onDismissRequest = {
                showStoragePermissionDialog = false
                pendingStorageAction = null
            },
            containerColor = SiloColors.Card,
            titleContentColor = SiloColors.TextPrimary,
            textContentColor = SiloColors.TextSecondary,
            shape = SiloShapes.Hero,
            title = { Text("Storage Permission Required") },
            text = {
                val targetLabel = downloadFolder.ifEmpty { defaultDownloadsPath }
                Text(
                    "Silo needs All Files Access to read and restore media in $targetLabel without creating duplicate folders or failing after a fresh install."
                )
            },
            confirmButton = {
                TextButton(onClick = { launchAllFilesAccessSettings(context) }) {
                    Text("Grant Permission", color = SiloColors.Accent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showStoragePermissionDialog = false
                        pendingStorageAction = null
                    }
                ) {
                    Text("Cancel", color = SiloColors.TextSecondary)
                }
            }
        )
    }

    if (showLocalDeleteDialog && localBackupToDelete != null) {
        val backup = localBackupToDelete!!
        AlertDialog(
            onDismissRequest = { showLocalDeleteDialog = false },
            containerColor = SiloColors.Card,
            titleContentColor = SiloColors.TextPrimary,
            textContentColor = SiloColors.TextSecondary,
            shape = SiloShapes.Hero,
            title = { Text("Delete Local Backup") },
            text = {
                Text("Are you sure you want to delete ${backup.name}? This backup file cannot be recovered.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLocalDeleteDialog = false
                        viewModel.deleteLocalBackup(backup)
                    }
                ) {
                    Text("Delete", color = SiloColors.Destructive, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLocalDeleteDialog = false }) {
                    Text("Cancel", color = SiloColors.TextSecondary)
                }
            }
        )
    }

    if (showRepairDetailsDialog) {
        val doneState = repairUiState as? LibraryRepairUiState.Done
        val legacyState = state as? ExportImportState.Success
        val details = doneState?.result?.details ?: legacyState?.details ?: emptyList()
        AlertDialog(
            onDismissRequest = { showRepairDetailsDialog = false },
            containerColor = SiloColors.Card,
            titleContentColor = SiloColors.TextPrimary,
            textContentColor = SiloColors.TextSecondary,
            shape = SiloShapes.Hero,
            title = { Text("Library Repair Details") },
            text = {
                if (details.isEmpty()) {
                    Text("No anomalies detected. Library is fully synchronized.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(SiloSpacing.xs)
                    ) {
                        items(details) { detail ->
                            if (detail.isEmpty()) {
                                Spacer(Modifier.height(SiloSpacing.sm))
                            } else {
                                val isHeader = !detail.startsWith(" ")
                                Text(
                                    text = detail,
                                    style = if (isHeader) {
                                        MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold, color = SiloColors.TextPrimary)
                                    } else {
                                        MaterialTheme.typography.bodySmall.tabular().copy(color = SiloColors.TextSecondary)
                                    }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRepairDetailsDialog = false }) {
                    Text("Close", color = SiloColors.Accent)
                }
            }
        )
    }

    if (showBrokenFilesDialog) {
        AlertDialog(
            onDismissRequest = { showBrokenFilesDialog = false },
            containerColor = SiloColors.Card,
            titleContentColor = SiloColors.TextPrimary,
            textContentColor = SiloColors.TextSecondary,
            shape = SiloShapes.Hero,
            title = {
                val totalSize = orphanFiles.sumOf { it.sizeBytes }
                Column {
                    Text("Broken Files Found", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                    Spacer(Modifier.height(SiloSpacing.xxs))
                    Text(
                        text = "${orphanFiles.size} files • Total: ${viewModel.formatOrphanSize(totalSize)}",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = SiloColors.Destructive
                    )
                }
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (orphanFiles.isNotEmpty()) {
                        SiloButton(
                            text = "Delete All Broken Files",
                            onClick = {
                                viewModel.deleteAllOrphans()
                                showBrokenFilesDialog = false
                            },
                            variant = SiloButtonVariant.DangerSolid,
                            size = SiloButtonSize.Small,
                            fullWidth = true,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(SiloSpacing.ItemGap)
                    ) {
                        items(orphanFiles) { orphan ->
                            Surface(
                                shape = SiloShapes.Control,
                                color = SiloColors.Raised,
                                border = BorderStroke(SiloSizes.Hairline, SiloColors.Border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(SiloSpacing.sm),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = orphan.name,
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                            color = SiloColors.TextPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = "${if (orphan.isAudio) "Audio" else "Video"} • ${viewModel.formatOrphanSize(orphan.sizeBytes)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SiloColors.TextSecondary
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            viewModel.deleteOrphanFile(orphan)
                                            if (orphanFiles.size <= 1) {
                                                showBrokenFilesDialog = false
                                            }
                                        }
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_mn_trash),
                                            contentDescription = "Delete file",
                                            tint = SiloColors.Destructive,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBrokenFilesDialog = false }) {
                    Text("Close", color = SiloColors.Accent)
                }
            }
        )
    }
}

// =============================================================================
// Helper Composables & Color Utilities
// =============================================================================

@Composable
private fun SettingsSectionHeader(
    title: String,
    iconRes: Int,
    subtitle: String? = null,
    badge: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = SiloSpacing.sm, bottom = SiloSpacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f, fill = false)
        ) {
            Box(
                modifier = Modifier
                    .size(SiloSizes.RowCompact)
                    .clip(SiloShapes.Control)
                    .background(SiloColors.Raised),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = SiloColors.Accent,
                    modifier = Modifier.size(SiloIconSize.Default)
                )
            }
            Spacer(Modifier.width(SiloSpacing.md))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = SiloColors.TextPrimary
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = SiloColors.TextSecondary
                    )
                }
            }
        }
        if (badge != null) {
            Surface(
                shape = SiloShapes.Chip,
                color = SiloColors.Raised,
                border = BorderStroke(SiloSizes.Hairline, SiloColors.Border)
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = SiloColors.TextSecondary,
                    modifier = Modifier.padding(
                        horizontal = SiloSpacing.sm,
                        vertical = SiloSpacing.xxs
                    )
                )
            }
        }
    }
}

@Composable
private fun customTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = SiloColors.Accent,
    unfocusedBorderColor = SiloColors.Border,
    focusedLabelColor = SiloColors.Accent,
    unfocusedLabelColor = SiloColors.TextSecondary,
    cursorColor = SiloColors.Accent,
    focusedTextColor = SiloColors.TextPrimary,
    unfocusedTextColor = SiloColors.TextPrimary,
    focusedContainerColor = SiloColors.Raised.copy(alpha = 0.35f),
    unfocusedContainerColor = SiloColors.Raised.copy(alpha = 0.2f),
    disabledBorderColor = SiloColors.Border.copy(alpha = 0.4f),
    disabledTextColor = SiloColors.TextSecondary.copy(alpha = 0.6f),
    disabledLabelColor = SiloColors.TextSecondary.copy(alpha = 0.6f),
    disabledContainerColor = SiloColors.Raised.copy(alpha = 0.1f)
)

private fun getPathFromUri(context: Context, uri: Uri): String? {
    try {
        val authority = uri.authority
        val docId = DocumentsContract.getTreeDocumentId(uri)
        if ("com.android.externalstorage.documents" == authority) {
            val split = docId.split(":")
            if (split.size >= 2) {
                val type = split[0]
                val relativePath = split[1]
                if ("primary".equals(type, ignoreCase = true)) {
                    return android.os.Environment.getExternalStorageDirectory().absolutePath + "/" + relativePath
                } else {
                    val extDirs = context.getExternalFilesDirs(null)
                    for (extDir in extDirs) {
                        val path = extDir.absolutePath
                        val rootIndex = path.indexOf("/Android/data")
                        if (rootIndex != -1) {
                            val rootPath = path.substring(0, rootIndex)
                            val sdCardFile = File(rootPath + "/" + relativePath)
                            if (sdCardFile.exists() || sdCardFile.mkdirs()) {
                                return sdCardFile.absolutePath
                            }
                        }
                    }
                }
            }
        } else if ("com.android.providers.downloads.documents" == authority) {
            if (docId.startsWith("raw:")) {
                return docId.substring(4)
            }
            if (docId == "downloads" || docId == "downloads-list") {
                return android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS).absolutePath
            }
            if (docId.startsWith("downloads:")) {
                return android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS).absolutePath
            }
            val idx = docId.indexOf("/storage/emulated/")
            if (idx != -1) return docId.substring(idx)
        } else if ("com.android.providers.media.documents" == authority) {
            val split = docId.split(":")
            if (split.size >= 2) {
                val type = split[0]
                val relativePath = split[1]
                if ("primary".equals(type, ignoreCase = true)) {
                    return android.os.Environment.getExternalStorageDirectory().absolutePath + "/" + relativePath
                }
            }
        }

        if (docId.startsWith("raw:")) {
            return docId.substring(4)
        }
        if (docId.contains("primary:")) {
            val idx = docId.indexOf("primary:")
            return android.os.Environment.getExternalStorageDirectory().absolutePath + "/" + docId.substring(idx + 8)
        }
        val idx = docId.indexOf("/storage/emulated/")
        if (idx != -1) return docId.substring(idx)
    } catch (_: Exception) { }
    return null
}

@Composable
private fun ThemeLivePreviewCard(theme: SiloThemeOption) {
    val p = theme.palette
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = SiloShapes.Hero,
        color = p.background,
        border = BorderStroke(SiloSizes.Hairline, p.border)
    ) {
        Column(
            modifier = Modifier.padding(SiloSpacing.md),
            verticalArrangement = Arrangement.spacedBy(SiloSpacing.sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Preview · ${theme.displayName}",
                    style = MaterialTheme.typography.labelMedium,
                    color = p.textSecondary
                )
                Box(
                    modifier = Modifier
                        .clip(SiloShapes.Keycap)
                        .background(p.navigationActive)
                        .padding(horizontal = SiloSpacing.sm, vertical = SiloSpacing.xs)
                ) {
                    Text(
                        text = "Active",
                        style = MaterialTheme.typography.labelSmall,
                        color = p.accent
                    )
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = SiloShapes.Card,
                color = p.card,
                border = BorderStroke(SiloSizes.Hairline, p.border)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(SiloSpacing.md),
                    horizontalArrangement = Arrangement.spacedBy(SiloSpacing.md),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 64.dp, height = 40.dp)
                            .clip(SiloShapes.Control)
                            .background(p.thumbnailPlaceholder)
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .height(3.dp)
                                .background(p.progressTrack)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.65f)
                                    .fillMaxHeight()
                                    .background(p.accent)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(SiloSpacing.xs)
                    ) {
                        Text(
                            text = "Surface & Card",
                            style = MaterialTheme.typography.titleSmall,
                            color = p.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Secondary text · 1080p",
                            style = MaterialTheme.typography.labelSmall,
                            color = p.textSecondary,
                            maxLines = 1
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(SiloShapes.Keycap)
                            .background(p.accent)
                            .padding(horizontal = SiloSpacing.sm, vertical = SiloSpacing.xs)
                    ) {
                        Text(
                            text = "Accent",
                            style = MaterialTheme.typography.labelSmall,
                            color = p.onAccent
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(SiloShapes.Control)
                    .background(p.navigationBar)
                    .padding(horizontal = SiloSpacing.md, vertical = SiloSpacing.sm),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(SiloSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(SiloSpacing.sm)
                            .clip(CircleShape)
                            .background(p.accent)
                    )
                    Text(
                        text = "Navigation bar",
                        style = MaterialTheme.typography.labelSmall,
                        color = p.textPrimary
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(SiloSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(SiloSpacing.sm)
                            .clip(CircleShape)
                            .background(p.success)
                    )
                    Text(
                        text = "Synced",
                        style = MaterialTheme.typography.labelSmall,
                        color = p.success
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeOptionRow(
    option: SiloThemeOption,
    selected: Boolean,
    onSelect: () -> Unit
) {
    val p = option.palette
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SiloShapes.Card)
            .clickable { onSelect() },
        shape = SiloShapes.Card,
        color = if (selected) SiloColors.Raised else SiloColors.Background,
        border = BorderStroke(
            width = SiloSizes.Hairline,
            color = if (selected) SiloColors.Accent else SiloColors.Border
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SiloSpacing.CardPaddingCompact),
            horizontalArrangement = Arrangement.spacedBy(SiloSpacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Color palette swatch preview
            Row(
                modifier = Modifier
                    .clip(SiloShapes.Control)
                    .background(p.background)
                    .padding(SiloSpacing.xs),
                horizontalArrangement = Arrangement.spacedBy(SiloSpacing.xs)
            ) {
                Box(
                    modifier = Modifier
                        .size(SiloSpacing.md)
                        .clip(CircleShape)
                        .background(p.card)
                )
                Box(
                    modifier = Modifier
                        .size(SiloSpacing.md)
                        .clip(CircleShape)
                        .background(p.raised)
                )
                Box(
                    modifier = Modifier
                        .size(SiloSpacing.md)
                        .clip(CircleShape)
                        .background(p.accent)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(SiloSpacing.xxs)
            ) {
                Text(
                    text = option.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = SiloColors.TextPrimary
                )
                Text(
                    text = option.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = SiloColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (selected) {
                Icon(
                    painter = painterResource(R.drawable.ic_mn_check),
                    contentDescription = "Selected",
                    tint = SiloColors.Accent,
                    modifier = Modifier.size(SiloIconSize.Default)
                )
            }
        }
    }
}

private fun requiresAllFilesAccess(context: Context, downloadFolder: String): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
    if (Environment.isExternalStorageManager()) return false
    val resolved = downloadFolder.trim()
    if (resolved.isEmpty()) return true
    val appInternal = context.filesDir.absolutePath
    val appExternal = context.getExternalFilesDir(null)?.absolutePath
    val isAppPrivate = resolved.startsWith(appInternal) ||
        (appExternal != null && resolved.startsWith(appExternal))
    return !isAppPrivate
}

private fun launchAllFilesAccessSettings(context: Context) {
    val packageUri = Uri.parse("package:${context.packageName}")
    val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, packageUri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        val fallback = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(fallback)
    }
}
