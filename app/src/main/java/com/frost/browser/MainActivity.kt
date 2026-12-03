package com.frost.browser

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoView

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as BrowserApp
        val tabManager = TabManager(app.geckoRuntime)

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                FrostBrowserRoot(
                    tabManager = tabManager,
                    runtime = app.geckoRuntime,
                    preferences = app.preferences,
                    extensionManager = app.extensionManager
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FrostBrowserRoot(
    tabManager: TabManager,
    runtime: GeckoRuntime,
    preferences: BrowserPreferences,
    extensionManager: ExtensionManager
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val activeTab = tabManager.activeTab

    val bookmarks by preferences.bookmarksFlow.collectAsState(initial = emptyList())
    val isCurrentPageBookmarked = !activeTab.isHome && bookmarks.any { it.url == activeTab.url }

    var urlText by remember(activeTab.id, activeTab.url) { mutableStateOf(activeTab.url) }
    var showTabsSheet by remember { mutableStateOf(false) }
    var showExtensionsSheet by remember { mutableStateOf(false) }
    var backgroundModeEnabled by remember { mutableStateOf(false) }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            backgroundModeEnabled = true
            BackgroundBrowserService.setEnabled(context, true)
            Toast.makeText(context, "Background mode ON", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Notification permission required for background mode", Toast.LENGTH_SHORT).show()
        }
    }

    BackHandler(enabled = !activeTab.isHome) {
        if (activeTab.canGoBack) {
            activeTab.session.goBack()
        } else {
            activeTab.isHome = true
            activeTab.url = ""
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        if (activeTab.isHome) {
            HomeScreen(
                preferences = preferences,
                onNavigate = { url -> tabManager.loadInput(url) }
            )
        } else {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    GeckoView(ctx).apply {
                        setSession(activeTab.session)
                    }
                },
                update = { geckoView ->
                    if (geckoView.session != activeTab.session) {
                        geckoView.releaseSession()
                        geckoView.setSession(activeTab.session)
                    }
                }
            )
        }

        if (activeTab.isLoading) {
            LinearProgressIndicator(
                progress = { activeTab.progress / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(2.dp)
                    .align(Alignment.TopCenter),
                color = Color(0xFF60A5FA),
                trackColor = Color.Transparent
            )
        }

        val pillShape = RoundedCornerShape(30.dp)
        val pillBackground = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF1F293D).copy(alpha = 0.78f),
                Color(0xFF0F1522).copy(alpha = 0.88f)
            )
        )
        val pillBorder = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.34f),
                Color.White.copy(alpha = 0.10f)
            )
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .fillMaxWidth()
                .height(58.dp)
                .shadow(elevation = 16.dp, shape = pillShape, clip = false)
                .clip(pillShape)
                .background(pillBackground)
                .border(1.dp, pillBorder, pillShape)
                .pointerInput(tabManager.tabs.size, tabManager.activeIndex) {
                    var totalDrag = 0f
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (totalDrag < -90f && tabManager.activeIndex < tabManager.tabs.lastIndex) {
                                tabManager.selectTab(tabManager.activeIndex + 1)
                            } else if (totalDrag > 90f && tabManager.activeIndex > 0) {
                                tabManager.selectTab(tabManager.activeIndex - 1)
                            }
                            totalDrag = 0f
                        },
                        onHorizontalDrag = { _, dragAmount -> totalDrag += dragAmount }
                    )
                }
                .padding(horizontal = 10.dp)
        ) {
            IconButton(
                onClick = { activeTab.isHome = true },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(Icons.Rounded.Home, contentDescription = "Home", tint = Color.White)
            }

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (urlText.isEmpty()) {
                    Text("Search or enter website", color = Color.White.copy(alpha = 0.55f), fontSize = 15.sp)
                }
                BasicTextField(
                    value = urlText,
                    onValueChange = { urlText = it },
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                    cursorBrush = SolidColor(Color(0xFF60A5FA)),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = {
                        focusManager.clearFocus()
                        tabManager.loadInput(urlText)
                    }),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (!activeTab.isHome && activeTab.url.isNotBlank()) {
                IconButton(
                    onClick = {
                        scope.launch { preferences.toggleBookmark(activeTab.title, activeTab.url) }
                    },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = if (isCurrentPageBookmarked) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        contentDescription = "Bookmark",
                        tint = if (isCurrentPageBookmarked) Color(0xFFFBBF24) else Color.White.copy(alpha = 0.8f)
                    )
                }
            }

            IconButton(
                onClick = {
                    if (!backgroundModeEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val hasPerm = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!hasPerm) {
                            notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            return@IconButton
                        }
                    }
                    backgroundModeEnabled = !backgroundModeEnabled
                    BackgroundBrowserService.setEnabled(context, backgroundModeEnabled)
                    Toast.makeText(
                        context,
                        if (backgroundModeEnabled) "Background mode ON" else "Background mode OFF",
                        Toast.LENGTH_SHORT
                    ).show()
                },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    Icons.Rounded.Headphones,
                    contentDescription = "Background Mode",
                    tint = if (backgroundModeEnabled) Color(0xFF60A5FA) else Color.White.copy(alpha = 0.7f)
                )
            }

            IconButton(
                onClick = { showExtensionsSheet = true },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(Icons.Rounded.Extension, contentDescription = "Extensions", tint = Color.White)
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color.White.copy(alpha = 0.18f))
                    .clickable { showTabsSheet = true }
            ) {
                Text("${tabManager.tabs.size}", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showTabsSheet) {
        TabsAndBookmarksSheet(
            tabManager = tabManager,
            bookmarks = bookmarks,
            onRemoveBookmark = { item -> scope.launch { preferences.toggleBookmark(item.title, item.url) } },
            onOpenBookmark = { url ->
                tabManager.loadInput(url)
                showTabsSheet = false
            },
            onDismiss = { showTabsSheet = false }
        )
    }

    if (showExtensionsSheet) {
        ExtensionsSheet(
            runtime = runtime,
            extensionManager = extensionManager,
            onDismiss = { showExtensionsSheet = false }
        )
    }

    extensionManager.pendingInstallPrompt?.let { prompt ->
        ExtensionInstallPromptDialog(
            request = prompt,
            onAllow = { allowPrivate -> extensionManager.resolveInstallPrompt(granted = true, allowInPrivate = allowPrivate) },
            onDeny = { extensionManager.resolveInstallPrompt(granted = false) }
        )
    }

    extensionManager.activePopup?.let { popup ->
        ExtensionPopupSheet(
            popup = popup,
            onDismiss = { extensionManager.closePopup() }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabsAndBookmarksSheet(
    tabManager: TabManager,
    bookmarks: List<BookmarkItem>,
    onRemoveBookmark: (BookmarkItem) -> Unit,
    onOpenBookmark: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedSection by remember { mutableIntStateOf(0) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SingleChoiceSegmentedButtonRow {
                    SegmentedButton(
                        selected = selectedSection == 0,
                        onClick = { selectedSection = 0 },
                        shape = SegmentedButtonDefaults.itemShape(0, 2)
                    ) { Text("Tabs (${tabManager.tabs.size})") }
                    SegmentedButton(
                        selected = selectedSection == 1,
                        onClick = { selectedSection = 1 },
                        shape = SegmentedButtonDefaults.itemShape(1, 2)
                    ) { Text("Bookmarks (${bookmarks.size})") }
                }

                if (selectedSection == 0) {
                    FilledTonalButton(onClick = {
                        tabManager.createTab()
                        onDismiss()
                    }) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("New")
                    }
                }
            }

            if (selectedSection == 0) {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(tabManager.tabs) { index, tab ->
                        ListItem(
                            headlineContent = { Text(tab.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            supportingContent = { Text(tab.url.ifEmpty { "Home Screen" }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            trailingContent = {
                                IconButton(onClick = { tabManager.closeTab(index) }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Close Tab")
                                }
                            },
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    tabManager.selectTab(index)
                                    onDismiss()
                                }
                        )
                    }
                }
            } else {
                if (bookmarks.isEmpty()) {
                    Text(
                        "No bookmarks yet. Tap the star in the address bar to save a page.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(bookmarks, key = { it.url }) { item ->
                            ListItem(
                                headlineContent = { Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                supportingContent = { Text(item.url, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                trailingContent = {
                                    IconButton(onClick = { onRemoveBookmark(item) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove Bookmark")
                                    }
                                },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onOpenBookmark(item.url) }
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExtensionsSheet(
    runtime: GeckoRuntime,
    extensionManager: ExtensionManager,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var xpiUrl by remember { mutableStateOf("") }

    fun installXpi(url: String) {
        runtime.webExtensionController.install(url).accept(
            { ext ->
                Toast.makeText(context, "Installed: ${ext?.metaData?.name ?: ext?.id}", Toast.LENGTH_SHORT).show()
                extensionManager.refreshInstalled()
            },
            { err ->
                Toast.makeText(context, "Install canceled or failed: ${err?.message}", Toast.LENGTH_LONG).show()
            }
        )
    }

    LaunchedEffect(Unit) { extensionManager.refreshInstalled() }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Extensions (Firefox Add-ons)", style = MaterialTheme.typography.titleMedium)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(
                    onClick = { installXpi("https://addons.mozilla.org/firefox/downloads/latest/ublock-origin/latest.xpi") },
                    label = { Text("+ uBlock Origin") }
                )
                AssistChip(
                    onClick = { installXpi("https://addons.mozilla.org/firefox/downloads/latest/darkreader/latest.xpi") },
                    label = { Text("+ Dark Reader") }
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = xpiUrl,
                    onValueChange = { xpiUrl = it },
                    label = { Text("Paste .xpi URL") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = {
                    if (xpiUrl.isNotBlank()) {
                        installXpi(xpiUrl.trim())
                        xpiUrl = ""
                    }
                }) { Text("Install") }
            }

            HorizontalDivider()
            Text("Installed (${extensionManager.installedExtensions.size})", style = MaterialTheme.typography.labelLarge)

            extensionManager.installedExtensions.forEach { ext ->
                val hasPopupAction = extensionManager.actionsByExtensionId.containsKey(ext.id)
                ListItem(
                    headlineContent = { Text(ext.metaData.name ?: ext.id) },
                    supportingContent = { Text("v${ext.metaData.version ?: "1.0"}") },
                    trailingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (hasPopupAction) {
                                FilledTonalButton(
                                    onClick = {
                                        onDismiss()
                                        extensionManager.triggerExtensionAction(ext.id)
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Text("Open UI")
                                }
                            }
                            if (!ext.isBuiltIn) {
                                IconButton(onClick = {
                                    runtime.webExtensionController.uninstall(ext).accept {
                                        extensionManager.refreshInstalled()
                                    }
                                }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Uninstall")
                                }
                            }
                        }
                    }
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun ExtensionInstallPromptDialog(
    request: InstallPromptRequest,
    onAllow: (Boolean) -> Unit,
    onDeny: () -> Unit
) {
    var allowPrivate by remember { mutableStateOf(false) }
    val allPerms = (request.permissions + request.origins).distinct()

    AlertDialog(
        onDismissRequest = onDeny,
        title = { Text("Add ${request.extension.metaData.name ?: request.extension.id}?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("This extension requests the following permissions:", style = MaterialTheme.typography.bodyMedium)
                if (allPerms.isEmpty()) {
                    Text("• No special permissions requested", style = MaterialTheme.typography.bodySmall)
                } else {
                    allPerms.take(8).forEach { perm ->
                        Text("• $perm", style = MaterialTheme.typography.bodySmall)
                    }
                    if (allPerms.size > 8) {
                        Text("• +${allPerms.size - 8} more permissions", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { allowPrivate = !allowPrivate }
                ) {
                    Checkbox(checked = allowPrivate, onCheckedChange = { allowPrivate = it })
                    Text("Allow in private browsing", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = { onAllow(allowPrivate) }) { Text("Add") }
        },
        dismissButton = {
            TextButton(onClick = onDeny) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExtensionPopupSheet(
    popup: ActiveExtensionPopup,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(modifier = Modifier.fillMaxWidth().heightIn(min = 420.dp, max = 600.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(popup.title, style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close Popup")
                }
            }
            HorizontalDivider()

            var popupViewRef by remember { mutableStateOf<GeckoView?>(null) }
            DisposableEffect(popup.session) {
                onDispose { popupViewRef?.releaseSession() }
            }

            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    GeckoView(ctx).apply {
                        setSession(popup.session)
                        popupViewRef = this
                    }
                }
            )
        }
    }
}
