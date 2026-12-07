package com.purecopy.reader

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.purecopy.reader.feature.reader.manga.clampMangaPan
import com.purecopy.reader.feature.reader.manga.fillWidthImageSize
import com.purecopy.reader.feature.reader.manga.fittedImageSize
import com.purecopy.reader.feature.reader.manga.maxMangaPan
import com.purecopy.reader.feature.reader.manga.stripOffsetAfterZoom
import com.purecopy.reader.feature.reader.manga.stripScrollOffsetAfterZoom
import com.purecopy.reader.feature.reader.manga.zoomMangaOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class MangaZoomMathTest {

    @Test
    fun fitAndFillWidthContentSizesRespectAspectRatio() {
        val wide = Size(4000f, 2000f)
        val viewport = Size(1000f, 2000f)
        assertEquals(Size(1000f, 500f), fittedImageSize(viewport, wide))
        assertEquals(Size(1000f, 500f), fillWidthImageSize(viewport, wide))
    }

    @Test
    fun panBoundsFollowTheScaledImageAndViewport() {
        val viewport = Size(1000f, 2000f)
        val content = Size(1000f, 500f)
        assertEquals(Offset(500f, 0f), maxMangaPan(viewport, content, scale = 2f))
        assertEquals(Offset(-500f, 0f), clampMangaPan(Offset(-900f, 50f), viewport, content, 2f))
    }

    @Test
    fun pinchKeepsTheContentPointUnderTheCentroid() {
        // Content is 500x500 inside a 1000x1000 viewport, already at 2x.
        val viewport = Size(1000f, 1000f)
        val content = Size(500f, 500f)
        val centroid = Offset(250f, 500f) // 250px left of center
        val (scale, offset) = zoomMangaOffset(
            oldOffset = Offset.Zero,
            oldScale = 2f,
            newScale = 4f,
            centroid = centroid,
            viewport = viewport,
            content = content,
        )

        assertEquals(4f, scale, 0.001f)
        // screen = center + scale * contentPoint + offset; solving for the point
        // under the centroid before the gesture gives the invariant below.
        assertEquals(250f, offset.x, 0.001f)
        assertEquals(0f, offset.y, 0.001f)
    }

    @Test
    fun zoomingBackToMinimumResetsTranslation() {
        val (scale, offset) = zoomMangaOffset(
            oldOffset = Offset(120f, -80f),
            oldScale = 2f,
            newScale = 0.4f,
            centroid = Offset(600f, 300f),
            viewport = Size(1000f, 1000f),
            content = Size(1000f, 1000f),
        )
        assertEquals(1f, scale, 0.001f)
        assertEquals(Offset.Zero, offset)
    }

    @Test
    fun panIsClampedWhenTheImageIsSmallerThanTheViewport() {
        val viewport = Size(1000f, 1000f)
        val content = Size(800f, 800f)
        val (_, offset) = zoomMangaOffset(
            oldOffset = Offset.Zero,
            oldScale = 1f,
            newScale = 2f,
            centroid = Offset(500f, 500f),
            viewport = viewport,
            content = content,
            pan = Offset(300f, -300f),
        )
        assertEquals(Offset(300f, -300f), offset)
    }

    @Test
    fun stripZoomKeepsTheContentUnderTheCentroid() {
        val offset = stripOffsetAfterZoom(
            oldOffsetX = 0f,
            oldScale = 1f,
            newScale = 2f,
            centroidX = 250f,
            panX = 0f,
            viewportWidth = 1000f,
        )
        // 0 is centered; the content point under x=250 stays under x=250.
        assertEquals(250f, offset, 0.001f)
    }

    @Test
    fun stripZoomCanReachBothEdges() {
        val left = stripOffsetAfterZoom(
            oldOffsetX = 0f,
            oldScale = 1f,
            newScale = 2f,
            centroidX = 0f,
            panX = 0f,
            viewportWidth = 1000f,
        )
        val right = stripOffsetAfterZoom(
            oldOffsetX = 0f,
            oldScale = 1f,
            newScale = 2f,
            centroidX = 1000f,
            panX = 0f,
            viewportWidth = 1000f,
        )
        assertEquals(500f, left, 0.001f)
        assertEquals(-500f, right, 0.001f)
    }

    @Test
    fun stripPanMovesTheWholeStripWithTheFingers() {
        val offset = stripOffsetAfterZoom(
            oldOffsetX = -500f,
            oldScale = 2f,
            newScale = 2f,
            centroidX = 250f,
            panX = 50f,
            viewportWidth = 1000f,
        )
        assertEquals(-450f, offset, 0.001f)
    }

    @Test
    fun stripZoomClampsToTheRightEdge() {
        val offset = stripOffsetAfterZoom(
            oldOffsetX = 0f,
            oldScale = 1f,
            newScale = 2f,
            centroidX = 1000f,
            panX = 0f,
            viewportWidth = 1000f,
        )
        assertEquals(-500f, offset, 0.001f)
    }

    @Test
    fun stripScrollOffsetKeepsTheAnchorAtTheCentroid() {
        assertEquals(-100, stripScrollOffsetAfterZoom(deltaInItem = 100f, itemScaleRatio = 2f, targetY = 300f))
    }
}
