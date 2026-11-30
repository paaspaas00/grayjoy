package com.futo.platformplayer.compose.ui.screens

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class FullscreenPinchPanTest {
    private val viewport = Size(1000f, 600f)
    private fun assertNear(expected: Offset, actual: Offset) {
        assertEquals(expected.x, actual.x, .01f); assertEquals(expected.y, actual.y, .01f)
    }
    @Test fun pinchIsAnchoredUnderTheFingersInsteadOfThePlayerCenter() {
        val focus = Offset(800f, 180f)
        val result = VideoViewportTransform().transformed(PinchPanChange(focus,focus,2f,viewport), 5f/3f)
        assertEquals(2f,result.scale)
        assertNear(Offset(-300f,120f),result.offset)
        val center = Offset(500f,300f)
        assertNear(focus, center + (focus-center)*result.scale + result.offset)
    }
    @Test fun panAndZoomCanHappenTogetherWithoutLosingTheFocalPoint() {
        val old = VideoViewportTransform(1.8f,Offset(50f,-20f))
        val from = Offset(700f,220f)
        val to = from + Offset(-35f,40f)
        val result = old.transformed(PinchPanChange(from,to,1.2f,viewport),5f/3f)
        val center = Offset(500f,300f)
        val videoPoint = center + (from-center-old.offset)/old.scale
        assertNear(to, center + (videoPoint-center)*result.scale + result.offset)
    }
    @Test fun panClampsToTheFittedPictureAndUnpinchingResetsAllTranslation() {
        val size = fittedVideoSize(Size(800f,600f),16f/9f)
        assertEquals(Size(800f,450f),size)
        val current = VideoViewportTransform(2f,Offset(10_000f,-10_000f)).constrained(size)
        assertNear(Offset(400f,-225f),current.offset)
        val result = current.transformed(PinchPanChange(Offset(400f,300f),Offset(600f,500f),.1f,Size(800f,600f)),16f/9f)
        assertEquals(VideoViewportTransform(),result)
    }
    @Test fun oneTimesZoomCannotPanAndInvalidEventsCannotProduceInvalidTransforms() {
        assertEquals(VideoViewportTransform(),VideoViewportTransform().transformed(
            PinchPanChange(Offset(500f,300f),Offset(700f,400f),1f,viewport),5f/3f))
        val random = Random(7302)
        var value = VideoViewportTransform()
        repeat(10_000) {
            val zoom = when(it%100) { 0 -> Float.NaN; 1 -> Float.POSITIVE_INFINITY; else -> random.nextFloat()*3f }
            value = value.transformed(PinchPanChange(Offset(random.nextFloat()*1000, random.nextFloat()*600),
                Offset(random.nextFloat()*1000,random.nextFloat()*600),zoom,viewport),16f/9f)
            assertTrue(value.scale.isFinite() && value.scale in 1f..3f)
            assertTrue(value.offset.x.isFinite() && value.offset.y.isFinite())
            assertTrue(kotlin.math.abs(value.offset.x) <= viewport.width*(value.scale-1f)/2 + .01f)
            assertTrue(kotlin.math.abs(value.offset.y) <= viewport.height*(value.scale-1f)/2 + .01f)
        }
    }
}
