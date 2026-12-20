package com.futo.platformplayer.compose.ui.screens

import android.animation.ValueAnimator
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import kotlin.math.*

// Small vector scenes in a common 300 × 144 coordinate system. Motion is read in the
// draw pass, so animating an illustration never recomposes the settings list.
@Composable
internal fun PreferenceIllustration(page: PreferencePage, active: Boolean, modifier: Modifier) {
    PreferenceCanvas(modifier.testTag("prefs-art-${page.name}"), active, 300f) { phase ->
        backdrop(phase)
        when (page) {
            PreferencePage.Appearance -> swatches(phase)
            PreferencePage.Home -> newsFeed(phase)
            PreferencePage.Playback -> cinema(phase)
            PreferencePage.Gestures -> fingers(phase)
            PreferencePage.Quality -> magnifier(phase)
            PreferencePage.Audio -> headphones(phase)
            PreferencePage.Connections -> wireless(phase)
            PreferencePage.Privacy -> safe(phase)
            PreferencePage.Data -> backup(phase)
        }
    }
}

@Composable
internal fun PreferenceCanvas(modifier: Modifier, active: Boolean, width: Float,
    content: PreferenceDrawing.(Float) -> Unit) {
    var visible by remember { mutableStateOf(false) }
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val animate = active && visible && lifecycle.isAtLeast(Lifecycle.State.RESUMED) && ValueAnimator.areAnimatorsEnabled()
    val phase = if (animate) rememberInfiniteTransition(label = "preference-art").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(5400, easing = LinearEasing)), label = "scene")
    else rememberUpdatedState(.23f)
    val scheme = MaterialTheme.colorScheme
    val palette = remember(scheme) { PreferenceInk(scheme.primary, scheme.surfaceContainer.luminance() < .4f) }
    Canvas(modifier.onGloballyPositioned { visible = !it.boundsInWindow().isEmpty }) {
        scale(size.width / width, size.width / width, Offset.Zero) {
            PreferenceDrawing(this, palette).content(phase.value)
        }
    }
}

internal class PreferenceInk(primary: Color, dark: Boolean) {
    val ink = Color(0xff202842)
    val paper = Color(0xfffffdf7)
    val blue = lerp(Color(0xff8199ff), primary, .28f)
    val sky = lerp(Color(0xffd5e0ff), primary, .09f)
    val mint = Color(0xff67d8bd)
    val gold = Color(0xffffc15a)
    val coral = Color(0xffff8572)
    val haze = lerp(primary, if (dark) Color.White else Color.Transparent, .12f).copy(alpha = if (dark) .19f else .10f)
    val accent = if (dark) sky else ink
}

internal class PreferenceDrawing(val draw: DrawScope, palette: PreferenceInk) {
    val ink = palette.ink
    val paper = palette.paper
    val blue = palette.blue
    val sky = palette.sky
    val mint = palette.mint
    val gold = palette.gold
    val coral = palette.coral
    val haze = palette.haze
    val accent = palette.accent

    fun wave(t: Float) = .5f - .5f * cos(t * 2f * PI.toFloat())
    fun box(x: Float, y: Float, w: Float, h: Float, radius: Float, fill: Color, border: Float = 0f) {
        draw.drawRoundRect(fill, Offset(x,y), Size(w,h), CornerRadius(radius))
        if (border > 0) draw.drawRoundRect(ink, Offset(x,y), Size(w,h), CornerRadius(radius), style = Stroke(border))
    }
    fun dot(x: Float, y: Float, r: Float, fill: Color, border: Float = 0f) {
        draw.drawCircle(fill, r, Offset(x,y))
        if (border > 0) draw.drawCircle(ink, r, Offset(x,y), style = Stroke(border))
    }
    fun line(x: Float, y: Float, xx: Float, yy: Float, color: Color = ink, weight: Float = 3f) =
        draw.drawLine(color, Offset(x,y), Offset(xx,yy), weight, StrokeCap.Round)
    fun arc(x: Float, y: Float, r: Float, start: Float, sweep: Float, color: Color, weight: Float) =
        draw.drawArc(color, start, sweep, false, Offset(x-r,y-r), Size(r*2,r*2), style = Stroke(weight, cap = StrokeCap.Round))
    fun triangle(x: Float, y: Float, r: Float, color: Color) {
        draw.drawPath(Path().apply {
            moveTo(x-r*.65f,y-r); lineTo(x+r,y); lineTo(x-r*.65f,y+r); close()
        }, color)
    }
    fun tick(x: Float, y: Float, r: Float) {
        line(x-r,y,x-r*.25f,y+r*.65f,ink,r*.36f)
        line(x-r*.25f,y+r*.65f,x+r,y-r*.65f,ink,r*.36f)
    }
    fun shine(x: Float, y: Float, r: Float, color: Color) {
        draw.drawPath(Path().apply {
            moveTo(x,y-r)
            quadraticTo(x,y,x+r*.85f,y); quadraticTo(x,y,x,y+r)
            quadraticTo(x,y,x-r*.85f,y); quadraticTo(x,y,x,y-r)
        }, color)
    }
    fun backdrop(t: Float) {
        draw.drawPath(Path().apply {
            moveTo(27f,89f)
            cubicTo(8f,37f,68f,21f,116f,29f)
            cubicTo(173f,39f,191f,-4f,247f,27f)
            cubicTo(296f,54f,272f,104f,226f,118f)
            cubicTo(166f,136f,52f,154f,27f,89f)
        }, haze)
        shine(44f,47f,7f+wave(t)*5f,accent)
        shine(253f,90f,12f-5f*wave(t),accent)
        dot(249f,21f,4f,coral)
        dot(56f,107f,3.8f,mint)
        line(259f,41f,266f,34f,accent,2.6f)
        line(263f,49f,274f,47f,accent,2.6f)
    }

    private fun swatch(i: Int, angle: Float, color: Color) {
        draw.rotate(angle,Offset(121f,111f)) {
            box(101f,13f,40f,116f,9f,paper,3f)
            box(106f,19f,30f,26f,5f,color)
            box(106f,48f,30f,24f,4f,lerp(color,paper,.32f))
            box(106f,75f,30f,18f,4f,lerp(color,paper,.65f))
            if (i == 0) dot(121f,111f,6f,gold,2.5f)
        }
    }
    fun swatches(t: Float) {
        val spread = 22f + wave(t)*12f
        swatch(3, spread*2, mint)
        swatch(2, spread, gold)
        swatch(1, 0f, coral)
        swatch(0, -spread, blue)
        val x = 213f - 18f*wave(t)
        draw.rotate(32f, Offset(x,70f)) {
            box(x-6f,12f,12f,66f,6f,blue,3f)
            box(x-9f,69f,18f,17f,4f,paper,3f)
            val brush = Path().apply {
                moveTo(x-7f,86f); lineTo(x+7f,86f)
                cubicTo(x+17f,103f,x+4f,112f,x-17f,112f)
                cubicTo(x-8f,106f,x-17f,97f,x-7f,86f)
            }
            draw.drawPath(brush,coral); draw.drawPath(brush,ink,style=Stroke(3f))
        }
    }

    fun newsFeed(t: Float) {
        draw.rotate(-9f, Offset(132f,69f)) { box(71f,24f,121f,100f,13f,blue,3f) }
        box(91f,12f,126f,118f,14f,paper,3.3f)
        dot(106f,26f,4f,coral); dot(118f,26f,4f,gold)
        line(178f,26f,203f,26f,ink,4f)
        val shift = wave(t)*40f
        draw.clipRect(95f,38f,212f,122f) {
            for (i in 0..3) {
                val y = 40f + i*40f - shift
                box(101f,y,43f,31f,6f,when(i) { 0 -> gold; 1 -> mint; else -> sky })
                triangle(121f,y+15f,7f,ink)
                line(153f,y+8f,201f,y+8f,ink,4f)
                line(153f,y+18f,185f,y+18f,blue,3f)
            }
        }
        draw.rotate(12f-24f*wave(t*2),Offset(215f,47f)) {
            dot(215f,47f,21f,gold,3f)
            dot(215f,55f,3f,ink)
            box(208f,37f,14f,16f,7f,ink)
            line(206f,52f,224f,52f,ink,3f)
        }
    }

    fun cinema(t: Float) {
        val v = wave(t)
        draw.rotate(-6f,Offset(140f,75f)) {
            box(72f,45f,143f,80f,10f,ink,3f)
            box(79f,68f,129f,50f,6f,blue)
            line(92f,103f,160f,103f,sky,5f)
            line(92f,103f,97f+57f*v,103f,ink,5f)
            dot(97f+57f*v,103f,5f,paper,2f)
            for (i in 0..4) line(81f+i*28f,50f,90f+i*28f,60f,paper,6f)
            draw.rotate(-7f*wave(t*2),Offset(77f,44f)) {
                box(72f,26f,143f,18f,4f,ink,2f)
                for (i in 0..4) line(82f+i*28f,39f,91f+i*28f,30f,paper,6f)
                dot(77f,35f,2f,gold)
            }
        }
        dot(206f,99f,32f,ink)
        dot(206f,96f,31f,gold,3f)
        triangle(205f,96f,15f,ink)
        shine(111f,88f,7f+3f*v,paper)
    }

    fun fingers(t: Float) {
        val v = wave(t)
        box(62f,23f,176f,99f,18f,ink,2f)
        box(68f,29f,164f,87f,13f,sky)
        line(74f,66f,74f,79f,ink,3f)
        val gap = 17f+17f*v
        val radius = 17f + 12f*v
        dot(150f,72f,radius,blue)
        triangle(149f,72f,radius*.48f,paper)
        for (dir in listOf(-1f,1f)) {
            val x = 150f + dir*gap
            val y = 72f - dir*gap*.62f
            line(150f+dir*13f,72f-dir*8f,x,y,ink.copy(.55f),2f)
            dot(x,y,13f,ink.copy(.14f)); dot(x,y,8f,paper,2.6f)
            val side = 150f + dir*62f
            line(side,51f,side,96f,ink,8f)
            line(side,94f,side,90f-35f*(if (dir<0) v else 1f-v),if (dir<0) gold else mint,5f)
        }
        dot(88f,41f,4f,ink)
        for (i in 0..7) draw.rotate(i*45f,Offset(88f,41f)) { line(88f,34f,88f,33f,ink,1.3f) }
        box(206f,39f,5f,5f,1f,ink)
        draw.rotate(180f,Offset(212f,41f)) { triangle(212f,41f,5f,ink) }
        arc(213f,41f,6f,-52f,104f,ink,1.6f)
    }

    fun magnifier(t: Float) {
        box(66f,23f,142f,96f,13f,paper,3.2f)
        box(75f,32f,124f,78f,8f,sky)
        dot(110f,53f,12f,gold)
        val hills = Path().apply {
            moveTo(75f,93f); lineTo(115f,67f); lineTo(132f,83f); lineTo(166f,48f)
            lineTo(199f,84f); lineTo(199f,110f); lineTo(75f,110f); close()
        }
        draw.drawPath(hills,blue)
        val x = 151f + wave(t)*30f
        val y = 64f - wave(t)*9f
        line(x+24f,y+26f,x+55f,y+58f,ink,18f)
        line(x+24f,y+26f,x+55f,y+58f,gold,11f)
        dot(x,y,39f,paper,3.2f)
        dot(x,y,33f,mint,2.4f)
        for (i in -1..1) for (j in -1..1) {
            box(x+i*15f-6f,y+j*15f-6f,12f,12f,2.5f,
                if (i+j > 0) ink else if (i+j == 0) blue else paper)
        }
        arc(x,y,29f,203f,48f,paper,3f)
    }

    fun headphones(t: Float) {
        arc(150f,80f,61f,167f,206f,ink,18f)
        arc(150f,80f,61f,167f,206f,blue,11f)
        arc(150f,80f,61f,235f,69f,sky,4f)
        val beat = wave(t*6f)
        for (dir in listOf(-1f, 1f)) {
            val x = 150f + dir*55f
            draw.rotate(dir*10f,Offset(x,94f)) {
                box(x-17f,69f,34f,49f,15f,gold,3f)
                box(x-dir*10f-7f,65f-beat,14f,57f+2f*beat,7f,ink)
                line(x+dir*6f,79f,x+dir*6f,91f,paper,3f)
            }
        }
        for (i in -3..3) {
            val h = 4f + (21f-abs(i)*4f)*wave(t*5f+i*.21f)
            line(150f+i*8f,81f-h,150f+i*8f,81f+h,if (i==0) coral else accent,5f)
        }
        note(222f,46f-9f*wave(t),coral)
        note(62f,69f-9f*wave(t+.5f),mint)
    }

    fun note(x: Float, y: Float, color: Color) {
        line(x+4f,y,x+4f,y-19f,ink,3f)
        line(x+4f,y-19f,x+11f,y-16f,ink,3f)
        dot(x,y,5.5f,color,2.5f)
    }

    fun wireless(t: Float) {
        box(109f,25f,124f,81f,9f,ink)
        box(114f,30f,114f,70f,6f,blue)
        box(98f,104f,146f,11f,5f,paper,3f)
        line(158f,109f,183f,109f,ink,3f)
        dot(189f,65f,23f,sky)
        triangle(189f,65f,11f,ink)
        draw.rotate(-8f,Offset(89f,84f)) {
            box(64f,39f,52f,92f,11f,ink,2f)
            box(68f,43f,44f,84f,9f,paper)
            line(85f,48f,96f,48f,ink,3f)
            box(73f,58f,34f,33f,6f,mint)
            triangle(90f,75f,9f,ink)
            line(76f,100f,103f,100f,ink,3f)
            line(76f,108f,92f,108f,blue,3f)
            line(85f,122f,96f,122f,ink,2f)
        }
        for (i in 0..2) {
            val opacity = .28f+.72f*wave(t*3f-i*.18f)
            arc(115f,73f,12f+i*10f,-60f,120f,paper.copy(opacity),4f)
        }
        dot(218f,101f,16f,mint,3f)
        tick(218f,101f,8f)
    }

    fun safe(t: Float) {
        box(82f,20f,141f,109f,19f,ink,2.5f)
        box(76f,15f,140f,108f,18f,blue,3f)
        box(88f,27f,116f,84f,11f,sky,3f)
        for (y in listOf(39f,84f)) box(81f,y,13f,17f,4f,gold,2.7f)
        dot(140f,69f,31f,ink)
        dot(140f,67f,27f,paper,2f)
        draw.rotate(215f*wave(t), Offset(140f,67f)) {
            for (i in 0..11) draw.rotate(i*30f, Offset(140f,67f)) {
                line(140f,45f,140f,48f,ink,2f)
            }
            dot(140f,67f,15f,coral,2.5f)
            line(140f,57f,140f,65f,ink,3f)
        }
        line(188f,57f,188f,82f,ink,7f)
        val y = 95f-10f*wave(t*2f)
        arc(217f,y,12f,180f,180f,ink,6f)
        line(205f,y,205f,104f,ink,6f)
        line(229f,y,229f,y+6f,ink,6f)
        box(196f,98f,42f,31f,8f,gold,3f)
        dot(217f,111f,4f,ink)
        line(217f,111f,217f,118f,ink,3f)
    }

    fun backup(t: Float) {
        val lift = 4f*wave(t)
        draw.translate(0f,-lift) {
            for (c in listOf(ink, paper)) {
                val d = if (c == ink) 3f else 0f
                dot(115f,48f,21f+d,c); dot(148f,40f,29f+d,c); dot(181f,47f,22f+d,c)
                box(112f-d,44f-d,71f+2*d,25f+2*d,6f,c)
            }
        }
        box(78f,99f,144f,29f,11f,ink)
        box(78f,94f,144f,29f,10f,blue,3f)
        line(91f,108f,146f,108f,ink,5f)
        dot(204f,108f,5f,lerp(paper,mint,wave(t*4f)),2f)
        dot(187f,108f,3.5f,ink)
        for (dir in listOf(-1f,1f)) {
            val x = 149f+dir*18f
            val y = 66f+dir*(wave(t*2)*16f-8f)
            draw.rotate(if (dir==1f) 180f else 0f,Offset(x,y)) {
                line(x,y-17f,x,y+12f,ink,10f)
                line(x-10f,y+5f,x,y+15f,ink,10f); line(x,y+15f,x+10f,y+5f,ink,10f)
                val color = if (dir==1f) mint else gold
                line(x,y-17f,x,y+12f,color,5f)
                line(x-10f,y+5f,x,y+15f,color,5f); line(x,y+15f,x+10f,y+5f,color,5f)
            }
        }
    }
}
