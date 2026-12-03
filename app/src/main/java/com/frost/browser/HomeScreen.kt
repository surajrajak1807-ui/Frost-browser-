package com.frost.browser

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val WALLPAPER_PRESETS = listOf(
    listOf(Color(0xFF0F2027), Color(0xFF203A43), Color(0xFF2C5364)),
    listOf(Color(0xFF1A1A2E), Color(0xFF3D2C8D), Color(0xFF916BBF)),
    listOf(Color(0xFF1E3C72), Color(0xFF2A5298), Color(0xFF4CA1AF)),
    listOf(Color(0xFF23074D), Color(0xFFCC5333))
)

@Composable
fun HomeScreen(
    preferences: BrowserPreferences,
    onNavigate: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val shortcuts by preferences.shortcutsFlow.collectAsState(initial = emptyList())
    val wallpaperIndex by preferences.wallpaperPresetFlow.collectAsState(initial = 0)
    val customWallpaperUri by preferences.customWallpaperUriFlow.collectAsState(initial = null)
    var showAddDialog by remember { mutableStateOf(false) }

    val wallpaperPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            scope.launch { preferences.setCustomWallpaperUri(uri.toString()) }
        }
    }

    val currentTime = remember { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()) }
    val currentDate = remember { SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(Date()) }

    val glassFill = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.22f),
            Color.White.copy(alpha = 0.10f)
        )
    )
    val glassRim = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.34f),
            Color.White.copy(alpha = 0.08f)
        )
    )

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .blur(18.dp)
        ) {
            if (!customWallpaperUri.isNullOrBlank()) {
                AsyncImage(
                    model = Uri.parse(customWallpaperUri),
                    contentDescription = "Custom Wallpaper",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.28f))
                )
            } else {
                val safeIndex = wallpaperIndex.coerceIn(0, WALLPAPER_PRESETS.lastIndex)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(WALLPAPER_PRESETS[safeIndex]))
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(currentTime, fontSize = 44.sp, fontWeight = FontWeight.Light, color = Color.White)
                    Text(currentDate, fontSize = 15.sp, color = Color.White.copy(alpha = 0.84f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = { wallpaperPicker.launch(arrayOf("image/*")) },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(glassFill)
                            .border(1.dp, glassRim, CircleShape)
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = "Pick Gallery Wallpaper", tint = Color.White)
                    }

                    IconButton(
                        onClick = {
                            val next = (wallpaperIndex + 1) % WALLPAPER_PRESETS.size
                            scope.launch { preferences.setWallpaperPreset(next) }
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(glassFill)
                            .border(1.dp, glassRim, CircleShape)
                    ) {
                        Icon(Icons.Rounded.Palette, contentDescription = "Switch Gradient Theme", tint = Color.White)
                    }
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 96.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(shortcuts, key = { "${it.title}_${it.url}" }) { item ->
                    val cardShape = RoundedCornerShape(22.dp)
                    Box(
                        modifier = Modifier
                            .height(92.dp)
                            .clip(cardShape)
                            .background(glassFill)
                            .border(1.dp, glassRim, cardShape)
                            .clickable { onNavigate(item.url) }
                            .padding(14.dp)
                    ) {
                        Column(
                            modifier = Modifier.align(Alignment.BottomStart),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                item.title,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                item.url.removePrefix("https://"),
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Remove Shortcut",
                            tint = Color.White.copy(alpha = 0.65f),
                            modifier = Modifier
                                .size(18.dp)
                                .align(Alignment.TopEnd)
                                .clickable { scope.launch { preferences.removeShortcut(item) } }
                        )
                    }
                }

                item {
                    val cardShape = RoundedCornerShape(22.dp)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .height(92.dp)
                            .clip(cardShape)
                            .background(Color.White.copy(alpha = 0.10f))
                            .border(1.dp, glassRim, cardShape)
                            .clickable { showAddDialog = true }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White)
                            Text("Add Site", color = Color.White, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("https://") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Speed Dial") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
                    OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("URL") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank() && url.isNotBlank()) {
                        val normalized = if (url.startsWith("http")) url.trim() else "https://${url.trim()}"
                        scope.launch { preferences.addShortcut(SpeedDialItem(name.trim(), normalized)) }
                        showAddDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
        )
    }
}
