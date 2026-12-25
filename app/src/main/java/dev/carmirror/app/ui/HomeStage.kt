package dev.carmirror.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.carmirror.app.R
import dev.carmirror.app.data.AspectMode
import dev.carmirror.app.data.Bookmark
import dev.carmirror.app.data.CarConnectionState
import dev.carmirror.app.data.CarMode
import dev.carmirror.app.data.MirrorState
import dev.carmirror.app.ui.theme.LocalCarMirrorColors

enum class StageStatus {
    OFF,
    WAITING,
    BROWSER,
    READY,
    MIRROR,
    PAUSED
}

fun resolveStageStatus(
    connectionState: CarConnectionState,
    activeMode: CarMode,
    mirrorState: MirrorState
): StageStatus {
    return when {
        mirrorState == MirrorState.ACTIVE -> StageStatus.MIRROR
        connectionState == CarConnectionState.DISCONNECTED -> StageStatus.OFF
        connectionState == CarConnectionState.CONNECTED_LOCKED -> StageStatus.WAITING
        activeMode == CarMode.BROWSER -> StageStatus.BROWSER
        mirrorState == MirrorState.STOPPED_BY_LOCK -> StageStatus.PAUSED
        else -> StageStatus.READY
    }
}

@Composable
fun HeroStageHeader(
    stageStatus: StageStatus,
    currentUrl: String,
    bookmarks: List<Bookmark>,
    aspectMode: AspectMode,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalCarMirrorColors.current
    val isLive = stageStatus == StageStatus.BROWSER || stageStatus == StageStatus.MIRROR
    val isNeeds = stageStatus == StageStatus.WAITING || stageStatus == StageStatus.PAUSED

    val targetStageBg = when {
        isLive -> ext.stageLiveBg
        isNeeds -> ext.stageNeedsBg
        else -> ext.stageIdleBg
    }
    val targetStageFg = when {
        isLive -> ext.stageLiveFg
        isNeeds -> ext.stageNeedsFg
        else -> ext.stageIdleFg
    }
    val targetDotColor = when {
        isLive -> ext.stageLiveDot
        isNeeds -> ext.stageNeedsDot
        stageStatus == StageStatus.READY -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outline
    }
    val targetRailColor = when {
        isLive || stageStatus == StageStatus.READY -> ext.previewRailLive
        isNeeds -> ext.previewRailAmber
        else -> ext.previewRailInactive
    }

    val stageBg by animateColorAsState(targetStageBg, tween(360), label = "stage_bg")
    val stageFg by animateColorAsState(targetStageFg, tween(360), label = "stage_fg")
    val dotColor by animateColorAsState(targetDotColor, tween(300), label = "stage_dot")
    val dotRadius by animateDpAsState(if (isLive) 3.dp else 5.dp, tween(250), label = "stage_dot_r")
    val railColor by animateColorAsState(targetRailColor, tween(300), label = "rail_on")

    val currentDomain = extractHost(currentUrl)
    val matchedSiteName = bookmarks.firstOrNull { extractHost(it.url).equals(currentDomain, ignoreCase = true) }?.title
        ?: extractBookmarkTitle(currentUrl)

    val chipText = when (stageStatus) {
        StageStatus.OFF -> stringResource(R.string.stage_chip_off)
        StageStatus.WAITING -> stringResource(R.string.stage_chip_waiting)
        StageStatus.BROWSER, StageStatus.MIRROR -> stringResource(R.string.stage_chip_live)
        StageStatus.READY -> stringResource(R.string.stage_chip_ready)
        StageStatus.PAUSED -> stringResource(R.string.stage_chip_paused)
    }

    val headlineText = when (stageStatus) {
        StageStatus.OFF -> stringResource(R.string.stage_head_off)
        StageStatus.WAITING -> stringResource(R.string.stage_head_waiting)
        StageStatus.BROWSER -> matchedSiteName
        StageStatus.READY -> stringResource(R.string.stage_head_ready)
        StageStatus.MIRROR -> stringResource(R.string.stage_head_mirror)
        StageStatus.PAUSED -> stringResource(R.string.stage_head_paused)
    }

    val subtitleText = when (stageStatus) {
        StageStatus.OFF -> stringResource(R.string.stage_sub_off)
        StageStatus.WAITING -> stringResource(R.string.stage_sub_waiting)
        StageStatus.BROWSER -> stringResource(R.string.stage_sub_browser)
        StageStatus.READY -> stringResource(R.string.stage_sub_ready)
        StageStatus.MIRROR -> stringResource(R.string.stage_sub_mirror)
        StageStatus.PAUSED -> stringResource(R.string.stage_sub_paused)
    }

    val settingsLabel = stringResource(R.string.settings_title)

    Surface(
        color = stageBg,
        contentColor = stageFg,
        shape = RoundedCornerShape(bottomStart = 44.dp, bottomEnd = 44.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 24.dp)
        ) {
            // Top bar: status chip + Settings icon
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(dotRadius))
                            .background(dotColor)
                    )
                    Text(
                        text = chipText,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = stageFg
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .offset(x = 12.dp)
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(
                            role = Role.Button,
                            onClickLabel = settingsLabel,
                            onClick = onOpenSettings
                        )
                        .semantics { contentDescription = settingsLabel }
                ) {
                    SlidersIcon(
                        tint = stageFg,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Text(
                text = headlineText,
                style = MaterialTheme.typography.headlineLarge,
                color = stageFg,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp)
            )

            Text(
                text = subtitleText,
                style = MaterialTheme.typography.bodyMedium,
                color = stageFg,
                modifier = Modifier
                    .padding(top = 2.dp, bottom = 14.dp)
                    .defaultMinSize(minHeight = 42.dp)
            )

            CarHeadUnitPreview(
                stageStatus = stageStatus,
                domain = currentDomain,
                aspectMode = aspectMode,
                railOnColor = railColor
            )
        }
    }
}

@Composable
fun CarHeadUnitPreview(
    stageStatus: StageStatus,
    domain: String,
    aspectMode: AspectMode,
    railOnColor: Color,
    modifier: Modifier = Modifier
) {
    val ext = LocalCarMirrorColors.current
    val previewAlt = stringResource(R.string.stage_preview_description)

    // The car head unit layout stays LTR regardless of app language.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .height(178.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(ext.previewBezel)
                .padding(8.dp)
                .semantics { contentDescription = previewAlt },
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Android Auto left rail
            Column(
                modifier = Modifier
                    .width(30.dp)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(ext.previewRailInactive)
                )
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(ext.previewRailInactive)
                )
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(railOnColor)
                )
            }

            // Inner head unit screen
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(19.dp))
                    .background(ext.previewScreen)
            ) {
                AnimatedContent(
                    targetState = stageStatus,
                    transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(200)) },
                    label = "preview_state"
                ) { status ->
                    when (status) {
                        StageStatus.OFF -> PreviewOffIllustration()
                        StageStatus.WAITING -> PreviewWaitingIllustration()
                        StageStatus.BROWSER -> PreviewBrowserIllustration(domain = domain)
                        StageStatus.READY -> PreviewPhoneIllustration(aspectMode = aspectMode, dimmed = true)
                        StageStatus.MIRROR -> PreviewPhoneIllustration(aspectMode = aspectMode, dimmed = false)
                        StageStatus.PAUSED -> PreviewPausedIllustration()
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewOffIllustration() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val sx = size.width / 312f
        val sy = size.height / 162f
        val midY = 81f * sy
        val cableColor = Color(0xFF5B5F69)
        val prongColor = Color(0xFF9A9EA8)

        // Left USB plug
        drawLine(cableColor, Offset(-10f * sx, midY), Offset(96f * sx, midY), strokeWidth = 7f * sy, cap = StrokeCap.Round)
        drawRoundRect(
            color = cableColor,
            topLeft = Offset(96f * sx, 60f * sy),
            size = Size(46f * sx, 42f * sy),
            cornerRadius = CornerRadius(11f * sx, 11f * sy)
        )
        drawLine(prongColor, Offset(142f * sx, 72f * sy), Offset(156f * sx, 72f * sy), strokeWidth = 7f * sy, cap = StrokeCap.Round)
        drawLine(prongColor, Offset(142f * sx, 90f * sy), Offset(156f * sx, 90f * sy), strokeWidth = 7f * sy, cap = StrokeCap.Round)

        // Right USB socket
        drawLine(cableColor, Offset(322f * sx, midY), Offset(222f * sx, midY), strokeWidth = 7f * sy, cap = StrokeCap.Round)
        drawRoundRect(
            color = cableColor,
            topLeft = Offset(190f * sx, 56f * sy),
            size = Size(32f * sx, 50f * sy),
            cornerRadius = CornerRadius(12f * sx, 12f * sy)
        )
    }
}

@Composable
private fun PreviewWaitingIllustration() {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(9.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .width(150.dp)
                    .height(9.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF8B8F99))
            )
            Box(
                modifier = Modifier
                    .width(104.dp)
                    .height(9.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF4A4D55))
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .clip(RoundedCornerShape(28.dp))
                .background(Color(0x38FFC65C))
                .padding(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(112.dp)
                    .height(40.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFFFFC65C))
            )
        }
    }
}

@Composable
private fun PreviewBrowserIllustration(domain: String) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp)
                .background(Color(0xFF282B31))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LockStrokeIcon(
                tint = Color(0xFFF1F1F4),
                strokeWidth = 2.4f,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = domain,
                color = Color(0xFFF1F1F4),
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Scenic video player card
            Box(
                modifier = Modifier
                    .weight(1.75f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFF6B26B))
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val sx = size.width / 180f
                    val sy = size.height / 112f

                    // Sun
                    drawCircle(
                        color = Color(0xFFFFF1D0),
                        radius = 20f * minOf(sx, sy),
                        center = Offset(128f * sx, 44f * sy)
                    )

                    // Mid mountain
                    val mountain1 = Path().apply {
                        moveTo(0f, 78f * sy)
                        lineTo(44f * sx, 40f * sy)
                        lineTo(78f * sx, 68f * sy)
                        lineTo(106f * sx, 50f * sy)
                        lineTo(180f * sx, 96f * sy)
                        lineTo(180f * sx, 112f * sy)
                        lineTo(0f, 112f * sy)
                        close()
                    }
                    drawPath(mountain1, Color(0xFFB5524A))

                    // Foreground ridge
                    val mountain2 = Path().apply {
                        moveTo(0f, 96f * sy)
                        lineTo(60f * sx, 72f * sy)
                        lineTo(110f * sx, 92f * sy)
                        lineTo(180f * sx, 78f * sy)
                        lineTo(180f * sx, 112f * sy)
                        lineTo(0f, 112f * sy)
                        close()
                    }
                    drawPath(mountain2, Color(0xFF5E2B45))

                    // Play button circle + triangle
                    drawCircle(
                        color = Color(0xB80B0C0E),
                        radius = 21f * minOf(sx, sy),
                        center = Offset(90f * sx, 56f * sy)
                    )
                    val play = Path().apply {
                        moveTo(84f * sx, 46f * sy)
                        lineTo(84f * sx, 66f * sy)
                        lineTo(101f * sx, 56f * sy)
                        close()
                    }
                    drawPath(play, Color.White)
                }
            }

            // Up-next sidebar thumbnails
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF4C6B8A))
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF7A6A9B))
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF5F7F73))
                )
            }
        }
    }
}

@Composable
private fun PreviewPhoneIllustration(
    aspectMode: AspectMode,
    dimmed: Boolean
) {
    val isFill = aspectMode == AspectMode.FILL
    val alpha by animateFloatAsState(if (dimmed) 0.45f else 1f, tween(300), label = "phone_alpha")
    val widthFraction by animateFloatAsState(if (isFill) 1f else 0.28f, tween(350), label = "phone_w")
    val verticalPadding by animateDpAsState(if (isFill) 0.dp else 6.dp, tween(350), label = "phone_vpad")
    val cornerRadius by animateDpAsState(if (isFill) 0.dp else 13.dp, tween(350), label = "phone_r")
    val innerPadding by animateDpAsState(if (isFill) 12.dp else 7.dp, tween(350), label = "phone_inpad")

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .alpha(alpha)
            .padding(vertical = verticalPadding)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(widthFraction)
                .fillMaxHeight()
                .clip(RoundedCornerShape(cornerRadius))
                .background(Color(0xFFE9E6F4))
                .padding(innerPadding),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.32f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF6C8CFF))
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.68f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(7.dp)).background(Color(0xFFFFB65C)))
                    Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(7.dp)).background(Color(0xFF4FB7A5)))
                    Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(7.dp)).background(Color(0xFFEF7C8E)))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(7.dp)).background(Color(0xFFB79CED)))
                    Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(7.dp)).background(Color(0xFF5AA9E6)))
                    Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(7.dp)).background(Color(0xFF8C93A8)))
                }
            }
        }
    }
}

@Composable
private fun PreviewPausedIllustration() {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize()
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(68.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFFFFC65C))
        ) {
            LockStrokeIcon(
                tint = Color(0xFF271900),
                strokeWidth = 2.2f,
                modifier = Modifier.size(32.dp)
            )
        }
    }
}
