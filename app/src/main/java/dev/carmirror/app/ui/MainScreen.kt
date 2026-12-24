package dev.carmirror.app.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Cast
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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

@OptIn(ExperimentalMaterial3Api::class)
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
    var urlInput by rememberSaveable { mutableStateOf("") }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            StatusCard(
                connectionState = connectionState,
                activeMode = activeMode,
                currentUrl = currentUrl,
                onModeSelected = onModeSelected
            )

            ScreenMirrorCard(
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

            CarBrowserCard(
                urlInput = urlInput,
                bookmarks = bookmarks,
                onUrlInputChange = { urlInput = it },
                onSubmitUrl = { url ->
                    onOpenUrlOnCar(url)
                    urlInput = ""
                },
                onAddBookmark = { rawUrl ->
                    val normalized = VirtualWebViewRenderer.normalizeUrl(rawUrl)
                    val title = extractBookmarkTitle(normalized)
                    onAddBookmark(Bookmark(title = title, url = normalized))
                },
                onRemoveBookmark = onRemoveBookmark
            )

            AndroidAutoSlotCard(
                selectedSlot = categorySlot,
                onSlotSelected = onCategorySlotSelected
            )

            AppearanceAndLanguageCard(
                themeMode = themeMode,
                currentLanguage = currentLanguage,
                onThemeModeSelected = onThemeModeSelected,
                onLanguageSelected = onLanguageSelected
            )

            SetupGuideCard()

            Text(
                text = stringResource(R.string.safety_footer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun StatusCard(
    connectionState: CarConnectionState,
    activeMode: CarMode,
    currentUrl: String,
    onModeSelected: (CarMode) -> Unit
) {
    val (statusText, containerColor, contentColor) = when (connectionState) {
        CarConnectionState.CONNECTED_ACTIVE -> Triple(
            stringResource(R.string.status_connected_unlocked),
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer
        )

        CarConnectionState.CONNECTED_LOCKED -> Triple(
            stringResource(R.string.status_connected_locked),
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer
        )

        CarConnectionState.DISCONNECTED -> Triple(
            stringResource(R.string.status_disconnected),
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    val modes = listOf(
        CarMode.BROWSER to stringResource(R.string.mode_browser),
        CarMode.MIRROR to stringResource(R.string.mode_mirror)
    )

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionHeader(
                icon = Icons.Outlined.DirectionsCar,
                title = stringResource(R.string.status_section_title)
            )

            Surface(
                color = containerColor,
                contentColor = contentColor,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }

            Text(
                text = stringResource(R.string.mode_label),
                style = MaterialTheme.typography.labelLarge
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                modes.forEachIndexed { index, (mode, label) ->
                    SegmentedButton(
                        selected = activeMode == mode,
                        onClick = { onModeSelected(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size)
                    ) {
                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            if (connectionState == CarConnectionState.CONNECTED_ACTIVE && activeMode == CarMode.BROWSER) {
                Text(
                    text = stringResource(R.string.status_current_url, currentUrl),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ScreenMirrorCard(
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

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionHeader(
                icon = Icons.Outlined.Cast,
                title = stringResource(R.string.mirror_section_title)
            )

            if (mirrorState == MirrorState.ACTIVE) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.mirror_status_active),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }

                Button(
                    onClick = onStopMirroring,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.StopCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.mirror_stop_button))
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
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                Button(
                    onClick = onStartMirroring,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Cast,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.mirror_start_button))
                }
            }

            Text(
                text = stringResource(R.string.mirror_aspect_label),
                style = MaterialTheme.typography.labelLarge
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

            HorizontalDivider()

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
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.mirror_overlay_permission_action))
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.TouchApp,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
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
                FilledTonalButton(onClick = onOpenAccessibilitySettings) {
                    Text(stringResource(R.string.mirror_touch_settings_button))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CarBrowserCard(
    urlInput: String,
    bookmarks: List<Bookmark>,
    onUrlInputChange: (String) -> Unit,
    onSubmitUrl: (String) -> Unit,
    onAddBookmark: (String) -> Unit,
    onRemoveBookmark: (String) -> Unit
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionHeader(
                icon = Icons.Outlined.Public,
                title = stringResource(R.string.browser_section_title)
            )

            OutlinedTextField(
                value = urlInput,
                onValueChange = onUrlInputChange,
                label = { Text(stringResource(R.string.browser_url_label)) },
                placeholder = { Text(stringResource(R.string.browser_url_placeholder)) },
                singleLine = true,
                trailingIcon = {
                    if (urlInput.isNotBlank()) {
                        IconButton(onClick = { onAddBookmark(urlInput) }) {
                            Icon(
                                imageVector = Icons.Outlined.BookmarkAdd,
                                contentDescription = stringResource(R.string.browser_save_bookmark)
                            )
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Go
                ),
                keyboardActions = KeyboardActions(
                    onGo = { if (urlInput.isNotBlank()) onSubmitUrl(urlInput) }
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = stringResource(R.string.browser_bookmarks_label),
                style = MaterialTheme.typography.labelLarge
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                bookmarks.forEach { bookmark ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .clickable { onSubmitUrl(bookmark.url) }
                                    .padding(
                                        start = 12.dp,
                                        end = if (bookmarks.size > 1) 4.dp else 12.dp,
                                        top = 8.dp,
                                        bottom = 8.dp
                                    )
                            ) {
                                Text(
                                    text = bookmark.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (bookmarks.size > 1) {
                                Box(
                                    modifier = Modifier
                                        .clickable { onRemoveBookmark(bookmark.url) }
                                        .padding(start = 4.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = stringResource(R.string.browser_remove_bookmark),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = { onSubmitUrl(urlInput.ifBlank { "https://m.youtube.com" }) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Outlined.OpenInBrowser,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.browser_open_button))
            }
        }
    }
}

@Composable
private fun AndroidAutoSlotCard(
    selectedSlot: CarCategorySlot,
    onSlotSelected: (CarCategorySlot) -> Unit
) {
    val slots = listOf(
        CarCategorySlot.WEATHER to stringResource(R.string.aa_slot_weather),
        CarCategorySlot.NAVIGATION to stringResource(R.string.aa_slot_navigation)
    )

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionHeader(
                icon = Icons.Outlined.DirectionsCar,
                title = stringResource(R.string.aa_section_title)
            )

            Text(
                text = stringResource(R.string.aa_slot_label),
                style = MaterialTheme.typography.labelLarge
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                slots.forEachIndexed { index, (slot, label) ->
                    SegmentedButton(
                        selected = selectedSlot == slot,
                        onClick = { onSlotSelected(slot) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = slots.size)
                    ) {
                        Text(label)
                    }
                }
            }

            Text(
                text = if (selectedSlot == CarCategorySlot.WEATHER) {
                    stringResource(R.string.aa_slot_weather_hint)
                } else {
                    stringResource(R.string.aa_slot_navigation_hint)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AppearanceAndLanguageCard(
    themeMode: ThemeMode,
    currentLanguage: AppLanguage,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onLanguageSelected: (AppLanguage) -> Unit
) {
    val themes = listOf(
        ThemeMode.SYSTEM to stringResource(R.string.theme_system),
        ThemeMode.LIGHT to stringResource(R.string.theme_light),
        ThemeMode.DARK to stringResource(R.string.theme_dark)
    )

    val languages = listOf(
        AppLanguage.ENGLISH to stringResource(R.string.language_english),
        AppLanguage.PERSIAN to stringResource(R.string.language_persian)
    )

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionHeader(
                icon = Icons.Outlined.Palette,
                title = stringResource(R.string.appearance_section_title)
            )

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

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Language,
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

@Composable
private fun SetupGuideCard() {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SectionHeader(
                icon = Icons.Outlined.VerifiedUser,
                title = stringResource(R.string.setup_section_title)
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.setup_steps),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SectionHeader(
    icon: ImageVector,
    title: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium
        )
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
