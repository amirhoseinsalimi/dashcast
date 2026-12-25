package dev.carmirror.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.carmirror.app.data.Bookmark
import java.net.URI
import kotlin.math.abs

data class BookmarkBadgeStyle(
    val mark: String,
    val background: Color,
    val foreground: Color,
    val shape: Shape
)

private val CustomBadgeColors = listOf(
    Color(0xFF4C6B8A),
    Color(0xFF7A5A8E),
    Color(0xFF2D6A6A),
    Color(0xFF8C5A3C),
    Color(0xFF53683B),
    Color(0xFF45557A)
)

private val CustomBadgeShapes = listOf(
    RoundedCornerShape(16.dp),
    CircleShape,
    RoundedCornerShape(10.dp)
)

fun bookmarkBadgeStyle(bookmark: Bookmark, index: Int): BookmarkBadgeStyle {
    val host = extractHost(bookmark.url).lowercase()
    val mark = bookmark.title.trim().firstOrNull()?.uppercase()
        ?: host.firstOrNull()?.uppercase()
        ?: "W"

    return when {
        "youtube" in host -> BookmarkBadgeStyle(
            mark = mark,
            background = Color(0xFFC8372D),
            foreground = Color.White,
            shape = RoundedCornerShape(16.dp)
        )
        "google" in host -> BookmarkBadgeStyle(
            mark = mark,
            background = Color(0xFF2F6B4F),
            foreground = Color.White,
            shape = CircleShape
        )
        "wikipedia" in host -> BookmarkBadgeStyle(
            mark = mark,
            background = Color(0xFF3B3E46),
            foreground = Color.White,
            shape = RoundedCornerShape(8.dp)
        )
        else -> {
            val hash = abs(host.hashCode() + index)
            BookmarkBadgeStyle(
                mark = mark,
                background = CustomBadgeColors[hash % CustomBadgeColors.size],
                foreground = Color.White,
                shape = CustomBadgeShapes[hash % CustomBadgeShapes.size]
            )
        }
    }
}

fun extractHost(url: String): String {
    return runCatching {
        val host = URI(url).host
        host?.removePrefix("www.")?.removePrefix("m.") ?: url
    }.getOrDefault(url)
}

fun extractBookmarkTitle(url: String): String {
    val host = extractHost(url)
    val base = host.substringBefore('.').ifBlank { "Site" }
    return base.replaceFirstChar { it.uppercaseChar() }
}

/**
 * Crisp 24x24 stroke icons matching the design foundations (2dp stroke, round caps/joins).
 */
@Composable
fun SlidersIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val stroke = Stroke(width = 2f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawLine(tint, Offset(4f * sx, 8f * sy), Offset(13f * sx, 8f * sy), strokeWidth = 2f * sx, cap = StrokeCap.Round)
        drawLine(tint, Offset(19f * sx, 8f * sy), Offset(20f * sx, 8f * sy), strokeWidth = 2f * sx, cap = StrokeCap.Round)
        drawLine(tint, Offset(4f * sx, 16f * sy), Offset(5f * sx, 16f * sy), strokeWidth = 2f * sx, cap = StrokeCap.Round)
        drawLine(tint, Offset(11f * sx, 16f * sy), Offset(20f * sx, 16f * sy), strokeWidth = 2f * sx, cap = StrokeCap.Round)
        drawCircle(tint, radius = 2.6f * sx, center = Offset(16f * sx, 8f * sy), style = stroke)
        drawCircle(tint, radius = 2.6f * sx, center = Offset(8f * sx, 16f * sy), style = stroke)
    }
}

@Composable
fun AutoMirroredArrowForwardIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(
        modifier = modifier.graphicsLayer { scaleX = if (isRtl) -1f else 1f }
    ) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val stroke = Stroke(width = 2.2f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawLine(tint, Offset(5f * sx, 12f * sy), Offset(19f * sx, 12f * sy), strokeWidth = 2.2f * sx, cap = StrokeCap.Round)
        val head = Path().apply {
            moveTo(13f * sx, 6f * sy)
            lineTo(19f * sx, 12f * sy)
            lineTo(13f * sx, 18f * sy)
        }
        drawPath(head, tint, style = stroke)
    }
}

@Composable
fun AutoMirroredArrowBackIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(
        modifier = modifier.graphicsLayer { scaleX = if (isRtl) -1f else 1f }
    ) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val stroke = Stroke(width = 2f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawLine(tint, Offset(19f * sx, 12f * sy), Offset(5f * sx, 12f * sy), strokeWidth = 2f * sx, cap = StrokeCap.Round)
        val head = Path().apply {
            moveTo(11f * sx, 6f * sy)
            lineTo(5f * sx, 12f * sy)
            lineTo(11f * sx, 18f * sy)
        }
        drawPath(head, tint, style = stroke)
    }
}

@Composable
fun AutoMirroredChevronForwardIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(
        modifier = modifier.graphicsLayer { scaleX = if (isRtl) -1f else 1f }
    ) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val stroke = Stroke(width = 2f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val path = Path().apply {
            moveTo(9f * sx, 5f * sy)
            lineTo(16f * sx, 12f * sy)
            lineTo(9f * sx, 19f * sy)
        }
        drawPath(path, tint, style = stroke)
    }
}

@Composable
fun ChevronDownIcon(
    tint: Color,
    rotated: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier.graphicsLayer { rotationZ = if (rotated) 180f else 0f }
    ) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val stroke = Stroke(width = 2f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val path = Path().apply {
            moveTo(6f * sx, 9f * sy)
            lineTo(12f * sx, 15f * sy)
            lineTo(18f * sx, 9f * sy)
        }
        drawPath(path, tint, style = stroke)
    }
}

@Composable
fun CheckStrokeIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val stroke = Stroke(width = 2.2f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val path = Path().apply {
            moveTo(5f * sx, 12.5f * sy)
            lineTo(9.5f * sx, 17f * sy)
            lineTo(19f * sx, 7.5f * sy)
        }
        drawPath(path, tint, style = stroke)
    }
}

@Composable
fun CloseStrokeIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        drawLine(tint, Offset(6f * sx, 6f * sy), Offset(18f * sx, 18f * sy), strokeWidth = 2f * sx, cap = StrokeCap.Round)
        drawLine(tint, Offset(18f * sx, 6f * sy), Offset(6f * sx, 18f * sy), strokeWidth = 2f * sx, cap = StrokeCap.Round)
    }
}

@Composable
fun DragHandleStrokeIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        drawLine(tint, Offset(5f * sx, 9f * sy), Offset(19f * sx, 9f * sy), strokeWidth = 2f * sx, cap = StrokeCap.Round)
        drawLine(tint, Offset(5f * sx, 15f * sy), Offset(19f * sx, 15f * sy), strokeWidth = 2f * sx, cap = StrokeCap.Round)
    }
}

@Composable
fun LockStrokeIcon(
    tint: Color,
    strokeWidth: Float = 2.2f,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val stroke = Stroke(width = strokeWidth * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawRoundRect(
            color = tint,
            topLeft = Offset(5f * sx, 11f * sy),
            size = Size(14f * sx, 9f * sy),
            cornerRadius = CornerRadius(2.5f * sx, 2.5f * sy),
            style = stroke
        )
        val shackle = Path().apply {
            moveTo(8f * sx, 11f * sy)
            lineTo(8f * sx, 8f * sy)
            cubicTo(8f * sx, 4.8f * sy, 16f * sx, 4.8f * sy, 16f * sx, 8f * sy)
            lineTo(16f * sx, 11f * sy)
        }
        drawPath(shackle, tint, style = stroke)
    }
}
