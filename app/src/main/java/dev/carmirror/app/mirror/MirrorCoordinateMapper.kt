package dev.carmirror.app.mirror

import dev.carmirror.app.data.AspectMode

data class PhonePoint(val x: Float, val y: Float)

data class PhoneDelta(val dx: Float, val dy: Float)

data class ViewportMapping(
    val sourceWidth: Int,
    val sourceHeight: Int,
    val destWidth: Int,
    val destHeight: Int,
    val aspectMode: AspectMode,
    val glScaleX: Float,
    val glScaleY: Float,
    val contentLeft: Float,
    val contentTop: Float,
    val contentRight: Float,
    val contentBottom: Float
) {
    val contentWidth: Float get() = (contentRight - contentLeft).coerceAtLeast(1f)
    val contentHeight: Float get() = (contentBottom - contentTop).coerceAtLeast(1f)

    fun mapCarToPhone(carX: Float, carY: Float): PhonePoint? {
        if (sourceWidth <= 0 || sourceHeight <= 0 || destWidth <= 0 || destHeight <= 0) {
            return null
        }

        if (aspectMode == AspectMode.FIT) {
            if (carX < contentLeft || carX > contentRight || carY < contentTop || carY > contentBottom) {
                return null
            }
        }

        val normX = ((carX - contentLeft) / contentWidth).coerceIn(0f, 1f)
        val normY = ((carY - contentTop) / contentHeight).coerceIn(0f, 1f)
        return PhonePoint(
            x = normX * sourceWidth,
            y = normY * sourceHeight
        )
    }

    fun mapCarDeltaToPhoneDelta(dx: Float, dy: Float): PhoneDelta {
        if (sourceWidth <= 0 || sourceHeight <= 0) return PhoneDelta(0f, 0f)
        return PhoneDelta(
            dx = dx * (sourceWidth / contentWidth),
            dy = dy * (sourceHeight / contentHeight)
        )
    }
}

object MirrorCoordinateMapper {

    fun compute(
        sourceWidth: Int,
        sourceHeight: Int,
        destWidth: Int,
        destHeight: Int,
        aspectMode: AspectMode
    ): ViewportMapping {
        if (sourceWidth <= 0 || sourceHeight <= 0 || destWidth <= 0 || destHeight <= 0) {
            return ViewportMapping(
                sourceWidth = sourceWidth,
                sourceHeight = sourceHeight,
                destWidth = destWidth,
                destHeight = destHeight,
                aspectMode = aspectMode,
                glScaleX = 1f,
                glScaleY = 1f,
                contentLeft = 0f,
                contentTop = 0f,
                contentRight = destWidth.toFloat(),
                contentBottom = destHeight.toFloat()
            )
        }

        val srcAspect = sourceWidth.toFloat() / sourceHeight.toFloat()
        val dstAspect = destWidth.toFloat() / destHeight.toFloat()

        val glScaleX: Float
        val glScaleY: Float

        when (aspectMode) {
            AspectMode.FIT -> {
                if (srcAspect > dstAspect) {
                    glScaleX = 1f
                    glScaleY = dstAspect / srcAspect
                } else {
                    glScaleX = srcAspect / dstAspect
                    glScaleY = 1f
                }
            }

            AspectMode.FILL -> {
                if (srcAspect > dstAspect) {
                    glScaleX = srcAspect / dstAspect
                    glScaleY = 1f
                } else {
                    glScaleX = 1f
                    glScaleY = dstAspect / srcAspect
                }
            }
        }

        val renderedWidth = destWidth * glScaleX
        val renderedHeight = destHeight * glScaleY
        val left = (destWidth - renderedWidth) / 2f
        val top = (destHeight - renderedHeight) / 2f

        return ViewportMapping(
            sourceWidth = sourceWidth,
            sourceHeight = sourceHeight,
            destWidth = destWidth,
            destHeight = destHeight,
            aspectMode = aspectMode,
            glScaleX = glScaleX,
            glScaleY = glScaleY,
            contentLeft = left,
            contentTop = top,
            contentRight = left + renderedWidth,
            contentBottom = top + renderedHeight
        )
    }
}
