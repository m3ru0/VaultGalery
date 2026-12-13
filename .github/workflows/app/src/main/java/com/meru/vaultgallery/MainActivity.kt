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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PlayCircleFilled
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

// Paleta principal extraída + tonos oscuros armónicos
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

@Composable
fun BrutalBox(
    modifier: Modifier = Modifier,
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
                .fillMaxWidth()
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
    var refreshTrigger by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var colorPickerFolder by remember { mutableStateOf<File?>(null) }
    var viewerStartIndex by remember { mutableStateOf<Int?>(null) }

    val (subfolders, mediaFiles) = remember(currentDir, refreshTrigger, searchQuery) {
        val children = currentDir.listFiles()?.toList().orEmpty()
        val query = searchQuery.trim().lowercase()
        val dirs = children
            .filter { it.isDirectory && it.name != ".thumbnails" }
            .filter { query.isEmpty() || it.name.lowercase().contains(query) }
            .sortedBy { it.name.lowercase() }
        val media = children
            .filter { it.isFile && it.isMediaFile() }
            .filter { query.isEmpty() || it.name.lowercase().contains(query) }
            .sortedByDescending { it.lastModified() }
        dirs to media
    }

    BackHandler(enabled = viewerStartIndex != null || showSearch || currentDir.absolutePath != rootStorage.absolutePath) {
        when {
            viewerStartIndex != null -> viewerStartIndex = null
            showSearch -> {
                showSearch = false
                searchQuery = ""
            }
            else -> currentDir.parentFile?.let { parent ->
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
        return
    }

    val isPinnedHome = currentDir.absolutePath == homePath

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CharcoalBg)
            .statusBarsPadding()
            .padding(horizontal = 14.dp)
    ) {
        // Barra superior estilo Neobrutalista (botones cuadrados con borde y sombra)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (currentDir.absolutePath != rootStorage.absolutePath) {
                BrutalBox(
                    containerColor = SurfaceDark,
                    cornerRadius = 12.dp,
                    shadowOffset = 3.dp,
                    onClick = { currentDir.parentFile?.let { currentDir = it } }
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
                    containerColor = if (isPinnedHome) PineNeedle else SurfaceDark,
                    cornerRadius = 12.dp,
                    shadowOffset = 3.dp,
                    onClick = {
                        val newHome = if (isPinnedHome) rootStorage.absolutePath else currentDir.absolutePath
                        homePath = newHome
                        prefs.edit().putString("home_path", newHome).apply()
                    }
                ) {
                    Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPinnedHome) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = "Fijar inicio",
                            tint = Wheat
                        )
                    }
                }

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
            }
        }

        // Título grande estilo Tuckii
        Text(
            text = if (currentDir.absolutePath == rootStorage.absolutePath) "Vault\nGallery." else currentDir.name,
            color = Wheat,
            fontSize = 30.sp,
            lineHeight = 33.sp,
            fontWeight = FontWeight.Black,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp)
        )
        Text(
            text = currentDir.absolutePath.removePrefix(rootStorage.absolutePath).ifEmpty { "/storage/emulated/0" },
            color = Wheat.copy(alpha = 0.65f),
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        // Barra de acción rápida + botón "+" para crear carpeta dentro de la carpeta actual
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BrutalBox(
                modifier = Modifier.weight(1f),
                containerColor = SurfaceDark,
                cornerRadius = 12.dp,
                shadowOffset = 4.dp,
                onClick = { if (!showSearch) showNewFolderDialog = true }
            ) {
                if (showSearch) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Filtrar carpetas o videos...", color = Wheat.copy(alpha = 0.5f), fontSize = 14.sp) },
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
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Nueva subcarpeta aquí",
                            color = Wheat.copy(alpha = 0.8f),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = Icons.Default.CreateNewFolder,
                            contentDescription = null,
                            tint = Wheat.copy(alpha = 0.8f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            BrutalBox(
                containerColor = BrickRed,
                cornerRadius = 12.dp,
                shadowOffset = 4.dp,
                onClick = { showNewFolderDialog = true }
            ) {
                Box(modifier = Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Crear carpeta",
                        tint = Wheat,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }

        // Cuadrícula mixta: tarjetas estilo carpeta física (2 columnas) + miniaturas multimedia (3 columnas)
        if (subfolders.isEmpty() && mediaFiles.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Carpeta vacía — toca + para crear una subcarpeta", color = Wheat.copy(alpha = 0.6f), fontSize = 14.sp)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(6),
                contentPadding = PaddingValues(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (subfolders.isNotEmpty()) {
                    item(span = { GridItemSpan(6) }) {
                        Text(
                            text = "Colecciones (${subfolders.size})",
                            color = Wheat,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                    itemsIndexed(
                        items = subfolders,
                        key = { _, f -> f.absolutePath },
                        span = { _, _ -> GridItemSpan(3) }
                    ) { _, folder ->
                        val savedHex = prefs.getString("color_${folder.absolutePath}", "#20483A") ?: "#20483A"
                        val folderColor = remember(savedHex, refreshTrigger) { parseHexColor(savedHex, PineNeedle) }
                        NeoBrutalFolderCard(
                            folder = folder,
                            accentColor = folderColor,
                            onClick = { currentDir = folder },
                            onLongClick = { colorPickerFolder = folder }
                        )
                    }
                }

                if (mediaFiles.isNotEmpty()) {
                    item(span = { GridItemSpan(6) }) {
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
                        key = { _, f -> f.absolutePath },
                        span = { _, _ -> GridItemSpan(2) }
                    ) { index, file ->
                        NeoBrutalMediaTile(
                            file = file,
                            imageLoader = imageLoader,
                            onClick = { viewerStartIndex = index }
                        )
                    }
                }
            }
        }
    }

    // Diálogo para crear subcarpeta con selector de color Hex incluido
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

    // Diálogo al mantener presionada una carpeta para cambiar su color Hex
    colorPickerFolder?.let { targetFolder ->
        val currentHex = prefs.getString("color_${targetFolder.absolutePath}", "#20483A") ?: "#20483A"
        FolderColorDialog(
            folderName = targetFolder.name,
            initialHex = currentHex,
            onDismiss = { colorPickerFolder = null },
            onSave = { newHex ->
                prefs.edit().putString("color_${targetFolder.absolutePath}", newHex).apply()
                refreshTrigger++
                colorPickerFolder = null
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NeoBrutalFolderCard(
    folder: File,
    accentColor: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val stats = remember(folder) {
        val list = folder.listFiles().orEmpty()
        val filesCount = list.count { it.isFile && it.isMediaFile() }
        val dirsCount = list.count { it.isDirectory && it.name != ".thumbnails" }
        filesCount to dirsCount
    }
    val iconTint = remember(accentColor) { contrastIconColor(accentColor) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        // Pestaña superior de carpeta física estilo Tuckii
        Box(
            modifier = Modifier
                .padding(start = 10.dp)
                .width(64.dp)
                .height(11.dp)
                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                .background(accentColor)
                .border(
                    width = 2.dp,
                    color = BrutalBorder,
                    shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
                )
        )

        // Cuerpo principal de la tarjeta con sombra dura desplazada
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
                    .background(SurfaceDark)
                    .border(2.dp, BrutalBorder, RoundedCornerShape(12.dp))
                    .padding(11.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(accentColor)
                            .border(2.dp, BrutalBorder, RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Folder,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "${stats.first} archivos",
                            color = Wheat.copy(alpha = 0.75f),
                            fontSize = 11.sp
                        )
                        if (stats.second > 0) {
                            Text(
                                text = "${stats.second} carpetas",
                                color = Wheat.copy(alpha = 0.55f),
                                fontSize = 10.sp
                            )
                        }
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

@Composable
fun NeoBrutalMediaTile(file: File, imageLoader: ImageLoader, onClick: () -> Unit) {
    Box(modifier = Modifier.padding(end = 3.dp, bottom = 3.dp)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 3.dp, y = 3.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(BrutalShadow)
        )
        Box(
            modifier = Modifier
                .aspectRatio(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(SurfaceDark)
                .border(2.dp, BrutalBorder, RoundedCornerShape(10.dp))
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
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(34.dp)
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
    onSave: (String) -> Unit
) {
    var hexInput by remember { mutableStateOf(initialHex) }
    val previewColor = remember(hexInput) { parseHexColor(hexInput, PineNeedle) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = { Text("Color de \"$folderName\"", color = Wheat, fontWeight = FontWeight.Bold) },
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
        BrutalBox(containerColor = SurfaceDark, cornerRadius = 16.dp, shadowOffset = 6.dp) {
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
