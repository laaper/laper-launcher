package com.laper.launcher

import android.content.Intent
import android.content.Context
import android.app.ActivityManager
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.os.Build
import android.app.role.RoleManager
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
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Tune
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
                    onSettings = { requestDefaultHomeLauncher() }
                )
            }
        }
    }

    private fun requestDefaultHomeLauncher() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                if (!roleManager.isRoleHeld(RoleManager.ROLE_HOME)) {
                    startActivityForResult(roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME), 4107)
                }
                return
            }
        }
        try {
            startActivity(Intent(android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
        } catch (_: Exception) {
            startActivity(Intent(android.provider.Settings.ACTION_SETTINGS))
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
    apps: List<LaunchApp>, wallpaperIndex: Int, favorites: Set<String>, customWallpaperUri: String?,
    onCustomWallpaperChange: (String?) -> Unit, onWallpaperChange: (Int) -> Unit,
    onFavoritesChange: (Set<String>) -> Unit, onLaunch: (String) -> Unit, onSettings: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    var now by remember { mutableStateOf(Date()) }
    var showSettings by remember { mutableStateOf(false) }
    var showAllApps by remember { mutableStateOf(false) }
    var showPhoneCare by remember { mutableStateOf(false) }
    var showControlCenter by remember { mutableStateOf(false) }
    var selectedApp by remember { mutableStateOf<LaunchApp?>(null) }
    LaunchedEffect(Unit) { while (true) { now = Date(); delay(1000) } }

    val matchingApps = apps.filter { it.label.contains(search, ignoreCase = true) }
    val shownApps = if (showAllApps || search.isNotBlank()) matchingApps else matchingApps.take(12)
    val favoritesApps = apps.filter { it.packageName in favorites }.take(4)
    val suggested = listOf("phone", "messages", "camera", "chrome").mapNotNull { key ->
        apps.firstOrNull { it.label.contains(key, ignoreCase = true) }
    }
    val dockApps = (favoritesApps + suggested).distinctBy { it.packageName }.take(4).ifEmpty { apps.take(4) }
    val colors = launcherWallpapers[wallpaperIndex.coerceIn(0, launcherWallpapers.lastIndex)]
    val context = androidx.compose.ui.platform.LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            try { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            catch (_: SecurityException) { }
            onCustomWallpaperChange(uri.toString())
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (customWallpaperUri != null) {
            AndroidView(factory = { c -> android.widget.ImageView(c).apply {
                scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
            } }, update = { it.setImageURI(Uri.parse(customWallpaperUri)) }, modifier = Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Color(0x77070B18)))
        } else {
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(colors)))
        }
        Box(Modifier.align(Alignment.TopEnd).offset(x = 95.dp, y = 130.dp).size(260.dp)
            .background(Color(0x6679B8FF), CircleShape).blur(100.dp))
        Box(Modifier.align(Alignment.BottomStart).offset(x = (-90).dp, y = (-50).dp).size(290.dp)
            .background(Color(0x557E68E8), CircleShape).blur(105.dp))

        Column(Modifier.fillMaxSize().padding(start = 22.dp, end = 22.dp, top = 24.dp, bottom = 12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("LAPER", color = Color.White.copy(alpha = .62f), fontSize = 10.sp,
                        fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                    Text("Make it yours.", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                }
                GlassRoundButton("Quick controls", Icons.Default.Tune) { showControlCenter = true }
                Spacer(Modifier.width(9.dp))
                GlassRoundButton("Personalise", Icons.Default.Settings) { showSettings = true }
            }

            Spacer(Modifier.height(24.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text(SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(now).uppercase(),
                        color = Color.White.copy(alpha = .72f), fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold, letterSpacing = 1.3.sp)
                    Text(SimpleDateFormat("h:mm", Locale.getDefault()).format(now),
                        color = Color.White, fontSize = 78.sp, lineHeight = 82.sp,
                        fontWeight = FontWeight.Light, letterSpacing = (-5).sp)
                }
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(bottom = 12.dp)) {
                    Text(SimpleDateFormat("EEE", Locale.getDefault()).format(now).uppercase(),
                        color = Color.White.copy(alpha = .65f), fontSize = 10.sp, letterSpacing = 1.5.sp)
                    Text(SimpleDateFormat("dd", Locale.getDefault()).format(now),
                        color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.Light)
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                Surface(Modifier.weight(1.15f).height(91.dp).clickable { showPhoneCare = true },
                    shape = RoundedCornerShape(24.dp), color = Color.White.copy(alpha = .13f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = .23f))) {
                    Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
                        Text("DEVICE", color = Color.White.copy(alpha = .66f), fontSize = 9.sp,
                            fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                        Text("Phone Care  ↗", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Surface(Modifier.weight(.85f).height(91.dp).clickable { showSettings = true },
                    shape = RoundedCornerShape(24.dp), color = Color(0x22FFFFFF),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = .20f))) {
                    Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
                        Text("YOUR LOOK", color = Color.White.copy(alpha = .66f), fontSize = 9.sp,
                            fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
                        Text("Change style  ↗", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Spacer(Modifier.height(23.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (search.isBlank()) "Your apps" else "Search results",
                        color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                    Text(if (search.isBlank()) "Everything, in its place" else matchingApps.size.toString() + " found",
                        color = Color.White.copy(alpha = .58f), fontSize = 11.sp)
                }
                GlassRoundButton("Search apps", Icons.Default.Search) { showAllApps = true }
                Spacer(Modifier.width(8.dp))
                Surface(onClick = { showAllApps = !showAllApps; search = "" },
                    shape = RoundedCornerShape(18.dp), color = Color.White.copy(alpha = .13f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = .20f))) {
                    Text(if (showAllApps) "DONE" else "ALL", color = Color.White, fontSize = 10.sp,
                        fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp))
                }
            }

            if (showAllApps || search.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Surface(shape = RoundedCornerShape(18.dp), color = Color.White.copy(alpha = .13f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = .18f))) {
                    TextField(value = search, onValueChange = { search = it },
                        placeholder = { Text("Find an app", color = Color.White.copy(alpha = .55f)) },
                        singleLine = true, modifier = Modifier.fillMaxWidth(),
                        colors = TextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                            focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                            cursorColor = Color.White))
                }
            }

            Spacer(Modifier.height(15.dp))
            LazyVerticalGrid(columns = GridCells.Fixed(4), modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(top = 4.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(shownApps, key = { it.packageName }) { app ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.combinedClickable(onClick = { onLaunch(app.packageName) },
                            onLongClick = { selectedApp = app }).padding(vertical = 2.dp)) {
                        AppIcon(app, 55)
                        Spacer(Modifier.height(7.dp))
                        Text(app.label, color = Color.White, fontSize = 11.sp, maxLines = 1, textAlign = TextAlign.Center)
                    }
                }
            }

            Surface(Modifier.fillMaxWidth().padding(bottom = 2.dp), shape = RoundedCornerShape(30.dp),
                color = Color(0x66EAF1FF),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = .43f)),
                shadowElevation = 22.dp) {
                Row(Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    dockApps.forEach { app ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f).clickable { onLaunch(app.packageName) }) {
                            AppIcon(app, 51)
                        }
                    }
                }
            }
        }
    }

    if (showControlCenter) {
        AlertDialog(onDismissRequest = { showControlCenter = false }, containerColor = Color(0xEE18213B),
            title = { Text("Quick Controls", color = Color.White, fontSize = 21.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickControlTile("Internet", "Wi-Fi & data", Modifier.weight(1f)) {
                            openLaperPanel(context, "android.settings.panel.action.INTERNET_CONNECTIVITY", android.provider.Settings.ACTION_WIFI_SETTINGS)
                        }
                        QuickControlTile("Bluetooth", "Devices", Modifier.weight(1f)) {
                            openLaperPanel(context, "android.settings.panel.action.BLUETOOTH", android.provider.Settings.ACTION_BLUETOOTH_SETTINGS)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickControlTile("Brightness", "Display", Modifier.weight(1f)) {
                            openLaperPanel(context, "android.settings.panel.action.BRIGHTNESS", android.provider.Settings.ACTION_DISPLAY_SETTINGS)
                        }
                        QuickControlTile("Sound", "Volume", Modifier.weight(1f)) {
                            openLaperPanel(context, "android.settings.panel.action.VOLUME", android.provider.Settings.ACTION_SOUND_SETTINGS)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickControlTile("Battery", "Power", Modifier.weight(1f)) {
                            openLaperPanel(context, "android.settings.panel.action.BATTERY", android.provider.Settings.ACTION_BATTERY_SAVER_SETTINGS)
                        }
                        QuickControlTile("Storage", "Space", Modifier.weight(1f)) {
                            try { context.startActivity(Intent(android.provider.Settings.ACTION_INTERNAL_STORAGE_SETTINGS)) }
                            catch (_: Exception) { context.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS)) }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showControlCenter = false }) { Text("Close", color = Color.White) } })
    }

    if (showSettings) {
        AlertDialog(onDismissRequest = { showSettings = false }, containerColor = Color(0xEE18213B),
            title = { Text("Make Laper yours", color = Color.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    Text("Choose a colour world", color = Color.White.copy(alpha = .83f))
                    launcherWallpapers.forEachIndexed { index, palette ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = if (index == wallpaperIndex) .20f else .07f))
                            .clickable { onWallpaperChange(index) }.padding(9.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                            Box(Modifier.size(56.dp, 34.dp).clip(RoundedCornerShape(10.dp)).background(Brush.horizontalGradient(palette)))
                            Text(listOf("Midnight", "Coastal", "Orchid", "Slate", "Amber")[index],
                                color = Color.White, modifier = Modifier.weight(1f))
                            if (index == wallpaperIndex) Text("✓", color = Color.White)
                        }
                    }
                    OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Wallpaper, null); Spacer(Modifier.width(8.dp)); Text("Choose your wallpaper")
                    }
                    if (customWallpaperUri != null) TextButton(onClick = { onCustomWallpaperChange(null) }) {
                        Text("Remove custom wallpaper", color = Color.White)
                    }
                    OutlinedButton(onClick = { showPhoneCare = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Phone Care · Storage & RAM")
                    }
                    Button(onClick = onSettings, modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC6DFFF), contentColor = Color(0xFF15243B))) {
                        Text("Set Laper as default Home app", fontWeight = FontWeight.SemiBold)
                    }
                    Text("Android will ask you to confirm Laper as your Home app.",
                        color = Color.White.copy(alpha = .65f), fontSize = 11.sp)
                }
            },
            confirmButton = { TextButton(onClick = { showSettings = false }) { Text("Done", color = Color.White) } })
    }

    if (showPhoneCare) {
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memory = ActivityManager.MemoryInfo().also { manager.getMemoryInfo(it) }
        val storage = StatFs(Environment.getDataDirectory().path)
        val totalGb = storage.totalBytes / (1024.0 * 1024.0 * 1024.0)
        val freeGb = storage.availableBytes / (1024.0 * 1024.0 * 1024.0)
        AlertDialog(onDismissRequest = { showPhoneCare = false }, containerColor = Color(0xEE18213B),
            title = { Text("Phone Care", color = Color.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("RAM available: " + (memory.availMem / (1024L * 1024L)) + " MB / " +
                        (memory.totalMem / (1024L * 1024L)) + " MB", color = Color.White)
                    Text("Storage free: " + String.format(Locale.getDefault(), "%.1f", freeGb) + " GB / " +
                        String.format(Locale.getDefault(), "%.1f", totalGb) + " GB", color = Color.White)
                    Text("Android manages app caches and background tasks. Laper won't force-stop apps or delete your files.",
                        color = Color.White.copy(alpha = .72f), fontSize = 12.sp)
                    Button(onClick = {
                        try { context.startActivity(Intent(android.provider.Settings.ACTION_INTERNAL_STORAGE_SETTINGS)) }
                        catch (_: Exception) { context.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS)) }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Open storage settings") }
                    OutlinedButton(onClick = {
                        try { context.startActivity(Intent(android.provider.Settings.ACTION_BATTERY_SAVER_SETTINGS)) }
                        catch (_: Exception) { context.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS)) }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Open battery settings") }
                }
            },
            confirmButton = { TextButton(onClick = { showPhoneCare = false }) { Text("Done", color = Color.White) } })
    }

    selectedApp?.let { app ->
        AlertDialog(onDismissRequest = { selectedApp = null }, containerColor = Color(0xEE18213B),
            title = { Text(app.label, color = Color.White) },
            text = { Text(if (app.packageName in favorites) "Remove from dock favourites?" else "Add to dock favourites?",
                color = Color.White.copy(alpha = .85f)) },
            confirmButton = {
                TextButton(onClick = {
                    val next = favorites.toMutableSet()
                    if (app.packageName in next) next.remove(app.packageName) else if (next.size < 5) next.add(app.packageName)
                    onFavoritesChange(next); selectedApp = null
                }) { Text(if (app.packageName in favorites) "Remove" else "Add to favourites", color = Color.White) }
            },
            dismissButton = { TextButton(onClick = { selectedApp = null }) { Text("Cancel", color = Color.White) } })
    }
}

@Composable
private fun GlassRoundButton(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = CircleShape, color = Color.White.copy(alpha = .14f),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = .27f)), shadowElevation = 8.dp) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.padding(12.dp).size(19.dp))
    }
}

@Composable
private fun QuickControlTile(title: String, subtitle: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(modifier = modifier.height(88.dp).clickable(onClick = onClick), shape = RoundedCornerShape(20.dp),
        color = Color.White.copy(alpha = .105f),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = .18f))) {
        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.SpaceBetween) {
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = Color.White.copy(alpha = .62f), fontSize = 10.sp, maxLines = 1)
        }
    }
}

private fun openLaperPanel(context: Context, panelAction: String, fallbackAction: String) {
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) context.startActivity(Intent(panelAction))
        else context.startActivity(Intent(fallbackAction))
    } catch (_: Exception) {
        try { context.startActivity(Intent(fallbackAction)) }
        catch (_: Exception) { context.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS)) }
    }
}

@Composable
private fun AppIcon(app: LaunchApp, size: Int) {
    Surface(
        modifier = Modifier.size(size.dp),
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.16f),
        border = androidx.compose.foundation.BorderStroke(0.8.dp, Color.White.copy(alpha = 0.30f)),
        shadowElevation = 5.dp
    ) {
        AndroidView(
            factory = { context ->
                android.widget.ImageView(context).apply {
                    setImageDrawable(app.icon.constantState?.newDrawable()?.mutate() ?: app.icon)
                    scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
                }
            },
            modifier = Modifier.fillMaxSize().padding(5.dp)
        )
    }
}
@Composable
private fun GlassPanel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = Color.White.copy(alpha = 0.11f),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
        shadowElevation = 8.dp
    ) { content() }
}

@Composable
private fun DockAction(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clip(RoundedCornerShape(18.dp)).clickable(onClick = onClick)
            .background(if (selected) Color.White.copy(alpha = 0.17f) else Color.Transparent)
            .padding(horizontal = 15.dp, vertical = 6.dp)
    ) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(21.dp))
        Spacer(Modifier.height(3.dp))
        Text(label, color = Color.White.copy(alpha = if (selected) 1f else 0.72f), fontSize = 9.sp)
    }
}



@Composable
private fun QuickControlTile(title: String, subtitle: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier.height(88.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = Color.White.copy(alpha = 0.105f),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
    ) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = Color.White.copy(alpha = 0.62f), fontSize = 10.sp, maxLines = 1)
        }
    }
}

private fun openLaperPanel(context: Context, panelAction: String, fallbackAction: String) {
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            context.startActivity(Intent(panelAction))
        } else {
            context.startActivity(Intent(fallbackAction))
        }
    } catch (_: Exception) {
        try { context.startActivity(Intent(fallbackAction)) }
        catch (_: Exception) { context.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS)) }
    }
}
