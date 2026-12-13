package com.meru.vaultgallery

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.VideoFrameDecoder
import java.io.File

private val BgDark = Color(0xFF0D0B12)
private val CardDark = Color(0xFF191624)
private val AccentPurple = Color(0xFF9D6BFF)

private val VideoExts = setOf("mp4", "mkv", "webm", "mov", "avi", "m4v", "3gp", "ts")
private val ImageExts = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic")

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val externalUri: Uri? = if (intent?.action == Intent.ACTION_VIEW) intent.data else null

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = BgDark,
                    surface = CardDark,
                    primary = AccentPurple,
                    onBackground = Color.White,
                    onSurface = Color.White
                )
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = BgDark) {
                    VaultGalleryApp(externalUri = externalUri)
                }
            }
        }
    }
}

fun hasAllFilesAccess(): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Environment.isExternalStorageManager()
    } else true
}

fun File.isVideoFile(): Boolean = extension.lowercase() in VideoExts
fun File.isImageFile(): Boolean = extension.lowercase() in ImageExts
fun File.isMediaFile(): Boolean = isVideoFile() || isImageFile()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultGalleryApp(externalUri: Uri?) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("vault_prefs", Context.MODE_PRIVATE) }
    val rootStorage = remember { Environment.getExternalStorageDirectory() }

    var permissionGranted by remember { mutableStateOf(hasAllFilesAccess()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionGranted = hasAllFilesAccess()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (externalUri != null) {
        SingleUriViewer(uri = externalUri)
        return
    }

    if (!permissionGranted) {
        PermissionScreen(onRequestPermission = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                    data = Uri.parse("package:${context.packageName}")
                }
                context.startActivity(intent)
            }
        })
        return
    }

    val imageLoader = remember {
        ImageLoader.Builder(context)
            .components { add(VideoFrameDecoder.Factory()) }
            .crossfade(true)
            .build()
    }

    var homePath by remember {
        mutableStateOf(prefs.getString("home_path", rootStorage.absolutePath) ?: rootStorage.absolutePath)
    }
    var currentDir by remember {
        val saved = File(homePath)
        mutableStateOf(if (saved.exists() && saved.isDirectory) saved else rootStorage)
    }
    var viewerStartIndex by remember { mutableStateOf<Int?>(null) }

    val (subfolders, mediaFiles) = remember(currentDir) {
        val children = currentDir.listFiles()?.toList().orEmpty()
        val dirs = children
            .filter { it.isDirectory && it.name != ".thumbnails" }
            .sortedBy { it.name.lowercase() }
        val media = children
            .filter { it.isFile && it.isMediaFile() }
            .sortedByDescending { it.lastModified() }
        dirs to media
    }

    BackHandler(enabled = viewerStartIndex != null || currentDir.absolutePath != rootStorage.absolutePath) {
        if (viewerStartIndex != null) {
            viewerStartIndex = null
        } else {
            currentDir.parentFile?.let { parent ->
                if (parent.absolutePath.startsWith(rootStorage.absolutePath)) {
                    currentDir = parent
                }
            }
        }
    }

    if (viewerStartIndex != null && mediaFiles.isNotEmpty()) {
        MediaPagerViewer(
            files = mediaFiles,
            initialIndex = viewerStartIndex!!.coerceIn(0, mediaFiles.lastIndex),
            imageLoader = imageLoader,
            onClose = { viewerStartIndex = null }
        )
    } else {
        val isPinnedHome = currentDir.absolutePath == homePath
        Scaffold(
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = BgDark),
                    navigationIcon = {
                        if (currentDir.absolutePath != rootStorage.absolutePath) {
                            IconButton(onClick = {
                                currentDir.parentFile?.let { currentDir = it }
                            }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás", tint = Color.White)
                            }
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = if (currentDir.absolutePath == rootStorage.absolutePath) "Almacenamiento" else currentDir.name,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = currentDir.absolutePath.removePrefix(rootStorage.absolutePath).ifEmpty { "/" },
                                fontSize = 11.sp,
                                color = Color.Gray,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            val newHome = if (isPinnedHome) rootStorage.absolutePath else currentDir.absolutePath
                            homePath = newHome
                            prefs.edit().putString("home_path", newHome).apply()
                        }) {
                            Icon(
                                imageVector = if (isPinnedHome) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = "Fijar como carpeta de inicio",
                                tint = if (isPinnedHome) AccentPurple else Color.LightGray
                            )
                        }
                    }
                )
            }
        ) { padding ->
            if (subfolders.isEmpty() && mediaFiles.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Carpeta vacía", color = Color.Gray)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(
                        top = padding.calculateTopPadding() + 6.dp,
                        bottom = padding.calculateBottomPadding() + 16.dp,
                        start = 6.dp,
                        end = 6.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(subfolders, key = { _, f -> f.absolutePath }) { _, folder ->
                        FolderTile(folder = folder, onClick = { currentDir = folder })
                    }
                    itemsIndexed(mediaFiles, key = { _, f -> f.absolutePath }) { index, file ->
                        MediaTile(
                            file = file,
                            imageLoader = imageLoader,
                            onClick = { viewerStartIndex = index }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FolderTile(folder: File, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(10.dp))
            .background(CardDark)
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Icon(
            imageVector = Icons.Default.Folder,
            contentDescription = null,
            tint = AccentPurple,
            modifier = Modifier.size(34.dp)
        )
        Text(
            text = folder.name,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun MediaTile(file: File, imageLoader: ImageLoader, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(10.dp))
            .background(CardDark)
            .clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = file,
            imageLoader = imageLoader,
            contentDescription = file.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        if (file.isVideoFile()) {
            Icon(
                imageVector = Icons.Default.PlayCircleFilled,
                contentDescription = "Video",
                tint = Color.White.copy(alpha = 0.88f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(36.dp)
            )
        }
    }
}

@Composable
fun MediaPagerViewer(
    files: List<File>,
    initialIndex: Int,
    imageLoader: ImageLoader,
    onClose: () -> Unit
) {
    val pagerState = rememberPagerState(initialPage = initialIndex, pageCount = { files.size })

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val file = files[page]
            val isCurrentPage = pagerState.currentPage == page
            if (file.isVideoFile()) {
                AutoPlayVideoPlayer(
                    uri = Uri.fromFile(file),
                    isActive = isCurrentPage
                )
            } else {
                AsyncImage(
                    model = file,
                    imageLoader = imageLoader,
                    contentDescription = file.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Cerrar", tint = Color.White)
            }
            Text(
                text = files[pagerState.currentPage].name,
                color = Color.White,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun AutoPlayVideoPlayer(uri: Uri, isActive: Boolean) {
    val context = LocalContext.current
    val exoPlayer = remember(uri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(uri))
            repeatMode = Player.REPEAT_MODE_ONE
            prepare()
        }
    }

    LaunchedEffect(isActive) {
        exoPlayer.playWhenReady = isActive
        if (!isActive) exoPlayer.pause()
    }

    DisposableEffect(uri) {
        onDispose { exoPlayer.release() }
    }

    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                player = exoPlayer
                useController = true
                controllerShowTimeoutMs = 2000
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
fun SingleUriViewer(uri: Uri) {
    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AutoPlayVideoPlayer(uri = uri, isActive = true)
    }
}

@Composable
fun PermissionScreen(onRequestPermission: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Acceso a carpetas locales",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Activa el permiso para leer carpetas con archivo .nomedia y mantener tu árbol de subcarpetas intacto sin conexión.",
            fontSize = 14.sp,
            color = Color.LightGray
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(onClick = onRequestPermission) {
            Text("Conceder permiso")
        }
    }
}
