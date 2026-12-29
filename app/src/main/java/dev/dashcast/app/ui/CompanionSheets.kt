package dev.dashcast.app.ui

import android.content.ClipboardManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.dashcast.app.BuildConfig
import dev.dashcast.app.R
import dev.dashcast.app.car.VirtualWebViewRenderer
import dev.dashcast.app.data.Bookmark
import dev.dashcast.app.ui.theme.LocalDashCastColors
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

private val SheetTopShape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp)
private val SheetScrimColor = Color(0x850A0C10)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DashCastModalSheet(
    onDismiss: () -> Unit,
    actions: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val ext = LocalDashCastColors.current
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = SheetTopShape,
        containerColor = ext.sheetBg,
        contentColor = MaterialTheme.colorScheme.onSurface,
        scrimColor = SheetScrimColor,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.outline)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(
                        start = 24.dp,
                        end = 24.dp,
                        top = 8.dp,
                        bottom = if (actions != null) 16.dp else 28.dp
                    ),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                content = content
            )

            if (actions != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    content = actions
                )
            }
        }
    }
}

@Composable
private fun SheetPrimaryButton(
    text: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shape = RoundedCornerShape(30.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimary
            )
        }
    }
}

@Composable
private fun SheetTonalButton(
    text: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = RoundedCornerShape(26.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
private fun SheetTextButton(
    text: String,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

fun resolveSiteOrSearchUrl(rawInput: String): String {
    val trimmed = rawInput.trim()
    if (trimmed.isEmpty()) return "https://m.youtube.com"
    val looksLikeUrl = trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true) ||
        (!trimmed.contains(' ') && trimmed.contains('.'))
    return if (looksLikeUrl) {
        VirtualWebViewRenderer.normalizeUrl(trimmed)
    } else {
        val encoded = URLEncoder.encode(trimmed, StandardCharsets.UTF_8.name())
        "https://www.google.com/search?q=$encoded"
    }
}

@Composable
fun OpenSiteSheet(
    pinByDefault: Boolean,
    onDismiss: () -> Unit,
    onOpenSite: (url: String, pin: Boolean) -> Unit
) {
    val ext = LocalDashCastColors.current
    val context = LocalContext.current
    val fieldState = rememberTextFieldState()
    var pinSite by remember(pinByDefault) { mutableStateOf(pinByDefault) }

    val submit = {
        val raw = fieldState.text.toString().trim()
        if (raw.isNotEmpty()) {
            onOpenSite(resolveSiteOrSearchUrl(raw), pinSite)
            onDismiss()
        }
    }

    DashCastModalSheet(
        onDismiss = onDismiss,
        actions = {
            SheetPrimaryButton(
                text = stringResource(R.string.sheet_send_cta),
                onClick = submit
            )
        }
    ) {
        Text(
            text = stringResource(R.string.sheet_send_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.sheet_send_field_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(ext.sheetCardBg)
                    .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(20.dp))
                    .padding(start = 18.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BasicTextField(
                    state = fieldState,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Go
                    ),
                    onKeyboardAction = { submit() },
                    modifier = Modifier.weight(1f)
                )

                Surface(
                    onClick = {
                        val clip = context.getSystemService(ClipboardManager::class.java)
                            ?.primaryClip
                            ?.takeIf { it.itemCount > 0 }
                            ?.getItemAt(0)
                            ?.coerceToText(context)
                            ?.toString()
                            ?.trim()
                        if (!clip.isNullOrEmpty()) {
                            fieldState.setTextAndPlaceCursorAtEnd(clip)
                        }
                    },
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.sheet_send_paste),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable(role = Role.Checkbox) { pinSite = !pinSite },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.sheet_send_pin),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight(560)),
                color = MaterialTheme.colorScheme.onSurface
            )
            Checkbox(
                checked = pinSite,
                onCheckedChange = { pinSite = it },
                colors = CheckboxDefaults.colors(
                    checkedColor = MaterialTheme.colorScheme.primary,
                    checkmarkColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    }
}

@Composable
fun EditPinnedSitesSheet(
    bookmarks: List<Bookmark>,
    onDismiss: () -> Unit,
    onAddSite: () -> Unit,
    onRemoveBookmark: (String) -> Unit,
    onRenameBookmark: (url: String, newTitle: String) -> Unit,
    onReorderBookmarks: (List<Bookmark>) -> Unit
) {
    val ext = LocalDashCastColors.current
    var renamingTarget by remember { mutableStateOf<Bookmark?>(null) }

    DashCastModalSheet(
        onDismiss = onDismiss,
        actions = {
            SheetTonalButton(
                text = stringResource(R.string.browser_add_site),
                onClick = onAddSite
            )
            SheetPrimaryButton(
                text = stringResource(R.string.sheet_pins_done),
                onClick = onDismiss
            )
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(R.string.sheet_pins_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.sheet_pins_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp)),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            bookmarks.forEachIndexed { index, bookmark ->
                val style = bookmarkBadgeStyle(bookmark, index)
                val removeDesc = stringResource(R.string.sheet_pins_remove, bookmark.title)
                val moveDesc = stringResource(R.string.sheet_pins_move, bookmark.title)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 72.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(ext.sheetCardBg)
                        .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(style.shape)
                            .background(style.background)
                    ) {
                        Text(
                            text = style.mark,
                            color = style.foreground,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { renamingTarget = bookmark }
                            .padding(vertical = 4.dp)
                    ) {
                        Text(
                            text = bookmark.title,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight(560)),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = extractHost(bookmark.url),
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(
                                role = Role.Button,
                                onClickLabel = removeDesc,
                                onClick = { onRemoveBookmark(bookmark.url) }
                            )
                            .semantics { contentDescription = removeDesc }
                    ) {
                        CloseStrokeIcon(
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(width = 44.dp, height = 48.dp)
                            .clip(CircleShape)
                            .clickable(
                                role = Role.Button,
                                onClickLabel = moveDesc,
                                enabled = bookmarks.size > 1,
                                onClick = {
                                    val mutable = bookmarks.toMutableList()
                                    val moved = mutable.removeAt(index)
                                    val targetIndex = if (index > 0) index - 1 else mutable.size
                                    mutable.add(targetIndex, moved)
                                    onReorderBookmarks(mutable)
                                }
                            )
                            .semantics { contentDescription = moveDesc }
                    ) {
                        DragHandleStrokeIcon(
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }

    val target = renamingTarget
    if (target != null) {
        var editedTitle by remember(target.url) { mutableStateOf(target.title) }
        AlertDialog(
            onDismissRequest = { renamingTarget = null },
            title = { Text(stringResource(R.string.sheet_pins_rename_title)) },
            text = {
                OutlinedTextField(
                    value = editedTitle,
                    onValueChange = { editedTitle = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (editedTitle.isNotBlank()) {
                            onRenameBookmark(target.url, editedTitle.trim())
                        }
                        renamingTarget = null
                    }
                ) {
                    Text(stringResource(R.string.sheet_pins_rename_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingTarget = null }) {
                    Text(stringResource(R.string.sheet_pins_rename_cancel))
                }
            }
        )
    }
}

@Composable
fun KeepAwakeSheet(
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val illustrationAlt = stringResource(R.string.sheet_awake_illustration)

    DashCastModalSheet(
        onDismiss = onDismiss,
        actions = {
            SheetPrimaryButton(
                text = stringResource(R.string.sheet_open_android_settings),
                onClick = {
                    onDismiss()
                    onOpenSettings()
                }
            )
            SheetTextButton(
                text = stringResource(R.string.sheet_not_now),
                onClick = onDismiss
            )
        }
    ) {
        // Dimmed phone next to bright car display illustration
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(168.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color(0xFFFFDEA6))
                    .semantics { contentDescription = illustrationAlt },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally)
            ) {
                // Dimmed phone
                Box(
                    modifier = Modifier
                        .size(width = 62.dp, height = 122.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF0B0C0E))
                        .padding(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(9.dp))
                            .background(Color(0xFF23252B))
                    )
                }

                // Bright car head unit
                Box(
                    modifier = Modifier
                        .size(width = 206.dp, height = 108.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF0B0C0E))
                        .padding(7.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 38.dp, height = 78.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF6C8CFF))
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.sheet_awake_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.sheet_awake_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Text(
            text = stringResource(R.string.sheet_awake_hint),
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun TouchControlSheet(
    onDismiss: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenRestrictedSettingsGuide: () -> Unit
) {
    val ext = LocalDashCastColors.current
    val bullets = listOf(
        stringResource(R.string.sheet_touch_bullet1),
        stringResource(R.string.sheet_touch_bullet2),
        stringResource(R.string.sheet_touch_bullet3)
    )

    DashCastModalSheet(
        onDismiss = onDismiss,
        actions = {
            SheetPrimaryButton(
                text = stringResource(R.string.sheet_open_android_settings),
                onClick = {
                    onDismiss()
                    onOpenAccessibilitySettings()
                }
            )
            SheetTextButton(
                text = stringResource(R.string.sheet_touch_keep_view_only),
                onClick = onDismiss
            )
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.sheet_touch_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.sheet_touch_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(ext.sheetCardBg)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            bullets.forEach { bullet ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    CheckStrokeIcon(
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .size(22.dp)
                    )
                    Text(
                        text = bullet,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.sheet_touch_hint),
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = stringResource(R.string.sheet_touch_blocked_link),
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button, onClick = onOpenRestrictedSettingsGuide)
                    .padding(vertical = 4.dp)
            )
        }
    }
}

@Composable
fun RestrictedSettingsSheet(
    onDismiss: () -> Unit,
    onOpenAppInfo: () -> Unit
) {
    val ext = LocalDashCastColors.current
    val step2Prefix = stringResource(R.string.sheet_restricted_step2_prefix)
    val step2Bold = stringResource(R.string.sheet_restricted_step2_bold)

    DashCastModalSheet(
        onDismiss = onDismiss,
        actions = {
            SheetPrimaryButton(
                text = stringResource(R.string.sheet_restricted_cta),
                onClick = {
                    onDismiss()
                    onOpenAppInfo()
                }
            )
            SheetTextButton(
                text = stringResource(R.string.sheet_not_now),
                onClick = onDismiss
            )
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.sheet_restricted_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.sheet_restricted_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(ext.sheetCardBg)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            NumberedStepRow(number = "1") {
                Text(
                    text = stringResource(R.string.sheet_restricted_step1),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            NumberedStepRow(number = "2") {
                Text(
                    text = buildAnnotatedString {
                        append(step2Prefix.trimEnd())
                        append(' ')
                        withStyle(SpanStyle(fontWeight = FontWeight(650))) {
                            append(step2Bold)
                        }
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            NumberedStepRow(number = "3") {
                Text(
                    text = stringResource(R.string.sheet_restricted_step3),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun NumberedStepRow(
    number: String,
    content: @Composable () -> Unit
) {
    val ext = LocalDashCastColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 44.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(ext.badgeStepBg)
        ) {
            Text(
                text = number,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = ext.badgeStepFg
            )
        }
        content()
    }
}

@Composable
fun LanguageSheet(
    currentLanguage: AppLanguage,
    onDismiss: () -> Unit,
    onLanguageSelected: (AppLanguage) -> Unit
) {
    val ext = LocalDashCastColors.current

    DashCastModalSheet(onDismiss = onDismiss) {
        Text(
            text = stringResource(R.string.language_label),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp)),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            AppLanguage.entries.forEach { language ->
                val isSelected = language == currentLanguage
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else ext.sheetCardBg)
                        .clickable(role = Role.RadioButton) {
                            onLanguageSelected(language)
                            onDismiss()
                        }
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = language.nativeLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                    if (isSelected) {
                        CheckStrokeIcon(
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DebugLogsSheet(
    debugLoggingEnabled: Boolean,
    logSizeKb: Long,
    logPath: String,
    onDismiss: () -> Unit,
    onDebugLoggingChanged: (Boolean) -> Unit,
    onShareLogs: () -> Unit,
    onSaveLogsCopy: () -> Unit,
    onClearLogs: () -> Unit
) {
    val ext = LocalDashCastColors.current

    DashCastModalSheet(
        onDismiss = onDismiss,
        actions = {
            SheetPrimaryButton(
                text = stringResource(R.string.sheet_logs_share),
                onClick = onShareLogs
            )
            SheetTonalButton(
                text = stringResource(R.string.sheet_logs_save_copy),
                onClick = onSaveLogsCopy
            )
            SheetTextButton(
                text = stringResource(R.string.sheet_logs_clear),
                onClick = onClearLogs
            )
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.sheet_logs_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.sheet_logs_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(ext.sheetCardBg)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.sheet_logs_toggle_title),
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight(560)),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.sheet_logs_toggle_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                CompactPillSwitch(
                    checked = debugLoggingEnabled,
                    contentDescriptionText = stringResource(R.string.sheet_logs_toggle_title),
                    onCheckedChange = onDebugLoggingChanged
                )
            }

            Text(
                text = stringResource(R.string.sheet_logs_size_kb, logSizeKb, logPath),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun AboutSheet(
    onDismiss: () -> Unit,
    onOpenRepository: () -> Unit
) {
    val repoUrl = stringResource(R.string.about_repo_url)

    DashCastModalSheet(
        onDismiss = onDismiss,
        actions = {
            SheetTonalButton(
                text = stringResource(R.string.about_view_github),
                onClick = onOpenRepository
            )
            SheetPrimaryButton(
                text = stringResource(R.string.action_close),
                onClick = onDismiss
            )
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.settings_about),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = stringResource(R.string.about_description),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = repoUrl,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Text(
            text = stringResource(R.string.safety_footer),
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
