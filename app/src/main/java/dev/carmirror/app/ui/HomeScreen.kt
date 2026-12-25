package dev.carmirror.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.carmirror.app.R
import dev.carmirror.app.data.AspectMode
import dev.carmirror.app.data.Bookmark
import dev.carmirror.app.data.CarConnectionState
import dev.carmirror.app.data.CarMode
import dev.carmirror.app.data.MirrorState

@Composable
fun HomeScreen(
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
    onOpenSettings: () -> Unit,
    onOpenBookmark: (Bookmark) -> Unit,
    onOpenAddSiteSheet: () -> Unit,
    onOpenSendSiteSheet: () -> Unit,
    onOpenEditPinnedSheet: () -> Unit,
    onStartMirroring: () -> Unit,
    onStopMirroring: () -> Unit,
    onAspectModeSelected: (AspectMode) -> Unit,
    onKeepAwakeDimChanged: (Boolean) -> Unit,
    onOpenKeepAwakeSheet: () -> Unit,
    onOpenTouchControlSheet: () -> Unit
) {
    val stageStatus = resolveStageStatus(connectionState, activeMode, mirrorState)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
    ) {
        HeroStageHeader(
            stageStatus = stageStatus,
            currentUrl = currentUrl,
            bookmarks = bookmarks,
            aspectMode = aspectMode,
            onOpenSettings = onOpenSettings
        )

        ModeSwitcherRow(
            activeMode = activeMode,
            onModeSelected = onModeSelected
        )

        AnimatedContent(
            targetState = activeMode,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
            label = "home_mode_panel"
        ) { mode ->
            when (mode) {
                CarMode.BROWSER -> BrowserPanel(
                    bookmarks = bookmarks,
                    onOpenBookmark = onOpenBookmark,
                    onOpenAddSiteSheet = onOpenAddSiteSheet,
                    onOpenSendSiteSheet = onOpenSendSiteSheet,
                    onOpenEditPinnedSheet = onOpenEditPinnedSheet
                )

                CarMode.MIRROR -> MirrorPanel(
                    mirrorState = mirrorState,
                    aspectMode = aspectMode,
                    keepAwakeDimEnabled = keepAwakeDimEnabled,
                    hasOverlayPermission = hasOverlayPermission,
                    isAccessibilityEnabled = isAccessibilityEnabled,
                    onStartMirroring = onStartMirroring,
                    onStopMirroring = onStopMirroring,
                    onAspectModeSelected = onAspectModeSelected,
                    onKeepAwakeDimChanged = onKeepAwakeDimChanged,
                    onOpenKeepAwakeSheet = onOpenKeepAwakeSheet,
                    onOpenTouchControlSheet = onOpenTouchControlSheet
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f, fill = true))

        Text(
            text = stringResource(R.string.safety_footer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 24.dp)
        )
    }
}

@Composable
private fun ModeSwitcherRow(
    activeMode: CarMode,
    onModeSelected: (CarMode) -> Unit
) {
    val browserSelected = activeMode == CarMode.BROWSER
    val browserWeight by animateFloatAsState(if (browserSelected) 1.18f else 1f, tween(300), label = "b_weight")
    val mirrorWeight by animateFloatAsState(if (!browserSelected) 1.18f else 1f, tween(300), label = "m_weight")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ModeSwitcherTile(
            title = stringResource(R.string.mode_browser),
            subtitle = stringResource(R.string.mode_browser_subtitle),
            selected = browserSelected,
            onClick = { onModeSelected(CarMode.BROWSER) },
            modifier = Modifier.weight(browserWeight)
        )
        ModeSwitcherTile(
            title = stringResource(R.string.mode_mirror),
            subtitle = stringResource(R.string.mode_mirror_subtitle),
            selected = !browserSelected,
            onClick = { onModeSelected(CarMode.MIRROR) },
            modifier = Modifier.weight(mirrorWeight)
        )
    }
}

@Composable
private fun ModeSwitcherTile(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val radius by animateDpAsState(if (selected) 41.dp else 22.dp, tween(300), label = "mode_r")
    val bg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.inverseSurface
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        animationSpec = tween(300),
        label = "mode_bg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.inverseOnSurface
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(300),
        label = "mode_fg"
    )

    Surface(
        onClick = onClick,
        color = bg,
        contentColor = fg,
        shape = RoundedCornerShape(radius),
        modifier = modifier
            .height(82.dp)
            .semantics { this.selected = selected }
    ) {
        Column(
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private sealed interface PinnedTileItem {
    data class Site(val bookmark: Bookmark, val index: Int) : PinnedTileItem
    data object Add : PinnedTileItem
}

@Composable
private fun BrowserPanel(
    bookmarks: List<Bookmark>,
    onOpenBookmark: (Bookmark) -> Unit,
    onOpenAddSiteSheet: () -> Unit,
    onOpenSendSiteSheet: () -> Unit,
    onOpenEditPinnedSheet: () -> Unit
) {
    val items = buildList {
        bookmarks.forEachIndexed { index, bookmark ->
            add(PinnedTileItem.Site(bookmark, index))
        }
        add(PinnedTileItem.Add)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 6.dp)
    ) {
        // Pinned header + Edit link
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .padding(start = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.browser_bookmarks_label),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .defaultMinSize(minHeight = 44.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .clickable(role = Role.Button, onClick = onOpenEditPinnedSheet)
                    .padding(horizontal = 12.dp)
            ) {
                Text(
                    text = stringResource(R.string.browser_edit_bookmarks),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // 2-column grid of pinned sites + Add site
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rowItems.forEach { item ->
                        when (item) {
                            is PinnedTileItem.Site -> PinnedSiteTile(
                                bookmark = item.bookmark,
                                index = item.index,
                                onClick = { onOpenBookmark(item.bookmark) },
                                modifier = Modifier.weight(1f)
                            )

                            PinnedTileItem.Add -> AddSiteTile(
                                onClick = onOpenAddSiteSheet,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    if (rowItems.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // Full-pill address bar trigger
        Surface(
            onClick = onOpenSendSiteSheet,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            shape = RoundedCornerShape(30.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
                .height(60.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 22.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.browser_address_prompt),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                ) {
                    AutoMirroredArrowForwardIcon(
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PinnedSiteTile(
    bookmark: Bookmark,
    index: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val style = bookmarkBadgeStyle(bookmark, index)

    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(22.dp),
        modifier = modifier.height(68.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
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
            Text(
                text = bookmark.title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight(560)),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AddSiteTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(22.dp),
        modifier = modifier.height(68.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
            ) {
                Text(
                    text = "+",
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = stringResource(R.string.browser_add_site),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight(560)),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MirrorPanel(
    mirrorState: MirrorState,
    aspectMode: AspectMode,
    keepAwakeDimEnabled: Boolean,
    hasOverlayPermission: Boolean,
    isAccessibilityEnabled: Boolean,
    onStartMirroring: () -> Unit,
    onStopMirroring: () -> Unit,
    onAspectModeSelected: (AspectMode) -> Unit,
    onKeepAwakeDimChanged: (Boolean) -> Unit,
    onOpenKeepAwakeSheet: () -> Unit,
    onOpenTouchControlSheet: () -> Unit
) {
    val isLive = mirrorState == MirrorState.ACTIVE
    val ctaRadius by animateDpAsState(if (isLive) 22.dp else 32.dp, tween(300), label = "cta_r")
    val ctaBg by animateColorAsState(
        targetValue = if (isLive) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.primary,
        animationSpec = tween(260),
        label = "cta_bg"
    )
    val ctaFg by animateColorAsState(
        targetValue = if (isLive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimary,
        animationSpec = tween(260),
        label = "cta_fg"
    )
    val ctaText = when (mirrorState) {
        MirrorState.ACTIVE -> stringResource(R.string.mirror_stop_button)
        MirrorState.STOPPED_BY_LOCK -> stringResource(R.string.mirror_start_again_button)
        MirrorState.STOPPED -> stringResource(R.string.mirror_start_button)
    }

    val awakeSubtitle = when {
        !hasOverlayPermission -> stringResource(R.string.mirror_awake_sub_no_perm)
        keepAwakeDimEnabled -> stringResource(R.string.mirror_awake_sub_on)
        else -> stringResource(R.string.mirror_awake_sub_off)
    }

    val touchSubtitle = if (isAccessibilityEnabled) {
        stringResource(R.string.mirror_touch_sub_on)
    } else {
        stringResource(R.string.mirror_touch_sub_off)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 14.dp)
    ) {
        // Hero CTA
        Surface(
            onClick = if (isLive) onStopMirroring else onStartMirroring,
            color = ctaBg,
            contentColor = ctaFg,
            shape = RoundedCornerShape(ctaRadius),
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Text(
                    text = ctaText,
                    fontSize = 18.sp,
                    fontWeight = FontWeight(650),
                    color = ctaFg
                )
            }
        }

        // Grouped settings block (24dp outer clip, 2dp gap, 4dp inner rows)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
                .clip(RoundedCornerShape(24.dp)),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // Row 1: Picture Fit / Fill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 64.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(start = 18.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.mirror_picture_label),
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight(560)),
                    color = MaterialTheme.colorScheme.onSurface
                )

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    MorphingPillOption(
                        label = stringResource(R.string.mirror_aspect_fit),
                        selected = aspectMode == AspectMode.FIT,
                        onClick = { onAspectModeSelected(AspectMode.FIT) }
                    )
                    MorphingPillOption(
                        label = stringResource(R.string.mirror_aspect_fill),
                        selected = aspectMode == AspectMode.FILL,
                        onClick = { onAspectModeSelected(AspectMode.FILL) }
                    )
                }
            }

            // Row 2: Keep awake and dim
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 68.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(start = 18.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.mirror_awake_title),
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight(560)),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = awakeSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (hasOverlayPermission) {
                    CompactPillSwitch(
                        checked = keepAwakeDimEnabled,
                        contentDescriptionText = stringResource(R.string.mirror_awake_title),
                        onCheckedChange = onKeepAwakeDimChanged
                    )
                } else {
                    Surface(
                        onClick = onOpenKeepAwakeSheet,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.height(44.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 18.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.mirror_allow_button),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            // Row 3: Car touch control
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 68.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .clickable(role = Role.Button, onClick = onOpenTouchControlSheet)
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.mirror_touch_title),
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight(560)),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = touchSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                AutoMirroredChevronForwardIcon(
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun MorphingPillOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val radius by animateDpAsState(if (selected) 22.dp else 10.dp, tween(250), label = "seg_r")
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = tween(250),
        label = "seg_bg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        animationSpec = tween(250),
        label = "seg_fg"
    )

    Surface(
        onClick = onClick,
        color = bg,
        contentColor = fg,
        shape = RoundedCornerShape(radius),
        modifier = Modifier
            .height(44.dp)
            .widthIn(min = 68.dp)
            .semantics { this.selected = selected }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = fg
            )
        }
    }
}

@Composable
private fun CompactPillSwitch(
    checked: Boolean,
    contentDescriptionText: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val trackBg by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        animationSpec = tween(220),
        label = "switch_track"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.surface,
        animationSpec = tween(220),
        label = "switch_thumb"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(52.dp)
            .height(44.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(role = Role.Switch) { onCheckedChange(!checked) }
            .semantics {
                contentDescription = contentDescriptionText
                stateDescription = if (checked) "On" else "Off"
            }
    ) {
        Row(
            modifier = Modifier
                .width(52.dp)
                .height(32.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(trackBg)
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (checked) Arrangement.End else Arrangement.Start
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(thumbColor)
            )
        }
    }
}
