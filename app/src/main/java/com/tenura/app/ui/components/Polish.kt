package com.tenura.app.ui.components

import androidx.compose.foundation.layout.statusBarsPadding
import kotlin.math.roundToInt
import androidx.compose.foundation.clickable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tenura.app.ui.theme.Brand

// ====================================================================== progress ring

/** "How much of this month is in": a ring that fills smoothly to [percent], with the number in the middle. */
@Composable
fun CollectionRing(percent: Int, modifier: Modifier = Modifier, size: Dp = 52.dp, stroke: Dp = 5.dp, track: Color = Color.White.copy(alpha = 0.16f), fill: Color = Brand.Brass, textColor: Color = Color.White) {
    val motion = rememberSceneMotion()
    val progress = remember { Animatable(0f) }
    LaunchedEffect(percent) {
        val target = percent.coerceIn(0, 100) / 100f
        if (motion) progress.animateTo(target, tween(1_100, easing = FastOutSlowInEasing)) else progress.snapTo(target)
    }
    Box(modifier.size(size).semantics { contentDescription = "$percent percent collected" }.testTag("collection_ring"), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = stroke.toPx()
            val inset = w / 2
            val arcSize = Size(this.size.width - w, this.size.height - w)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(w))
            drawArc(fill, -90f, 360f * progress.value, false, Offset(inset, inset), arcSize, style = Stroke(w, cap = StrokeCap.Round))
        }
        Text("${(progress.value * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = textColor)
    }
}

// ====================================================================== celebration

/** A single brass light sweep across whatever this is applied to, each time [trigger] changes (0 = never). */
fun Modifier.brassSweep(trigger: Int): Modifier = composed {
    val motion = rememberSceneMotion()
    val sweep = remember { Animatable(-1f) }
    LaunchedEffect(trigger) {
        if (trigger != 0 && motion) {
            sweep.snapTo(0f); sweep.animateTo(1f, tween(1_200, easing = FastOutSlowInEasing)); sweep.snapTo(-1f)
        }
    }
    val brass = Brand.Brass
    drawWithContent {
        drawContent()
        val p = sweep.value
        if (p in 0f..1f) {
            val x = -size.width * 0.6f + p * size.width * 1.8f
            drawRect(Brush.linearGradient(listOf(Color.Transparent, brass.copy(alpha = 0.38f), Color.Transparent), start = Offset(x, 0f), end = Offset(x + size.width * 0.45f, size.height)))
        }
    }
}

/** "All rent collected for December" — shown once, the first time Home sees the month fully collected. */
@Composable
fun CelebrationBanner(visible: Boolean, message: String, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible, modifier = modifier,
        enter = fadeIn(tween(400)) + expandVertically(tween(400)),
        exit = fadeOut(tween(300)) + shrinkVertically(tween(300)),
    ) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Brand.BrassTint).brassSweep(if (visible) 1 else 0)
                .padding(horizontal = 14.dp, vertical = 12.dp).testTag("celebration"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DrawnCheck(Modifier.size(28.dp), color = Brand.BrassText)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(message, style = MaterialTheme.typography.titleSmall, color = Brand.Ink)
                Text("Every tenant has paid this month.", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
            Text(
                "OK", style = MaterialTheme.typography.labelLarge, color = Brand.BrassText,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onDismiss).padding(horizontal = 10.dp, vertical = 8.dp).testTag("celebration_ok"),
            )
        }
    }
}

/** A check mark that draws itself, inside a soft circle. Used after saving and when a month is fully collected. */
@Composable
fun DrawnCheck(modifier: Modifier = Modifier, color: Color = Brand.SuccessText, ring: Color = color.copy(alpha = 0.14f)) {
    val motion = rememberSceneMotion()
    val drawn = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(Unit) { if (motion) drawn.animateTo(1f, tween(650, delayMillis = 120, easing = FastOutSlowInEasing)) }
    Canvas(modifier) {
        drawCircle(ring)
        val check = Path().apply {
            moveTo(size.width * 0.28f, size.height * 0.52f)
            lineTo(size.width * 0.44f, size.height * 0.67f)
            lineTo(size.width * 0.73f, size.height * 0.36f)
        }
        val measure = PathMeasure().apply { setPath(check, false) }
        val part = Path()
        measure.getSegment(0f, measure.length * drawn.value, part, true)
        drawPath(part, color, style = Stroke(size.minDimension * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** The receipt's "Payment saved" moment: a check that pops in and draws itself, then fades after a moment. */
@Composable
fun SavedCheck(visible: Boolean, modifier: Modifier = Modifier) {
    val scale by animateFloatAsState(if (visible) 1f else 0.6f, spring(dampingRatio = 0.55f, stiffness = 380f), label = "saved")
    AnimatedVisibility(visible, enter = fadeIn(tween(200)), exit = fadeOut(tween(400)), modifier = modifier) {
        Row(
            Modifier.clip(RoundedCornerShape(50)).background(Brand.Card).padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)
                .testTag("saved_check"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DrawnCheck(Modifier.size((30 * scale).dp))
            Spacer(Modifier.width(8.dp))
            Text("Payment saved", style = MaterialTheme.typography.labelLarge, color = Brand.SuccessText)
        }
    }
}

// ====================================================================== skeletons

/** Soft grey shape with a slow light sweep, standing in for content that's still loading. */
fun Modifier.shimmer(): Modifier = composed {
    val motion = rememberSceneMotion()
    val base = Brand.Segment
    val light = Brand.Card.copy(alpha = 0.7f)
    if (!motion) return@composed this.background(base)
    val t = rememberInfiniteTransition(label = "shimmer")
    val x by t.animateFloat(-1f, 2f, infiniteRepeatable(tween(1_300, easing = LinearEasing), RepeatMode.Restart), label = "shimmer-x")
    this.drawWithContent {
        drawRect(base)
        val start = size.width * x
        drawRect(Brush.linearGradient(listOf(base, light, base), start = Offset(start - size.width * 0.4f, 0f), end = Offset(start, size.height)))
    }
}

@Composable
fun SkeletonBox(modifier: Modifier, radius: Dp = 10.dp) {
    Box(modifier.clip(RoundedCornerShape(radius)).shimmer())
}

/** Home while it loads: the header block, the Today card and a few rows. */
@Composable
fun HomeSkeleton(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().semantics { contentDescription = "Loading" }.testTag("skeleton_home")) {
        Box(Modifier.fillMaxWidth().height(260.dp).background(Brand.Teal).padding(20.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(width = 140.dp, height = 18.dp).clip(RoundedCornerShape(9.dp)).background(Color.White.copy(alpha = 0.14f)))
                Box(Modifier.size(width = 180.dp, height = 36.dp).clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.10f)))
                Box(Modifier.size(width = 200.dp, height = 40.dp).clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.14f)))
            }
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SkeletonBox(Modifier.fillMaxWidth().height(120.dp), 22.dp)
            SkeletonBox(Modifier.fillMaxWidth().height(96.dp), 22.dp)
            repeat(3) { SkeletonRow() }
        }
    }
}

/** One list row: avatar, two lines, an amount. */
@Composable
fun SkeletonRow(modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Brand.Card).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SkeletonBox(Modifier.size(44.dp), 14.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            SkeletonBox(Modifier.fillMaxWidth(0.6f).height(14.dp))
            SkeletonBox(Modifier.fillMaxWidth(0.4f).height(11.dp))
        }
        SkeletonBox(Modifier.size(width = 64.dp, height = 16.dp))
    }
}

/** A list screen (Tenants, Money) while it loads. */
@Composable
fun ListSkeleton(modifier: Modifier = Modifier, rows: Int = 5, heroHeight: Dp = 120.dp) {
    Column(modifier.fillMaxWidth().padding(16.dp).semantics { contentDescription = "Loading" }.testTag("skeleton_list"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (heroHeight > 0.dp) SkeletonBox(Modifier.fillMaxWidth().height(heroHeight), 26.dp)
        SkeletonBox(Modifier.fillMaxWidth().height(52.dp), 16.dp)
        repeat(rows) { SkeletonRow() }
    }
}

/** Units while it loads: the hero and a building of tiles. */
@Composable
fun UnitsSkeleton(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(16.dp).semantics { contentDescription = "Loading" }.testTag("skeleton_units"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SkeletonBox(Modifier.fillMaxWidth().height(130.dp), 26.dp)
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Brand.Card).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(3) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeletonBox(Modifier.size(width = 36.dp, height = 40.dp))
                    repeat(3) { SkeletonBox(Modifier.weight(1f).height(88.dp), 14.dp) }
                }
            }
        }
    }
}

/** A tenant's page while it loads. */
@Composable
fun TenantPageSkeleton() {
    Column(Modifier.fillMaxSize().background(Brand.Background).semantics { contentDescription = "Loading" }.testTag("skeleton_tenant")) {
        // Same size and shape as the tenant page hero it stands in for.
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)).background(Brand.Teal).statusBarsPadding().height(StreetHeroHeight))
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SkeletonBox(Modifier.fillMaxWidth().height(84.dp), 22.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SkeletonBox(Modifier.weight(1f).height(92.dp), 18.dp); SkeletonBox(Modifier.weight(1f).height(92.dp), 18.dp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SkeletonBox(Modifier.weight(1f).height(92.dp), 18.dp); SkeletonBox(Modifier.weight(1f).height(92.dp), 18.dp)
            }
            repeat(2) { SkeletonRow() }
        }
    }
}

// ====================================================================== empty-state art

/** Which little drawing an empty screen shows. All share the twin-blocks line style. */
enum class EmptyArt { WELCOME, UNITS, TENANTS, MONEY, PAYMENT, PROPERTIES, ALL_CLEAR, SEARCH }

/**
 * Line drawings in the twin-blocks style: the two towers from the logo drawn as outlines (teal), with one brass
 * detail that says what the screen is about. No fills except a soft ground shadow, so they sit quietly in both themes.
 */
@Composable
fun EmptyArtwork(art: EmptyArt, modifier: Modifier = Modifier) {
    val teal = Brand.TealLink
    val brass = Brand.Brass
    val soft = Brand.TealTint
    val motion = rememberSceneMotion()
    val float = if (motion) {
        val t = rememberInfiniteTransition(label = "art")
        t.animateFloat(0f, 1f, infiniteRepeatable(tween(2_400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "art-float").value
    } else 0.5f
    Canvas(modifier.size(width = 168.dp, height = 120.dp).testTag("empty_art_${art.name}")) {
        val u = size.width / 168f
        val line = Stroke(2.2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun r(l: Float, t: Float, w: Float, h: Float, c: Color = teal, rad: Float = 4f) =
            drawRoundRect(c, Offset(l * u, t * u), Size(w * u, h * u), CornerRadius(rad * u), style = line)
        fun ln(x1: Float, y1: Float, x2: Float, y2: Float, c: Color = teal) =
            drawLine(c, Offset(x1 * u, y1 * u), Offset(x2 * u, y2 * u), line.width, StrokeCap.Round)

        // ground shadow and plinth
        drawOval(soft, Offset(30 * u, 104 * u), Size(108 * u, 12 * u))
        ln(34f, 106f, 134f, 106f)
        // twin towers (short left, tall right) with a sky-bridge, like the logo
        r(50f, 46f, 30f, 60f)
        r(90f, 24f, 30f, 82f)
        ln(80f, 64f, 90f, 64f); ln(80f, 70f, 90f, 70f)
        // windows
        listOf(56f, 66f, 76f).forEach { ln(57f, it, 73f, it) }
        listOf(34f, 44f, 54f).forEach { ln(97f, it, 113f, it) }
        // door
        drawArc(teal, 180f, 180f, false, Offset(99 * u, 88 * u), Size(12 * u, 10 * u), style = line)
        ln(99f, 93f, 99f, 106f); ln(111f, 93f, 111f, 106f)

        val bob = (float - 0.5f) * 4f
        when (art) {
            EmptyArt.WELCOME -> { // a brass sun rising behind the towers
                drawArc(brass, 180f, 180f, false, Offset(118 * u, (30 + bob) * u), Size(30 * u, 30 * u), style = line)
                ln(133f, 22f + bob, 133f, 16f + bob, brass); ln(146f, 28f + bob, 150f, 24f + bob, brass); ln(120f, 28f + bob, 116f, 24f + bob, brass)
            }
            EmptyArt.UNITS -> { // a brass "+" window waiting to be added
                r(130f, 70f, 22f, 22f, brass, 6f); ln(141f, 75f, 141f, 87f, brass); ln(135f, 81f, 147f, 81f, brass)
            }
            EmptyArt.TENANTS -> { // a person arriving with a key
                drawCircle(brass, 6f * u, Offset(140 * u, (66 + bob) * u), style = line)
                drawArc(brass, 200f, 140f, false, Offset(128 * u, (76 + bob) * u), Size(24 * u, 22 * u), style = line)
                drawCircle(brass, 3.2f * u, Offset(30 * u, 84 * u), style = line); ln(33f, 84f, 42f, 84f, brass); ln(39f, 84f, 39f, 88f, brass)
            }
            EmptyArt.MONEY -> { // coins stacking up
                listOf(0, 1, 2).forEach { i -> drawOval(brass, Offset(128 * u, (94 - i * 8 + if (i == 2) bob else 0f) * u), Size(26 * u, 9 * u), style = line) }
                ln(22f, 96f, 22f, 76f, brass); ln(30f, 96f, 30f, 66f, brass); ln(38f, 96f, 38f, 84f, brass)
            }
            EmptyArt.PAYMENT -> { // a receipt with a check
                r(124f, (54 + bob), 30f, 40f, brass, 3f); ln(130f, 64f + bob, 148f, 64f + bob, brass); ln(130f, 71f + bob, 142f, 71f + bob, brass)
                ln(131f, 82f + bob, 136f, 87f + bob, brass); ln(136f, 87f + bob, 146f, 77f + bob, brass)
            }
            EmptyArt.PROPERTIES -> { // a plot marker for a new building
                drawCircle(brass, 7f * u, Offset(26 * u, (62 + bob) * u), style = line); ln(26f, 69f + bob, 26f, 96f, brass)
                r(130f, 84f, 24f, 22f, brass, 3f)
            }
            EmptyArt.ALL_CLEAR -> { // a brass check in a circle above the towers
                drawCircle(brass, 13f * u, Offset(140 * u, (40 + bob) * u), style = line)
                ln(134f, 40f + bob, 139f, 45f + bob, brass); ln(139f, 45f + bob, 147f, 35f + bob, brass)
            }
            EmptyArt.SEARCH -> { // a magnifying glass
                drawCircle(brass, 11f * u, Offset(138 * u, (60 + bob) * u), style = line); ln(146f, 68f + bob, 156f, 78f + bob, brass)
            }
        }
    }
}
