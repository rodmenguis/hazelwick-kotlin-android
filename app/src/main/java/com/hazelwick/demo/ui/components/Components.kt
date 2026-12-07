package com.hazelwick.demo.ui.components

import android.provider.Settings as AndroidSettings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.hazelwick.demo.domain.Rules
import com.hazelwick.demo.model.ActivityItem
import com.hazelwick.demo.model.Special
import com.hazelwick.demo.ui.theme.Brand
import com.hazelwick.demo.ui.theme.CodeStyle
import com.hazelwick.demo.viewmodel.CodeSheet
import com.hazelwick.demo.viewmodel.Notice
import java.time.Instant
import kotlin.math.cos
import kotlin.math.sin

val CardShadow = 12.dp

@Composable
fun rememberReducedMotion(): Boolean {
    val ctx = LocalContext.current
    return remember {
        AndroidSettings.Global.getFloat(ctx.contentResolver, AndroidSettings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = source,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (pressed) Brand.PrimaryPressed else Brand.Primary,
            contentColor = Color.White,
            disabledContainerColor = Brand.SurfaceAlt,
            disabledContentColor = Brand.InkMuted,
        ),
        modifier = modifier.fillMaxWidth().heightIn(min = 52.dp),
    ) { Text(text, style = MaterialTheme.typography.labelLarge) }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.5.dp, if (enabled) Brand.Primary else Brand.Line),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Brand.Primary, disabledContentColor = Brand.InkMuted),
        modifier = modifier.fillMaxWidth().heightIn(min = 52.dp),
    ) { Text(text, style = MaterialTheme.typography.labelLarge) }
}

@Composable
fun NoticeBanner(notice: Notice, modifier: Modifier = Modifier) {
    val bg = if (notice.isError) Brand.DangerSoft else Brand.SageSoft
    val fg = if (notice.isError) Brand.Danger else Color(0xFF3F5B3C)
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(bg).padding(14.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(fg))
        Spacer(Modifier.width(10.dp))
        Text(notice.text, color = fg, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
    }
}

@Composable
fun SoftCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.shadow(2.dp, RoundedCornerShape(16.dp), ambientColor = Brand.Ink.copy(alpha = 0.08f), spotColor = Brand.Ink.copy(alpha = 0.08f)),
        shape = RoundedCornerShape(16.dp),
        color = Brand.Surface,
        border = BorderStroke(1.dp, Brand.Line),
        content = content,
    )
}

@Composable
fun Pill(text: String, bg: Color, fg: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        color = fg,
        style = MaterialTheme.typography.labelMedium,
        modifier = modifier.clip(RoundedCornerShape(999.dp)).background(bg).padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier, highlight: Boolean = false, hero: Boolean = false) {
    val bg = if (highlight) Brand.AccentSoft else Brand.SurfaceAlt
    Column(
        modifier.fillMaxHeight().clip(RoundedCornerShape(16.dp)).background(bg)
            .border(1.dp, if (highlight) Brand.Accent else Brand.Line, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 16.dp)
            .semantics(mergeDescendants = true) { contentDescription = "$label: $value" },
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        val baseStyle = if (hero) MaterialTheme.typography.displayLarge.copy(fontSize = 48.sp) else MaterialTheme.typography.titleLarge
        // Keep the value on one line: shrink the font step by step until it fits the tile width.
        var shrink by remember(value) { mutableStateOf(1f) }
        Text(
            value,
            style = baseStyle.copy(fontSize = baseStyle.fontSize * shrink, lineHeight = baseStyle.lineHeight * shrink),
            color = if (highlight) Brand.Primary else Brand.Ink,
            maxLines = 1,
            softWrap = false,
            onTextLayout = { if (it.didOverflowWidth && shrink > 0.5f) shrink *= 0.92f },
        )
        Spacer(Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = Brand.InkMuted, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis)
    }
}


/** The stamp card: [total] slots, [filled] stamped. Newly filled slots drop in; a full card celebrates. */
@Composable
fun StampCard(filled: Int, total: Int, rewardName: String, ready: Boolean, modifier: Modifier = Modifier) {
    val reduced = rememberReducedMotion()
    var previous by remember { mutableStateOf(filled) }
    var animateFrom by remember { mutableStateOf(-1) }
    var wasReady by remember { mutableStateOf(ready) }
    val burst = remember { Animatable(1f) }
    val glow = remember { Animatable(if (ready) 1f else 0f) }

    LaunchedEffect(filled) {
        if (filled > previous) animateFrom = previous
        previous = filled
    }
    LaunchedEffect(ready) {
        if (ready && !wasReady && !reduced) {
            burst.snapTo(0f)
            burst.animateTo(1f, tween(900))
        }
        wasReady = ready
        glow.animateTo(if (ready) 1f else 0f, tween(200))
    }

    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier
            .shadow(2.dp, shape, ambientColor = Brand.Ink.copy(alpha = 0.08f), spotColor = Brand.Ink.copy(alpha = 0.08f))
            .clip(shape)
            .background(androidx.compose.ui.graphics.lerp(Brand.Surface, Brand.AccentSoft, glow.value))
            .border(if (ready) 2.dp else 1.dp, if (ready) Brand.Primary else Brand.Line, shape)
            .semantics(mergeDescendants = true) {
                contentDescription = if (ready) "Stamp card full, reward ready" else "$filled of $total stamps"
            },
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(rewardName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("$filled of $total", style = MaterialTheme.typography.bodySmall, color = Brand.InkMuted)
                }
                if (ready) Pill("Reward ready", Brand.Primary, Color.White)
            }
            Spacer(Modifier.height(16.dp))
            val perRow = 6
            val rows = (total + perRow - 1) / perRow
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(rows) { r ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        repeat(perRow) { c ->
                            val index = r * perRow + c
                            if (index < total) {
                                StampSlot(index < filled, drop = index >= animateFrom && animateFrom >= 0 && index < filled && !reduced)
                            } else Spacer(Modifier.size(44.dp))
                        }
                    }
                }
            }
        }
        if (burst.value < 1f) Confetti(burst.value, Modifier.matchParentSize())
    }
}

private fun Modifier.matchParentSize(): Modifier = this.fillMaxWidth().height(180.dp)

@Composable
private fun StampSlot(filled: Boolean, drop: Boolean) {
    val scale = remember { Animatable(if (filled && drop) 0f else 1f) }
    LaunchedEffect(filled, drop) {
        if (filled && drop) {
            scale.snapTo(0f)
            scale.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium))
        } else scale.snapTo(1f)
    }
    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
        if (filled) {
            Box(
                Modifier.size(44.dp).scale(scale.value).clip(CircleShape).background(Brand.Accent),
                contentAlignment = Alignment.Center,
            ) { BunGlyph(26.dp, Brand.Primary) }
        } else {
            Box(Modifier.size(44.dp).clip(CircleShape).background(Brand.SurfaceAlt).border(2.dp, Brand.Line, CircleShape))
        }
    }
}

@Composable
private fun Confetti(progress: Float, modifier: Modifier) {
    val colors = listOf(Brand.Accent, Brand.Primary, Brand.Sage, Brand.AccentSoft)
    Canvas(modifier) {
        val c = Offset(size.width / 2, size.height * 0.55f)
        repeat(18) { i ->
            val angle = i * (2 * Math.PI / 18).toFloat()
            val dist = size.width * 0.45f * progress
            val p = Offset(c.x + cos(angle) * dist, c.y + sin(angle) * dist * 0.7f)
            drawCircle(colors[i % colors.size].copy(alpha = (1f - progress)), radius = 5.dp.toPx() * (1f - progress * 0.4f), center = p)
        }
    }
}

@Composable
fun SpecialTile(
    special: Special,
    claimed: Boolean,
    onOpen: () -> Unit,
    onClaim: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SoftCard(modifier.width(264.dp)) {
        Column(Modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onOpen)) {
            SpecialArt(special.imagePath, Modifier.fillMaxWidth().height(84.dp), glyphSize = 48.dp)
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Pill("Special", Brand.AccentSoft, Brand.Primary)
                Text(special.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(special.description, style = MaterialTheme.typography.bodySmall, color = Brand.InkMuted, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.heightIn(min = 36.dp))
                Text(Rules.endsText(special, withZone = true).replace(" PM", " PM").replace(" AM", " AM"), style = MaterialTheme.typography.labelMedium, color = Brand.InkMuted)
                Spacer(Modifier.height(4.dp))
                if (claimed) SecondaryButton("View code", onClaim) else PrimaryButton("Claim", onClaim)
            }
        }
    }
}

@Composable
fun ActivityRow(item: ActivityItem, now: Instant) {
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        val (bg, fg) = when (item.kind) {
            "stamp" -> Brand.AccentSoft to Brand.Primary
            "undo" -> Brand.DangerSoft to Brand.Danger
            "special" -> Brand.SageSoft to Brand.Sage
            else -> Brand.SurfaceAlt to Brand.Primary
        }
        Box(Modifier.size(36.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) { BunGlyph(20.dp, fg) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(item.title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(Rules.relativeTime(item.at, now), style = MaterialTheme.typography.bodySmall, color = Brand.InkMuted)
        }
        if (item.kind == "stamp") Text("+1", style = MaterialTheme.typography.titleSmall, color = Brand.Primary)
    }
}

/** Large code, QR of the code, label and the till hint. Closing keeps the code in "Your codes". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodeSheetView(sheet: CodeSheet, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Brand.Surface,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp).navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Pill(Rules.codeTypeLabel(sheet.code.kind), Brand.AccentSoft, Brand.Primary)
            Text(sheet.label, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            Text(
                sheet.code.code,
                style = CodeStyle,
                color = Brand.Primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp)).background(Brand.SurfaceAlt)
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .semantics { contentDescription = "Code ${sheet.code.code.toCharArray().joinToString(" ")}" },
            )
            QrCode(sheet.code.code, Modifier.size(176.dp))
            Text("Show this to the till.", style = MaterialTheme.typography.bodyLarge, color = Brand.InkMuted)
            SecondaryButton("Close", onDismiss)
        }
    }
}

@Composable
fun QrCode(content: String, modifier: Modifier = Modifier) {
    val matrix = remember(content) {
        QRCodeWriter().encode(
            content, BarcodeFormat.QR_CODE, 0, 0,
            mapOf(EncodeHintType.MARGIN to 0, EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M),
        )
    }
    val inkArgb = Brand.Ink.toArgb()
    val bitmap = remember(content) {
        val w = matrix.width
        val px = IntArray(w * matrix.height) { i -> if (matrix[i % w, i / w]) inkArgb else android.graphics.Color.WHITE }
        android.graphics.Bitmap.createBitmap(px, w, matrix.height, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
    }
    Canvas(modifier.clip(RoundedCornerShape(12.dp)).background(Color.White).border(1.dp, Brand.Line, RoundedCornerShape(12.dp)).padding(10.dp)
        .semantics { contentDescription = "QR code for $content" }) {
        // One bitmap, integer module size, nearest-neighbour: no seams between modules.
        val module = maxOf(1, (size.minDimension / bitmap.width).toInt())
        val side = module * bitmap.width
        val origin = IntOffset(((size.width - side) / 2).toInt(), ((size.height - side) / 2).toInt())
        drawImage(
            bitmap, srcOffset = IntOffset.Zero, srcSize = IntSize(bitmap.width, bitmap.height),
            dstOffset = origin, dstSize = IntSize(side, side), filterQuality = FilterQuality.None,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DemoSettingsSheet(
    useServer: Boolean,
    baseUrl: String,
    onUseServer: (Boolean) -> Unit,
    onBaseUrl: (String) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    var url by remember(baseUrl) { mutableStateOf(baseUrl) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Brand.Surface,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Demo settings", style = MaterialTheme.typography.titleLarge)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Use server", style = MaterialTheme.typography.titleSmall)
                    Text(
                        if (useServer) "Calling the server below." else "Off: everything runs on this phone, with no network.",
                        style = MaterialTheme.typography.bodySmall, color = Brand.InkMuted,
                    )
                }
                Switch(
                    checked = useServer,
                    onCheckedChange = { onBaseUrl(url); onUseServer(it) },
                    colors = SwitchDefaults.colors(checkedTrackColor = Brand.Primary, checkedThumbColor = Color.White, uncheckedTrackColor = Brand.SurfaceAlt, uncheckedBorderColor = Brand.Line),
                )
            }
            OutlinedTextField(
                value = url,
                onValueChange = { url = it; onBaseUrl(it) },
                label = { Text("Server address") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Brand.Primary, unfocusedBorderColor = Brand.Line, focusedContainerColor = Brand.SurfaceAlt, unfocusedContainerColor = Brand.SurfaceAlt),
            )
            SecondaryButton("Reset demo data", onReset)
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Done", color = Brand.Primary) }
        }
    }
}

