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
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.42f)))
        } else {
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(colors)))
        }

        // Soft ambient light behind the glass surfaces.
        Box(
            Modifier.align(Alignment.TopStart).offset(x = (-45).dp, y = 110.dp)
                .size(230.dp).background(Color(0x557BCBFF), CircleShape).blur(75.dp)
        )
        Box(
            Modifier.align(Alignment.BottomEnd).offset(x = 70.dp, y = (-90).dp)
                .size(260.dp).background(Color(0x66E4A8FF), CircleShape).blur(85.dp)
        )

        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 34.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "LAPER",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 3.sp
                    )
                    Text(
                        "Your space, your style",
                        color = Color.White.copy(alpha = 0.70f),
                        fontSize = 11.sp
                    )
                }
                Surface(
                    onClick = { showSettings = true },
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.17f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
                ) {
                    Icon(
                        Icons.Default.Settings,
                        contentDescription = "Launcher settings",
                        tint = Color.White,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            // Clock card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(32.dp),
                color = Color.White.copy(alpha = 0.13f),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.20f)),
                tonalElevation = 0.dp
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 19.dp),
                    horizontalAlignment = Alignment.Start
                ) {
                    Text(
                        date.uppercase(Locale.getDefault()),
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 2.sp
                    )
                    Text(
                        time,
                        color = Color.White,
                        fontSize = 68.sp,
                        lineHeight = 72.sp,
                        fontWeight = FontWeight.Light,
                        letterSpacing = (-3).sp
                    )
                    Text(
                        "Everything in its place.",
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(Modifier.height(15.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = Color.White.copy(alpha = 0.17f),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.17f)),
                tonalElevation = 0.dp
            ) {
                Row(
                    Modifier.padding(horizontal = 15.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Search, contentDescription = null, tint = Color.White.copy(alpha = 0.9f))
                    Spacer(Modifier.width(10.dp))
                    TextField(
                        value = search,
                        onValueChange = { search = it; showAllApps = true },
                        placeholder = { Text("Search your apps", color = Color.White.copy(alpha = 0.68f)) },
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

            if (!showAllApps && search.isBlank()) {
                Spacer(Modifier.height(19.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Favourites",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "HOLD AN APP TO EDIT",
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 8.sp,
                        letterSpacing = 1.sp
                    )
                }
                Spacer(Modifier.height(10.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(25.dp),
                    color = Color.White.copy(alpha = 0.13f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                ) {
                    Row(
                        Modifier.fillMaxWidth().height(91.dp)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(15.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (favoriteApps.isEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("Make it yours", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text("Long-press an app below to pin it here.", color = Color.White.copy(alpha = 0.72f), fontSize = 10.sp)
                            }
                        } else {
                            favoriteApps.forEach { app ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.width(53.dp).clickable { onLaunch(app.packageName) }
                                ) {
                                    AppIcon(app, 43)
                                    Spacer(Modifier.height(4.dp))
                                    Text(app.label, color = Color.White, fontSize = 9.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (search.isNotBlank()) "Search results" else if (showAllApps) "All apps" else "Quick launch",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "${shownApps.size} apps",
                        color = Color.White.copy(alpha = 0.66f),
                        fontSize = 10.sp
                    )
                }
                Text(
                    if (showAllApps) "HOME" else "SEE ALL",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    modifier = Modifier.clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.17f))
                        .clickable { showAllApps = !showAllApps; search = "" }
                        .padding(horizontal = 13.dp, vertical = 8.dp)
                )
            }
            Spacer(Modifier.height(9.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 12.dp, top = 5.dp),
                verticalArrangement = Arrangement.spacedBy(17.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(shownApps, key = { it.packageName }) { app ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.combinedClickable(
                            onClick = { onLaunch(app.packageName) },
                            onLongClick = { selectedApp = app }
                        ).padding(vertical = 3.dp)
                    ) {
                        AppIcon(app, 54)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            app.label,
                            color = Color.White,
                            fontSize = 10.sp,
                            maxLines = 1,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Floating glass navigation dock
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = Color.White.copy(alpha = 0.19f),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                shadowElevation = 10.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable { showAllApps = false; search = "" }
                    ) {
                        Text("⌂", color = Color.White, fontSize = 19.sp)
                        Text("Home", color = Color.White, fontSize = 9.sp)
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable { showAllApps = true; search = "" }
                    ) {
                        Text("▦", color = Color.White, fontSize = 18.sp)
                        Text("Library", color = Color.White, fontSize = 9.sp)
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable { showPhoneCare = true }
                    ) {
                        Text("✧", color = Color.White, fontSize = 19.sp)
                        Text("Care", color = Color.White, fontSize = 9.sp)
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable { showSettings = true }
                    ) {
                        Text("⚙", color = Color.White, fontSize = 18.sp)
                        Text("Style", color = Color.White, fontSize = 9.sp)
                    }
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
