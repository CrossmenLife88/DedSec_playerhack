package com.example.dedsec_playerhack

import android.Manifest
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.example.dedsec_playerhack.data.AppDatabase
import com.example.dedsec_playerhack.data.ExtendedTrackInfo
import com.example.dedsec_playerhack.data.FolderImporter
import com.example.dedsec_playerhack.data.MusicFolder
import com.example.dedsec_playerhack.data.Track
import com.example.dedsec_playerhack.data.displayTitle
import com.example.dedsec_playerhack.data.formatFileSize
import com.example.dedsec_playerhack.data.getExtendedTrackInfo
import com.example.dedsec_playerhack.player.PlayerManager
import com.example.dedsec_playerhack.ui.FullPlayerScreen
import com.example.dedsec_playerhack.ui.MiniPlayer
import com.example.dedsec_playerhack.ui.TrackCoverArt
import com.example.dedsec_playerhack.ui.theme.DedSec_playerhackTheme
import com.example.dedsec_playerhack.ui.settings.SettingsWindow
import com.example.dedsec_playerhack.ui.settings.PlayerSettingsState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.io.File
import com.example.dedsec_playerhack.ui.HackVisualScreen

class MainActivity : ComponentActivity() {
    private lateinit var playerManager: PlayerManager

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        playerManager = PlayerManager(this)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            DedSec_playerhackTheme {
                MainScreen(playerManager = playerManager)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        playerManager.release()
    }
}

enum class TrackSortMode(val label: String) {
    NAME("NAME"), ARTIST("ARTIST"), DATE("DATE");
    fun next(): TrackSortMode = when (this) {
        NAME -> ARTIST
        ARTIST -> DATE
        DATE -> NAME
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun MainScreen(playerManager: PlayerManager) {
    val context = LocalContext.current
    val db = remember { AppDatabase.getInstance(context) }
    val coroutineScope = rememberCoroutineScope()

    val folders by db.musicFolderDao().getAllSortedByDate().collectAsState(initial = emptyList())

    var selectedFolder by remember { mutableStateOf<MusicFolder?>(null) }
    var actionFolder by remember { mutableStateOf<MusicFolder?>(null) }
    var pendingCoverFolder by remember { mutableStateOf<MusicFolder?>(null) }
    var isFullPlayerVisible by remember { mutableStateOf(false) }
    var showTrackInfo by remember { mutableStateOf(false) }
    var extendedInfo by remember { mutableStateOf<ExtendedTrackInfo?>(null) }
    var sortMode by remember { mutableStateOf(TrackSortMode.NAME) }
    var folderSearchQuery by remember { mutableStateOf("") }
    var trackSearchQuery by remember { mutableStateOf("") }
    var showSettings by remember { mutableStateOf(false) }
    var eqAboveMiniPlayer by rememberSaveable { mutableStateOf(false) }
    var tallFolderRows by rememberSaveable { mutableStateOf(false) }
    var renamingTrack by remember { mutableStateOf<Track?>(null) }
    var renameText by remember { mutableStateOf(TextFieldValue("")) }

    // Hoisted so both the top bar (TOTAL label) and the folder content below
    // can read the same live list without two separate DB collectors.
    val tracks by remember(selectedFolder) {
        selectedFolder?.let { db.trackDao().getByFolder(it.id) } ?: flowOf(emptyList())
    }.collectAsState(initial = emptyList())

    var showRemainingTime by rememberSaveable { mutableStateOf(false) }

    var showHackScreen by remember { mutableStateOf(false) }
    var tapCount by remember { mutableStateOf(0) }
    var lastTapTime by remember { mutableStateOf(0L) }

    val colors = playerManager.playerColors
    val cAccent = colors?.accent ?: Color.White
    val cDim = colors?.accentDim ?: Color.Gray
    val cActive = colors?.active ?: Color.Green

    LaunchedEffect(selectedFolder) {
        trackSearchQuery = ""
    }
    LaunchedEffect(showTrackInfo, playerManager.currentTrack?.uri) {
        if (showTrackInfo) {
            val track = playerManager.currentTrack
            extendedInfo = if (track != null) {
                withContext(Dispatchers.IO) { getExtendedTrackInfo(context, track.uri) }
            } else null
        } else {
            extendedInfo = null
        }
    }

    BackHandler(enabled = isFullPlayerVisible || selectedFolder != null || actionFolder != null || showHackScreen || showTrackInfo || showSettings || renamingTrack != null) {
        when {
            renamingTrack != null -> renamingTrack = null
            showSettings -> showSettings = false
            showTrackInfo -> showTrackInfo = false
            isFullPlayerVisible -> isFullPlayerVisible = false
            showHackScreen -> showHackScreen = false
            actionFolder != null -> actionFolder = null
            selectedFolder != null -> selectedFolder = null
        }
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult

        context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION
        )

        (context as ComponentActivity).lifecycleScope.launch {
            val importer = FolderImporter(context)
            val scannedTracks = importer.scanFolder(uri)

            val folderName = uri.lastPathSegment?.substringAfterLast("/") ?: "Папка"
            val folderId = db.musicFolderDao().insert(
                MusicFolder(
                    uri = uri.toString(),
                    displayName = folderName,
                    dateAdded = System.currentTimeMillis()
                )
            )

            val tracksToSave = scannedTracks.map { scanned ->
                Track(
                    folderId = folderId,
                    uri = scanned.uri,
                    title = scanned.title,
                    artist = scanned.artist,
                    durationMs = scanned.durationMs,
                    hasCoverArt = scanned.hasCoverArt
                )
            }
            db.trackDao().insertAll(tracksToSave)

            Toast.makeText(context, "Импортировано треков: ${tracksToSave.size}", Toast.LENGTH_SHORT).show()
        }
    }

    val coverPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        val targetFolder = pendingCoverFolder
        pendingCoverFolder = null
        if (uri == null || targetFolder == null) return@rememberLauncherForActivityResult

        (context as ComponentActivity).lifecycleScope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                saveCoverImageToInternalStorage(context, targetFolder.id, uri)
            }
            if (savedPath != null) {
                db.musicFolderDao().setCoverImagePath(targetFolder.id, savedPath)
            } else {
                Toast.makeText(context, "Не удалось сохранить обложку", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        Scaffold(
            containerColor = Color.Black,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Black,
                        titleContentColor = cAccent,
                        navigationIconContentColor = cAccent,
                        actionIconContentColor = cAccent
                    ),
                    title = {
                        Text(
                            text = if (selectedFolder == null) ">> DEDSEC_PLAYER.BAT" else ">> ${selectedFolder?.displayName}",
                            style = MaterialTheme.typography.titleLarge,
                            color = cAccent,
                            modifier = Modifier.combinedClickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() },
                                onClick = {
                                    val now = System.currentTimeMillis()
                                    if (now - lastTapTime > 1500) tapCount = 0
                                    lastTapTime = now
                                    tapCount++
                                    if (tapCount >= 5) {
                                        tapCount = 0
                                        showHackScreen = true
                                    }
                                },
                                onLongClick = {
                                    if (selectedFolder == null) showSettings = true
                                }
                            )
                        )
                    },
                    navigationIcon = {
                        if (selectedFolder != null) {
                            IconButton(onClick = { selectedFolder = null }) {
                                Text("<", style = MaterialTheme.typography.titleLarge, color = cAccent)
                            }
                        }
                    },
                    actions = {
                        if (selectedFolder == null) {
                            Text(
                                text = "[+]",
                                style = MaterialTheme.typography.titleLarge,
                                color = cAccent,
                                modifier = Modifier
                                    .clickable { folderPickerLauncher.launch(null) }
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        } else {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = ">>TOTAL = ${tracks.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cDim,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                                )
                                Text(
                                    text = "[SORT: ${sortMode.label}]",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = cActive,
                                    modifier = Modifier
                                        .clickable { sortMode = sortMode.next() }
                                        .padding(horizontal = 16.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (playerManager.currentTrack != null) {
                    Surface(
                        color = Color.Transparent,
                        contentColor = cAccent,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp
                    ) {
                        MiniPlayer(
                            playerManager = playerManager,
                            onExpand = { isFullPlayerVisible = true },
                            showRemainingTime = showRemainingTime,
                            showEqualizer = eqAboveMiniPlayer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 12.dp)
            ) {
                if (selectedFolder == null) {
                    val filteredFolders = remember(folders, folderSearchQuery) {
                        if (folderSearchQuery.isBlank()) folders
                        else folders.filter { it.displayName.contains(folderSearchQuery, ignoreCase = true) }
                    }

                    if (folders.isNotEmpty()) {
                        DedSecSearchField(
                            query = folderSearchQuery,
                            onQueryChange = { folderSearchQuery = it },
                            placeholder = "search directories...",
                            accentColor = cAccent,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    }

                    if (filteredFolders.isEmpty()) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = if (folders.isEmpty()) "[SYSTEM] >> No directories loaded. Tap [+] above." else "[SYSTEM] >> No matches.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = cDim
                        )
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(filteredFolders, key = { it.id }) { folder ->
                                val borderColor = if (folder.isPinned) Color(0xFFFFD700) else Color.White
                                val hasCover = !folder.coverImagePath.isNullOrBlank()

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp)
                                        .border(1.dp, borderColor)
                                        .background(Color.Black)
                                        .combinedClickable(
                                            onClick = { selectedFolder = folder },
                                            onLongClick = { actionFolder = folder }
                                        )
                                        .padding(12.dp)
                                ) {
                                    if (hasCover) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            FolderCoverImage(
                                                path = folder.coverImagePath!!,
                                                modifier = Modifier
                                                    .size(56.dp)
                                                    .border(1.dp, Color.White)
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Text(
                                                text = (if (folder.isPinned) "★ " else "") + "♫♫ [DIR] >> ${folder.displayName}",
                                                color = if (folder.isPinned) Color(0xFFFFD700) else cAccent,
                                                style = MaterialTheme.typography.bodyLarge
                                            )
                                        }
                                    } else {
                                        Column {
                                            Text(
                                                text = (if (folder.isPinned) "★ " else "") + "♫♫ [DIR] >> ${folder.displayName}",
                                                color = if (folder.isPinned) Color(0xFFFFD700) else cAccent,
                                                style = MaterialTheme.typography.bodyLarge
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val currentFolder = selectedFolder!!
                    val sortedTracks = remember(tracks, sortMode) {
                        when (sortMode) {
                            TrackSortMode.NAME -> tracks.sortedBy { it.displayTitle.lowercase() }
                            TrackSortMode.ARTIST -> tracks.sortedBy { (it.artist ?: "").lowercase() }
                            TrackSortMode.DATE -> tracks.sortedByDescending { it.dateAdded }
                        }
                    }
                    val filteredTracks = remember(sortedTracks, trackSearchQuery) {
                        if (trackSearchQuery.isBlank()) sortedTracks
                        else sortedTracks.filter {
                            it.displayTitle.contains(trackSearchQuery, ignoreCase = true) ||
                                    (it.artist?.contains(trackSearchQuery, ignoreCase = true) == true)
                        }
                    }

                    if (tracks.isNotEmpty()) {
                        DedSecSearchField(
                            query = trackSearchQuery,
                            onQueryChange = { trackSearchQuery = it },
                            placeholder = "search tracks...",
                            accentColor = cAccent,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    }

                    if (filteredTracks.isEmpty()) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = if (tracks.isEmpty()) "[SYSTEM] >> Directory is empty." else "[SYSTEM] >> No matches.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = cDim
                        )
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(filteredTracks, key = { it.id }) { track ->
                                val isCurrentPlaying = playerManager.currentTrack?.id == track.id

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                        .border(1.dp, if (isCurrentPlaying) cActive else Color.White)
                                        .background(Color.Black)
                                        .combinedClickable(
                                            onClick = { playerManager.playPlaylist(filteredTracks, track) },
                                            onLongClick = {
                                                renamingTrack = track
                                                renameText = TextFieldValue(track.displayTitle)
                                            }
                                        )
                                        .padding(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .border(1.dp, Color.White.copy(alpha = 0.5f))
                                                    .background(Color.DarkGray)
                                            ) {
                                                TrackCoverArt(track = track, modifier = Modifier.fillMaxSize(), compact = true)
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column {
                                                Text(
                                                    text = track.displayTitle,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = if (isCurrentPlaying) cActive else cAccent
                                                )
                                                Text(
                                                    text = if (track.artist.isNullOrBlank()) "UNKNOWN_ARTIST" else track.artist!!,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = cDim
                                                )
                                            }
                                        }
                                        Text(
                                            text = formatDuration(track.durationMs),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (isCurrentPlaying) cActive else cAccent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        actionFolder?.let { folder ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) { actionFolder = null }
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .width(280.dp)
                        .border(1.dp, Color.White)
                        .background(Color.Black)
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) { }
                        .padding(16.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = ">> ACTIONS",
                                style = MaterialTheme.typography.titleMedium,
                                color = cAccent
                            )
                            Text(
                                text = "[X]",
                                color = cAccent,
                                modifier = Modifier
                                    .clickable { actionFolder = null }
                                    .padding(4.dp)
                            )
                        }

                        Spacer(Modifier.height(16.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    coroutineScope.launch {
                                        db.musicFolderDao().setPinned(folder.id, !folder.isPinned)
                                    }
                                    actionFolder = null
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = Color(0xFFFFD700),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (folder.isPinned) "UNSTAR" else "STAR",
                                color = Color(0xFFFFD700),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (folder.coverImagePath.isNullOrBlank()) {
                                        pendingCoverFolder = folder
                                        actionFolder = null
                                        coverPickerLauncher.launch("image/*")
                                    } else {
                                        val oldPath = folder.coverImagePath
                                        coroutineScope.launch {
                                            withContext(Dispatchers.IO) {
                                                oldPath?.let { File(it).delete() }
                                            }
                                            db.musicFolderDao().setCoverImagePath(folder.id, null)
                                        }
                                        actionFolder = null
                                    }
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "♫♫",
                                color = cAccent,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (folder.coverImagePath.isNullOrBlank()) "ADD PHOTO" else "DELETE PHOTO",
                                color = cAccent,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    coroutineScope.launch {
                                        db.trackDao().deleteByFolder(folder.id)
                                        db.musicFolderDao().delete(folder)
                                        Toast.makeText(context, "Directory removed", Toast.LENGTH_SHORT).show()
                                    }
                                    actionFolder = null
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = null,
                                tint = Color(0xFFFF003C),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "DELETE",
                                color = Color(0xFFFF003C),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            }
        }

        if (showSettings) {
            SettingsWindow(
                settings = PlayerSettingsState(
                    equalizerAboveMiniPlayer = eqAboveMiniPlayer,
                    tallFolderRows = tallFolderRows,
                ),
                cAccent = cAccent,
                onEqualizerAboveMiniPlayerChange = { eqAboveMiniPlayer = it },
                onTallFolderRowsChange = { tallFolderRows = it },
                onDismiss = { showSettings = false },
            )
        }

        renamingTrack?.let { track ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.9f))
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) { renamingTrack = null }
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .width(300.dp)
                        .border(1.dp, cAccent)
                        .background(Color.Black)
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) { }
                        .padding(16.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = ">> RENAME.SYS",
                                style = MaterialTheme.typography.titleMedium,
                                color = cAccent
                            )
                            Text(
                                text = "[X]",
                                color = cAccent,
                                modifier = Modifier
                                    .clickable { renamingTrack = null }
                                    .padding(4.dp)
                            )
                        }

                        Spacer(Modifier.height(16.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, cAccent.copy(alpha = 0.5f))
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            BasicTextField(
                                value = renameText,
                                onValueChange = { renameText = it },
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = cAccent),
                                cursorBrush = SolidColor(cAccent),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Spacer(Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (track.customTitle != null) {
                                Text(
                                    text = "RESET",
                                    color = Color(0xFFFF003C),
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier
                                        .clickable {
                                            coroutineScope.launch {
                                                db.trackDao().setCustomTitle(track.id, null)
                                            }
                                            renamingTrack = null
                                        }
                                        .padding(8.dp)
                                )
                            } else {
                                Spacer(modifier = Modifier.width(1.dp))
                            }
                            Text(
                                text = "SAVE",
                                color = cActive,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier
                                    .clickable {
                                        val newTitle = renameText.text.trim().ifBlank { null }
                                        coroutineScope.launch {
                                            db.trackDao().setCustomTitle(track.id, newTitle)
                                        }
                                        renamingTrack = null
                                    }
                                    .padding(8.dp)
                            )
                        }
                    }
                }
            }
        }

        if (isFullPlayerVisible) {
            FullPlayerScreen(
                playerManager = playerManager,
                showRemainingTime = showRemainingTime,
                onToggleShowRemainingTime = { showRemainingTime = !showRemainingTime },
                onClose = { isFullPlayerVisible = false },
                onPropertiesClick = { showTrackInfo = true }
            )
        }

        if (showTrackInfo) {
            playerManager.currentTrack?.let { track ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.9f))
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) { showTrackInfo = false }
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .width(320.dp)
                            .heightIn(max = 520.dp)
                            .border(1.dp, cAccent)
                            .background(Color.Black)
                            .clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() }
                            ) { }
                            .padding(16.dp)
                    ) {
                        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = ">> TRACK_INFO.SYS",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = cAccent
                                )
                                Text(
                                    text = "[X]",
                                    color = cAccent,
                                    modifier = Modifier
                                        .clickable { showTrackInfo = false }
                                        .padding(4.dp)
                                )
                            }
                            Spacer(Modifier.height(16.dp))

                            InfoRow("TITLE", track.displayTitle, cDim, cAccent)
                            if (track.customTitle != null) {
                                InfoRow("ORIGINAL_TITLE", track.title, cDim, cAccent, small = true)
                            }
                            InfoRow("ARTIST", if (track.artist.isNullOrBlank()) "UNKNOWN" else track.artist!!, cDim, cAccent)
                            InfoRow("ALBUM", extendedInfo?.album ?: "—", cDim, cAccent)
                            InfoRow("GENRE", extendedInfo?.genre ?: "—", cDim, cAccent)
                            InfoRow("YEAR", extendedInfo?.year ?: "—", cDim, cAccent)
                            InfoRow("COMPOSER", extendedInfo?.composer ?: "—", cDim, cAccent)
                            InfoRow("DURATION", formatDuration(track.durationMs), cDim, cAccent)
                            InfoRow("BITRATE", extendedInfo?.bitrate ?: "—", cDim, cAccent)
                            InfoRow("FORMAT", extendedInfo?.mimeType ?: "—", cDim, cAccent)
                            InfoRow("FILE_SIZE", formatFileSize(extendedInfo?.fileSizeBytes), cDim, cAccent)
                            InfoRow("FILE_NAME", extendedInfo?.fileName ?: "—", cDim, cAccent, small = true)
                            InfoRow("COVER_ART", if (track.hasCoverArt) "YES" else "NO", cDim, cAccent)
                            InfoRow("FILE_URI", track.uri, cDim, cAccent, small = true)

                            if (extendedInfo == null) {
                                Spacer(Modifier.height(8.dp))
                                Text(text = "LOADING...", color = cDim, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

// ================= Пасхалка (5 тапов) =================
        if (showHackScreen) {
            HackVisualScreen(onClose = { showHackScreen = false })
        }
    }
}

fun formatDuration(durationMs: Long): String {
    val totalSeconds = durationMs / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
}

@Composable
fun DedSecSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, accentColor.copy(alpha = 0.5f))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(">> ", color = accentColor, style = MaterialTheme.typography.bodyMedium)
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = accentColor.copy(alpha = 0.4f),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = accentColor),
                    cursorBrush = SolidColor(accentColor),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                Text(
                    text = "[X]",
                    color = accentColor,
                    modifier = Modifier
                        .clickable { onQueryChange("") }
                        .padding(start = 6.dp)
                )
            }
        }
    }
}
@Composable
fun InfoRow(label: String, value: String, labelColor: Color, valueColor: Color, small: Boolean = false) {
    Column(modifier = Modifier.padding(vertical = 6.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = labelColor)
        Text(
            text = value,
            style = if (small) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodyMedium,
            color = valueColor
        )
    }
}

// Decodes a locally-stored cover image file off the main thread and draws it,
// cropped to fill its bounds. Shows nothing while decoding (folder row still
// has its dark background underneath).
@Composable
fun FolderCoverImage(path: String, modifier: Modifier = Modifier) {
    var bitmap by remember(path) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(path) {
        bitmap = withContext(Dispatchers.IO) {
            BitmapFactory.decodeFile(path)?.asImageBitmap()
        }
    }

    Box(modifier = modifier.background(Color.DarkGray)) {
        bitmap?.let {
            Image(
                bitmap = it,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
    }
}

// Copies the picked image into the app's private storage as
// covers/cover_<folderId>.jpg, overwriting any previous cover for that
// folder. Returns the absolute path to store in the database, or null on
// failure.
suspend fun saveCoverImageToInternalStorage(
    context: android.content.Context,
    folderId: Long,
    sourceUri: Uri
): String? {
    return try {
        val coversDir = File(context.filesDir, "covers").apply { mkdirs() }
        val destFile = File(coversDir, "cover_$folderId.jpg")
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            destFile.outputStream().use { output -> input.copyTo(output) }
        } ?: return null
        destFile.absolutePath
    } catch (e: Exception) {
        null
    }
}