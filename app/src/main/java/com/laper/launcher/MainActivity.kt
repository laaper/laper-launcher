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
    var showControlCenter by remember { mutableStateOf(false) }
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
    val shownApps = if (showAllApps || search.isNotBlank()) matchingApps else matchingApps.take(16)
    val favoriteApps = apps.filter { it.packageName in favorites }.take(5)
    val suggestedDockApps = listOf("phone", "messages", "camera", "chrome").mapNotNull { key -> apps.firstOrNull { it.label.contains(key, ignoreCase = true) } }
    val dockApps = (favoriteApps + suggestedDockApps).distinctBy { it.packageName }.take(4).ifEmpty { apps.take(4) }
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
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.48f)))
        } else {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(colors)))
        }

        // Soft, wide light fields create depth without turning every surface into a white card.
        Box(
            Modifier.align(Alignment.TopEnd).offset(x = 90.dp, y = 110.dp)
                .size(250.dp).background(Color(0x5579B8FF), CircleShape).blur(90.dp)
        )
        Box(
            Modifier.align(Alignment.BottomStart).offset(x = (-100).dp, y = (-80).dp)
                .size(270.dp).background(Color(0x557F69E8), CircleShape).blur(100.dp)
        )

        Column(
            modifier = Modifier.fillMaxSize().padding(start = 22.dp, end = 22.dp, top = 30.dp, bottom = 14.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("LAPER", color = Color.White.copy(alpha = 0.72f), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.6.sp)
                    Text("Good to see you", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Surface(
                        onClick = { showControlCenter = true },
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.15f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = "Quick controls", tint = Color.White, modifier = Modifier.padding(12.dp).size(19.dp))
                    }
                    Surface(
                        onClick = { showSettings = true },
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.12f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Color.White, modifier = Modifier.padding(12.dp).size(19.dp))
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            Text(date.uppercase(), color = Color.White.copy(alpha = 0.82f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.1.sp)
            Text(
                time,
                color = Color.White,
                fontSize = 76.sp,
                lineHeight = 80.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = (-4.5).sp
            )

            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth().height(112.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassPanel(Modifier.weight(0.9f).fillMaxHeight()) {
                    Column(Modifier.fillMaxSize().padding(horizontal = 15.dp, vertical = 12.dp), verticalArrangement = Arrangement.SpaceBetween) {
                        Text(SimpleDateFormat("EEE", Locale.getDefault()).format(now).uppercase(), color = Color.White.copy(alpha = 0.72f), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                        Text(SimpleDateFormat("d", Locale.getDefault()).format(now), color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Light, lineHeight = 36.sp)
                        Text(SimpleDateFormat("MMMM", Locale.getDefault()).format(now), color = Color.White.copy(alpha = 0.78f), fontSize = 11.sp)
                    }
                }
                GlassPanel(Modifier.weight(1.35f).fillMaxHeight()) {
                    Column(
                        Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp)).clickable { showPhoneCare = true }.padding(horizontal = 15.dp, vertical = 13.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("LAPER CARE", color = Color.White.copy(alpha = 0.72f), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
                        Text("Your phone, at a glance", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("Storage  ·  Memory  ·  Battery  ›", color = Color.White.copy(alpha = 0.72f), fontSize = 10.sp)
                    }
                }
            }

            Spacer(Modifier.height(15.dp))

            // Search is a single floating capsule, not a boxed text field.
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = Color.White.copy(alpha = 0.13f),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                shadowElevation = 12.dp
            ) {
                Row(
                    Modifier.height(54.dp).padding(horizontal = 17.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Search, contentDescription = null, tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    TextField(
                        value = search,
                        onValueChange = { search = it; showAllApps = true },
                        placeholder = { Text("Search apps", color = Color.White.copy(alpha = 0.60f), fontSize = 14.sp) },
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
                Spacer(Modifier.height(21.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Favourites", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text("HOLD TO EDIT", color = Color.White.copy(alpha = 0.52f), fontSize = 9.sp, letterSpacing = 1.2.sp)
                }
                Spacer(Modifier.height(12.dp))
                if (favoriteApps.isEmpty()) {
                    GlassPanel(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 13.dp)) {
                            Text("Make this space yours", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text("Long-press any app below to add it here.", color = Color.White.copy(alpha = 0.66f), fontSize = 11.sp)
                        }
                    }
                } else {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(19.dp)
                    ) {
                        favoriteApps.forEach { app ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.width(54.dp).clickable { onLaunch(app.packageName) }
                            ) {
                                AppIcon(app, 48)
                                Spacer(Modifier.height(6.dp))
                                Text(app.label, color = Color.White, fontSize = 10.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(22.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (search.isNotBlank()) "Results" else if (showAllApps) "App library" else "Your apps",
                        color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold
                    )
                    Text("${matchingApps.size} installed apps", color = Color.White.copy(alpha = 0.58f), fontSize = 11.sp)
                }
                Surface(
                    onClick = { showAllApps = !showAllApps; search = "" },
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White.copy(alpha = 0.12f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.20f))
                ) {
                    Text(
                        if (showAllApps) "HOME" else "VIEW ALL",
                        color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp, modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(top = 4.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(19.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(shownApps, key = { it.packageName }) { app ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.combinedClickable(
                            onClick = { onLaunch(app.packageName) },
                            onLongClick = { selectedApp = app }
                        ).padding(vertical = 2.dp)
                    ) {
                        AppIcon(app, 57)
                        Spacer(Modifier.height(7.dp))
                        Text(app.label, color = Color.White.copy(alpha = 0.94f), fontSize = 11.sp, maxLines = 1, textAlign = TextAlign.Center)
                    }
                }
            }

            // A restrained floating dock with real vector icons.
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(31.dp),
                color = Color(0xAAE8F0FF),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.34f)),
                shadowElevation = 24.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 17.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    dockApps.forEach { app ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f).clickable { onLaunch(app.packageName) }
                        ) {
                            AppIcon(app, 52)
                        }
                    }
                }
            }
        }
    }


    if (showControlCenter) {
        AlertDialog(
            onDismissRequest = { showControlCenter = false },
            containerColor = Color(0xEE18213B),
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Quick Controls", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                    Text("Your Android settings, one tap away", color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickControlTile("Internet", "Wi-Fi & mobile data", Modifier.weight(1f)) {
                            openLaperPanel(context, "android.settings.panel.action.INTERNET_CONNECTIVITY", android.provider.Settings.ACTION_WIFI_SETTINGS)
                        }
                        QuickControlTile("Bluetooth", "Connected devices", Modifier.weight(1f)) {
                            openLaperPanel(context, "android.settings.panel.action.BLUETOOTH", android.provider.Settings.ACTION_BLUETOOTH_SETTINGS)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickControlTile("Brightness", "Display level", Modifier.weight(1f)) {
                            openLaperPanel(context, "android.settings.panel.action.BRIGHTNESS", android.provider.Settings.ACTION_DISPLAY_SETTINGS)
                        }
                        QuickControlTile("Sound", "Volume controls", Modifier.weight(1f)) {
                            openLaperPanel(context, "android.settings.panel.action.VOLUME", android.provider.Settings.ACTION_SOUND_SETTINGS)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickControlTile("Battery", "Power settings", Modifier.weight(1f)) {
                            openLaperPanel(context, "android.settings.panel.action.BATTERY", android.provider.Settings.ACTION_BATTERY_SAVER_SETTINGS)
                        }
                        QuickControlTile("Storage", "Free up space", Modifier.weight(1f)) {
                            try { context.startActivity(Intent(android.provider.Settings.ACTION_INTERNAL_STORAGE_SETTINGS)) }
                            catch (_: Exception) { context.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS)) }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showControlCenter = false }) {
                    Text("Close", color = Color.White)
                }
            }
        )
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
                    Button(
                        onClick = onSettings,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFB8D7FF),
                            contentColor = Color(0xFF15243B)
                        )
                    ) {
                        Text("Set Laper as default Home app", fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        "Android will ask you to confirm Laper as your Home app.",
                        color = Color.White.copy(alpha = 0.68f),
                        fontSize = 11.sp
                    )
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
