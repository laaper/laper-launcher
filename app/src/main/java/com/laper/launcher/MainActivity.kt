package com.laper.launcher

import android.content.Intent
import android.content.Context
import android.app.ActivityManager
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.graphics.drawable.Drawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LaunchApp(val label: String, val packageName: String, val icon: Drawable)

private val launcherWallpapers = listOf(
    listOf(Color(0xFF101A35), Color(0xFF292B58), Color(0xFF674B83), Color(0xFFB18C9C)),
    listOf(Color(0xFF071E26), Color(0xFF145B67), Color(0xFF4F9B91), Color(0xFFB6D5B8)),
    listOf(Color(0xFF251044), Color(0xFF5B247A), Color(0xFFB64F82), Color(0xFFF2A7A0)),
    listOf(Color(0xFF111827), Color(0xFF334155), Color(0xFF64748B), Color(0xFFCBD5E1)),
    listOf(Color(0xFF301A12), Color(0xFF75452B), Color(0xFFC58A52), Color(0xFFE9C99A))
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        window.decorView.systemUiVisibility =
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION

        val prefs = getSharedPreferences("laper_launcher", MODE_PRIVATE)
        setContent {
            MaterialTheme {
                var wallpaper by remember { mutableIntStateOf(prefs.getInt("wallpaper", 0).coerceIn(0, launcherWallpapers.lastIndex)) }
                var favorites by remember {
                    mutableStateOf(prefs.getStringSet("favorites", emptySet())?.toSet().orEmpty())
                }
                var customWallpaper by remember { mutableStateOf(prefs.getString("custom_wallpaper", null)) }
                LaperHome(
                    apps = loadApps(),
                    wallpaperIndex = wallpaper,
                    favorites = favorites,
                    customWallpaperUri = customWallpaper,
                    onCustomWallpaperChange = { uri ->
                        customWallpaper = uri
                        if (uri == null) prefs.edit().remove("custom_wallpaper").apply()
                        else prefs.edit().putString("custom_wallpaper", uri).apply()
                    },
                    onWallpaperChange = {
                        wallpaper = it
                        prefs.edit().putInt("wallpaper", it).apply()
                    },
                    onFavoritesChange = {
                        favorites = it
                        prefs.edit().putStringSet("favorites", it.toSet()).apply()
                    },
                    onLaunch = { packageName ->
                        packageManager.getLaunchIntentForPackage(packageName)?.let { startActivity(it) }
                    },
                    onSettings = {
                        startActivity(Intent(android.provider.Settings.ACTION_SETTINGS))
                    }
                )
            }
        }
    }

    private fun loadApps(): List<LaunchApp> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(intent, 0)
            .map {
                LaunchApp(
                    it.loadLabel(packageManager).toString(),
                    it.activityInfo.packageName,
                    it.loadIcon(packageManager)
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase(Locale.getDefault()) }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun LaperHome(
    apps: List<LaunchApp>,
    wallpaperIndex: Int,
    favorites: Set<String>,
    customWallpaperUri: String?,
    onCustomWallpaperChange: (String?) -> Unit,
    onWallpaperChange: (Int) -> Unit,
    onFavoritesChange: (Set<String>) -> Unit,
    onLaunch: (String) -> Unit,
    onSettings: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    var now by remember { mutableStateOf(Date()) }
    var showSettings by remember { mutableStateOf(false) }
    var showAllApps by remember { mutableStateOf(false) }
    var showPhoneCare by remember { mutableStateOf(false) }
    var selectedApp by remember { mutableStateOf<LaunchApp?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(1000)
        }
    }

    val time = SimpleDateFormat("h:mm", Locale.getDefault()).format(now)
    val date = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(now)
    val matchingApps = apps.filter { it.label.contains(search, ignoreCase = true) }
    val shownApps = if (showAllApps || search.isNotBlank()) matchingApps else matchingApps.take(8)
    val favoriteApps = apps.filter { it.packageName in favorites }.take(5)
    val colors = launcherWallpapers[wallpaperIndex.coerceIn(0, launcherWallpapers.lastIndex)]
    val context = androidx.compose.ui.platform.LocalContext.current
    val wallpaperPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {
                // Some providers grant temporary rather than persistable access.
            }
            onCustomWallpaperChange(uri.toString())
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (customWallpaperUri != null) {
            AndroidView(
                factory = { viewContext ->
                    android.widget.ImageView(viewContext).apply {
                        scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
                    }
                },
                update = { imageView -> imageView.setImageURI(Uri.parse(customWallpaperUri)) },
                modifier = Modifier.fillMaxSize()
            )
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.30f)))
        } else {
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(colors)))
        }
        Box(
            Modifier.align(Alignment.TopStart).padding(start = 35.dp, top = 130.dp)
                .size(190.dp).background(Color(0x557BCBFF), CircleShape).blur(65.dp)
        )
        Box(
            Modifier.align(Alignment.BottomEnd).padding(end = 10.dp, bottom = 150.dp)
                .size(230.dp).background(Color(0x66F2B6D2), CircleShape).blur(75.dp)
        )

        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 42.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Surface(
                    onClick = { showSettings = true },
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.16f)
                ) {
                    Icon(
                        Icons.Default.Settings,
                        contentDescription = "Launcher settings",
                        tint = Color.White,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(time, color = Color.White, fontSize = 64.sp, fontWeight = FontWeight.Light)
            Text(date, color = Color.White.copy(alpha = 0.82f), fontSize = 15.sp)
            Spacer(Modifier.height(22.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = Color.White.copy(alpha = 0.16f),
                tonalElevation = 0.dp
            ) {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Search, contentDescription = null, tint = Color.White)
                    Spacer(Modifier.size(8.dp))
                    TextField(
                        value = search,
                        onValueChange = { search = it; showAllApps = true },
                        placeholder = { Text("Search apps", color = Color.White.copy(alpha = 0.7f)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = TextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            cursorColor = Color.White
                        )
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (search.isNotBlank()) "SEARCH RESULTS" else if (showAllApps) "ALL APPS" else "YOUR APPS",
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
                Text(
                    if (showAllApps) "HOME" else "APP LIBRARY",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(18.dp))
                        .background(Color.White.copy(alpha = 0.16f))
                        .clickable { showAllApps = !showAllApps; search = "" }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
            Spacer(Modifier.height(12.dp))

            if (!showAllApps && search.isBlank()) {
                Text(
                    "FAVORITES",
                    color = Color.White.copy(alpha = 0.68f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    modifier = Modifier.align(Alignment.Start).padding(start = 4.dp, bottom = 10.dp)
                )
                Row(
                    Modifier.fillMaxWidth().height(88.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.White.copy(alpha = 0.13f))
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (favoriteApps.isEmpty()) {
                        Text(
                            "Long-press an app to add it here",
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 12.sp
                        )
                    } else {
                        favoriteApps.forEach { app ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.width(54.dp).clickable { onLaunch(app.packageName) }
                            ) {
                                AppIcon(app, 42)
                                Text(app.label, color = Color.White, fontSize = 9.sp, maxLines = 1)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    "QUICK LAUNCH",
                    color = Color.White.copy(alpha = 0.68f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    modifier = Modifier.align(Alignment.Start).padding(start = 4.dp, bottom = 10.dp)
                )
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 14.dp, top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(shownApps, key = { it.packageName }) { app ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.combinedClickable(
                            onClick = { onLaunch(app.packageName) },
                            onLongClick = { selectedApp = app }
                        )
                    ) {
                        AppIcon(app, 56)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            app.label,
                            color = Color.White,
                            fontSize = 11.sp,
                            maxLines = 1,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(30.dp),
                color = Color.White.copy(alpha = 0.20f)
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "LAPER",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp
                    )
                    Text(
                        "HOME",
                        color = Color.White.copy(alpha = 0.95f),
                        fontSize = 11.sp,
                        modifier = Modifier.clickable { showAllApps = false; search = "" }
                    )
                    Text(
                        "ALL APPS · ${apps.size}",
                        color = Color.White.copy(alpha = 0.95f),
                        fontSize = 11.sp,
                        modifier = Modifier.clickable { showAllApps = true; search = "" }
                    )
                }
            }
        }
    }

    if (showSettings) {
        AlertDialog(
            onDismissRequest = { showSettings = false },
            containerColor = Color(0xFF25233B),
            title = { Text("Laper settings", color = Color.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("Choose your wallpaper", color = Color.White.copy(alpha = 0.85f))
                    launcherWallpapers.forEachIndexed { index, palette ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                                .background(Color.White.copy(alpha = if (index == wallpaperIndex) 0.22f else 0.08f))
                                .clickable { onWallpaperChange(index) }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                Modifier.size(54.dp, 34.dp).clip(RoundedCornerShape(10.dp))
                                    .background(Brush.horizontalGradient(palette))
                            )
                            Text(
                                listOf("Midnight", "Coastal", "Orchid", "Slate", "Amber")[index],
                                color = Color.White,
                                modifier = Modifier.weight(1f)
                            )
                            if (index == wallpaperIndex) Text("✓", color = Color.White)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            wallpaperPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Wallpaper, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Choose photo from gallery")
                    }
                    if (customWallpaperUri != null) {
                        TextButton(onClick = { onCustomWallpaperChange(null) }) {
                            Text("Remove custom photo", color = Color.White)
                        }
                    }
                    OutlinedButton(
                        onClick = { showPhoneCare = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Phone Care · Storage & RAM")
                    }
                    TextButton(onClick = onSettings) {
                        Text("Open Android system settings")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSettings = false }) {
                    Text("Done", color = Color.White)
                }
            }
        )
    }

    if (showPhoneCare) {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo().also { activityManager.getMemoryInfo(it) }
        val totalRamMb = memoryInfo.totalMem / (1024L * 1024L)
        val availableRamMb = memoryInfo.availMem / (1024L * 1024L)
        val storage = StatFs(Environment.getDataDirectory().path)
        val totalStorageGb = storage.totalBytes / (1024.0 * 1024.0 * 1024.0)
        val freeStorageGb = storage.availableBytes / (1024.0 * 1024.0 * 1024.0)
        AlertDialog(
            onDismissRequest = { showPhoneCare = false },
            containerColor = Color(0xFF25233B),
            title = { Text("Phone Care", color = Color.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("A quick look at your device", color = Color.White.copy(alpha = 0.8f))
                    Text("RAM available: ${availableRamMb} MB / ${totalRamMb} MB", color = Color.White)
                    Text(
                        "Storage free: ${String.format(Locale.getDefault(), "%.1f", freeStorageGb)} GB / ${String.format(Locale.getDefault(), "%.1f", totalStorageGb)} GB",
                        color = Color.White
                    )
                    Text(
                        "For safe cleanup, Android manages app caches and background tasks. Laper won't force-stop other apps or delete your files.",
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = 12.sp
                    )
                    Button(
                        onClick = {
                            val intent = Intent(android.provider.Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
                            try { context.startActivity(intent) }
                            catch (_: Exception) { context.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS)) }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Open storage settings") }
                    OutlinedButton(
                        onClick = {
                            try { context.startActivity(Intent(android.provider.Settings.ACTION_BATTERY_SAVER_SETTINGS)) }
                            catch (_: Exception) { context.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS)) }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Open battery settings") }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPhoneCare = false }) {
                    Text("Done", color = Color.White)
                }
            }
        )
    }

    selectedApp?.let { app ->
        AlertDialog(
            onDismissRequest = { selectedApp = null },
            containerColor = Color(0xFF25233B),
            title = { Text(app.label, color = Color.White) },
            text = {
                Text(
                    if (app.packageName in favorites) "Remove this app from your favorites?" else "Add this app to your favorites dock?",
                    color = Color.White.copy(alpha = 0.85f)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val next = favorites.toMutableSet()
                    if (app.packageName in next) next.remove(app.packageName)
                    else if (next.size < 5) next.add(app.packageName)
                    onFavoritesChange(next)
                    selectedApp = null
                }) {
                    Text(if (app.packageName in favorites) "Remove" else if (favorites.size < 5) "Add to favorites" else "Dock is full", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedApp = null }) {
                    Text("Cancel", color = Color.White.copy(alpha = 0.8f))
                }
            }
        )
    }
}

@Composable
private fun AppIcon(app: LaunchApp, size: Int) {
    AndroidView(
        factory = { context ->
            android.widget.ImageView(context).apply {
                setImageDrawable(app.icon.constantState?.newDrawable()?.mutate() ?: app.icon)
                scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
    }
        },
        modifier = Modifier.size(size.dp).clip(RoundedCornerShape((size / 3).dp))
    )
}
