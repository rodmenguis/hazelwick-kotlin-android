package com.hazelwick.demo.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.hazelwick.demo.ui.theme.Brand
import com.hazelwick.demo.ui.theme.Fraunces
import com.hazelwick.demo.ui.theme.NunitoSans
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Spiral bun: an outer ring and an inward spiral, drawn in a square of [size]. */
@Composable
fun BunGlyph(size: Dp, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) { drawBun(color) }
}

fun DrawScope.drawBun(color: Color) {
    val s = this.size.minDimension
    val c = Offset(this.size.width / 2, this.size.height / 2)
    val w = s * 0.09f
    drawCircle(color, radius = s * 0.46f, center = c, style = Stroke(width = w))
    val path = Path()
    val turns = 2.25f
    val steps = 90
    for (i in 0..steps) {
        val t = i / steps.toFloat()
        val angle = t * turns * 2f * PI.toFloat()
        val r = s * 0.34f * t
        val p = Offset(c.x + r * cos(angle), c.y + r * sin(angle))
        if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
    }
    drawPath(path, color, style = Stroke(width = w, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

@Composable
fun CupGlyph(size: Dp, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension
        val w = s * 0.08f
        val body = Path().apply {
            moveTo(s * 0.18f, s * 0.38f)
            lineTo(s * 0.62f, s * 0.38f)
            lineTo(s * 0.58f, s * 0.70f)
            quadraticTo(s * 0.57f, s * 0.78f, s * 0.49f, s * 0.78f)
            lineTo(s * 0.31f, s * 0.78f)
            quadraticTo(s * 0.23f, s * 0.78f, s * 0.22f, s * 0.70f)
            close()
        }
        drawPath(body, color, style = Stroke(width = w, join = StrokeJoin.Round))
        drawArc(color, -90f, 180f, false, Offset(s * 0.52f, s * 0.44f), Size(s * 0.26f, s * 0.22f), style = Stroke(width = w))
        for (i in 0..1) {
            val x = s * (0.30f + i * 0.14f)
            val steam = Path().apply {
                moveTo(x, s * 0.30f)
                quadraticTo(x - s * 0.05f, s * 0.22f, x, s * 0.15f)
                quadraticTo(x + s * 0.05f, s * 0.08f, x, s * 0.03f)
            }
            drawPath(steam, color, style = Stroke(width = w * 0.8f, cap = StrokeCap.Round))
        }
    }
}

@Composable
fun WheatGlyph(size: Dp, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension
        val w = s * 0.06f
        drawLine(color, Offset(s * 0.5f, s * 0.95f), Offset(s * 0.5f, s * 0.12f), strokeWidth = w, cap = StrokeCap.Round)
        for (i in 0..3) {
            val y = s * (0.62f - i * 0.15f)
            for (side in listOf(-1f, 1f)) {
                val leaf = Path().apply {
                    moveTo(s * 0.5f, y)
                    quadraticTo(s * (0.5f + side * 0.22f), y - s * 0.02f, s * (0.5f + side * 0.2f), y - s * 0.14f)
                    quadraticTo(s * (0.5f + side * 0.04f), y - s * 0.08f, s * 0.5f, y)
                }
                drawPath(leaf, color)
            }
        }
        drawOval(color, Offset(s * 0.45f, s * 0.04f), Size(s * 0.1f, s * 0.16f))
    }
}

@Composable
fun CookieGlyph(size: Dp, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension
        drawCircle(color, radius = s * 0.42f, center = center, style = Stroke(width = s * 0.07f))
        listOf(0.38f to 0.4f, 0.6f to 0.36f, 0.5f to 0.58f, 0.34f to 0.62f, 0.66f to 0.62f).forEach { (x, y) ->
            drawCircle(color, radius = s * 0.045f, center = Offset(s * x, s * y))
        }
    }
}

/** Flat colour tile with a glyph, named after the seed's imagePath. */
@Composable
fun SpecialArt(imagePath: String?, modifier: Modifier = Modifier, glyphSize: Dp = 56.dp) {
    val (bg, fg) = when (imagePath) {
        "special-coffee.svg" -> Brand.SageSoft to Brand.Sage
        "special-cookie.svg" -> Brand.SurfaceAlt to Brand.Primary
        "special-brunch.svg" -> Brand.DangerSoft to Brand.Primary
        else -> Brand.AccentSoft to Brand.Primary
    }
    Box(modifier.background(bg).semantics { contentDescription = "" }, contentAlignment = Alignment.Center) {
        when (imagePath) {
            "special-coffee.svg" -> CupGlyph(glyphSize, fg)
            "special-cookie.svg" -> CookieGlyph(glyphSize, fg)
            "special-brunch.svg" -> WheatGlyph(glyphSize, fg)
            else -> BunGlyph(glyphSize, fg)
        }
    }
}

/** "Hazelwick" in Fraunces 700 over "PANTRY", with an accent dot above the i. */
@Composable
fun Wordmark(modifier: Modifier = Modifier, scale: Float = 1f) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Box(
        modifier.clearAndSetSemantics { contentDescription = "Hazelwick Pantry" },
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.layout.Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                // dotless i, so the accent dot is the only dot
                text = "Hazelwıck",
                style = MaterialTheme.typography.displayLarge.copy(fontSize = (44 * scale).sp, lineHeight = (48 * scale).sp),
                color = Brand.Primary,
                fontFamily = Fraunces,
                fontWeight = FontWeight.Bold,
                onTextLayout = { layout = it },
                modifier = Modifier.drawBehind {
                    layout?.let { l ->
                        val box = l.getBoundingBox(6)
                        drawCircle(Brand.Accent, radius = 4.5.dp.toPx() * scale, center = Offset(box.center.x, box.top + box.height * 0.22f))
                    }
                },
            )
            Text(
                text = "PANTRY",
                color = Brand.Primary,
                fontFamily = NunitoSans,
                fontWeight = FontWeight.Bold,
                fontSize = (13 * scale).sp,
                letterSpacing = 0.2.em,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = Brand.InkMuted,
        letterSpacing = 1.2.sp,
        modifier = modifier,
    )
}
