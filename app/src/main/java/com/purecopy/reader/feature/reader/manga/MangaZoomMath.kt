package com.purecopy.reader.feature.reader.manga

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlin.math.min
import kotlin.math.roundToInt

internal const val MAX_MANGA_ZOOM = 4f
private const val MIN_ZOOM_EPSILON = 1.001f

/** Size of the image after [androidx.compose.ui.layout.ContentScale.Fit] inside the viewport. */
internal fun fittedImageSize(viewport: Size, image: Size): Size {
    if (image.width <= 0f || image.height <= 0f ||
        viewport.width <= 0f || viewport.height <= 0f
    ) {
        return viewport
    }
    val fit = min(viewport.width / image.width, viewport.height / image.height)
    return Size(image.width * fit, image.height * fit)
}

/**
 * Size of the image after [androidx.compose.ui.layout.ContentScale.FillWidth].
 * The height comes from the image aspect ratio; the fallback is used until it loads.
 */
internal fun fillWidthImageSize(viewport: Size, image: Size): Size {
    if (viewport.width <= 0f) return viewport
    val height = if (image.width > 0f && image.height > 0f) {
        viewport.width * image.height / image.width
    } else {
        viewport.height
    }
    return Size(viewport.width, height)
}

/** Maximum translation on each axis before the scaled content leaves the viewport. */
internal fun maxMangaPan(viewport: Size, content: Size, scale: Float): Offset {
    val maxX = ((content.width * scale - viewport.width) / 2f).coerceAtLeast(0f)
    val maxY = ((content.height * scale - viewport.height) / 2f).coerceAtLeast(0f)
    return Offset(maxX, maxY)
}

internal fun clampMangaPan(offset: Offset, viewport: Size, content: Size, scale: Float): Offset {
    val max = maxMangaPan(viewport, content, scale)
    return Offset(
        offset.x.coerceIn(-max.x, max.x),
        offset.y.coerceIn(-max.y, max.y),
    )
}

/**
 * Applies a pinch/double-tap zoom around [centroid] and returns the clamped
 * scale/translation pair. The content point under the centroid stays under it
 * (before [pan] moves that centroid), which is what makes pinch-to-zoom feel
 * anchored to the fingers instead of jumping toward the screen center.
 */
internal fun zoomMangaOffset(
    oldOffset: Offset,
    oldScale: Float,
    newScale: Float,
    centroid: Offset,
    viewport: Size,
    content: Size,
    pan: Offset = Offset.Zero,
): Pair<Float, Offset> {
    val scale = newScale.coerceIn(1f, MAX_MANGA_ZOOM)
    if (scale <= MIN_ZOOM_EPSILON) return 1f to Offset.Zero

    val center = Offset(viewport.width / 2f, viewport.height / 2f)
    val pivot = centroid - center
    val appliedZoom = scale / oldScale
    val candidate = (oldOffset - pivot) * appliedZoom + pivot + pan
    return scale to clampMangaPan(candidate, viewport, content, scale)
}

/**
 * Horizontal offset for the whole-webtoon-strip zoom. The strip is centered
 * in the viewport, so [oldOffsetX]/[newOffsetX] are 0 when centered and
 * +/- (scaledWidth - viewportWidth) / 2 at the edges.
 */
internal fun stripOffsetAfterZoom(
    oldOffsetX: Float,
    oldScale: Float,
    newScale: Float,
    centroidX: Float,
    panX: Float,
    viewportWidth: Float,
): Float {
    val scale = newScale.coerceIn(1f, MAX_MANGA_ZOOM)
    if (scale <= MIN_ZOOM_EPSILON) return 0f

    val oldExtent = viewportWidth * (oldScale - 1f) / 2f
    val newExtent = viewportWidth * (scale - 1f) / 2f
    val contentLeftOld = -oldExtent + oldOffsetX
    val contentX = centroidX - contentLeftOld
    val ratio = scale / oldScale
    val contentLeftNew = centroidX + panX - contentX * ratio
    val candidate = contentLeftNew + newExtent
    return candidate.coerceIn(-newExtent, newExtent)
}

/**
 * Scroll offset for [androidx.compose.foundation.lazy.LazyListState.requestScrollToItem]
 * after the strip scale changes, keeping the anchor under the fingers.
 */
internal fun stripScrollOffsetAfterZoom(
    deltaInItem: Float,
    itemScaleRatio: Float,
    targetY: Float,
): Int = (deltaInItem * itemScaleRatio - targetY).roundToInt()
