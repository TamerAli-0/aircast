package com.aircast.ui.settings

import android.app.Activity
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SettingsEthernet
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.aircast.billing.SubscriptionTier
import com.aircast.data.auth.AuthState
import com.aircast.ui.theme.GlassCard
import com.aircast.ui.theme.ThemeVariant
import com.aircast.ui.theme.displayName
import com.aircast.ui.theme.primaryColor
import kotlinx.coroutines.launch
import kotlin.math.roundToInt


@Composable
fun SettingsScreen() {
    val viewModel: SettingsViewModel = hiltViewModel()
    val currentTheme by viewModel.themeVariant.collectAsStateWithLifecycle()
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val subscriptionTier by viewModel.subscriptionTier.collectAsStateWithLifecycle()
    val signInError by viewModel.signInError.collectAsStateWithLifecycle()

    // Browser
    val searchEngine by viewModel.searchEngine.collectAsStateWithLifecycle()
    val desktopMode by viewModel.desktopMode.collectAsStateWithLifecycle()
    val browserJs by viewModel.browserJavascript.collectAsStateWithLifecycle()

    // Downloads
    val downloadFolder by viewModel.downloadFolderUri.collectAsStateWithLifecycle()
    val defaultSegments by viewModel.defaultSegmentCount.collectAsStateWithLifecycle()
    val maxConcurrent by viewModel.maxConcurrentDownloads.collectAsStateWithLifecycle()
    val wifiOnly by viewModel.wifiOnlyDownloads.collectAsStateWithLifecycle()

    // Player
    val skipInterval by viewModel.defaultSkipInterval.collectAsStateWithLifecycle()
    val autoResume by viewModel.autoResume.collectAsStateWithLifecycle()

    // Casting
    val autoConnect by viewModel.autoConnectLastDevice.collectAsStateWithLifecycle()
    val proxyEnabled by viewModel.proxyEnabled.collectAsStateWithLifecycle()

    // Detection
    val mseDisable by viewModel.mseDisableEnabled.collectAsStateWithLifecycle()
    val adBlockGlobal by viewModel.adBlockGlobal.collectAsStateWithLifecycle()

    // Subtitles
    val subtitleLang by viewModel.subtitleLanguage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var themePickerExpanded by remember { mutableStateOf(false) }
    var searchEngineExpanded by remember { mutableStateOf(false) }
    var subtitleLangExpanded by remember { mutableStateOf(false) }

    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            context.contentResolver.takePersistableUriPermission(
                uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
            viewModel.setDownloadFolderUri(uri.toString())
        }
    }

    LaunchedEffect(signInError) {
        val error = signInError
        if (error != null) {
            snackbarHostState.showSnackbar(error)
            viewModel.clearSignInError()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
            )

            LazyColumn(modifier = Modifier.fillMaxSize()) {

                // ════════════════════════════════════════════════════════
                // APPEARANCE
                // ════════════════════════════════════════════════════════
                item { SectionHeader("Appearance") }

                item {
                    SettingsCard {
                        Column {
                            SettingsRow(
                                icon = Icons.Default.Palette,
                                title = "Theme",
                                subtitle = currentTheme.displayName(),
                                onClick = { themePickerExpanded = !themePickerExpanded }
                            )

                            AnimatedVisibility(
                                visible = themePickerExpanded,
                                enter = expandVertically(expandFrom = Alignment.Top),
                                exit = shrinkVertically(shrinkTowards = Alignment.Top)
                            ) {
                                ThemePicker(
                                    current = currentTheme,
                                    onSelect = { variant ->
                                        viewModel.setThemeVariant(variant)
                                        themePickerExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                // ════════════════════════════════════════════════════════
                // BROWSER
                // ════════════════════════════════════════════════════════
                item { SectionHeader("Browser") }

                item {
                    val engines = listOf("google" to "Google", "duckduckgo" to "DuckDuckGo", "bing" to "Bing", "yahoo" to "Yahoo")
                    SettingsCard {
                        Column {
                            SettingsRow(
                                icon = Icons.Default.Search,
                                title = "Search Engine",
                                subtitle = engines.find { it.first == searchEngine }?.second ?: "Google",
                                onClick = { searchEngineExpanded = !searchEngineExpanded }
                            )
                            AnimatedVisibility(
                                visible = searchEngineExpanded,
                                enter = expandVertically(expandFrom = Alignment.Top),
                                exit = shrinkVertically(shrinkTowards = Alignment.Top)
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                                    engines.forEach { (key, name) ->
                                        ListItem(
                                            headlineContent = { Text(name) },
                                            trailingContent = {
                                                if (key == searchEngine) Icon(Icons.Default.Check, "Selected",
                                                    tint = MaterialTheme.colorScheme.primary)
                                            },
                                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                            modifier = Modifier.clickable {
                                                viewModel.setSearchEngine(key)
                                                searchEngineExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                            SettingsToggle(
                                icon = Icons.Default.DesktopWindows,
                                title = "Desktop Mode",
                                subtitle = "Request desktop site by default",
                                checked = desktopMode,
                                onToggle = { viewModel.setDesktopMode(it) }
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                            SettingsToggle(
                                icon = Icons.Default.Code,
                                title = "JavaScript",
                                subtitle = "Disable to speed up simple pages",
                                checked = browserJs,
                                onToggle = { viewModel.setBrowserJavascript(it) }
                            )
                        }
                    }
                }

                // ════════════════════════════════════════════════════════
                // DOWNLOADS
                // ════════════════════════════════════════════════════════
                item { SectionHeader("Downloads") }

                item {
                    SettingsCard {
                        Column {
                            SettingsRow(
                                icon = Icons.Default.Folder,
                                title = "Download Folder",
                                subtitle = downloadFolder?.let { Uri.parse(it).lastPathSegment ?: "Custom folder" } ?: "Default (Downloads)",
                                onClick = { folderPicker.launch(null) }
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

                            // Segment count slider
                            ListItem(
                                leadingContent = { Icon(Icons.Default.SettingsEthernet, null, tint = MaterialTheme.colorScheme.primary) },
                                headlineContent = { Text("Default Segments") },
                                supportingContent = {
                                    Column {
                                        Text("$defaultSegments segments per download")
                                        Slider(
                                            value = defaultSegments.toFloat(),
                                            onValueChange = { viewModel.setDefaultSegmentCount(it.roundToInt()) },
                                            valueRange = 1f..32f,
                                            steps = 30
                                        )
                                    }
                                },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

                            // Max concurrent
                            ListItem(
                                leadingContent = { Icon(Icons.Default.Download, null, tint = MaterialTheme.colorScheme.primary) },
                                headlineContent = { Text("Max Concurrent Downloads") },
                                supportingContent = {
                                    Column {
                                        Text("$maxConcurrent simultaneous")
                                        Slider(
                                            value = maxConcurrent.toFloat(),
                                            onValueChange = { viewModel.setMaxConcurrentDownloads(it.roundToInt()) },
                                            valueRange = 1f..5f,
                                            steps = 3
                                        )
                                    }
                                },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

                            SettingsToggle(
                                icon = Icons.Default.Wifi,
                                title = "WiFi Only",
                                subtitle = "Pause downloads on mobile data",
                                checked = wifiOnly,
                                onToggle = { viewModel.setWifiOnlyDownloads(it) }
                            )
                        }
                    }
                }

                // ════════════════════════════════════════════════════════
                // PLAYER
                // ════════════════════════════════════════════════════════
                item { SectionHeader("Player") }

                item {
                    SettingsCard {
                        Column {
                            ListItem(
                                leadingContent = { Icon(Icons.Default.Forward10, null, tint = MaterialTheme.colorScheme.primary) },
                                headlineContent = { Text("Skip Interval") },
                                supportingContent = {
                                    Column {
                                        Text("${skipInterval}s forward/backward")
                                        Slider(
                                            value = skipInterval.toFloat(),
                                            onValueChange = { viewModel.setDefaultSkipInterval(it.roundToInt()) },
                                            valueRange = 5f..30f,
                                            steps = 4
                                        )
                                    }
                                },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

                            SettingsToggle(
                                icon = Icons.Default.PlayArrow,
                                title = "Auto-Resume",
                                subtitle = "Continue from where you left off",
                                checked = autoResume,
                                onToggle = { viewModel.setAutoResume(it) }
                            )
                        }
                    }
                }

                // ════════════════════════════════════════════════════════
                // CASTING
                // ════════════════════════════════════════════════════════
                item { SectionHeader("Casting") }

                item {
                    SettingsCard {
                        Column {
                            SettingsToggle(
                                icon = Icons.Default.Cast,
                                title = "Auto-Connect",
                                subtitle = "Reconnect to last used device on launch",
                                checked = autoConnect,
                                onToggle = { viewModel.setAutoConnectLastDevice(it) }
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                            SettingsToggle(
                                icon = Icons.Default.Sync,
                                title = "Media Proxy",
                                subtitle = "Route media through phone for cookie/header support",
                                checked = proxyEnabled,
                                onToggle = { viewModel.setProxyEnabled(it) }
                            )
                        }
                    }
                }

                // ════════════════════════════════════════════════════════
                // VIDEO DETECTION
                // ════════════════════════════════════════════════════════
                item { SectionHeader("Video Detection") }

                item {
                    SettingsCard {
                        Column {
                            SettingsToggle(
                                icon = Icons.Default.Language,
                                title = "MSE Disable",
                                subtitle = "Force sites to use direct video URLs (catches more videos)",
                                checked = mseDisable,
                                onToggle = { viewModel.setMseDisable(it) }
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                            SettingsToggle(
                                icon = Icons.Default.Security,
                                title = "Ad Blocker",
                                subtitle = "Block ads, popups, and redirects globally",
                                checked = adBlockGlobal,
                                onToggle = { viewModel.setAdBlockGlobal(it) }
                            )
                        }
                    }
                }

                // ════════════════════════════════════════════════════════
                // SUBTITLES
                // ════════════════════════════════════════════════════════
                item { SectionHeader("Subtitles") }

                item {
                    val languages = listOf(
                        "en" to "English", "ar" to "Arabic", "tr" to "Turkish",
                        "fr" to "French", "de" to "German", "es" to "Spanish",
                        "pt" to "Portuguese", "it" to "Italian", "nl" to "Dutch",
                        "ru" to "Russian", "ja" to "Japanese", "ko" to "Korean", "zh" to "Chinese"
                    )
                    SettingsCard {
                        Column {
                            SettingsRow(
                                icon = Icons.Default.Subtitles,
                                title = "Auto-Subtitle Language",
                                subtitle = languages.find { it.first == subtitleLang }?.second ?: subtitleLang,
                                onClick = { subtitleLangExpanded = !subtitleLangExpanded }
                            )
                            AnimatedVisibility(
                                visible = subtitleLangExpanded,
                                enter = expandVertically(expandFrom = Alignment.Top),
                                exit = shrinkVertically(shrinkTowards = Alignment.Top)
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                                    languages.forEach { (code, name) ->
                                        ListItem(
                                            headlineContent = { Text(name) },
                                            trailingContent = {
                                                if (code == subtitleLang) Icon(Icons.Default.Check, "Selected",
                                                    tint = MaterialTheme.colorScheme.primary)
                                            },
                                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                            modifier = Modifier.clickable {
                                                viewModel.setSubtitleLanguage(code)
                                                subtitleLangExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // ════════════════════════════════════════════════════════
                // ACCOUNT
                // ════════════════════════════════════════════════════════
                item { SectionHeader("Account") }

                item {
                    SettingsCard {
                        when (val state = authState) {
                            is AuthState.SignedOut -> {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(Icons.Default.Person, null, Modifier.size(48.dp),
                                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                                    Spacer(Modifier.height(8.dp))
                                    Text("Not signed in", style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                                    Spacer(Modifier.height(12.dp))
                                    FilledTonalButton(
                                        onClick = { viewModel.signIn(context) },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Default.Person, null, Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Sign in with Google")
                                    }
                                }
                            }
                            is AuthState.SignedIn -> {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    ListItem(
                                        headlineContent = { Text(state.displayName) },
                                        supportingContent = { Text(state.email) },
                                        leadingContent = {
                                            if (state.photoUrl != null) {
                                                AsyncImage(
                                                    model = state.photoUrl, contentDescription = "Profile",
                                                    modifier = Modifier.size(40.dp).clip(CircleShape),
                                                    contentScale = ContentScale.Crop
                                                )
                                            } else {
                                                Box(
                                                    modifier = Modifier.size(40.dp).clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.primary),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(state.displayName.first().uppercase(),
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = MaterialTheme.colorScheme.onPrimary)
                                                }
                                            }
                                        },
                                        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                                    )
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                                    TextButton(
                                        onClick = { viewModel.signOut() },
                                        modifier = Modifier.align(Alignment.End).padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) { Text("Sign Out", color = MaterialTheme.colorScheme.error) }
                                }
                            }
                        }
                    }
                }

                // ════════════════════════════════════════════════════════
                // SUBSCRIPTION
                // ════════════════════════════════════════════════════════
                item { SectionHeader("Subscription") }

                item {
                    when (subscriptionTier) {
                        SubscriptionTier.FREE -> {
                            SettingsCard(
                                borderColor = Color(0xFFFFC107).copy(alpha = 0.4f)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Stars, null, tint = Color(0xFFFFC107), modifier = Modifier.size(24.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Column {
                                            Text("Free Plan", style = MaterialTheme.typography.titleSmall)
                                            Text("Ads shown. Upgrade for ad-free.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                                        }
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    Button(
                                        onClick = {
                                            val activity = context as? Activity
                                                ?: (context as? android.content.ContextWrapper)?.baseContext as? Activity
                                            if (activity != null) viewModel.purchasePremium(activity)
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Default.WorkspacePremium, null, Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Upgrade to Premium")
                                    }
                                }
                            }
                        }
                        SubscriptionTier.PREMIUM -> {
                            SettingsCard(
                                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                            ) {
                                ListItem(
                                    headlineContent = { Text("Premium Active") },
                                    supportingContent = { Text("Ad-free experience unlocked") },
                                    leadingContent = {
                                        Icon(Icons.Default.WorkspacePremium, null,
                                            tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                                    },
                                    trailingContent = {
                                        Icon(Icons.Default.Check, "Active", tint = MaterialTheme.colorScheme.primary)
                                    },
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                                )
                            }
                        }
                    }
                }

                // ════════════════════════════════════════════════════════
                // STORAGE
                // ════════════════════════════════════════════════════════
                item { SectionHeader("Storage") }

                item {
                    SettingsCard {
                        SettingsRow(
                            icon = Icons.Default.Delete,
                            title = "Clear Cache",
                            subtitle = "Free up space used by browser cache",
                            onClick = {
                                context.cacheDir.deleteRecursively()
                                scope.launch { snackbarHostState.showSnackbar("Cache cleared") }
                            }
                        )
                    }
                }

                // ════════════════════════════════════════════════════════
                // ABOUT
                // ════════════════════════════════════════════════════════
                item { SectionHeader("About") }

                item {
                    SettingsCard {
                        ListItem(
                            headlineContent = { Text("AirCast") },
                            supportingContent = { Text("v2.0.0") },
                            leadingContent = {
                                Icon(Icons.Default.Info, null, tint = MaterialTheme.colorScheme.primary)
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                        )
                    }
                }

                // Bottom padding for nav bar
                item { Spacer(Modifier.height(80.dp)) }
            }
        }

        SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
    }
}

// ── Reusable composables ─────────────────────────────────────────────

@Composable
private fun SectionHeader(title: String) {
    Spacer(Modifier.height(8.dp))
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
    )
}

@Composable
private fun SettingsCard(
    borderColor: Color? = null,
    content: @Composable () -> Unit
) {
    val modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 4.dp)
    GlassCard(
        modifier = if (borderColor != null)
            modifier.border(1.dp, borderColor, RoundedCornerShape(16.dp))
        else modifier
    ) { content() }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        leadingContent = { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) },
        trailingContent = {
            Icon(Icons.Default.ChevronRight, null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick)
    )
}

@Composable
private fun SettingsToggle(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        leadingContent = { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) },
        trailingContent = { Switch(checked = checked, onCheckedChange = onToggle) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
    )
}
