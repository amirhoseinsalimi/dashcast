package dev.carmirror.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.carmirror.app.BuildConfig
import dev.carmirror.app.R
import dev.carmirror.app.car.VirtualWebViewRenderer
import dev.carmirror.app.data.AspectMode
import dev.carmirror.app.data.Bookmark
import dev.carmirror.app.data.CarCategorySlot
import dev.carmirror.app.data.CarConnectionState
import dev.carmirror.app.data.CarMode
import dev.carmirror.app.data.MirrorState
import dev.carmirror.app.data.ThemeMode
import java.net.URI

enum class AppLanguage(val tag: String) {
    ENGLISH("en"),
    PERSIAN("fa")
}

private enum class AppTab {
    DRIVE,
    SETTINGS
}

@Composable
fun MainScreen(
    connectionState: CarConnectionState,
    activeMode: CarMode,
    mirrorState: MirrorState,
    aspectMode: AspectMode,
    keepAwakeDimEnabled: Boolean,
    hasOverlayPermission: Boolean,
    isAccessibilityEnabled: Boolean,
    currentUrl: String,
    bookmarks: List<Bookmark>,
    themeMode: ThemeMode,
    categorySlot: CarCategorySlot,
    currentLanguage: AppLanguage,
    onModeSelected: (CarMode) -> Unit,
    onStartMirroring: () -> Unit,
    onStopMirroring: () -> Unit,
    onAspectModeSelected: (AspectMode) -> Unit,
    onKeepAwakeDimChanged: (Boolean) -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenUrlOnCar: (String) -> Unit,
    onAddBookmark: (Bookmark) -> Unit,
    onRemoveBookmark: (String) -> Unit,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onCategorySlotSelected: (CarCategorySlot) -> Unit,
    onLanguageSelected: (AppLanguage) -> Unit
) {
    var selectedTab by rememberSaveable { mutableStateOf(AppTab.DRIVE) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 0.dp
            ) {
                NavigationBarItem(
                    selected = selectedTab == AppTab.DRIVE,
                    onClick = { selectedTab = AppTab.DRIVE },
                    icon = {
                        Icon(
                            imageVector = if (selectedTab == AppTab.DRIVE) {
                                Icons.Rounded.DirectionsCar
                            } else {
                                Icons.Outlined.DirectionsCar
                            },
                            contentDescription = null
                        )
                    },
                    label = { Text(stringResource(R.string.nav_home)) }
                )
                NavigationBarItem(
                    selected = selectedTab == AppTab.SETTINGS,
                    onClick = { selectedTab = AppTab.SETTINGS },
                    icon = {
                        Icon(
                            imageVector = if (selectedTab == AppTab.SETTINGS) {
                                Icons.Rounded.Settings
                            } else {
                                Icons.Outlined.Settings
                            },
                            contentDescription = null
                        )
                    },
                    label = { Text(stringResource(R.string.nav_settings)) }
                )
            }
        }
    ) { innerPadding ->
        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "tab_content",
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) { tab ->
            when (tab) {
                AppTab.DRIVE -> DriveDashboard(
                    connectionState = connectionState,
                    activeMode = activeMode,
                    mirrorState = mirrorState,
                    aspectMode = aspectMode,
                    keepAwakeDimEnabled = keepAwakeDimEnabled,
                    hasOverlayPermission = hasOverlayPermission,
                    isAccessibilityEnabled = isAccessibilityEnabled,
                    currentUrl = currentUrl,
                    bookmarks = bookmarks,
                    onModeSelected = onModeSelected,
                    onStartMirroring = onStartMirroring,
                    onStopMirroring = onStopMirroring,
                    onAspectModeSelected = onAspectModeSelected,
                    onKeepAwakeDimChanged = onKeepAwakeDimChanged,
                    onRequestOverlayPermission = onRequestOverlayPermission,
                    onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                    onOpenUrlOnCar = onOpenUrlOnCar,
                    onAddBookmark = onAddBookmark,
                    onRemoveBookmark = onRemoveBookmark
                )

                AppTab.SETTINGS -> SettingsDashboard(
                    keepAwakeDimEnabled = keepAwakeDimEnabled,
                    hasOverlayPermission = hasOverlayPermission,
                    isAccessibilityEnabled = isAccessibilityEnabled,
                    categorySlot = categorySlot,
                    themeMode = themeMode,
                    currentLanguage = currentLanguage,
                    onKeepAwakeDimChanged = onKeepAwakeDimChanged,
                    onRequestOverlayPermission = onRequestOverlayPermission,
                    onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                    onCategorySlotSelected = onCategorySlotSelected,
                    onThemeModeSelected = onThemeModeSelected,
                    onLanguageSelected = onLanguageSelected
                )
            }
        }
    }
}

@Composable
private fun DriveDashboard(
    connectionState: CarConnectionState,
    activeMode: CarMode,
    mirrorState: MirrorState,
    aspectMode: AspectMode,
    keepAwakeDimEnabled: Boolean,
    hasOverlayPermission: Boolean,
    isAccessibilityEnabled: Boolean,
    currentUrl: String,
    bookmarks: List<Bookmark>,
    onModeSelected: (CarMode) -> Unit,
    onStartMirroring: () -> Unit,
    onStopMirroring: () -> Unit,
    onAspectModeSelected: (AspectMode) -> Unit,
    onKeepAwakeDimChanged: (Boolean) -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenUrlOnCar: (String) -> Unit,
    onAddBookmark: (Bookmark) -> Unit,
    onRemoveBookmark: (String) -> Unit
) {
    var editingBookmarks by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Editorial header + live connection status
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            ConnectionStatusBanner(
                connectionState = connectionState,
                activeMode = activeMode,
                currentUrl = currentUrl
            )
        }

        // Smart 2-card Mode Switcher
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ModeTile(
                title = stringResource(R.string.mode_browser),
                subtitle = stringResource(R.string.mode_browser_subtitle),
                icon = Icons.Rounded.Public,
                selected = activeMode == CarMode.BROWSER,
                onClick = { onModeSelected(CarMode.BROWSER) },
                modifier = Modifier.weight(1f)
            )
            ModeTile(
                title = stringResource(R.string.mode_mirror),
                subtitle = stringResource(R.string.mode_mirror_subtitle),
                icon = Icons.Rounded.Cast,
                selected = activeMode == CarMode.MIRROR,
                onClick = { onModeSelected(CarMode.MIRROR) },
                modifier = Modifier.weight(1f)
            )
        }

        // Contextual Active Panel
        AnimatedContent(
            targetState = activeMode,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "mode_panel"
        ) { mode ->
            when (mode) {
                CarMode.BROWSER -> BrowserWorkspace(
                    bookmarks = bookmarks,
                    editingBookmarks = editingBookmarks,
                    onSubmitUrl = { url -> onOpenUrlOnCar(url) },
                    onAddBookmark = { rawUrl ->
                        val normalized = VirtualWebViewRenderer.normalizeUrl(rawUrl)
                        onAddBookmark(Bookmark(title = extractBookmarkTitle(normalized), url = normalized))
                    },
                    onRemoveBookmark = onRemoveBookmark,
                    onToggleEditBookmarks = { editingBookmarks = !editingBookmarks }
                )

                CarMode.MIRROR -> MirrorWorkspace(
                    mirrorState = mirrorState,
                    aspectMode = aspectMode,
                    keepAwakeDimEnabled = keepAwakeDimEnabled,
                    hasOverlayPermission = hasOverlayPermission,
                    isAccessibilityEnabled = isAccessibilityEnabled,
                    onStartMirroring = onStartMirroring,
                    onStopMirroring = onStopMirroring,
                    onAspectModeSelected = onAspectModeSelected,
                    onKeepAwakeDimChanged = onKeepAwakeDimChanged,
                    onRequestOverlayPermission = onRequestOverlayPermission,
                    onOpenAccessibilitySettings = onOpenAccessibilitySettings
                )
            }
        }
    }
}

@Composable
private fun ConnectionStatusBanner(
    connectionState: CarConnectionState,
    activeMode: CarMode,
    currentUrl: String
) {
    val containerColor by animateColorAsState(
        targetValue = when (connectionState) {
            CarConnectionState.CONNECTED_ACTIVE -> MaterialTheme.colorScheme.primaryContainer
            CarConnectionState.CONNECTED_LOCKED -> MaterialTheme.colorScheme.tertiaryContainer
            CarConnectionState.DISCONNECTED -> MaterialTheme.colorScheme.surfaceContainerLow
        },
        label = "status_bg"
    )
    val contentColor = when (connectionState) {
        CarConnectionState.CONNECTED_ACTIVE -> MaterialTheme.colorScheme.onPrimaryContainer
        CarConnectionState.CONNECTED_LOCKED -> MaterialTheme.colorScheme.onTertiaryContainer
        CarConnectionState.DISCONNECTED -> MaterialTheme.colorScheme.onSurface
    }
    val dotColor = when (connectionState) {
        CarConnectionState.CONNECTED_ACTIVE -> MaterialTheme.colorScheme.primary
        CarConnectionState.CONNECTED_LOCKED -> MaterialTheme.colorScheme.tertiary
        CarConnectionState.DISCONNECTED -> MaterialTheme.colorScheme.outline
    }

    val headline = when (connectionState) {
        CarConnectionState.CONNECTED_ACTIVE -> stringResource(R.string.status_connected_unlocked)
        CarConnectionState.CONNECTED_LOCKED -> stringResource(R.string.status_connected_locked)
        CarConnectionState.DISCONNECTED -> stringResource(R.string.status_disconnected)
    }

    val subtext = when {
        connectionState == CarConnectionState.CONNECTED_ACTIVE && activeMode == CarMode.BROWSER ->
            stringResource(R.string.status_current_url, extractHostOrUrl(currentUrl))
        connectionState == CarConnectionState.DISCONNECTED ->
            stringResource(R.string.status_disconnected_hint)
        else -> null
    }

    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = headline,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                if (subtext != null) {
                    Text(
                        text = subtext,
                        style = MaterialTheme.typography.bodySmall,
                        color = contentColor.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        label = "mode_tile_bg"
    )
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val border = if (selected) {
        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
    } else {
        null
    }

    Surface(
        onClick = onClick,
        color = bgColor,
        contentColor = contentColor,
        shape = MaterialTheme.shapes.large,
        border = border,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
                contentColor = if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                shape = CircleShape,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BrowserWorkspace(
    bookmarks: List<Bookmark>,
    editingBookmarks: Boolean,
    onSubmitUrl: (String) -> Unit,
    onAddBookmark: (String) -> Unit,
    onRemoveBookmark: (String) -> Unit,
    onToggleEditBookmarks: () -> Unit
) {
    val urlState = rememberTextFieldState()
    val urlText = urlState.text.toString()

    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        // Sleek Pill URL Bar
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Public,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )

                Box(modifier = Modifier.weight(1f)) {
                    if (urlText.isEmpty()) {
                        Text(
                            text = stringResource(R.string.browser_url_placeholder),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        state = urlState,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Go
                        ),
                        onKeyboardAction = {
                            val current = urlState.text.toString()
                            if (current.isNotBlank()) {
                                onSubmitUrl(current)
                                urlState.clearText()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (urlText.isNotBlank()) {
                    IconButton(onClick = { onAddBookmark(urlText) }) {
                        Icon(
                            imageVector = Icons.Rounded.BookmarkAdd,
                            contentDescription = stringResource(R.string.browser_save_bookmark),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                FilledIconButton(
                    onClick = {
                        val target = urlText.ifBlank { "https://m.youtube.com" }
                        onSubmitUrl(target)
                        urlState.clearText()
                    }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = stringResource(R.string.browser_open_button),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Pinned Bookmarks Grid
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.browser_bookmarks_label),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (bookmarks.size > 1 || editingBookmarks) {
                    TextButton(onClick = onToggleEditBookmarks) {
                        Text(
                            text = if (editingBookmarks) {
                                stringResource(R.string.browser_done_bookmarks)
                            } else {
                                stringResource(R.string.browser_edit_bookmarks)
                            }
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                bookmarks.forEach { bookmark ->
                    BookmarkPill(
                        bookmark = bookmark,
                        showRemove = editingBookmarks && bookmarks.size > 1,
                        onOpen = { onSubmitUrl(bookmark.url) },
                        onRemove = { onRemoveBookmark(bookmark.url) }
                    )
                }
            }
        }
    }
}

@Composable
private fun BookmarkPill(
    bookmark: Bookmark,
    showRemove: Boolean,
    onOpen: () -> Unit,
    onRemove: () -> Unit
) {
    val initial = bookmark.title.firstOrNull()?.uppercase() ?: "W"

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(end = if (showRemove) 4.dp else 0.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .clickable(onClick = onOpen)
                    .padding(start = 10.dp, end = 14.dp, top = 10.dp, bottom = 10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    shape = CircleShape,
                    modifier = Modifier.size(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = initial,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Text(
                    text = bookmark.title,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (showRemove) {
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.browser_remove_bookmark),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MirrorWorkspace(
    mirrorState: MirrorState,
    aspectMode: AspectMode,
    keepAwakeDimEnabled: Boolean,
    hasOverlayPermission: Boolean,
    isAccessibilityEnabled: Boolean,
    onStartMirroring: () -> Unit,
    onStopMirroring: () -> Unit,
    onAspectModeSelected: (AspectMode) -> Unit,
    onKeepAwakeDimChanged: (Boolean) -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit
) {
    val aspects = listOf(
        AspectMode.FIT to stringResource(R.string.mirror_aspect_fit),
        AspectMode.FILL to stringResource(R.string.mirror_aspect_fill)
    )

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            if (mirrorState == MirrorState.ACTIVE) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    shape = CircleShape
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.mirror_status_active),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                Button(
                    onClick = onStopMirroring,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.StopCircle,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.mirror_stop_button),
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            } else {
                if (mirrorState == MirrorState.STOPPED_BY_LOCK) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.mirror_status_locked),
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }

                Button(
                    onClick = onStartMirroring,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Cast,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.mirror_start_button),
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.mirror_aspect_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    aspects.forEachIndexed { index, (mode, label) ->
                        SegmentedButton(
                            selected = aspectMode == mode,
                            onClick = { onAspectModeSelected(mode) },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = aspects.size)
                        ) {
                            Text(label)
                        }
                    }
                }
            }

            // Quiet quick-status helper pills
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val dimReady = keepAwakeDimEnabled && hasOverlayPermission
                HelperStatusPill(
                    icon = Icons.Rounded.LightMode,
                    label = if (dimReady) {
                        stringResource(R.string.mirror_pill_dim_on)
                    } else {
                        stringResource(R.string.mirror_pill_dim_setup)
                    },
                    active = dimReady,
                    onClick = {
                        if (!hasOverlayPermission) {
                            onRequestOverlayPermission()
                        } else {
                            onKeepAwakeDimChanged(!keepAwakeDimEnabled)
                        }
                    }
                )

                HelperStatusPill(
                    icon = Icons.Rounded.TouchApp,
                    label = if (isAccessibilityEnabled) {
                        stringResource(R.string.mirror_pill_touch_on)
                    } else {
                        stringResource(R.string.mirror_pill_touch_setup)
                    },
                    active = isAccessibilityEnabled,
                    onClick = onOpenAccessibilitySettings
                )
            }
        }
    }
}

@Composable
private fun HelperStatusPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (active) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        contentColor = if (active) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

@Composable
private fun SettingsDashboard(
    keepAwakeDimEnabled: Boolean,
    hasOverlayPermission: Boolean,
    isAccessibilityEnabled: Boolean,
    categorySlot: CarCategorySlot,
    themeMode: ThemeMode,
    currentLanguage: AppLanguage,
    onKeepAwakeDimChanged: (Boolean) -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onCategorySlotSelected: (CarCategorySlot) -> Unit,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onLanguageSelected: (AppLanguage) -> Unit
) {
    val slots = listOf(
        CarCategorySlot.WEATHER to stringResource(R.string.aa_slot_weather),
        CarCategorySlot.NAVIGATION to stringResource(R.string.aa_slot_navigation)
    )
    val themes = listOf(
        ThemeMode.SYSTEM to stringResource(R.string.theme_system),
        ThemeMode.LIGHT to stringResource(R.string.theme_light),
        ThemeMode.DARK to stringResource(R.string.theme_dark)
    )
    val languages = listOf(
        AppLanguage.ENGLISH to stringResource(R.string.language_english),
        AppLanguage.PERSIAN to stringResource(R.string.language_persian)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        // Android Auto Group
        SettingsGroup(title = stringResource(R.string.aa_section_title)) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.aa_slot_label),
                    style = MaterialTheme.typography.labelLarge
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    slots.forEachIndexed { index, (slot, label) ->
                        SegmentedButton(
                            selected = categorySlot == slot,
                            onClick = { onCategorySlotSelected(slot) },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = slots.size)
                        ) {
                            Text(label)
                        }
                    }
                }
                Text(
                    text = if (categorySlot == CarCategorySlot.WEATHER) {
                        stringResource(R.string.aa_slot_weather_hint)
                    } else {
                        stringResource(R.string.aa_slot_navigation_hint)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Mirror Preferences Group
        SettingsGroup(title = stringResource(R.string.mirror_section_title)) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.mirror_keep_awake_title),
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = stringResource(R.string.mirror_keep_awake_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = keepAwakeDimEnabled && hasOverlayPermission,
                        onCheckedChange = { checked ->
                            if (checked && !hasOverlayPermission) {
                                onRequestOverlayPermission()
                            } else {
                                onKeepAwakeDimChanged(checked)
                            }
                        }
                    )
                }

                if (keepAwakeDimEnabled && !hasOverlayPermission) {
                    OutlinedButton(
                        onClick = onRequestOverlayPermission,
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.mirror_overlay_permission_action))
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.mirror_touch_title),
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = if (isAccessibilityEnabled) {
                                stringResource(R.string.mirror_touch_enabled)
                            } else {
                                stringResource(R.string.mirror_touch_disabled)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(
                        onClick = onOpenAccessibilitySettings,
                        shape = CircleShape
                    ) {
                        Text(stringResource(R.string.mirror_touch_settings_button))
                    }
                }
            }
        }

        // Appearance & Language Group
        SettingsGroup(title = stringResource(R.string.appearance_section_title)) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.theme_label),
                        style = MaterialTheme.typography.labelLarge
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        themes.forEachIndexed { index, (mode, label) ->
                            SegmentedButton(
                                selected = themeMode == mode,
                                onClick = { onThemeModeSelected(mode) },
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = themes.size)
                            ) {
                                Text(label)
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.language_label),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        languages.forEachIndexed { index, (language, label) ->
                            SegmentedButton(
                                selected = currentLanguage == language,
                                onClick = { onLanguageSelected(language) },
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = languages.size)
                            ) {
                                Text(label)
                            }
                        }
                    }
                }
            }
        }

        // Setup Guide Group
        SettingsGroup(title = stringResource(R.string.setup_section_title)) {
            Text(
                text = stringResource(R.string.setup_steps),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Text(
            text = "${stringResource(R.string.safety_footer)}  •  v${BuildConfig.VERSION_NAME}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}

@Composable
private fun SettingsGroup(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 6.dp)
        )
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(modifier = Modifier.padding(18.dp)) {
                content()
            }
        }
    }
}

private fun extractBookmarkTitle(url: String): String {
    val host = runCatching { URI(url).host }.getOrNull()
        ?.removePrefix("www.")
        ?.removePrefix("m.")
        ?.substringBefore('.')
        ?.replaceFirstChar { it.uppercase() }
    return host?.takeIf { it.isNotBlank() } ?: url
}

private fun extractHostOrUrl(url: String): String {
    return runCatching { URI(url).host }.getOrNull()
        ?.removePrefix("www.")
        ?.removePrefix("m.")
        ?.takeIf { it.isNotBlank() }
        ?: url
}
