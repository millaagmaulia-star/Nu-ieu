package com.example

import android.Manifest
import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAndroidRectF
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.graphics.toRect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.VideoSize
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.theme.NeonRed
import com.example.ui.theme.NeonRedBright
import com.example.ui.theme.NeonRedSurface
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PitchBlack
import com.example.ui.theme.RSPmusicTheme
import com.rspmusic.app.data.model.PlaybackMode
import com.rspmusic.app.ui.components.NeonFlexBorder
import com.rspmusic.app.ui.screens.HomeScreen
import com.rspmusic.app.ui.screens.PlayerScreen
import com.rspmusic.app.ui.screens.PlaylistAndSettingsScreen
import com.rspmusic.app.viewmodel.MusicViewModel

private const val ROUTE_HOME = "home"
private const val ROUTE_PLAYER = "player"
private const val ROUTE_LIBRARY = "library"

class MainActivity : ComponentActivity() {

    private val viewModel: MusicViewModel by viewModels()
    private var videoSourceRect: Rect? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        setContent {
            RSPmusicTheme {
                RequestNotificationPermissionIfNeeded()

                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val audioFxState by viewModel.audioFxState.collectAsStateWithLifecycle()
                val playlists by viewModel.playlists.collectAsStateWithLifecycle()
                val playHistory by viewModel.playHistory.collectAsStateWithLifecycle()
                val mediaController by viewModel.mediaController.collectAsStateWithLifecycle()

                LaunchedEffect(
                    uiState.currentTrack,
                    uiState.playbackMode,
                    uiState.isPlaying,
                    uiState.videoSize
                ) {
                    updatePipParamsIfSupported()
                }

                NeonFlexBorder(
                    enabled = audioFxState.neonEdgeEnabled && !uiState.isInPipMode,
                    isPlaying = uiState.isPlaying
                ) {
                    RSPmusicAppContent(
                        uiState = uiState,
                        audioFxState = audioFxState,
                        playlists = playlists,
                        playHistory = playHistory,
                        mediaController = mediaController,
                        viewModel = viewModel,
                        onEnterPip = { triggerPipMode() },
                        onUpdateVideoSourceRect = { rect ->
                            videoSourceRect = rect
                            updatePipParamsIfSupported()
                        }
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.connectToPlaybackService()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (shouldAutoEnterPip()) {
            triggerPipMode()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        viewModel.setInPipMode(isInPictureInPictureMode)
    }

    private fun shouldAutoEnterPip(): Boolean {
        val state = viewModel.uiState.value
        return state.currentTrack != null &&
            state.playbackMode == PlaybackMode.VIDEO &&
            state.isPlaying
    }

    private fun buildPipParams(): PictureInPictureParams? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        val builder = PictureInPictureParams.Builder()
        val videoSize = viewModel.uiState.value.videoSize
        val aspectRatio = if (videoSize != VideoSize.UNKNOWN && videoSize.width > 0 && videoSize.height > 0) {
            val rawRatio = videoSize.width.toFloat() / videoSize.height.toFloat()
            val clamped = rawRatio.coerceIn(0.45f, 2.35f)
            Rational((clamped * 100).toInt(), 100)
        } else {
            Rational(16, 9)
        }
        builder.setAspectRatio(aspectRatio)
        videoSourceRect?.let { builder.setSourceRectHint(it) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(shouldAutoEnterPip())
        }
        return builder.build()
    }

    private fun updatePipParamsIfSupported() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        ) {
            buildPipParams()?.let { params ->
                runCatching { setPictureInPictureParams(params) }
            }
        }
    }

    private fun triggerPipMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        ) {
            buildPipParams()?.let { params ->
                runCatching { enterPictureInPictureMode(params) }
            }
        }
    }
}

@Composable
private fun RequestNotificationPermissionIfNeeded() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = androidx.compose.ui.platform.LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = {}
    )
    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

@Composable
private fun RSPmusicAppContent(
    uiState: com.rspmusic.app.viewmodel.MusicUiState,
    audioFxState: com.rspmusic.app.audio.AudioFxState,
    playlists: List<com.rspmusic.app.data.local.PlaylistWithTracks>,
    playHistory: List<com.rspmusic.app.data.local.PlayHistoryEntity>,
    mediaController: androidx.media3.session.MediaController?,
    viewModel: MusicViewModel,
    onEnterPip: () -> Unit,
    onUpdateVideoSourceRect: (Rect) -> Unit
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_HOME
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.statusMessage) {
        uiState.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(PitchBlack)
    ) {
        val useNavRail = maxWidth >= 600.dp
        val showChrome = !uiState.isInPipMode && currentRoute != ROUTE_PLAYER

        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavRail && showChrome) {
                NavigationRail(
                    containerColor = ObsidianSurface,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    NavigationRailItem(
                        selected = currentRoute == ROUTE_HOME,
                        onClick = { navigateTopLevel(ROUTE_HOME) },
                        icon = { Icon(Icons.Rounded.Home, contentDescription = "Home") },
                        label = { Text(stringResource(R.string.tab_home)) },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = NeonRedBright,
                            selectedTextColor = NeonRedBright,
                            indicatorColor = NeonRedSurface
                        )
                    )
                    NavigationRailItem(
                        selected = currentRoute == ROUTE_PLAYER,
                        onClick = { navigateTopLevel(ROUTE_PLAYER) },
                        icon = { Icon(Icons.Rounded.PlayCircle, contentDescription = "Player") },
                        label = { Text(stringResource(R.string.tab_player)) },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = NeonRedBright,
                            selectedTextColor = NeonRedBright,
                            indicatorColor = NeonRedSurface
                        )
                    )
                    NavigationRailItem(
                        selected = currentRoute == ROUTE_LIBRARY,
                        onClick = { navigateTopLevel(ROUTE_LIBRARY) },
                        icon = {
                            Icon(
                                Icons.AutoMirrored.Rounded.QueueMusic,
                                contentDescription = "Library & FX"
                            )
                        },
                        label = { Text(stringResource(R.string.tab_library)) },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = NeonRedBright,
                            selectedTextColor = NeonRedBright,
                            indicatorColor = NeonRedSurface
                        )
                    )
                }
            }

            Scaffold(
                containerColor = PitchBlack,
                contentWindowInsets = if (uiState.isInPipMode) WindowInsets(0, 0, 0, 0) else WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useNavRail && showChrome) {
                        NavigationBar(
                            containerColor = ObsidianSurface
                        ) {
                            NavigationBarItem(
                                selected = currentRoute == ROUTE_HOME,
                                onClick = { navigateTopLevel(ROUTE_HOME) },
                                icon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Home,
                                        contentDescription = stringResource(R.string.tab_home)
                                    )
                                },
                                label = { Text(stringResource(R.string.tab_home)) },
                                modifier = Modifier.testTag("nav_home_tab"),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = NeonRedBright,
                                    selectedTextColor = NeonRedBright,
                                    indicatorColor = NeonRedSurface,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                            NavigationBarItem(
                                selected = currentRoute == ROUTE_PLAYER,
                                onClick = { navigateTopLevel(ROUTE_PLAYER) },
                                icon = {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayCircle,
                                        contentDescription = stringResource(R.string.tab_player)
                                    )
                                },
                                label = { Text(stringResource(R.string.tab_player)) },
                                modifier = Modifier.testTag("nav_player_tab"),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = NeonRedBright,
                                    selectedTextColor = NeonRedBright,
                                    indicatorColor = NeonRedSurface,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                            NavigationBarItem(
                                selected = currentRoute == ROUTE_LIBRARY,
                                onClick = { navigateTopLevel(ROUTE_LIBRARY) },
                                icon = {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                        contentDescription = stringResource(R.string.tab_library)
                                    )
                                },
                                label = { Text(stringResource(R.string.tab_library)) },
                                modifier = Modifier.testTag("nav_library_tab"),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = NeonRedBright,
                                    selectedTextColor = NeonRedBright,
                                    indicatorColor = NeonRedSurface,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = ROUTE_HOME,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    composable(ROUTE_HOME) {
                        HomeScreen(
                            uiState = uiState,
                            neonEdgeEnabled = audioFxState.neonEdgeEnabled,
                            playlists = playlists,
                            onToggleNeonEdge = viewModel::setNeonEdgeEnabled,
                            onSearchQueryChange = viewModel::updateSearchQuery,
                            onSearchSubmit = viewModel::searchVideos,
                            onVideoClick = { item ->
                                viewModel.playVideo(item)
                                navigateTopLevel(ROUTE_PLAYER)
                            },
                            onAddToPlaylist = viewModel::addTrackToPlaylist,
                            onMiniPlayerClick = { navigateTopLevel(ROUTE_PLAYER) },
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onSkipNext = viewModel::skipNext
                        )
                    }

                    composable(ROUTE_PLAYER) {
                        PlayerScreen(
                            uiState = uiState,
                            mediaController = mediaController,
                            playlists = playlists,
                            onMinimize = {
                                if (!navController.popBackStack()) {
                                    navigateTopLevel(ROUTE_HOME)
                                }
                            },
                            onSwitchMode = viewModel::switchPlaybackMode,
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onSeekTo = viewModel::seekTo,
                            onSeekBy = viewModel::seekBy,
                            onSkipNext = viewModel::skipNext,
                            onSkipPrevious = viewModel::skipPrevious,
                            onOpenAudioFx = { navigateTopLevel(ROUTE_LIBRARY) },
                            onEnterPip = onEnterPip,
                            onAddToPlaylist = viewModel::addTrackToPlaylist,
                            onVideoViewportPositioned = { coords ->
                                val rect = coords.boundsInWindow().toAndroidRectF().toRect()
                                onUpdateVideoSourceRect(rect)
                            }
                        )
                    }

                    composable(ROUTE_LIBRARY) {
                        PlaylistAndSettingsScreen(
                            playlists = playlists,
                            playHistory = playHistory,
                            audioFxState = audioFxState,
                            onCreatePlaylist = viewModel::createPlaylist,
                            onDeletePlaylist = viewModel::deletePlaylist,
                            onPlayPlaylist = { playlist, idx ->
                                viewModel.playPlaylist(playlist, idx)
                                navigateTopLevel(ROUTE_PLAYER)
                            },
                            onRemoveTrackFromPlaylist = viewModel::removeTrackFromPlaylist,
                            onPlayHistoryItem = { historyEntry ->
                                viewModel.playHistoryItem(historyEntry)
                                navigateTopLevel(ROUTE_PLAYER)
                            },
                            onClearHistory = viewModel::clearHistory,
                            onEqEnabledChange = viewModel::setEqEnabled,
                            onBassBoostEnabledChange = viewModel::setBassBoostEnabled,
                            onBandLevelChange = viewModel::setBandLevel,
                            onBassStrengthChange = viewModel::setBassStrength,
                            onApplyPreset = viewModel::applyPreset,
                            onSavePreset = viewModel::saveCustomPreset,
                            onDeletePreset = viewModel::deleteCustomPreset,
                            onToggleNeonEdge = viewModel::setNeonEdgeEnabled
                        )
                    }
                }
            }
        }
    }
}
