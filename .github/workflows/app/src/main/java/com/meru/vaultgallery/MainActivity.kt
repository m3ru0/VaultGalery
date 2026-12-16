package com.meru.vaultgallery

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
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
import java.io.File

private val CharcoalBg = Color(0xFF2B2B2B)
private val SurfaceDark = Color(0xFF1F1F1F)
private val PineNeedle = Color(0xFF20483A)
private val BrickRed = Color(0xFFA8432F)
private val Wheat = Color(0xFFE6D3A3)
private val BrutalBorder = Color(0xFF0E0E0E)
private val BrutalShadow = Color(0xFF121212)

private val PresetHexColors = listOf(
    "#20483A", // Pine Needle
    "#A8432F", // Brick Red
    "#E6D3A3", // Wheat
    "#6B5B95", // Muted Purple
    "#4A7C6F", // Sage Green
    "#C88A3B", // Warm Ochre
    "#8C4A5E", // Dusty Berry
    "#3B6988"  // Slate Blue
)

private val VideoExts = setOf("mp4", "mkv", "webm", "mov", "avi", "m4v", "3gp", "ts")
private val ImageExts = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic")

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val externalUri: Uri? = if (intent?.action == Intent.ACTION_VIEW) intent.data else null

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = CharcoalBg,
                    surface = SurfaceDark,
                    primary = Wheat,
                    secondary = PineNeedle,
                    tertiary = BrickRed,
                    onBackground = Wheat,
                    onSurface = Wheat
                )
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = CharcoalBg) {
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

fun parseHexColor(hex: String, fallback: Color = PineNeedle): Color {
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
    return if (luminance > 0.55f) BrutalBorder else Wheat
}

fun File.isVideoFile(): Boolean = extension.lowercase() in VideoExts
fun File.isImageFile(): Boolean = extension.lowercase() in ImageExts
fun File.isMediaFile(): Boolean = isVideoFile() || isImageFile()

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

fun moveFileSafely(source: File, targetDir: File): Boolean {
    if (!targetDir.exists()) targetDir.mkdirs()
    if (source.parentFile?.absolutePath == targetDir.absolutePath) return false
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
    if (source.renameTo(dest)) return true
    return try {
        source.copyTo(dest, overwrite = false)
        source.delete()
    } catch (_: Exception) {
        false
    }
}

@Composable
fun BrutalBox(
    modifier: Modifier = Modifier,
    fillWidth: Boolean = false,
    containerColor: Color = SurfaceDark,
    borderColor: Color = BrutalBorder,
    shadowColor: Color = BrutalShadow,
    cornerRadius: Dp = 12.dp,
    shadowOffset: Dp = 4.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier = modifier.padding(end = shadowOffset, bottom = shadowOffset)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = shadowOffset, y = shadowOffset)
                .clip(RoundedCornerShape(cornerRadius))
                .background(shadowColor)
        )
        Box(
            modifier = Modifier
                .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
                .clip(RoundedCornerShape(cornerRadius))
                .background(containerColor)
                .border(2.dp, borderColor, RoundedCornerShape(cornerRadius))
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
            content = content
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

    // Ruta principal única y rutas secundarias (solo contenido directo)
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
    var currentDir by remember(activeRoot) { mutableStateOf(activeRoot) }
    var activeSecondaryDir by remember(activeRoot) { mutableStateOf<File?>(null) }

    val isViewingSecondary = activeSecondaryDir != null
    val displayDir = activeSecondaryDir ?: currentDir
    val isAtMainRoot = !isViewingSecondary && currentDir.absolutePath == activeRoot.absolutePath

    val imageLoader = remember {
        ImageLoader.Builder(context)
            .components { add(VideoFrameDecoder.Factory()) }
            .crossfade(true)
            .build()
    }

    var refreshTrigger by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var colorPickerFolder by remember { mutableStateOf<File?>(null) }
    var colorPickerIsSecondary by remember { mutableStateOf(false) }
    var viewerStartIndex by remember { mutableStateOf<Int?>(null) }

    // Estado del modo "Acomodar archivos"
    var isOrganizeMode by remember { mutableStateOf(false) }
    var selectedPaths by remember { mutableStateOf(setOf<String>()) }
    var showMoveDestinationDialog by remember { mutableStateOf(false) }

    val secondaryFolders = remember(isAtMainRoot, secondaryPaths, refreshTrigger, searchQuery) {
        if (!isAtMainRoot) {
            emptyList()
        } else {
            val query = searchQuery.trim().lowercase()
            secondaryPaths
                .map { File(it) }
                .filter { it.exists() && it.isDirectory }
                .filter { query.isEmpty() || it.name.lowercase().contains(query) }
        }
    }

    val (subfolders, mediaFiles) = remember(displayDir, isViewingSecondary, refreshTrigger, searchQuery) {
        val children = displayDir.listFiles()?.toList().orEmpty()
        val query = searchQuery.trim().lowercase()
        val dirs = if (isViewingSecondary) {
            // Las carpetas secundarias SOLO muestran contenido multimedia directo, nunca subcarpetas
            emptyList()
        } else {
            children
                .filter { it.isDirectory && it.name != ".thumbnails" }
                .filter { query.isEmpty() || it.name.lowercase().contains(query) }
                .sortedBy { it.name.lowercase() }
        }
        val media = children
            .filter { it.isFile && it.isMediaFile() }
            .filter { query.isEmpty() || it.name.lowercase().contains(query) }
            .sortedByDescending { it.lastModified() }
        dirs to media
    }

    BackHandler(enabled = viewerStartIndex != null || isOrganizeMode || showSearch || isViewingSecondary || !isAtMainRoot) {
        when {
            viewerStartIndex != null -> viewerStartIndex = null
            isOrganizeMode -> {
                isOrganizeMode = false
                selectedPaths = emptySet()
            }
            showSearch -> {
                showSearch = false
                searchQuery = ""
            }
            isViewingSecondary -> {
                activeSecondaryDir = null
            }
            !isAtMainRoot -> currentDir.parentFile?.let { parent ->
                if (parent.absolutePath.startsWith(activeRoot.absolutePath)) {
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
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CharcoalBg)
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp)
        ) {
            // Barra superior: izquierda (Carpeta o Atrás) | derecha (Buscar + 3 puntitos)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (isViewingSecondary || !isAtMainRoot) {
                    BrutalBox(
                        containerColor = SurfaceDark,
                        cornerRadius = 12.dp,
                        shadowOffset = 3.dp,
                        onClick = {
                            if (isViewingSecondary) {
                                activeSecondaryDir = null
                            } else {
                                currentDir.parentFile?.let { currentDir = it }
                            }
                        }
                    ) {
                        Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás", tint = Wheat)
                        }
                    }
                } else {
                    BrutalBox(
                        containerColor = PineNeedle,
                        cornerRadius = 12.dp,
                        shadowOffset = 3.dp
                    ) {
                        Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Folder, contentDescription = null, tint = Wheat)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BrutalBox(
                        containerColor = if (showSearch) BrickRed else SurfaceDark,
                        cornerRadius = 12.dp,
                        shadowOffset = 3.dp,
                        onClick = {
                            showSearch = !showSearch
                            if (!showSearch) searchQuery = ""
                        }
                    ) {
                        Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (showSearch) Icons.Default.Close else Icons.Default.Search,
                                contentDescription = "Buscar",
                                tint = Wheat
                            )
                        }
                    }

                    // Botón 3 puntitos con menú desplegable
                    Box {
                        BrutalBox(
                            containerColor = if (isOrganizeMode) PineNeedle else SurfaceDark,
                            cornerRadius = 12.dp,
                            shadowOffset = 3.dp,
                            onClick = { showMenu = true }
                        ) {
                            Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "Opciones",
                                    tint = Wheat
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                            modifier = Modifier
                                .background(SurfaceDark)
                                .border(2.dp, BrutalBorder, RoundedCornerShape(8.dp))
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (isOrganizeMode) "Salir de acomodar" else "Acomodar archivos",
                                        color = Wheat,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = null, tint = Wheat)
                                },
                                onClick = {
                                    showMenu = false
                                    isOrganizeMode = !isOrganizeMode
                                    selectedPaths = emptySet()
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Carpeta principal y secundarias",
                                        color = Wheat,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.FolderOpen, contentDescription = null, tint = Wheat)
                                },
                                onClick = {
                                    showMenu = false
                                    isOrganizeMode = false
                                    selectedPaths = emptySet()
                                    activeSecondaryDir = null
                                    isPickingRoot = true
                                }
                            )
                        }
                    }
                }
            }

            // Título de la carpeta actual
            Text(
                text = displayDir.name,
                color = Wheat,
                fontSize = 28.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.Black,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp)
            )
            val subtitlePath = if (isViewingSecondary) {
                "Secundaria · ${displayDir.absolutePath.removePrefix(rootStorage.absolutePath)}"
            } else {
                currentDir.absolutePath
                    .removePrefix(activeRoot.absolutePath)
                    .ifEmpty { "/${activeRoot.name}" }
            }
            Text(
                text = subtitlePath,
                color = Wheat.copy(alpha = 0.65f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            // Buscador si está activo
            if (showSearch) {
                BrutalBox(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    fillWidth = true,
                    containerColor = SurfaceDark,
                    cornerRadius = 12.dp,
                    shadowOffset = 4.dp
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Buscar en esta carpeta...", color = Wheat.copy(alpha = 0.5f), fontSize = 14.sp) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedTextColor = Wheat,
                            unfocusedTextColor = Wheat,
                            cursorColor = Wheat
                        ),
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    )
                }
            }

            // Barra con "+" SOLO en la carpeta principal (no aparece en subcarpetas ni secundarias)
            if (isAtMainRoot && !showSearch) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BrutalBox(
                        modifier = Modifier.weight(1f),
                        fillWidth = true,
                        containerColor = SurfaceDark,
                        cornerRadius = 12.dp,
                        shadowOffset = 4.dp,
                        onClick = { showNewFolderDialog = true }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Nueva subcarpeta aquí",
                                color = Wheat.copy(alpha = 0.85f),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Icon(
                                imageVector = Icons.Default.CreateNewFolder,
                                contentDescription = null,
                                tint = Wheat.copy(alpha = 0.85f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    BrutalBox(
                        containerColor = BrickRed,
                        cornerRadius = 12.dp,
                        shadowOffset = 4.dp,
                        onClick = { showNewFolderDialog = true }
                    ) {
                        Box(modifier = Modifier.size(50.dp), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Crear carpeta",
                                tint = Wheat,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }
            }

            // Cuadrícula escalonada tipo Pinterest
            if (subfolders.isEmpty() && secondaryFolders.isEmpty() && mediaFiles.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = when {
                            isViewingSecondary -> "Carpeta secundaria sin fotos ni videos"
                            isAtMainRoot -> "Carpeta vacía — toca + para crear una subcarpeta"
                            else -> "Subcarpeta vacía"
                        },
                        color = Wheat.copy(alpha = 0.6f),
                        fontSize = 14.sp
                    )
                }
            } else {
                LazyVerticalStaggeredGrid(
                    columns = StaggeredGridCells.Fixed(2),
                    contentPadding = PaddingValues(bottom = if (isOrganizeMode) 90.dp else 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalItemSpacing = 10.dp,
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (subfolders.isNotEmpty()) {
                        item(span = StaggeredGridItemSpan.FullLine) {
                            Text(
                                text = "Subcarpetas (${subfolders.size})",
                                color = Wheat,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                modifier = Modifier.padding(bottom = 2.dp)
                            )
                        }
                        itemsIndexed(
                            items = subfolders,
                            key = { _, f -> f.absolutePath }
                        ) { _, folder ->
                            val savedHex = prefs.getString("color_${folder.absolutePath}", "#20483A") ?: "#20483A"
                            val folderColor = remember(savedHex, refreshTrigger) { parseHexColor(savedHex, PineNeedle) }
                            val isSelected = folder.absolutePath in selectedPaths
                            NeoBrutalFolderCard(
                                folder = folder,
                                accentColor = folderColor,
                                isSecondary = false,
                                isSelectMode = isOrganizeMode,
                                isSelected = isSelected,
                                onClick = {
                                    if (isOrganizeMode) {
                                        selectedPaths = if (isSelected) {
                                            selectedPaths - folder.absolutePath
                                        } else {
                                            selectedPaths + folder.absolutePath
                                        }
                                    } else {
                                        currentDir = folder
                                    }
                                },
                                onLongClick = {
                                    if (!isOrganizeMode) {
                                        colorPickerIsSecondary = false
                                        colorPickerFolder = folder
                                    }
                                }
                            )
                        }
                    }

                    if (secondaryFolders.isNotEmpty()) {
                        item(span = StaggeredGridItemSpan.FullLine) {
                            Text(
                                text = "Carpetas secundarias (${secondaryFolders.size})",
                                color = Wheat,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                modifier = Modifier.padding(
                                    top = if (subfolders.isNotEmpty()) 6.dp else 0.dp,
                                    bottom = 2.dp
                                )
                            )
                        }
                        itemsIndexed(
                            items = secondaryFolders,
                            key = { _, f -> "sec_${f.absolutePath}" }
                        ) { _, folder ->
                            val savedHex = prefs.getString("color_${folder.absolutePath}", "#A8432F") ?: "#A8432F"
                            val folderColor = remember(savedHex, refreshTrigger) { parseHexColor(savedHex, BrickRed) }
                            NeoBrutalFolderCard(
                                folder = folder,
                                accentColor = folderColor,
                                isSecondary = true,
                                isSelectMode = false,
                                isSelected = false,
                                onClick = {
                                    if (!isOrganizeMode) {
                                        activeSecondaryDir = folder
                                    }
                                },
                                onLongClick = {
                                    if (!isOrganizeMode) {
                                        colorPickerIsSecondary = true
                                        colorPickerFolder = folder
                                    }
                                }
                            )
                        }
                    }

                    if (mediaFiles.isNotEmpty()) {
                        item(span = StaggeredGridItemSpan.FullLine) {
                            Text(
                                text = "Archivos (${mediaFiles.size})",
                                color = Wheat,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                            )
                        }
                        itemsIndexed(
                            items = mediaFiles,
                            key = { _, f -> f.absolutePath }
                        ) { index, file ->
                            val isSelected = file.absolutePath in selectedPaths
                            PinterestMediaTile(
                                file = file,
                                imageLoader = imageLoader,
                                isSelectMode = isOrganizeMode,
                                isSelected = isSelected,
                                onClick = {
                                    if (isOrganizeMode) {
                                        selectedPaths = if (isSelected) {
                                            selectedPaths - file.absolutePath
                                        } else {
                                            selectedPaths + file.absolutePath
                                        }
                                    } else {
                                        viewerStartIndex = index
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        // Barra flotante inferior cuando estás en modo "Acomodar archivos"
        if (isOrganizeMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(14.dp)
            ) {
                BrutalBox(
                    fillWidth = true,
                    containerColor = PineNeedle,
                    cornerRadius = 14.dp,
                    shadowOffset = 4.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${selectedPaths.size} seleccionados",
                            color = Wheat,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = {
                                isOrganizeMode = false
                                selectedPaths = emptySet()
                            }) {
                                Text("Cancelar", color = Wheat.copy(alpha = 0.8f))
                            }
                            Button(
                                onClick = { if (selectedPaths.isNotEmpty()) showMoveDestinationDialog = true },
                                enabled = selectedPaths.isNotEmpty(),
                                colors = ButtonDefaults.buttonColors(containerColor = BrickRed, contentColor = Wheat)
                            ) {
                                Text("Mover a...", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    // Diálogo para elegir destino al mover archivos
    if (showMoveDestinationDialog) {
        MoveDestinationDialog(
            rootDir = activeRoot,
            currentDir = if (isViewingSecondary) activeRoot else currentDir,
            excludedPaths = selectedPaths,
            onDismiss = { showMoveDestinationDialog = false },
            onMoveConfirmed = { targetDir ->
                var movedCount = 0
                selectedPaths.forEach { path ->
                    val src = File(path)
                    if (src.exists() && moveFileSafely(src, targetDir)) {
                        movedCount++
                    }
                }
                Toast.makeText(context, "$movedCount elementos movidos", Toast.LENGTH_SHORT).show()
                selectedPaths = emptySet()
                isOrganizeMode = false
                showMoveDestinationDialog = false
                refreshTrigger++
            }
        )
    }

    if (showNewFolderDialog) {
        CreateFolderDialog(
            onDismiss = { showNewFolderDialog = false },
            onConfirm = { name, hexColor ->
                val cleanName = name.trim().replace("/", "_")
                if (cleanName.isNotEmpty()) {
                    val newDir = File(currentDir, cleanName)
                    if (!newDir.exists()) newDir.mkdirs()
                    prefs.edit().putString("color_${newDir.absolutePath}", hexColor).apply()
                    refreshTrigger++
                }
                showNewFolderDialog = false
            }
        )
    }

    colorPickerFolder?.let { targetFolder ->
        val defaultHex = if (colorPickerIsSecondary) "#A8432F" else "#20483A"
        val currentHex = prefs.getString("color_${targetFolder.absolutePath}", defaultHex) ?: defaultHex
        FolderColorDialog(
            folderName = targetFolder.name,
            initialHex = currentHex,
            onDismiss = { colorPickerFolder = null },
            onRemoveSecondary = if (colorPickerIsSecondary) {
                {
                    val updated = secondaryPaths - targetFolder.absolutePath
                    secondaryPaths = updated
                    saveSecondaryPaths(prefs, updated)
                    colorPickerFolder = null
                }
            } else null,
            onSave = { newHex ->
                prefs.edit().putString("color_${targetFolder.absolutePath}", newHex).apply()
                refreshTrigger++
                colorPickerFolder = null
            }
        )
    }
}

// Pantalla para elegir la carpeta principal y agregar/quitar carpetas secundarias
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
            .background(CharcoalBg)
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
                BrutalBox(
                    containerColor = SurfaceDark,
                    cornerRadius = 12.dp,
                    shadowOffset = 3.dp,
                    onClick = { browseDir.parentFile?.let { browseDir = it } }
                ) {
                    Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás", tint = Wheat)
                    }
                }
            } else {
                Spacer(modifier = Modifier.size(44.dp))
            }

            if (canCancel) {
                TextButton(onClick = onCancel) {
                    Text("Listo", color = Wheat, fontWeight = FontWeight.Bold)
                }
            }
        }

        Text(
            text = "Elige tus carpetas",
            color = Wheat,
            fontSize = 28.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier.padding(top = 8.dp)
        )
        Text(
            text = browseDir.absolutePath.removePrefix(rootStorage.absolutePath).ifEmpty { "/storage/emulated/0" },
            color = Wheat.copy(alpha = 0.7f),
            fontSize = 12.sp,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        // Botón 1: Carpeta principal (muestra contenido + árbol de subcarpetas)
        BrutalBox(
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
            fillWidth = true,
            containerColor = PineNeedle,
            cornerRadius = 12.dp,
            shadowOffset = 4.dp,
            onClick = { onMainFolderSelected(browseDir) }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Usar \"${browseDir.name}\" como carpeta principal",
                    color = Wheat,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Botón 2: Agregar carpeta secundaria (solo muestra su contenido directo, sin subcarpetas)
        val isAlreadyMain = browseDir.absolutePath == mainRootPath
        val isAlreadySecondary = browseDir.absolutePath in secondaryPaths
        BrutalBox(
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            fillWidth = true,
            containerColor = if (isAlreadyMain || isAlreadySecondary) SurfaceDark else BrickRed,
            cornerRadius = 12.dp,
            shadowOffset = 4.dp,
            onClick = { onAddSecondaryFolder(browseDir) }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = if (isAlreadySecondary) Icons.Default.CheckCircle else Icons.Default.Add,
                    contentDescription = null,
                    tint = Wheat,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = when {
                        isAlreadyMain -> "Ya es tu carpeta principal"
                        isAlreadySecondary -> "\"${browseDir.name}\" ya es secundaria"
                        else -> "Agregar \"${browseDir.name}\" como secundaria"
                    },
                    color = Wheat,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Lista horizontal de carpetas secundarias agregadas (con X para quitar)
        if (secondaryPaths.isNotEmpty()) {
            Text(
                text = "Secundarias agregadas (${secondaryPaths.size}) · solo contenido directo:",
                color = Wheat.copy(alpha = 0.75f),
                fontSize = 11.sp,
                modifier = Modifier.padding(bottom = 6.dp)
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                items(secondaryPaths, key = { it }) { secPath ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(SurfaceDark)
                            .border(1.5.dp, Wheat.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                            .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = File(secPath).name,
                            color = Wheat,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        IconButton(
                            onClick = { onRemoveSecondaryFolder(secPath) },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Quitar secundaria",
                                tint = BrickRed,
                                modifier = Modifier.size(15.dp)
                            )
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
                BrutalBox(
                    fillWidth = true,
                    containerColor = SurfaceDark,
                    cornerRadius = 10.dp,
                    shadowOffset = 3.dp,
                    onClick = { browseDir = folder }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.Folder, contentDescription = null, tint = Wheat)
                        Text(
                            text = folder.name,
                            color = Wheat,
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
        containerColor = SurfaceDark,
        title = {
            Column {
                Text("Mover a carpeta", color = Wheat, fontWeight = FontWeight.Bold)
                Text(
                    text = browseTarget.absolutePath.removePrefix(rootDir.absolutePath).ifEmpty { "/${rootDir.name}" },
                    color = Wheat.copy(alpha = 0.65f),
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
                            Text("← Subir nivel", color = Wheat)
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    TextButton(onClick = { showInlineCreate = !showInlineCreate }) {
                        Text("+ Nueva carpeta", color = Wheat)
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
                                focusedBorderColor = Wheat,
                                unfocusedBorderColor = Wheat.copy(alpha = 0.4f),
                                focusedTextColor = Wheat,
                                unfocusedTextColor = Wheat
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
                            colors = ButtonDefaults.buttonColors(containerColor = PineNeedle, contentColor = Wheat)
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
                                .clickable { browseTarget = sub }
                                .padding(vertical = 10.dp, horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.Folder, contentDescription = null, tint = Wheat)
                            Text(sub.name, color = Wheat, fontSize = 14.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onMoveConfirmed(browseTarget) },
                colors = ButtonDefaults.buttonColors(containerColor = PineNeedle, contentColor = Wheat)
            ) {
                Text("Mover aquí")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = Wheat.copy(alpha = 0.7f))
            }
        }
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NeoBrutalFolderCard(
    folder: File,
    accentColor: Color,
    isSecondary: Boolean = false,
    isSelectMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val stats = remember(folder, isSecondary) {
        val list = folder.listFiles().orEmpty()
        val filesCount = list.count { it.isFile && it.isMediaFile() }
        val dirsCount = if (isSecondary) 0 else list.count { it.isDirectory && it.name != ".thumbnails" }
        filesCount to dirsCount
    }
    val iconTint = remember(accentColor) { contrastIconColor(accentColor) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Box(
            modifier = Modifier
                .padding(start = 10.dp)
                .width(64.dp)
                .height(11.dp)
                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                .background(accentColor)
                .border(
                    width = 2.dp,
                    color = if (isSelected) Wheat else BrutalBorder,
                    shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
                )
        )

        Box(modifier = Modifier.padding(end = 4.dp, bottom = 4.dp)) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .offset(x = 4.dp, y = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(BrutalShadow)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isSelected) PineNeedle.copy(alpha = 0.45f) else SurfaceDark)
                    .border(2.dp, if (isSelected) Wheat else BrutalBorder, RoundedCornerShape(12.dp))
                    .padding(11.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(accentColor)
                                .border(2.dp, BrutalBorder, RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Folder,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "${stats.first} archivos",
                                color = Wheat.copy(alpha = 0.75f),
                                fontSize = 11.sp
                            )
                            if (isSecondary) {
                                Text(
                                    text = "Secundaria",
                                    color = Wheat.copy(alpha = 0.6f),
                                    fontSize = 10.sp
                                )
                            } else if (stats.second > 0) {
                                Text(
                                    text = "${stats.second} carpetas",
                                    color = Wheat.copy(alpha = 0.55f),
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }

                    if (isSelectMode) {
                        Icon(
                            imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = Wheat,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Text(
                    text = folder.name,
                    color = Wheat,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// Tarjeta multimedia estilo Pinterest (altura natural según proporción de la imagen o video)
@Composable
fun PinterestMediaTile(
    file: File,
    imageLoader: ImageLoader,
    isSelectMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Box(modifier = Modifier.padding(end = 4.dp, bottom = 4.dp)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 4.dp, y = 4.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(BrutalShadow)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceDark)
                .border(
                    width = if (isSelected) 3.dp else 2.dp,
                    color = if (isSelected) Wheat else BrutalBorder,
                    shape = RoundedCornerShape(12.dp)
                )
                .clickable(onClick = onClick)
        ) {
            AsyncImage(
                model = file,
                imageLoader = imageLoader,
                contentDescription = file.name,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 110.dp, max = 380.dp)
            )
            if (file.isVideoFile()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(CharcoalBg.copy(alpha = 0.85f))
                        .border(1.5.dp, Wheat, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayCircleFilled,
                        contentDescription = "Video",
                        tint = Wheat,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            if (isSelectMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(CharcoalBg.copy(alpha = 0.85f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = Wheat,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun CreateFolderDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var folderName by remember { mutableStateOf("") }
    var hexInput by remember { mutableStateOf("#20483A") }
    val previewColor = remember(hexInput) { parseHexColor(hexInput, PineNeedle) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = { Text("Nueva carpeta", color = Wheat, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    label = { Text("Nombre de la carpeta") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Wheat,
                        unfocusedBorderColor = Wheat.copy(alpha = 0.4f),
                        focusedTextColor = Wheat,
                        unfocusedTextColor = Wheat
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
                colors = ButtonDefaults.buttonColors(containerColor = PineNeedle, contentColor = Wheat)
            ) {
                Text("Crear")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = Wheat.copy(alpha = 0.7f))
            }
        }
    )
}

@Composable
fun FolderColorDialog(
    folderName: String,
    initialHex: String,
    onDismiss: () -> Unit,
    onRemoveSecondary: (() -> Unit)? = null,
    onSave: (String) -> Unit
) {
    var hexInput by remember { mutableStateOf(initialHex) }
    val previewColor = remember(hexInput) { parseHexColor(hexInput, PineNeedle) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = { Text("Color de \"$folderName\"", color = Wheat, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ColorSelectorSection(
                    hexInput = hexInput,
                    previewColor = previewColor,
                    onHexChange = { hexInput = it }
                )
                if (onRemoveSecondary != null) {
                    TextButton(
                        onClick = onRemoveSecondary,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Quitar de carpetas secundarias",
                            color = BrickRed,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(hexInput) },
                colors = ButtonDefaults.buttonColors(containerColor = PineNeedle, contentColor = Wheat)
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = Wheat.copy(alpha = 0.7f))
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
        Text("Colores armónicos o código Hex:", color = Wheat.copy(alpha = 0.8f), fontSize = 12.sp)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PresetHexColors.take(4).forEach { hex ->
                ColorSwatch(hex = hex, selected = hexInput.equals(hex, ignoreCase = true)) {
                    onHexChange(hex)
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
                    .size(42.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(previewColor)
                    .border(2.dp, BrutalBorder, RoundedCornerShape(8.dp))
            )
            OutlinedTextField(
                value = hexInput,
                onValueChange = { if (it.length <= 9) onHexChange(it) },
                label = { Text("Código Hex (#XXXXXX)") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Wheat,
                    unfocusedBorderColor = Wheat.copy(alpha = 0.4f),
                    focusedTextColor = Wheat,
                    unfocusedTextColor = Wheat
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
            .clip(RoundedCornerShape(8.dp))
            .background(swatchColor)
            .border(
                width = if (selected) 3.dp else 1.5.dp,
                color = if (selected) Wheat else BrutalBorder,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
    )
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
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Cerrar", tint = Wheat)
            }
            Text(
                text = files[pagerState.currentPage].name,
                color = Wheat,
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
        modifier = Modifier
            .fillMaxSize()
            .background(CharcoalBg)
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        BrutalBox(fillWidth = true, containerColor = SurfaceDark, cornerRadius = 16.dp, shadowOffset = 6.dp) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Acceso a carpetas locales",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    color = Wheat
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Activa el permiso para leer carpetas con archivo .nomedia y mantener tu árbol de subcarpetas intacto sin conexión.",
                    fontSize = 14.sp,
                    color = Wheat.copy(alpha = 0.8f)
                )
                Spacer(modifier = Modifier.height(22.dp))
                BrutalBox(
                    containerColor = PineNeedle,
                    cornerRadius = 12.dp,
                    shadowOffset = 4.dp,
                    onClick = onRequestPermission
                ) {
                    Box(modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)) {
                        Text("Conceder permiso", color = Wheat, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
