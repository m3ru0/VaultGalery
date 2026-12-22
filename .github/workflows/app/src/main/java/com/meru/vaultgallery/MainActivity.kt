package com.meru.vaultgallery

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

// Paleta Mualani adaptada a modo oscuro
private val VaultBg = Color(0xFF1D2335)          // Lienzo oscuro derivado de #2B334C
private val VaultSurface = Color(0xFF2B334C)     // Tarjetas, barra inferior, menús
private val VaultSurfaceSoft = Color(0xFF343E5C) // Superficies elevadas / inputs
private val VaultIce = Color(0xFFE1E9EE)         // Textos claros y cápsulas
private val VaultRoyalBlue = Color(0xFF3755BB)   // Acento primario
private val VaultSkyBlue = Color(0xFF7AB6D1)     // Acento secundario (+ ordenar / sugerencias)
private val VaultSand = Color(0xFFDEB485)        // Acento cálido (Favoritos / #1 espacio)

private val RingExtraColors = listOf(
    VaultSand,
    VaultRoyalBlue,
    VaultSkyBlue,
    VaultIce,
    Color(0xFF5D76C8),
    Color(0xFF4F8FAA),
    Color(0xFFB5926B)
)

private val PresetHexColors = listOf(
    "#3755BB", // Royal Blue
    "#7AB6D1", // Sky Blue
    "#DEB485", // Sand
    "#2B334C", // Deep Navy
    "#6B5B95", // Muted Purple
    "#4A7C6F", // Sage Green
    "#8C4A5E", // Dusty Berry
    "#A8432F"  // Brick Red
)

private val VideoExts = setOf("mp4", "mkv", "webm", "mov", "avi", "m4v", "3gp", "ts")
private val ImageExts = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic")
private val LongIdCutRegex = Regex("""_+\d{8,}.*$""")
private val GenericPrefixes = setOf(
    "img", "vid", "screenshot", "pxl", "dsc", "dcim",
    "photo", "video", "image", "media", "save", "download", "whatsapp"
)

enum class VaultTab(val label: String, val icon: ImageVector) {
    GALLERY("Galería", Icons.Default.PhotoLibrary),
    VIDEOS("Videos", Icons.Default.VideoLibrary),
    ALBUMS("Álbumes", Icons.Default.Folder),
    FAVORITES("Favoritos", Icons.Default.Favorite)
}

enum class SortOption(val shortLabel: String, val fullLabel: String) {
    DATE_DESC("Fecha ↓", "Fecha (más recientes)"),
    DATE_ASC("Fecha ↑", "Fecha (más antiguos)"),
    NAME_ASC("Nombre A-Z", "Nombre (A–Z)"),
    NAME_DESC("Nombre Z-A", "Nombre (Z–A)"),
    SIZE_DESC("Tamaño ↓", "Tamaño (mayor primero)"),
    SIZE_ASC("Tamaño ↑", "Tamaño (menor primero)"),
    TYPE_IMAGES_FIRST("Imágenes", "Tipo (imágenes primero)"),
    TYPE_VIDEOS_FIRST("Videos", "Tipo (videos primero)")
}

data class FolderSuggestion(
    val prefix: String,
    val files: List<File>,
    val existingFolder: File?
)

data class StorageBucket(
    val label: String,
    val sizeBytes: Long,
    val fileCount: Int,
    val isSecondary: Boolean,
    val color: Color
)

data class StorageReport(
    val buckets: List<StorageBucket>,
    val totalBytes: Long,
    val totalFiles: Int
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        val externalUri: Uri? = if (intent?.action == Intent.ACTION_VIEW) intent.data else null

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = VaultBg,
                    surface = VaultSurface,
                    surfaceVariant = VaultSurfaceSoft,
                    primary = VaultRoyalBlue,
                    secondary = VaultSkyBlue,
                    tertiary = VaultSand,
                    onBackground = VaultIce,
                    onSurface = VaultIce,
                    onPrimary = VaultIce,
                    onSecondary = VaultSurface,
                    onTertiary = VaultSurface
                )
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = VaultBg) {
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

fun parseHexColor(hex: String, fallback: Color = VaultRoyalBlue): Color {
    return try {
        val clean = hex.trim().removePrefix("#")
        if (clean.length == 6 || clean.length == 8) {
            Color(android.graphics.Color.parseColor("#$clean"))
        } else fallback
    } catch (_: Exception) {
        fallback
    }
}

fun contrastIconColor(bg: Color): Color {
    val luminance = 0.299f * bg.red + 0.587f * bg.green + 0.114f * bg.blue
    return if (luminance > 0.58f) VaultSurface else VaultIce
}

fun File.isVideoFile(): Boolean = extension.lowercase() in VideoExts
fun File.isImageFile(): Boolean = extension.lowercase() in ImageExts
fun File.isMediaFile(): Boolean = isVideoFile() || isImageFile()

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
    val gb = mb / 1024.0
    return String.format(Locale.US, "%.2f GB", gb)
}

fun loadSecondaryPaths(prefs: SharedPreferences): List<String> {
    val raw = prefs.getString("secondary_root_paths", "") ?: ""
    if (raw.isBlank()) return emptyList()
    return raw.split("\n")
        .map { it.trim() }
        .filter { it.isNotEmpty() && File(it).exists() && File(it).isDirectory }
        .distinct()
}

fun saveSecondaryPaths(prefs: SharedPreferences, paths: List<String>) {
    prefs.edit().putString("secondary_root_paths", paths.distinct().joinToString("\n")).apply()
}

fun loadFavoritePaths(prefs: SharedPreferences): Set<String> {
    val raw = prefs.getString("favorite_media_paths", "") ?: ""
    if (raw.isBlank()) return emptySet()
    return raw.split("\n")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .toSet()
}

fun saveFavoritePaths(prefs: SharedPreferences, paths: Set<String>) {
    prefs.edit().putString("favorite_media_paths", paths.joinToString("\n")).apply()
}

fun loadSortOption(prefs: SharedPreferences): SortOption {
    val saved = prefs.getString("media_sort_option", SortOption.DATE_DESC.name)
    return SortOption.entries.firstOrNull { it.name == saved } ?: SortOption.DATE_DESC
}

fun saveSortOption(prefs: SharedPreferences, option: SortOption) {
    prefs.edit().putString("media_sort_option", option.name).apply()
}

fun extractSuggestedFolderPrefix(fileName: String): String? {
    val base = fileName.substringBeforeLast('.')
    val match = LongIdCutRegex.find(base) ?: return null
    val cleaned = base.substring(0, match.range.first).trimEnd('_', ' ', '-')
    if (cleaned.length < 2) return null
    if (cleaned.lowercase() in GenericPrefixes) return null
    if (cleaned.all { it.isDigit() }) return null
    return cleaned
}

fun computeFolderSuggestions(
    files: List<File>,
    parentDir: File,
    allowCreate: Boolean
): List<FolderSuggestion> {
    if (!allowCreate || files.size < 5) return emptyList()
    val existingDirsByLower = parentDir.listFiles()
        ?.filter { it.isDirectory && it.name != ".thumbnails" }
        ?.associateBy { it.name.lowercase() }
        .orEmpty()

    val grouped = LinkedHashMap<String, MutableList<Pair<String, File>>>()
    files.forEach { file ->
        val prefix = extractSuggestedFolderPrefix(file.name) ?: return@forEach
        val key = prefix.lowercase()
        grouped.getOrPut(key) { mutableListOf() }.add(prefix to file)
    }

    return grouped.entries
        .filter { it.value.size >= 5 }
        .map { (key, pairs) ->
            val bestCasing = pairs.groupingBy { it.first }.eachCount().maxByOrNull { it.value }?.key
                ?: pairs.first().first
            FolderSuggestion(
                prefix = bestCasing,
                files = pairs.map { it.second },
                existingFolder = existingDirsByLower[key]
            )
        }
        .sortedByDescending { it.files.size }
}

fun sortMediaFiles(files: List<File>, option: SortOption): List<File> {
    return when (option) {
        SortOption.DATE_DESC -> files.sortedByDescending { it.lastModified() }
        SortOption.DATE_ASC -> files.sortedBy { it.lastModified() }
        SortOption.NAME_ASC -> files.sortedBy { it.name.lowercase() }
        SortOption.NAME_DESC -> files.sortedByDescending { it.name.lowercase() }
        SortOption.SIZE_DESC -> files.sortedByDescending { it.length() }
        SortOption.SIZE_ASC -> files.sortedBy { it.length() }
        SortOption.TYPE_IMAGES_FIRST -> files.sortedWith(
            compareBy<File> { if (it.isImageFile()) 0 else 1 }.thenByDescending { it.lastModified() }
        )
        SortOption.TYPE_VIDEOS_FIRST -> files.sortedWith(
            compareBy<File> { if (it.isVideoFile()) 0 else 1 }.thenByDescending { it.lastModified() }
        )
    }
}

fun collectMediaFilesRecursively(root: File, includeSubdirs: Boolean): List<File> {
    val result = mutableListOf<File>()
    fun walk(dir: File) {
        val children = dir.listFiles() ?: return
        for (child in children) {
            if (child.isDirectory) {
                if (includeSubdirs && child.name != ".thumbnails") {
                    walk(child)
                }
            } else if (child.isFile && child.isMediaFile()) {
                result.add(child)
            }
        }
    }
    walk(root)
    return result
}

fun computeFolderSizeAndCount(dir: File, includeSubdirs: Boolean): Pair<Long, Int> {
    var totalBytes = 0L
    var totalCount = 0
    fun walk(node: File) {
        val children = node.listFiles() ?: return
        for (child in children) {
            if (child.isDirectory) {
                if (includeSubdirs && child.name != ".thumbnails") {
                    walk(child)
                }
            } else if (child.isFile && child.isMediaFile()) {
                totalBytes += child.length()
                totalCount++
            }
        }
    }
    walk(dir)
    return totalBytes to totalCount
}

fun computeStorageReport(activeRoot: File, secondaryPaths: List<String>): StorageReport {
    val rawBuckets = mutableListOf<Triple<String, Pair<Long, Int>, Boolean>>()

    // Archivos directos en la raíz principal
    val rootDirectFiles = activeRoot.listFiles()?.filter { it.isFile && it.isMediaFile() }.orEmpty()
    if (rootDirectFiles.isNotEmpty()) {
        rawBuckets.add(
            Triple(
                "Raíz (${activeRoot.name})",
                rootDirectFiles.sumOf { it.length() } to rootDirectFiles.size,
                false
            )
        )
    }

    // Subcarpetas dentro de la raíz principal (recursivo)
    activeRoot.listFiles()
        ?.filter { it.isDirectory && it.name != ".thumbnails" }
        ?.forEach { sub ->
            val stats = computeFolderSizeAndCount(sub, includeSubdirs = true)
            if (stats.second > 0) {
                rawBuckets.add(Triple(sub.name, stats, false))
            }
        }

    // Carpetas secundarias (solo contenido directo)
    secondaryPaths.forEach { path ->
        val secDir = File(path)
        if (secDir.exists() && secDir.isDirectory) {
            val stats = computeFolderSizeAndCount(secDir, includeSubdirs = false)
            if (stats.second > 0) {
                rawBuckets.add(Triple(secDir.name, stats, true))
            }
        }
    }

    val sorted = rawBuckets.sortedByDescending { it.second.first }
    val buckets = sorted.mapIndexed { index, (label, stats, isSec) ->
        StorageBucket(
            label = label,
            sizeBytes = stats.first,
            fileCount = stats.second,
            isSecondary = isSec,
            color = RingExtraColors[index % RingExtraColors.size]
        )
    }
    return StorageReport(
        buckets = buckets,
        totalBytes = buckets.sumOf { it.sizeBytes },
        totalFiles = buckets.sumOf { it.fileCount }
    )
}

fun moveFileSafely(source: File, targetDir: File): File? {
    if (!targetDir.exists()) targetDir.mkdirs()
    if (source.parentFile?.absolutePath == targetDir.absolutePath) return null
    var dest = File(targetDir, source.name)
    if (dest.exists()) {
        val base = source.nameWithoutExtension
        val ext = if (source.extension.isNotEmpty()) ".${source.extension}" else ""
        var counter = 1
        while (dest.exists()) {
            dest = File(targetDir, "${base}_$counter$ext")
            counter++
        }
    }
    if (source.renameTo(dest)) return dest
    return try {
        source.copyTo(dest, overwrite = false)
        if (source.delete()) dest else dest
    } catch (_: Exception) {
        null
    }
}

fun migrateMetadataForMovedFile(
    prefs: SharedPreferences,
    oldPath: String,
    newPath: String,
    currentFavorites: Set<String>
): Set<String> {
    val updatedFavorites = if (oldPath in currentFavorites) {
        (currentFavorites - oldPath) + newPath
    } else currentFavorites

    val editor = prefs.edit()
    var modifiedPrefs = false
    prefs.all.forEach { (key, value) ->
        if (key.startsWith("cover_") && value == oldPath) {
            editor.putString(key, newPath)
            modifiedPrefs = true
        }
    }
    if (modifiedPrefs) editor.apply()
    if (updatedFavorites !== currentFavorites) {
        saveFavoritePaths(prefs, updatedFavorites)
    }
    return updatedFavorites
}

fun resolveAlbumCover(folder: File, isSecondary: Boolean, prefs: SharedPreferences): File? {
    val savedCoverPath = prefs.getString("cover_${folder.absolutePath}", null)
    if (!savedCoverPath.isNullOrBlank()) {
        val savedFile = File(savedCoverPath)
        if (savedFile.exists() && savedFile.isFile && savedFile.isMediaFile()) {
            return savedFile
        }
    }
    val directLatest = folder.listFiles()
        ?.filter { it.isFile && it.isMediaFile() }
        ?.maxByOrNull { it.lastModified() }
    if (directLatest != null) return directLatest
    if (isSecondary) return null
    return collectMediaFilesRecursively(folder, includeSubdirs = true)
        .maxByOrNull { it.lastModified() }
}

fun getMediaAspectRatio(file: File): Float {
    return try {
        if (file.isVideoFile()) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(file.absolutePath)
                val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toFloatOrNull() ?: 0f
                val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toFloatOrNull() ?: 0f
                val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                val (effW, effH) = if (rot == 90 || rot == 270) h to w else w to h
                if (effW > 0f && effH > 0f) (effW / effH).coerceIn(0.65f, 1.55f) else 0.85f
            } finally {
                retriever.release()
            }
        } else {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, opts)
            var w = opts.outWidth.toFloat()
            var h = opts.outHeight.toFloat()
            if (w > 0f && h > 0f) {
                val orientation = try {
                    ExifInterface(file.absolutePath).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } catch (_: Exception) {
                    ExifInterface.ORIENTATION_NORMAL
                }
                if (orientation == ExifInterface.ORIENTATION_ROTATE_90 ||
                    orientation == ExifInterface.ORIENTATION_ROTATE_270 ||
                    orientation == ExifInterface.ORIENTATION_TRANSPOSE ||
                    orientation == ExifInterface.ORIENTATION_TRANSVERSE
                ) {
                    val tmp = w; w = h; h = tmp
                }
                (w / h).coerceIn(0.65f, 1.55f)
            } else {
                0.85f
            }
        }
    } catch (_: Exception) {
        0.85f
    }
}

// Botón circular con borde discontinuo estilo referencia 2
@Composable
fun DashedCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    borderColor: Color = VaultIce.copy(alpha = 0.5f),
    tint: Color = VaultIce,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = Stroke(
                width = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            )
            drawCircle(color = borderColor, style = stroke)
        }
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}

// Botón circular sólido suave
@Composable
fun SoftCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color = VaultSurface,
    tint: Color = VaultIce,
    size: Dp = 44.dp,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(containerColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}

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

    var selectedRootPath by remember {
        mutableStateOf(prefs.getString("selected_root_path", "") ?: "")
    }
    var secondaryPaths by remember {
        mutableStateOf(loadSecondaryPaths(prefs))
    }
    var isPickingRoot by remember {
        val saved = File(selectedRootPath)
        mutableStateOf(selectedRootPath.isEmpty() || !saved.exists() || !saved.isDirectory)
    }

    if (isPickingRoot) {
        RootFolderPickerScreen(
            rootStorage = rootStorage,
            initialPath = selectedRootPath.ifEmpty { rootStorage.absolutePath },
            mainRootPath = selectedRootPath,
            secondaryPaths = secondaryPaths,
            canCancel = selectedRootPath.isNotEmpty() && File(selectedRootPath).exists(),
            onCancel = { isPickingRoot = false },
            onMainFolderSelected = { chosenDir ->
                val chosenPath = chosenDir.absolutePath
                selectedRootPath = chosenPath
                prefs.edit().putString("selected_root_path", chosenPath).apply()
                if (chosenPath in secondaryPaths) {
                    val updated = secondaryPaths - chosenPath
                    secondaryPaths = updated
                    saveSecondaryPaths(prefs, updated)
                }
                isPickingRoot = false
            },
            onAddSecondaryFolder = { chosenDir ->
                val chosenPath = chosenDir.absolutePath
                when {
                    chosenPath == selectedRootPath -> {
                        Toast.makeText(context, "Esa ya es tu carpeta principal", Toast.LENGTH_SHORT).show()
                    }
                    chosenPath in secondaryPaths -> {
                        Toast.makeText(context, "Ya está agregada como secundaria", Toast.LENGTH_SHORT).show()
                    }
                    else -> {
                        val updated = secondaryPaths + chosenPath
                        secondaryPaths = updated
                        saveSecondaryPaths(prefs, updated)
                        Toast.makeText(context, "Secundaria agregada: ${chosenDir.name}", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onRemoveSecondaryFolder = { pathToRemove ->
                val updated = secondaryPaths - pathToRemove
                secondaryPaths = updated
                saveSecondaryPaths(prefs, updated)
            }
        )
        return
    }

    val activeRoot = remember(selectedRootPath) { File(selectedRootPath) }
    val imageLoader = remember {
        ImageLoader.Builder(context)
            .components { add(VideoFrameDecoder.Factory()) }
            .crossfade(true)
            .build()
    }

    var activeTab by remember { mutableStateOf(VaultTab.GALLERY) }
    var showSettings by remember { mutableStateOf(false) }

    // Navegación dentro del apartado Álbumes
    var openedAlbumDir by remember(activeRoot) { mutableStateOf<File?>(null) }
    var activeSecondaryDir by remember(activeRoot) { mutableStateOf<File?>(null) }

    var refreshTrigger by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }
    var sortOption by remember { mutableStateOf(loadSortOption(prefs)) }
    var favoritePaths by remember { mutableStateOf(loadFavoritePaths(prefs)) }

    // Ordenar / selección múltiple
    var isOrganizeMode by remember { mutableStateOf(false) }
    var selectedPaths by remember { mutableStateOf(setOf<String>()) }
    var showMoveDestinationDialog by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }

    // Sugerencias descartadas en la sesión
    var dismissedSuggestions by remember { mutableStateOf(setOf<String>()) }
    var suggestionCursor by remember { mutableIntStateOf(0) }

    // Diálogos de álbum / carátula / archivo
    var albumOptionsTarget by remember { mutableStateOf<Pair<File, Boolean>?>(null) }
    var coverPickerTarget by remember { mutableStateOf<Pair<File, Boolean>?>(null) }
    var colorPickerTarget by remember { mutableStateOf<Pair<File, Boolean>?>(null) }
    var fileActionTarget by remember { mutableStateOf<File?>(null) }

    // Visor unificado (snapshot para que quitar favoritos no altere índices del pager)
    var viewerFiles by remember { mutableStateOf<List<File>>(emptyList()) }
    var viewerStartIndex by remember { mutableIntStateOf(0) }
    var viewerCoverFolder by remember { mutableStateOf<File?>(null) }

    // Caché en memoria de proporciones de carátulas de álbumes
    val aspectRatioCache = remember { mutableStateMapOf<String, Float>() }

    val isInsideAlbum = activeTab == VaultTab.ALBUMS && (openedAlbumDir != null || activeSecondaryDir != null)
    val isViewingSecondary = activeTab == VaultTab.ALBUMS && activeSecondaryDir != null
    val activeFolderContext: File? = when {
        activeTab == VaultTab.GALLERY -> activeRoot
        activeTab == VaultTab.ALBUMS && activeSecondaryDir != null -> activeSecondaryDir
        activeTab == VaultTab.ALBUMS && openedAlbumDir != null -> openedAlbumDir
        else -> null
    }

    // Carpeta donde el botón "+" crea una nueva carpeta
    val createFolderParentDir: File = when {
        activeTab == VaultTab.ALBUMS && openedAlbumDir != null -> openedAlbumDir!!
        else -> activeRoot
    }

    // Datos cargados en IO para fluidez
    val rootMedia by produceState(initialValue = emptyList<File>(), activeRoot, refreshTrigger) {
        value = withContext(Dispatchers.IO) {
            activeRoot.listFiles()
                ?.filter { it.isFile && it.isMediaFile() }
                .orEmpty()
        }
    }

    val allVideos by produceState(initialValue = emptyList<File>(), activeRoot, secondaryPaths, refreshTrigger) {
        value = withContext(Dispatchers.IO) {
            val fromMain = collectMediaFilesRecursively(activeRoot, includeSubdirs = true)
                .filter { it.isVideoFile() }
            val fromSecondary = secondaryPaths.flatMap { path ->
                val dir = File(path)
                if (dir.exists() && dir.isDirectory) {
                    collectMediaFilesRecursively(dir, includeSubdirs = false).filter { it.isVideoFile() }
                } else emptyList()
            }
            (fromMain + fromSecondary).distinctBy { it.absolutePath }
        }
    }

    val albumEntries by produceState(
        initialValue = emptyList<Pair<File, Boolean>>(),
        activeRoot,
        secondaryPaths,
        openedAlbumDir,
        refreshTrigger
    ) {
        value = withContext(Dispatchers.IO) {
            if (openedAlbumDir == null) {
                val mainSubs = activeRoot.listFiles()
                    ?.filter { it.isDirectory && it.name != ".thumbnails" }
                    ?.sortedBy { it.name.lowercase() }
                    ?.map { it to false }
                    .orEmpty()
                val secDirs = secondaryPaths
                    .map { File(it) }
                    .filter { it.exists() && it.isDirectory }
                    .map { it to true }
                mainSubs + secDirs
            } else {
                openedAlbumDir!!.listFiles()
                    ?.filter { it.isDirectory && it.name != ".thumbnails" }
                    ?.sortedBy { it.name.lowercase() }
                    ?.map { it to false }
                    .orEmpty()
            }
        }
    }

    val insideAlbumMedia by produceState(
        initialValue = emptyList<File>(),
        openedAlbumDir,
        activeSecondaryDir,
        refreshTrigger
    ) {
        value = withContext(Dispatchers.IO) {
            val target = activeSecondaryDir ?: openedAlbumDir ?: return@withContext emptyList()
            target.listFiles()
                ?.filter { it.isFile && it.isMediaFile() }
                .orEmpty()
        }
    }

    val favoriteFiles by produceState(initialValue = emptyList<File>(), favoritePaths, refreshTrigger) {
        value = withContext(Dispatchers.IO) {
            favoritePaths
                .map { File(it) }
                .filter { it.exists() && it.isFile && it.isMediaFile() }
        }
    }

    val filteredQuery = searchQuery.trim().lowercase()

    val displayedMedia = remember(
        activeTab,
        isInsideAlbum,
        rootMedia,
        allVideos,
        insideAlbumMedia,
        favoriteFiles,
        filteredQuery,
        sortOption
    ) {
        val raw = when {
            activeTab == VaultTab.GALLERY -> rootMedia
            activeTab == VaultTab.VIDEOS -> allVideos
            activeTab == VaultTab.FAVORITES -> favoriteFiles
            isInsideAlbum -> insideAlbumMedia
            else -> emptyList()
        }
        val filtered = if (filteredQuery.isEmpty()) raw else raw.filter {
            it.name.lowercase().contains(filteredQuery)
        }
        sortMediaFiles(filtered, sortOption)
    }

    val displayedAlbums = remember(albumEntries, filteredQuery) {
        if (filteredQuery.isEmpty()) albumEntries else albumEntries.filter {
            it.first.name.lowercase().contains(filteredQuery)
        }
    }

    // Sugerencias automáticas (solo en raíz o dentro de subcarpetas principales, >= 5 archivos)
    val activeSuggestions = remember(
        activeTab,
        activeFolderContext,
        isViewingSecondary,
        rootMedia,
        insideAlbumMedia,
        dismissedSuggestions
    ) {
        val folder = activeFolderContext ?: return@remember emptyList()
        val filesToCheck = when {
            activeTab == VaultTab.GALLERY -> rootMedia
            activeTab == VaultTab.ALBUMS && !isViewingSecondary && openedAlbumDir != null -> insideAlbumMedia
            else -> emptyList()
        }
        computeFolderSuggestions(
            files = filesToCheck,
            parentDir = folder,
            allowCreate = !isViewingSecondary
        ).filter { "${folder.absolutePath}::${it.prefix.lowercase()}" !in dismissedSuggestions }
    }

    // Helper para alternar favoritos
    val toggleFavorite: (File) -> Unit = { file ->
        val path = file.absolutePath
        val updated = if (path in favoritePaths) favoritePaths - path else favoritePaths + path
        favoritePaths = updated
        saveFavoritePaths(prefs, updated)
        val msg = if (path in updated) "Agregado a Favoritos" else "Quitado de Favoritos"
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    BackHandler(
        enabled = viewerFiles.isNotEmpty() ||
            showSettings ||
            isOrganizeMode ||
            showSearch ||
            isInsideAlbum ||
            activeTab != VaultTab.GALLERY
    ) {
        when {
            viewerFiles.isNotEmpty() -> viewerFiles = emptyList()
            showSettings -> showSettings = false
            isOrganizeMode -> {
                isOrganizeMode = false
                selectedPaths = emptySet()
            }
            showSearch -> {
                showSearch = false
                searchQuery = ""
            }
            activeTab == VaultTab.ALBUMS && activeSecondaryDir != null -> {
                activeSecondaryDir = null
            }
            activeTab == VaultTab.ALBUMS && openedAlbumDir != null -> {
                val parent = openedAlbumDir?.parentFile
                openedAlbumDir = if (parent != null && parent.absolutePath != activeRoot.absolutePath) {
                    parent
                } else {
                    null
                }
            }
            activeTab != VaultTab.GALLERY -> {
                activeTab = VaultTab.GALLERY
            }
        }
    }

    // Visor multimedia unificado
    if (viewerFiles.isNotEmpty()) {
        MediaPagerViewer(
            files = viewerFiles,
            initialIndex = viewerStartIndex.coerceIn(0, viewerFiles.lastIndex),
            imageLoader = imageLoader,
            favoritePaths = favoritePaths,
            coverTargetFolder = viewerCoverFolder,
            onToggleFavorite = toggleFavorite,
            onSetAsAlbumCover = { folder, file ->
                prefs.edit().putString("cover_${folder.absolutePath}", file.absolutePath).apply()
                refreshTrigger++
                Toast.makeText(context, "Carátula actualizada para \"${folder.name}\"", Toast.LENGTH_SHORT).show()
            },
            onClose = { viewerFiles = emptyList() }
        )
        return
    }

    // Apartado de Ajustes generales con anillo de almacenamiento
    if (showSettings) {
        SettingsStorageScreen(
            activeRoot = activeRoot,
            secondaryPaths = secondaryPaths,
            refreshTrigger = refreshTrigger,
            onBack = { showSettings = false },
            onConfigureFolders = {
                showSettings = false
                isPickingRoot = true
            }
        )
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VaultBg)
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            // Cabecera superior
            val showBackArrow = isInsideAlbum
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (showBackArrow) {
                    DashedCircleIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Atrás",
                        onClick = {
                            if (activeSecondaryDir != null) {
                                activeSecondaryDir = null
                            } else {
                                val parent = openedAlbumDir?.parentFile
                                openedAlbumDir = if (parent != null && parent.absolutePath != activeRoot.absolutePath) {
                                    parent
                                } else {
                                    null
                                }
                            }
                            isOrganizeMode = false
                            selectedPaths = emptySet()
                            searchQuery = ""
                        }
                    )
                } else {
                    Column {
                        Text(
                            text = when (activeTab) {
                                VaultTab.GALLERY -> "Galería"
                                VaultTab.VIDEOS -> "Videos"
                                VaultTab.ALBUMS -> "Álbumes"
                                VaultTab.FAVORITES -> "Favoritos"
                            },
                            color = VaultIce,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = when (activeTab) {
                                VaultTab.GALLERY -> "${rootMedia.size} en raíz · /${activeRoot.name}"
                                VaultTab.VIDEOS -> "${allVideos.size} videos en total"
                                VaultTab.ALBUMS -> "${albumEntries.size} carpetas disponibles"
                                VaultTab.FAVORITES -> "${favoriteFiles.size} elementos guardados"
                            },
                            color = VaultIce.copy(alpha = 0.62f),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isInsideAlbum) {
                        val targetAlbum = activeSecondaryDir ?: openedAlbumDir!!
                        SoftCircleIconButton(
                            icon = Icons.Default.Palette,
                            contentDescription = "Opciones del álbum",
                            onClick = { albumOptionsTarget = targetAlbum to isViewingSecondary }
                        )
                    }
                    SoftCircleIconButton(
                        icon = Icons.Default.Settings,
                        contentDescription = "Ajustes",
                        onClick = { showSettings = true }
                    )
                }
            }

            // Título de álbum abierto
            if (isInsideAlbum) {
                val targetAlbum = activeSecondaryDir ?: openedAlbumDir!!
                Text(
                    text = targetAlbum.name,
                    color = VaultIce,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
                Text(
                    text = if (isViewingSecondary) {
                        "Secundaria · ${insideAlbumMedia.size} archivos"
                    } else {
                        "${targetAlbum.absolutePath.removePrefix(activeRoot.absolutePath)} · ${insideAlbumMedia.size} archivos"
                    },
                    color = VaultIce.copy(alpha = 0.6f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
            } else {
                Spacer(modifier = Modifier.height(6.dp))
            }

            // Barra de búsqueda en cápsula (siempre visible en vista principal de Álbumes, desplegable en los demás)
            val forceSearchCapsule = activeTab == VaultTab.ALBUMS && !isInsideAlbum
            if (forceSearchCapsule || showSearch) {
                CapsuleSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = if (forceSearchCapsule) "Buscar álbum o carpeta..." else "Buscar por nombre...",
                    showClear = searchQuery.isNotEmpty() || (!forceSearchCapsule && showSearch),
                    onClear = {
                        if (searchQuery.isNotEmpty()) {
                            searchQuery = ""
                        } else if (!forceSearchCapsule) {
                            showSearch = false
                        }
                    },
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }

            // Fila de acciones estilo referencia 2 (píldora principal + botones circulares)
            if (!forceSearchCapsule) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Botón píldora: Ordenar / Organizar
                    Box(
                        modifier = Modifier
                            .height(42.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (isOrganizeMode) VaultSkyBlue else VaultRoyalBlue)
                            .clickable {
                                isOrganizeMode = !isOrganizeMode
                                selectedPaths = emptySet()
                            }
                            .padding(horizontal = 20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (isOrganizeMode) Icons.Default.Check else Icons.AutoMirrored.Filled.DriveFileMove,
                                contentDescription = null,
                                tint = if (isOrganizeMode) VaultSurface else VaultIce,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isOrganizeMode) "Terminar" else "Ordenar",
                                color = if (isOrganizeMode) VaultSurface else VaultIce,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }

                    // 3 botones circulares rápidos
                    SoftCircleIconButton(
                        icon = if (showSearch) Icons.Default.Close else Icons.Default.Search,
                        contentDescription = "Buscar",
                        containerColor = if (showSearch) VaultSand else VaultSurface,
                        tint = if (showSearch) VaultSurface else VaultIce,
                        size = 42.dp,
                        onClick = {
                            showSearch = !showSearch
                            if (!showSearch) searchQuery = ""
                        }
                    )

                    SoftCircleIconButton(
                        icon = Icons.Default.Refresh,
                        contentDescription = "Actualizar",
                        size = 42.dp,
                        onClick = {
                            refreshTrigger++
                            Toast.makeText(context, "Lista actualizada", Toast.LENGTH_SHORT).show()
                        }
                    )

                    if (isInsideAlbum && !isViewingSecondary) {
                        val targetAlbum = openedAlbumDir!!
                        SoftCircleIconButton(
                            icon = Icons.Default.Collections,
                            contentDescription = "Carátula del álbum",
                            size = 42.dp,
                            onClick = { coverPickerTarget = targetAlbum to false }
                        )
                    } else if (activeTab == VaultTab.GALLERY) {
                        SoftCircleIconButton(
                            icon = Icons.Default.FolderOpen,
                            contentDescription = "Carpetas base",
                            size = 42.dp,
                            onClick = { isPickingRoot = true }
                        )
                    }
                }
            }

            // Tarjeta banner de sugerencia automática de carpeta (estilo tarjeta destacada ref. 2)
            if (!forceSearchCapsule && activeSuggestions.isNotEmpty() && activeFolderContext != null) {
                val safeIndex = suggestionCursor.coerceIn(0, activeSuggestions.lastIndex)
                val suggestion = activeSuggestions[safeIndex]
                FolderSuggestionBanner(
                    suggestion = suggestion,
                    currentIndex = safeIndex,
                    totalCount = activeSuggestions.size,
                    onNext = { suggestionCursor = (safeIndex + 1) % activeSuggestions.size },
                    onDismiss = {
                        val key = "${activeFolderContext.absolutePath}::${suggestion.prefix.lowercase()}"
                        dismissedSuggestions = dismissedSuggestions + key
                    },
                    onAction = {
                        val targetDir = suggestion.existingFolder ?: File(activeFolderContext, suggestion.prefix)
                        if (!targetDir.exists()) targetDir.mkdirs()
                        var moved = 0
                        var favs = favoritePaths
                        suggestion.files.forEach { file ->
                            if (file.exists()) {
                                val movedDest = moveFileSafely(file, targetDir)
                                if (movedDest != null) {
                                    favs = migrateMetadataForMovedFile(prefs, file.absolutePath, movedDest.absolutePath, favs)
                                    moved++
                                }
                            }
                        }
                        favoritePaths = favs
                        refreshTrigger++
                        Toast.makeText(
                            context,
                            "$moved archivos movidos a \"${targetDir.name}\"",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }

            // Contenido principal según apartado
            if (forceSearchCapsule) {
                // Vista asimétrica de Álbumes (referencia 1 izquierda + proporción real de carátula)
                if (displayedAlbums.isEmpty()) {
                    EmptyStateBox(
                        title = "Sin álbumes todavía",
                        subtitle = "Crea una carpeta usando el botón Ordenar → + o agrega carpetas secundarias en Ajustes."
                    )
                } else {
                    LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalItemSpacing = 12.dp,
                        contentPadding = PaddingValues(bottom = 110.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(
                            items = displayedAlbums,
                            key = { _, (folder, isSec) -> if (isSec) "sec_${folder.absolutePath}" else folder.absolutePath }
                        ) { _, (folder, isSec) ->
                            val savedHex = prefs.getString("color_${folder.absolutePath}", if (isSec) "#DEB485" else "#3755BB")
                                ?: if (isSec) "#DEB485" else "#3755BB"
                            val folderAccent = remember(savedHex, refreshTrigger) { parseHexColor(savedHex) }
                            val coverFile = remember(folder, isSec, refreshTrigger) {
                                resolveAlbumCover(folder, isSec, prefs)
                            }
                            val cachedRatio = coverFile?.let { aspectRatioCache[it.absolutePath] } ?: 0.85f

                            LaunchedEffect(coverFile?.absolutePath) {
                                if (coverFile != null && coverFile.absolutePath !in aspectRatioCache) {
                                    val ratio = withContext(Dispatchers.IO) { getMediaAspectRatio(coverFile) }
                                    aspectRatioCache[coverFile.absolutePath] = ratio
                                }
                            }

                            AsymmetricAlbumCard(
                                folder = folder,
                                isSecondary = isSec,
                                accentColor = folderAccent,
                                coverFile = coverFile,
                                aspectRatio = cachedRatio,
                                imageLoader = imageLoader,
                                onClick = {
                                    searchQuery = ""
                                    showSearch = false
                                    if (isSec) {
                                        activeSecondaryDir = folder
                                        openedAlbumDir = null
                                    } else {
                                        openedAlbumDir = folder
                                        activeSecondaryDir = null
                                    }
                                },
                                onLongClick = { albumOptionsTarget = folder to isSec }
                            )
                        }
                    }
                }
            } else {
                // Encabezado de sección + píldora desplegable de orden (estilo "Health systems" + "All v")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = when {
                            isInsideAlbum -> "Contenido (${displayedMedia.size})"
                            activeTab == VaultTab.GALLERY -> "Recientes (${displayedMedia.size})"
                            activeTab == VaultTab.VIDEOS -> "Todos los videos (${displayedMedia.size})"
                            else -> "Guardados (${displayedMedia.size})"
                        },
                        color = VaultIce,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    )
                    SortSelectorPill(
                        selected = sortOption,
                        onSelect = { newOption ->
                            sortOption = newOption
                            saveSortOption(prefs, newOption)
                        }
                    )
                }

                val subdirsInsideAlbum = if (isInsideAlbum && !isViewingSecondary) displayedAlbums else emptyList()

                if (subdirsInsideAlbum.isEmpty() && displayedMedia.isEmpty()) {
                    EmptyStateBox(
                        title = when (activeTab) {
                            VaultTab.FAVORITES -> "Sin favoritos aún"
                            VaultTab.VIDEOS -> "No hay videos aquí"
                            else -> "Sin archivos"
                        },
                        subtitle = if (activeTab == VaultTab.FAVORITES) {
                            "Mantén pulsada cualquier foto o video (o toca el corazón en el visor) para guardarlo."
                        } else {
                            "Prueba otra búsqueda o agrega archivos a esta carpeta."
                        }
                    )
                } else {
                    LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalItemSpacing = 10.dp,
                        contentPadding = PaddingValues(bottom = if (isOrganizeMode) 165.dp else 108.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (subdirsInsideAlbum.isNotEmpty()) {
                            item(span = StaggeredGridItemSpan.FullLine) {
                                Text(
                                    text = "Subcarpetas (${subdirsInsideAlbum.size})",
                                    color = VaultIce.copy(alpha = 0.78f),
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(bottom = 2.dp)
                                )
                            }
                            itemsIndexed(
                                items = subdirsInsideAlbum,
                                key = { _, (folder, _) -> "sub_${folder.absolutePath}" }
                            ) { _, (folder, isSec) ->
                                val savedHex = prefs.getString("color_${folder.absolutePath}", "#3755BB") ?: "#3755BB"
                                val folderAccent = remember(savedHex, refreshTrigger) { parseHexColor(savedHex) }
                                val coverFile = remember(folder, refreshTrigger) {
                                    resolveAlbumCover(folder, isSec, prefs)
                                }
                                val ratio = coverFile?.let { aspectRatioCache[it.absolutePath] } ?: 0.9f
                                LaunchedEffect(coverFile?.absolutePath) {
                                    if (coverFile != null && coverFile.absolutePath !in aspectRatioCache) {
                                        aspectRatioCache[coverFile.absolutePath] = withContext(Dispatchers.IO) {
                                            getMediaAspectRatio(coverFile)
                                        }
                                    }
                                }
                                AsymmetricAlbumCard(
                                    folder = folder,
                                    isSecondary = isSec,
                                    accentColor = folderAccent,
                                    coverFile = coverFile,
                                    aspectRatio = ratio,
                                    imageLoader = imageLoader,
                                    onClick = { openedAlbumDir = folder },
                                    onLongClick = { albumOptionsTarget = folder to false }
                                )
                            }
                        }

                        if (displayedMedia.isNotEmpty()) {
                            if (subdirsInsideAlbum.isNotEmpty()) {
                                item(span = StaggeredGridItemSpan.FullLine) {
                                    Text(
                                        text = "Archivos (${displayedMedia.size})",
                                        color = VaultIce.copy(alpha = 0.78f),
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                                    )
                                }
                            }
                            itemsIndexed(
                                items = displayedMedia,
                                key = { _, f -> f.absolutePath }
                            ) { index, file ->
                                val isSelected = file.absolutePath in selectedPaths
                                val isFav = file.absolutePath in favoritePaths
                                MediaStaggeredTile(
                                    file = file,
                                    imageLoader = imageLoader,
                                    isOrganizeMode = isOrganizeMode,
                                    isSelected = isSelected,
                                    isFavorite = isFav,
                                    onClick = {
                                        if (isOrganizeMode) {
                                            selectedPaths = if (isSelected) {
                                                selectedPaths - file.absolutePath
                                            } else {
                                                selectedPaths + file.absolutePath
                                            }
                                        } else {
                                            viewerFiles = displayedMedia
                                            viewerStartIndex = index
                                            viewerCoverFolder = if (isInsideAlbum) {
                                                activeSecondaryDir ?: openedAlbumDir
                                            } else null
                                        }
                                    },
                                    onLongClick = {
                                        if (!isOrganizeMode) {
                                            fileActionTarget = file
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Controles inferiores flotantes
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Barra de selección múltiple (solo en modo Ordenar)
            AnimatedVisibility(visible = isOrganizeMode, enter = fadeIn(), exit = fadeOut()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(VaultSurfaceSoft)
                        .border(1.dp, VaultIce.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${selectedPaths.size} sel.",
                        color = VaultIce,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = {
                                val allVisible = displayedMedia.map { it.absolutePath }.toSet()
                                selectedPaths = if (selectedPaths.containsAll(allVisible) && allVisible.isNotEmpty()) {
                                    emptySet()
                                } else {
                                    allVisible
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("Todos", color = VaultSkyBlue, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = { if (selectedPaths.isNotEmpty()) showMoveDestinationDialog = true },
                            enabled = selectedPaths.isNotEmpty(),
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VaultRoyalBlue,
                                contentColor = VaultIce,
                                disabledContainerColor = VaultSurface,
                                disabledContentColor = VaultIce.copy(alpha = 0.35f)
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text("Mover", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        IconButton(
                            onClick = {
                                isOrganizeMode = false
                                selectedPaths = emptySet()
                            },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Cancelar", tint = VaultIce.copy(alpha = 0.8f), modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Barra de navegación flotante inferior (+ central aparece SOLO en modo Ordenar)
            FloatingBottomBar(
                activeTab = activeTab,
                showCenterPlus = isOrganizeMode,
                onSelectTab = { newTab ->
                    if (newTab != activeTab) {
                        activeTab = newTab
                        searchQuery = ""
                        showSearch = false
                        isOrganizeMode = false
                        selectedPaths = emptySet()
                        if (newTab != VaultTab.ALBUMS) {
                            openedAlbumDir = null
                            activeSecondaryDir = null
                        }
                    } else if (newTab == VaultTab.ALBUMS) {
                        openedAlbumDir = null
                        activeSecondaryDir = null
                        searchQuery = ""
                    }
                },
                onPlusClick = { showNewFolderDialog = true }
            )
        }
    }

    // Diálogo para mover archivos seleccionados
    if (showMoveDestinationDialog) {
        MoveDestinationDialog(
            rootDir = activeRoot,
            currentDir = if (activeTab == VaultTab.ALBUMS && !isViewingSecondary && openedAlbumDir != null) {
                openedAlbumDir!!
            } else activeRoot,
            excludedPaths = selectedPaths,
            onDismiss = { showMoveDestinationDialog = false },
            onMoveConfirmed = { targetDir ->
                var movedCount = 0
                var updatedFavs = favoritePaths
                selectedPaths.forEach { path ->
                    val src = File(path)
                    if (src.exists()) {
                        val movedDest = moveFileSafely(src, targetDir)
                        if (movedDest != null) {
                            updatedFavs = migrateMetadataForMovedFile(prefs, src.absolutePath, movedDest.absolutePath, updatedFavs)
                            movedCount++
                        }
                    }
                }
                favoritePaths = updatedFavs
                Toast.makeText(context, "$movedCount elementos movidos", Toast.LENGTH_SHORT).show()
                selectedPaths = emptySet()
                isOrganizeMode = false
                showMoveDestinationDialog = false
                refreshTrigger++
            }
        )
    }

    // Diálogo de crear nueva carpeta desde el botón "+" en modo Ordenar
    if (showNewFolderDialog) {
        CreateFolderDialog(
            targetParentName = createFolderParentDir.name,
            onDismiss = { showNewFolderDialog = false },
            onConfirm = { name, hexColor ->
                val cleanName = name.trim().replace("/", "_")
                if (cleanName.isNotEmpty()) {
                    val newDir = File(createFolderParentDir, cleanName)
                    if (!newDir.exists()) newDir.mkdirs()
                    prefs.edit().putString("color_${newDir.absolutePath}", hexColor).apply()
                    refreshTrigger++
                    Toast.makeText(context, "Carpeta \"$cleanName\" creada", Toast.LENGTH_SHORT).show()
                }
                showNewFolderDialog = false
            }
        )
    }

    // Menú de opciones de álbum (long-press sobre una tarjeta de álbum)
    albumOptionsTarget?.let { (folder, isSec) ->
        AlbumOptionsDialog(
            folder = folder,
            isSecondary = isSec,
            onDismiss = { albumOptionsTarget = null },
            onChooseCover = {
                albumOptionsTarget = null
                coverPickerTarget = folder to isSec
            },
            onChangeColor = {
                albumOptionsTarget = null
                colorPickerTarget = folder to isSec
            },
            onResetCover = {
                prefs.edit().remove("cover_${folder.absolutePath}").apply()
                refreshTrigger++
                albumOptionsTarget = null
                Toast.makeText(context, "Carátula automática restaurada", Toast.LENGTH_SHORT).show()
            },
            onRemoveSecondary = if (isSec) {
                {
                    val updated = secondaryPaths - folder.absolutePath
                    secondaryPaths = updated
                    saveSecondaryPaths(prefs, updated)
                    if (activeSecondaryDir?.absolutePath == folder.absolutePath) {
                        activeSecondaryDir = null
                    }
                    albumOptionsTarget = null
                }
            } else null
        )
    }

    // Selector de carátula de álbum
    coverPickerTarget?.let { (folder, isSec) ->
        val currentCover = prefs.getString("cover_${folder.absolutePath}", null)
        AlbumCoverPickerDialog(
            folder = folder,
            isSecondary = isSec,
            currentCoverPath = currentCover,
            imageLoader = imageLoader,
            onDismiss = { coverPickerTarget = null },
            onSelectAuto = {
                prefs.edit().remove("cover_${folder.absolutePath}").apply()
                refreshTrigger++
                coverPickerTarget = null
                Toast.makeText(context, "Usando carátula automática", Toast.LENGTH_SHORT).show()
            },
            onSelectFile = { chosen ->
                prefs.edit().putString("cover_${folder.absolutePath}", chosen.absolutePath).apply()
                aspectRatioCache.remove(chosen.absolutePath)
                refreshTrigger++
                coverPickerTarget = null
                Toast.makeText(context, "Carátula guardada", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // Selector de color de carpeta
    colorPickerTarget?.let { (folder, isSec) ->
        val defaultHex = if (isSec) "#DEB485" else "#3755BB"
        val currentHex = prefs.getString("color_${folder.absolutePath}", defaultHex) ?: defaultHex
        FolderColorDialog(
            folderName = folder.name,
            initialHex = currentHex,
            onDismiss = { colorPickerTarget = null },
            onSave = { newHex ->
                prefs.edit().putString("color_${folder.absolutePath}", newHex).apply()
                refreshTrigger++
                colorPickerTarget = null
            }
        )
    }

    // Opciones rápidas por archivo (long-press sobre miniatura)
    fileActionTarget?.let { file ->
        val isFav = file.absolutePath in favoritePaths
        val currentAlbum = if (isInsideAlbum) (activeSecondaryDir ?: openedAlbumDir) else null
        AlertDialog(
            onDismissRequest = { fileActionTarget = null },
            containerColor = VaultSurface,
            title = {
                Text(
                    text = file.name,
                    color = VaultIce,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${formatBytes(file.length())} · ${if (file.isVideoFile()) "Video" else "Imagen"}",
                        color = VaultIce.copy(alpha = 0.65f),
                        fontSize = 12.sp
                    )
                    DialogOptionRow(
                        icon = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        iconTint = VaultSand,
                        text = if (isFav) "Quitar de Favoritos" else "Agregar a Favoritos",
                        onClick = {
                            toggleFavorite(file)
                            fileActionTarget = null
                        }
                    )
                    if (currentAlbum != null) {
                        DialogOptionRow(
                            icon = Icons.Default.Collections,
                            iconTint = VaultSkyBlue,
                            text = "Usar como carátula de \"${currentAlbum.name}\"",
                            onClick = {
                                prefs.edit().putString("cover_${currentAlbum.absolutePath}", file.absolutePath).apply()
                                refreshTrigger++
                                Toast.makeText(context, "Carátula actualizada", Toast.LENGTH_SHORT).show()
                                fileActionTarget = null
                            }
                        )
                    }
                    DialogOptionRow(
                        icon = Icons.AutoMirrored.Filled.DriveFileMove,
                        iconTint = VaultIce,
                        text = "Mover a otra carpeta",
                        onClick = {
                            selectedPaths = setOf(file.absolutePath)
                            fileActionTarget = null
                            showMoveDestinationDialog = true
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { fileActionTarget = null }) {
                    Text("Cerrar", color = VaultSkyBlue, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
fun FloatingBottomBar(
    activeTab: VaultTab,
    showCenterPlus: Boolean,
    onSelectTab: (VaultTab) -> Unit,
    onPlusClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (showCenterPlus) 78.dp else 66.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(VaultSurface)
                .border(1.dp, VaultIce.copy(alpha = 0.08f), RoundedCornerShape(32.dp))
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            BottomNavTabItem(
                tab = VaultTab.GALLERY,
                selected = activeTab == VaultTab.GALLERY,
                onClick = { onSelectTab(VaultTab.GALLERY) }
            )
            BottomNavTabItem(
                tab = VaultTab.VIDEOS,
                selected = activeTab == VaultTab.VIDEOS,
                onClick = { onSelectTab(VaultTab.VIDEOS) }
            )

            if (showCenterPlus) {
                Spacer(modifier = Modifier.width(62.dp))
            }

            BottomNavTabItem(
                tab = VaultTab.ALBUMS,
                selected = activeTab == VaultTab.ALBUMS,
                onClick = { onSelectTab(VaultTab.ALBUMS) }
            )
            BottomNavTabItem(
                tab = VaultTab.FAVORITES,
                selected = activeTab == VaultTab.FAVORITES,
                onClick = { onSelectTab(VaultTab.FAVORITES) }
            )
        }

        // Botón central "+" circular elevado (aparece SOLO al entrar en modo Ordenar)
        if (showCenterPlus) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .size(62.dp)
                    .clip(CircleShape)
                    .background(VaultBg)
                    .padding(5.dp)
                    .clip(CircleShape)
                    .background(VaultSkyBlue)
                    .clickable(onClick = onPlusClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Nueva carpeta",
                    tint = VaultSurface,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

@Composable
fun BottomNavTabItem(
    tab: VaultTab,
    selected: Boolean,
    onClick: () -> Unit
) {
    val activeTint = if (tab == VaultTab.FAVORITES) VaultSand else VaultIce
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) VaultRoyalBlue else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = tab.icon,
            contentDescription = tab.label,
            tint = if (selected) activeTint else VaultIce.copy(alpha = 0.55f),
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
fun CapsuleSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    showClear: Boolean,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(50))
            .background(VaultSurface)
            .border(1.dp, VaultIce.copy(alpha = 0.08f), RoundedCornerShape(50))
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Search,
            contentDescription = null,
            tint = VaultIce.copy(alpha = 0.65f),
            modifier = Modifier.size(20.dp)
        )
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    color = VaultIce.copy(alpha = 0.45f),
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(color = VaultIce, fontSize = 14.sp),
                cursorBrush = SolidColor(VaultSkyBlue),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (showClear) {
            IconButton(onClick = onClear, modifier = Modifier.size(28.dp)) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Limpiar",
                    tint = VaultIce.copy(alpha = 0.7f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun SortSelectorPill(
    selected: SortOption,
    onSelect: (SortOption) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(VaultSurface)
                .border(1.dp, VaultIce.copy(alpha = 0.1f), RoundedCornerShape(50))
                .clickable { expanded = true }
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Default.SwapVert,
                contentDescription = null,
                tint = VaultSkyBlue,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = selected.shortLabel,
                color = VaultIce,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = VaultIce.copy(alpha = 0.7f),
                modifier = Modifier.size(16.dp)
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .background(VaultSurface)
                .border(1.dp, VaultIce.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
        ) {
            SortOption.entries.forEach { option ->
                val isSelected = option == selected
                DropdownMenuItem(
                    text = {
                        Text(
                            text = option.fullLabel,
                            color = if (isSelected) VaultSkyBlue else VaultIce,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 13.sp
                        )
                    },
                    trailingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = VaultSkyBlue,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else null,
                    onClick = {
                        onSelect(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
fun FolderSuggestionBanner(
    suggestion: FolderSuggestion,
    currentIndex: Int,
    totalCount: Int,
    onNext: () -> Unit,
    onDismiss: () -> Unit,
    onAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(VaultSkyBlue.copy(alpha = 0.18f))
            .border(1.dp, VaultSkyBlue.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
            .padding(16.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Folder,
            contentDescription = null,
            tint = VaultSkyBlue.copy(alpha = 0.16f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(72.dp)
                .offset(x = 8.dp, y = 10.dp)
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (suggestion.existingFolder != null) "Carpeta coincidente" else "Sugerencia de carpeta",
                    color = VaultSkyBlue,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (totalCount > 1) {
                        Text(
                            text = "${currentIndex + 1}/$totalCount · Siguiente",
                            color = VaultIce.copy(alpha = 0.8f),
                            fontSize = 11.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(VaultSurface.copy(alpha = 0.5f))
                                .clickable(onClick = onNext)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Ocultar sugerencia",
                        tint = VaultIce.copy(alpha = 0.65f),
                        modifier = Modifier
                            .size(18.dp)
                            .clickable(onClick = onDismiss)
                    )
                }
            }

            Text(
                text = if (suggestion.existingFolder != null) {
                    "Detectamos ${suggestion.files.size} archivos que coinciden con \"${suggestion.existingFolder.name}\"."
                } else {
                    "Detectamos ${suggestion.files.size} archivos de \"${suggestion.prefix}\"."
                },
                color = VaultIce,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 19.sp
            )

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(VaultSurface)
                    .clickable(onClick = onAction)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CreateNewFolder,
                        contentDescription = null,
                        tint = VaultSkyBlue,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (suggestion.existingFolder != null) "Mover ahí" else "Crear carpeta",
                        color = VaultIce,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

// Tarjeta de álbum asimétrica con proporción real de su carátula (referencia 1)
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AsymmetricAlbumCard(
    folder: File,
    isSecondary: Boolean,
    accentColor: Color,
    coverFile: File?,
    aspectRatio: Float,
    imageLoader: ImageLoader,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val stats = remember(folder, isSecondary) {
        val list = folder.listFiles().orEmpty()
        val images = list.count { it.isFile && it.isImageFile() }
        val videos = list.count { it.isFile && it.isVideoFile() }
        val subdirs = if (isSecondary) 0 else list.count { it.isDirectory && it.name != ".thumbnails" }
        Triple(images, videos, subdirs)
    }
    val totalDirect = stats.first + stats.second

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio.coerceIn(0.65f, 1.55f))
            .clip(RoundedCornerShape(22.dp))
            .background(VaultSurface)
            .border(1.dp, VaultIce.copy(alpha = 0.08f), RoundedCornerShape(22.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        if (coverFile != null) {
            AsyncImage(
                model = coverFile,
                imageLoader = imageLoader,
                contentDescription = folder.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Transparent,
                                Color(0xCC121726)
                            )
                        )
                    )
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.35f),
                                VaultSurface
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Folder,
                    contentDescription = null,
                    tint = accentColor.copy(alpha = 0.85f),
                    modifier = Modifier.size(44.dp)
                )
            }
        }

        // Cápsula clara arriba a la derecha
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
                .clip(RoundedCornerShape(50))
                .background(VaultIce)
                .padding(horizontal = 9.dp, vertical = 3.dp)
        ) {
            Text(
                text = if (isSecondary) "Sec · $totalDirect" else "$totalDirect",
                color = VaultSurface,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }

        // Título, subtítulo y flecha abajo
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = folder.name,
                    color = VaultIce,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 19.sp
                )
                val subtitle = buildString {
                    if (isSecondary) {
                        append("Secundaria")
                    } else if (stats.third > 0) {
                        append("${stats.third} subcarp.")
                    } else {
                        append("${stats.first} fotos · ${stats.second} vid")
                    }
                }
                Text(
                    text = subtitle,
                    color = VaultIce.copy(alpha = 0.78f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Flecha diagonal discreta
            Canvas(modifier = Modifier.size(14.dp).padding(start = 2.dp)) {
                val color = if (isSecondary) VaultSand else VaultIce.copy(alpha = 0.85f)
                val w = size.width
                val h = size.height
                drawLine(color = color, start = Offset(1f, 1f), end = Offset(w - 1f, h - 1f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                drawLine(color = color, start = Offset(w * 0.35f, h - 1f), end = Offset(w - 1f, h - 1f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                drawLine(color = color, start = Offset(w - 1f, h * 0.35f), end = Offset(w - 1f, h - 1f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
            }
        }
    }
}

// Miniatura multimedia escalonada tipo Pinterest (muestra nombre SOLO en modo Ordenar)
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaStaggeredTile(
    file: File,
    imageLoader: ImageLoader,
    isOrganizeMode: Boolean,
    isSelected: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(VaultSurface)
                .border(
                    width = if (isSelected) 2.5.dp else 1.dp,
                    color = if (isSelected) VaultRoyalBlue else VaultIce.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(18.dp)
                )
        ) {
            AsyncImage(
                model = file,
                imageLoader = imageLoader,
                contentDescription = file.name,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 108.dp, max = 360.dp)
            )

            if (file.isVideoFile()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(VaultSurface.copy(alpha = 0.85f))
                        .border(1.dp, VaultSand.copy(alpha = 0.8f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayCircleFilled,
                        contentDescription = "Video",
                        tint = VaultSand,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            if (isFavorite && !isOrganizeMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(VaultBg.copy(alpha = 0.72f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Favorite,
                        contentDescription = "Favorito",
                        tint = VaultSand,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            if (isOrganizeMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(VaultBg.copy(alpha = 0.82f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (isSelected) VaultSkyBlue else VaultIce,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Nombre del archivo visible SOLO cuando se usa la opción de Ordenar
        if (isOrganizeMode) {
            Text(
                text = file.name,
                color = if (isSelected) VaultSkyBlue else VaultIce.copy(alpha = 0.88f),
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 5.dp)
            )
        }
    }
}

// Apartado de Ajustes generales con el anillo de almacenamiento
@Composable
fun SettingsStorageScreen(
    activeRoot: File,
    secondaryPaths: List<String>,
    refreshTrigger: Int,
    onBack: () -> Unit,
    onConfigureFolders: () -> Unit
) {
    val reportState by produceState<StorageReport?>(
        initialValue = null,
        activeRoot,
        secondaryPaths,
        refreshTrigger
    ) {
        value = withContext(Dispatchers.IO) { computeStorageReport(activeRoot, secondaryPaths) }
    }

    BackHandler(onBack = onBack)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(VaultBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                DashedCircleIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Volver",
                    onClick = onBack
                )
                Text(
                    text = "Ajustes generales",
                    color = VaultIce,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(modifier = Modifier.size(44.dp))
            }
        }

        item {
            val report = reportState
            if (report == null) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(230.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = VaultSkyBlue)
                }
            } else {
                StorageRingSection(report = report)
            }
        }

        item {
            val report = reportState
            val largest = report?.buckets?.firstOrNull()
            if (largest != null && report.totalBytes > 0L) {
                val percent = (largest.sizeBytes * 100f / report.totalBytes)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(VaultSand.copy(alpha = 0.16f))
                        .border(1.dp, VaultSand.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(VaultSand),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Folder,
                            contentDescription = null,
                            tint = VaultSurface,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Carpeta que más espacio ocupa",
                            color = VaultSand,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = largest.label,
                            color = VaultIce,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${formatBytes(largest.sizeBytes)} · ${String.format(Locale.US, "%.1f%%", percent)} · ${largest.fileCount} archivos",
                            color = VaultIce.copy(alpha = 0.78f),
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        // Botón para configurar carpetas principal y secundarias
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(VaultSurface)
                    .clickable(onClick = onConfigureFolders)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(VaultRoyalBlue),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, tint = VaultIce, modifier = Modifier.size(20.dp))
                    }
                    Column {
                        Text(
                            text = "Carpeta principal y secundarias",
                            color = VaultIce,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Principal: ${activeRoot.name} · ${secondaryPaths.size} secundarias",
                            color = VaultIce.copy(alpha = 0.65f),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(VaultSkyBlue)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("Editar", color = VaultSurface, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Desglose de barras por carpeta (estilo "Health systems" de referencia 2)
        val report = reportState
        if (report != null && report.buckets.isNotEmpty()) {
            item {
                Text(
                    text = "Carpetas por tamaño",
                    color = VaultIce,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(report.buckets, key = { "${it.label}_${it.isSecondary}" }) { bucket ->
                val fraction = if (report.totalBytes > 0L) {
                    (bucket.sizeBytes.toFloat() / report.totalBytes.toFloat()).coerceIn(0.02f, 1f)
                } else 0f
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(VaultSurface)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(bucket.color.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Folder,
                            contentDescription = null,
                            tint = bucket.color,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (bucket.isSecondary) "${bucket.label} (Sec.)" else bucket.label,
                            color = VaultIce,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50))
                                .background(VaultBg)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(50))
                                    .background(bucket.color)
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = formatBytes(bucket.sizeBytes),
                            color = VaultIce,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${bucket.fileCount} arch.",
                            color = VaultIce.copy(alpha = 0.58f),
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StorageRingSection(report: StorageReport) {
    val displayedSlices = remember(report) {
        if (report.buckets.size <= 5) {
            report.buckets
        } else {
            val top = report.buckets.take(5)
            val restBytes = report.buckets.drop(5).sumOf { it.sizeBytes }
            val restCount = report.buckets.drop(5).sumOf { it.fileCount }
            top + StorageBucket("Otras", restBytes, restCount, false, VaultIce.copy(alpha = 0.45f))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(modifier = Modifier.size(230.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 24.dp.toPx()
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)

                if (report.totalBytes <= 0L || displayedSlices.isEmpty()) {
                    drawArc(
                        color = VaultIce.copy(alpha = 0.14f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                } else if (displayedSlices.size == 1) {
                    drawArc(
                        color = displayedSlices.first().color,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                } else {
                    val gapDegrees = 16f
                    val usableDegrees = (360f - gapDegrees * displayedSlices.size).coerceAtLeast(180f)
                    var start = -90f
                    displayedSlices.forEach { slice ->
                        val fraction = slice.sizeBytes.toFloat() / report.totalBytes.toFloat()
                        val sweep = (fraction * usableDegrees).coerceAtLeast(3f)
                        drawArc(
                            color = slice.color,
                            startAngle = start,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                        start += sweep + gapDegrees
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = formatBytes(report.totalBytes),
                    color = VaultIce,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "${report.totalFiles} archivos",
                    color = VaultIce.copy(alpha = 0.65f),
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
fun EmptyStateBox(title: String, subtitle: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 40.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
                imageVector = Icons.Default.Image,
                contentDescription = null,
                tint = VaultIce.copy(alpha = 0.3f),
                modifier = Modifier.size(44.dp)
            )
            Text(title, color = VaultIce, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text(
                text = subtitle,
                color = VaultIce.copy(alpha = 0.6f),
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun DialogOptionRow(
    icon: ImageVector,
    iconTint: Color,
    text: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(VaultSurfaceSoft)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
        Text(text, color = VaultIce, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun AlbumOptionsDialog(
    folder: File,
    isSecondary: Boolean,
    onDismiss: () -> Unit,
    onChooseCover: () -> Unit,
    onChangeColor: () -> Unit,
    onResetCover: () -> Unit,
    onRemoveSecondary: (() -> Unit)?
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VaultSurface,
        title = {
            Text(folder.name, color = VaultIce, fontWeight = FontWeight.ExtraBold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DialogOptionRow(
                    icon = Icons.Default.Collections,
                    iconTint = VaultSkyBlue,
                    text = "Elegir carátula del álbum",
                    onClick = onChooseCover
                )
                DialogOptionRow(
                    icon = Icons.Default.Palette,
                    iconTint = VaultIce,
                    text = "Cambiar color de carpeta",
                    onClick = onChangeColor
                )
                DialogOptionRow(
                    icon = Icons.Default.Refresh,
                    iconTint = VaultIce.copy(alpha = 0.8f),
                    text = "Restaurar carátula automática",
                    onClick = onResetCover
                )
                if (isSecondary && onRemoveSecondary != null) {
                    DialogOptionRow(
                        icon = Icons.Default.Close,
                        iconTint = VaultSand,
                        text = "Quitar de carpetas secundarias",
                        onClick = onRemoveSecondary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar", color = VaultSkyBlue, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
fun AlbumCoverPickerDialog(
    folder: File,
    isSecondary: Boolean,
    currentCoverPath: String?,
    imageLoader: ImageLoader,
    onDismiss: () -> Unit,
    onSelectAuto: () -> Unit,
    onSelectFile: (File) -> Unit
) {
    val candidates by produceState(initialValue = emptyList<File>(), folder, isSecondary) {
        value = withContext(Dispatchers.IO) {
            val direct = folder.listFiles()?.filter { it.isFile && it.isMediaFile() }.orEmpty()
            val list = if (direct.isNotEmpty() || isSecondary) direct else collectMediaFilesRecursively(folder, true)
            list.sortedByDescending { it.lastModified() }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VaultSurface,
        title = {
            Text("Carátula de \"${folder.name}\"", color = VaultIce, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        },
        text = {
            if (candidates.isEmpty()) {
                Text(
                    "Esta carpeta todavía no tiene fotos ni videos para usar como carátula.",
                    color = VaultIce.copy(alpha = 0.7f),
                    fontSize = 13.sp
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth().height(320.dp)
                ) {
                    items(candidates, key = { it.absolutePath }) { file ->
                        val isCurrent = file.absolutePath == currentCoverPath
                        Box(
                            modifier = Modifier
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    width = if (isCurrent) 3.dp else 1.dp,
                                    color = if (isCurrent) VaultSkyBlue else VaultIce.copy(alpha = 0.1f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { onSelectFile(file) }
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
                                    contentDescription = null,
                                    tint = VaultSand,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(4.dp)
                                        .size(18.dp)
                                )
                            }
                            if (isCurrent) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = VaultSkyBlue,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onSelectAuto) {
                Text("Automática", color = VaultSand, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = VaultIce.copy(alpha = 0.7f))
            }
        }
    )
}

@Composable
fun RootFolderPickerScreen(
    rootStorage: File,
    initialPath: String,
    mainRootPath: String,
    secondaryPaths: List<String>,
    canCancel: Boolean,
    onCancel: () -> Unit,
    onMainFolderSelected: (File) -> Unit,
    onAddSecondaryFolder: (File) -> Unit,
    onRemoveSecondaryFolder: (String) -> Unit
) {
    var browseDir by remember {
        val start = File(initialPath)
        mutableStateOf(if (start.exists() && start.isDirectory) start else rootStorage)
    }

    val folders = remember(browseDir) {
        browseDir.listFiles()
            ?.filter { it.isDirectory && !it.name.startsWith(".") }
            ?.sortedBy { it.name.lowercase() }
            .orEmpty()
    }

    BackHandler(enabled = browseDir.absolutePath != rootStorage.absolutePath || canCancel) {
        if (browseDir.absolutePath != rootStorage.absolutePath) {
            browseDir.parentFile?.let { browseDir = it }
        } else if (canCancel) {
            onCancel()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VaultBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (browseDir.absolutePath != rootStorage.absolutePath) {
                DashedCircleIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Atrás",
                    onClick = { browseDir.parentFile?.let { browseDir = it } }
                )
            } else {
                Spacer(modifier = Modifier.size(44.dp))
            }
            if (canCancel) {
                TextButton(onClick = onCancel) {
                    Text("Listo", color = VaultSkyBlue, fontWeight = FontWeight.Bold)
                }
            }
        }

        Text(
            text = "Elige tus carpetas",
            color = VaultIce,
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(top = 8.dp)
        )
        Text(
            text = browseDir.absolutePath.removePrefix(rootStorage.absolutePath).ifEmpty { "/storage/emulated/0" },
            color = VaultIce.copy(alpha = 0.65f),
            fontSize = 12.sp,
            modifier = Modifier.padding(bottom = 14.dp)
        )

        Button(
            onClick = { onMainFolderSelected(browseDir) },
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(containerColor = VaultRoyalBlue, contentColor = VaultIce),
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
        ) {
            Text(
                text = "Usar \"${browseDir.name}\" como principal",
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        val isAlreadyMain = browseDir.absolutePath == mainRootPath
        val isAlreadySecondary = browseDir.absolutePath in secondaryPaths
        Button(
            onClick = { onAddSecondaryFolder(browseDir) },
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isAlreadyMain || isAlreadySecondary) VaultSurface else VaultSand,
                contentColor = if (isAlreadyMain || isAlreadySecondary) VaultIce else VaultSurface
            ),
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
        ) {
            Icon(
                imageVector = if (isAlreadySecondary) Icons.Default.CheckCircle else Icons.Default.Add,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = when {
                    isAlreadyMain -> "Ya es tu carpeta principal"
                    isAlreadySecondary -> "\"${browseDir.name}\" ya es secundaria"
                    else -> "Agregar \"${browseDir.name}\" como secundaria"
                },
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (secondaryPaths.isNotEmpty()) {
            Text(
                text = "Secundarias (${secondaryPaths.size}) · solo contenido directo:",
                color = VaultIce.copy(alpha = 0.72f),
                fontSize = 11.sp,
                modifier = Modifier.padding(bottom = 6.dp)
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
            ) {
                items(secondaryPaths, key = { it }) { secPath ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(VaultSurface)
                            .border(1.dp, VaultSand.copy(alpha = 0.6f), RoundedCornerShape(50))
                            .padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(File(secPath).name, color = VaultIce, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        IconButton(
                            onClick = { onRemoveSecondaryFolder(secPath) },
                            modifier = Modifier.size(22.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Quitar", tint = VaultSand, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(folders, key = { it.absolutePath }) { folder ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(VaultSurface)
                        .clickable { browseDir = folder }
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.Folder, contentDescription = null, tint = VaultSkyBlue)
                    Text(
                        text = folder.name,
                        color = VaultIce,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun MoveDestinationDialog(
    rootDir: File,
    currentDir: File,
    excludedPaths: Set<String>,
    onDismiss: () -> Unit,
    onMoveConfirmed: (File) -> Unit
) {
    var browseTarget by remember { mutableStateOf(currentDir) }
    var newSubName by remember { mutableStateOf("") }
    var showInlineCreate by remember { mutableStateOf(false) }

    val availableSubfolders = remember(browseTarget, excludedPaths, showInlineCreate) {
        browseTarget.listFiles()
            ?.filter { it.isDirectory && it.name != ".thumbnails" && it.absolutePath !in excludedPaths }
            ?.sortedBy { it.name.lowercase() }
            .orEmpty()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VaultSurface,
        title = {
            Column {
                Text("Mover a carpeta", color = VaultIce, fontWeight = FontWeight.Bold)
                Text(
                    text = browseTarget.absolutePath.removePrefix(rootDir.absolutePath).ifEmpty { "/${rootDir.name}" },
                    color = VaultIce.copy(alpha = 0.65f),
                    fontSize = 12.sp
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (browseTarget.absolutePath != rootDir.absolutePath) {
                        TextButton(onClick = {
                            browseTarget.parentFile?.let {
                                if (it.absolutePath.startsWith(rootDir.absolutePath)) browseTarget = it
                            }
                        }) {
                            Text("← Subir nivel", color = VaultSkyBlue)
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }
                    TextButton(onClick = { showInlineCreate = !showInlineCreate }) {
                        Text("+ Nueva carpeta", color = VaultSand)
                    }
                }

                if (showInlineCreate) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = newSubName,
                            onValueChange = { newSubName = it },
                            placeholder = { Text("Nombre", fontSize = 13.sp) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = VaultSkyBlue,
                                unfocusedBorderColor = VaultIce.copy(alpha = 0.35f),
                                focusedTextColor = VaultIce,
                                unfocusedTextColor = VaultIce
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val clean = newSubName.trim().replace("/", "_")
                                if (clean.isNotEmpty()) {
                                    val created = File(browseTarget, clean)
                                    if (!created.exists()) created.mkdirs()
                                    browseTarget = created
                                    newSubName = ""
                                    showInlineCreate = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = VaultRoyalBlue, contentColor = VaultIce)
                        ) {
                            Text("Crear")
                        }
                    }
                }

                LazyColumn(modifier = Modifier.heightIn(max = 220.dp)) {
                    items(availableSubfolders, key = { it.absolutePath }) { sub ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { browseTarget = sub }
                                .padding(vertical = 10.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.Folder, contentDescription = null, tint = VaultSkyBlue)
                            Text(sub.name, color = VaultIce, fontSize = 14.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onMoveConfirmed(browseTarget) },
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = VaultRoyalBlue, contentColor = VaultIce)
            ) {
                Text("Mover aquí", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = VaultIce.copy(alpha = 0.7f))
            }
        }
    )
}

@Composable
fun CreateFolderDialog(
    targetParentName: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var folderName by remember { mutableStateOf("") }
    var hexInput by remember { mutableStateOf("#3755BB") }
    val previewColor = remember(hexInput) { parseHexColor(hexInput, VaultRoyalBlue) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VaultSurface,
        title = {
            Column {
                Text("Nueva carpeta", color = VaultIce, fontWeight = FontWeight.Bold)
                Text("Dentro de \"$targetParentName\"", color = VaultIce.copy(alpha = 0.6f), fontSize = 12.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    label = { Text("Nombre de la carpeta") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = VaultSkyBlue,
                        unfocusedBorderColor = VaultIce.copy(alpha = 0.35f),
                        focusedTextColor = VaultIce,
                        unfocusedTextColor = VaultIce
                    )
                )
                ColorSelectorSection(
                    hexInput = hexInput,
                    previewColor = previewColor,
                    onHexChange = { hexInput = it }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(folderName, hexInput) },
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = VaultSkyBlue, contentColor = VaultSurface)
            ) {
                Text("Crear", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = VaultIce.copy(alpha = 0.7f))
            }
        }
    )
}

@Composable
fun FolderColorDialog(
    folderName: String,
    initialHex: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var hexInput by remember { mutableStateOf(initialHex) }
    val previewColor = remember(hexInput) { parseHexColor(hexInput, VaultRoyalBlue) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VaultSurface,
        title = { Text("Color de \"$folderName\"", color = VaultIce, fontWeight = FontWeight.Bold) },
        text = {
            ColorSelectorSection(
                hexInput = hexInput,
                previewColor = previewColor,
                onHexChange = { hexInput = it }
            )
        },
        confirmButton = {
            Button(
                onClick = { onSave(hexInput) },
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = VaultRoyalBlue, contentColor = VaultIce)
            ) {
                Text("Guardar", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = VaultIce.copy(alpha = 0.7f))
            }
        }
    )
}

@Composable
fun ColorSelectorSection(
    hexInput: String,
    previewColor: Color,
    onHexChange: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Colores sugeridos o código Hex:", color = VaultIce.copy(alpha = 0.78f), fontSize = 12.sp)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PresetHexColors.take(4).forEach { hex ->
                ColorSwatch(hex = hex, selected = hexInput.equals(hex, ignoreCase = true)) {
                    onHexChange(hex)
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PresetHexColors.drop(4).forEach { hex ->
                ColorSwatch(hex = hex, selected = hexInput.equals(hex, ignoreCase = true)) {
                    onHexChange(hex)
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(previewColor)
                    .border(1.5.dp, VaultIce.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            )
            OutlinedTextField(
                value = hexInput,
                onValueChange = { if (it.length <= 9) onHexChange(it) },
                label = { Text("Hex (#XXXXXX)") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = VaultSkyBlue,
                    unfocusedBorderColor = VaultIce.copy(alpha = 0.35f),
                    focusedTextColor = VaultIce,
                    unfocusedTextColor = VaultIce
                ),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun ColorSwatch(hex: String, selected: Boolean, onClick: () -> Unit) {
    val swatchColor = remember(hex) { parseHexColor(hex) }
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(swatchColor)
            .border(
                width = if (selected) 3.dp else 1.dp,
                color = if (selected) VaultIce else VaultIce.copy(alpha = 0.2f),
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = contrastIconColor(swatchColor),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

// Visor unificado sin bloqueos al deslizar entre imágenes y videos
@Composable
fun MediaPagerViewer(
    files: List<File>,
    initialIndex: Int,
    imageLoader: ImageLoader,
    favoritePaths: Set<String>,
    coverTargetFolder: File?,
    onToggleFavorite: (File) -> Unit,
    onSetAsAlbumCover: (File, File) -> Unit,
    onClose: () -> Unit
) {
    val pagerState = rememberPagerState(
        initialPage = initialIndex.coerceIn(0, (files.size - 1).coerceAtLeast(0)),
        pageCount = { files.size }
    )
    val currentFile = files.getOrNull(pagerState.currentPage)

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val file = files[page]
            val isActiveVideo = pagerState.currentPage == page && !pagerState.isScrollInProgress
            Box(modifier = Modifier.fillMaxSize()) {
                if (file.isVideoFile()) {
                    if (isActiveVideo) {
                        AutoPlayVideoPlayer(uri = Uri.fromFile(file), isActive = true)
                    } else {
                        AsyncImage(
                            model = file,
                            imageLoader = imageLoader,
                            contentDescription = file.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(VaultSurface.copy(alpha = 0.8f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = VaultSand,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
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
        }

        // Cabecera translúcida del visor
        if (currentFile != null) {
            val isFav = currentFile.absolutePath in favoritePaths
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xB8000000), Color.Transparent)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Cerrar", tint = VaultIce)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = currentFile.name,
                        color = VaultIce,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${pagerState.currentPage + 1} / ${files.size} · ${formatBytes(currentFile.length())}",
                        color = VaultIce.copy(alpha = 0.72f),
                        fontSize = 11.sp
                    )
                }
                if (coverTargetFolder != null) {
                    IconButton(onClick = { onSetAsAlbumCover(coverTargetFolder, currentFile) }) {
                        Icon(
                            imageVector = Icons.Default.Collections,
                            contentDescription = "Usar como carátula",
                            tint = VaultSkyBlue
                        )
                    }
                }
                IconButton(onClick = { onToggleFavorite(currentFile) }) {
                    Icon(
                        imageVector = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Favorito",
                        tint = if (isFav) VaultSand else VaultIce
                    )
                }
            }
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
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VaultBg)
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(VaultSurface)
                .border(1.dp, VaultIce.copy(alpha = 0.12f), RoundedCornerShape(26.dp))
                .padding(26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(VaultRoyalBlue),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.FolderOpen, contentDescription = null, tint = VaultIce, modifier = Modifier.size(28.dp))
            }
            Text(
                text = "Acceso a carpetas locales",
                fontSize = 21.sp,
                fontWeight = FontWeight.ExtraBold,
                color = VaultIce,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Activa el permiso para leer carpetas con archivo .nomedia y mantener tu árbol de subcarpetas sin conexión.",
                fontSize = 13.sp,
                color = VaultIce.copy(alpha = 0.78f),
                textAlign = TextAlign.Center,
                lineHeight = 19.sp
            )
            Button(
                onClick = onRequestPermission,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = VaultSkyBlue, contentColor = VaultSurface),
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
            ) {
                Text("Conceder permiso", fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 4.dp))
            }
        }
    }
}
