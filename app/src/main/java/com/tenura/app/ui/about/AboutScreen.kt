package com.tenura.app.ui.about

import com.tenura.app.ui.components.rememberHaptics
import kotlin.math.exp
import androidx.compose.ui.graphics.drawscope.scale
import com.tenura.app.ui.components.ScrimScrollColumn
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.heading
import com.tenura.app.domain.BrandMark
import com.tenura.app.domain.PrivacyPolicy
import com.tenura.app.ui.components.AppSheet
import com.tenura.app.ui.components.LinkButton
import com.tenura.app.ui.components.AppCard
import com.tenura.app.ui.components.LitWindow
import com.tenura.app.ui.components.brandPath
import com.tenura.app.ui.components.drawBrandMark
import com.tenura.app.ui.components.drawSealRings
import com.tenura.app.ui.components.rememberIntro
import com.tenura.app.ui.components.rememberLoop
import com.tenura.app.ui.components.rememberSceneMotion
import com.tenura.app.ui.theme.Brand
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// =====================================================================================
//  Screen
// =====================================================================================

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "—"
    }
    AboutContent(version, onBack)
}

@Composable
fun AboutContent(version: String, onBack: () -> Unit) {
    var showPolicy by rememberSaveable { mutableStateOf(false) }
    if (showPolicy) PrivacyPolicySheet { showPolicy = false }
    BoxWithConstraints(Modifier.fillMaxSize().background(Brand.Background)) {
        val viewportHeight = maxHeight
        ScrimScrollColumn(Modifier.fillMaxSize().testTag("about_page")) {
            Column(Modifier.fillMaxWidth().heightIn(min = viewportHeight)) {
                AboutHero(onBack)
                Spacer(Modifier.height(20.dp))
                Spacer(Modifier.weight(0.55f))
                Box(Modifier.padding(horizontal = 16.dp)) { CreditsCard() }
                Spacer(Modifier.height(12.dp))
                LinkButton("Privacy policy", { showPolicy = true }, Modifier.align(Alignment.CenterHorizontally).testTag("about_privacy"))
                Spacer(Modifier.weight(0.45f))
                Spacer(Modifier.height(20.dp))
                Column(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 20.dp).testTag("about_footer"),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("Made with care for home owners in India", style = MaterialTheme.typography.bodySmall, color = Brand.Muted, textAlign = TextAlign.Center)
                    Text("Version $version", style = MaterialTheme.typography.labelSmall, color = Brand.Muted, modifier = Modifier.testTag("about_version"))
                }
            }
        }
    }
}

// =====================================================================================
//  Hero: rangoli ring, the logo drawing itself, rising diya sparks, and a "seal glint" on tap
// =====================================================================================

private val BrassC = Color(0xFFE9AE62)
private val BrassLight = Color(0xFFFFE0A6)

@Composable
private fun AboutHero(onBack: () -> Unit) {
    val motion = rememberSceneMotion()
    val draw = rememberIntro(3_000, motion, delayMs = 300)
    val words = rememberIntro(1_200, motion, delayMs = 2_900)
    val spin = rememberLoop(90_000, motion)
    val embers = rememberLoop(7_000, motion)
    val shimmer = rememberLoop(6_000, motion)
    val glint = remember { Animatable(1f) }
    var taps by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()

    Box(
        Modifier.fillMaxWidth().height(440.dp)
            .clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))
            .background(Brush.radialGradient(listOf(Color(0xFF15606E), Color(0xFF0A3540), Color(0xFF062229)), radius = 1400f)),
    ) {
        Canvas(Modifier.matchParentSize().testTag("about_hero_scene")) {
            val c = Offset(size.width / 2, size.height * 0.40f)
            drawRangoliRing(c, spin.value, draw.value)
            drawEmbers(c, embers.value, draw.value)
            val g = glint.value
            if (g < 1f) drawGlintWaves(c, g)
            scale(sealPress(g), c) { drawLogoDrawing(c, draw.value, shimmer.value) }
            if (g < 1f) {
                drawGlintSweep(c, g)
                drawGlintStars(c, g, taps)
            }
        }
        // tap the logo: it presses in like a seal being stamped, then a glint of light crosses it
        Box(
            Modifier.align(Alignment.TopCenter).padding(top = 108.dp).size(170.dp).clip(CircleShape)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    taps++
                    haptics.confirm()
                    if (motion) scope.launch { glint.snapTo(0f); glint.animateTo(1f, tween(GLINT_MS, easing = LinearEasing)) }
                }
                .semantics { contentDescription = "Tenura logo" }
                .testTag("about_logo"),
        )

        Row(Modifier.statusBarsPadding().padding(12.dp)) {
            IconButton(onClick = onBack, modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.12f))) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
        }
        Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            RisingTitle("Tenura", words.value)
            Spacer(Modifier.height(6.dp))
            Text(
                "Rent, beautifully kept.",
                color = Color.White.copy(alpha = 0.78f * words.value), style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.graphicsLayer { translationY = (1 - words.value) * 12.dp.toPx() },
            )

        }
    }
}

/** The name rises in letter by letter. */
@Composable
private fun RisingTitle(text: String, progress: Float) {
    Row(Modifier.semantics { contentDescription = text }) {
        text.forEachIndexed { i, ch ->
            val local = ((progress * (text.length + 6) - i) / 6f).coerceIn(0f, 1f)
            Text(
                ch.toString(), color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.graphicsLayer { alpha = local; translationY = (1 - local) * 18.dp.toPx() },
            )
        }
    }
}

/** Two dotted rings and twelve petals that turn very slowly in opposite directions. */
private fun DrawScope.drawRangoliRing(c: Offset, spin: Float, appear: Float) {
    val u = density
    val a = (appear * 1.4f).coerceAtMost(1f)
    rotate(spin * 360f, c) {
        for (i in 0 until 48) {
            val t = 2 * PI.toFloat() * i / 48
            drawCircle(BrassC.copy(alpha = 0.35f * a), 1.6f * u, Offset(c.x + cos(t) * 118 * u, c.y + sin(t) * 118 * u))
        }
        for (k in 0 until 12) {
            val t = 2 * PI.toFloat() * k / 12
            val tip = Offset(c.x + cos(t) * 108 * u, c.y + sin(t) * 108 * u)
            val l = Offset(c.x + cos(t - 0.13f) * 92 * u, c.y + sin(t - 0.13f) * 92 * u)
            val r = Offset(c.x + cos(t + 0.13f) * 92 * u, c.y + sin(t + 0.13f) * 92 * u)
            val base = Offset(c.x + cos(t) * 84 * u, c.y + sin(t) * 84 * u)
            drawPath(Path().apply {
                moveTo(base.x, base.y); quadraticTo(l.x, l.y, tip.x, tip.y); quadraticTo(r.x, r.y, base.x, base.y)
            }, BrassC.copy(alpha = 0.22f * a), style = Stroke(1.1f * u))
        }
    }
    rotate(-spin * 720f, c) {
        for (i in 0 until 24) {
            val t = 2 * PI.toFloat() * i / 24
            drawCircle(Color.White.copy(alpha = 0.18f * a), 1.2f * u, Offset(c.x + cos(t) * 132 * u, c.y + sin(t) * 132 * u))
        }
    }
    drawCircle(Brush.radialGradient(listOf(BrassC.copy(alpha = 0.18f * a), Color.Transparent), c, 110 * u), 110 * u, c)
}

/** Sparks rising from below the logo like a diya's embers. */
private fun DrawScope.drawEmbers(c: Offset, loop: Float, appear: Float) {
    val u = density
    for (i in 0 until 16) {
        val seed = (i * 0.618f) % 1f
        val p = (loop * (1 + i % 3) + seed) % 1f
        val x = c.x + (seed - 0.5f) * 190 * u + sin(2 * PI.toFloat() * (p * 2 + seed)) * 8 * u
        val y = c.y + 120 * u - p * 230 * u
        val alpha = sin(PI.toFloat() * p) * 0.8f * appear
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFC46B).copy(alpha = alpha), Color.Transparent), Offset(x, y), 5 * u), 5 * u, Offset(x, y))
        drawCircle(Color(0xFFFFF1C8).copy(alpha = alpha), 1.3f * u, Offset(x, y))
    }
}

/** Size of the seal in the About hero: the outer ring sits just inside the rangoli petals. */
private val SealUnitDp = 1.4f

/** Local 0..1 progress of a stage that runs from [from] to [to] of the overall [p]. */
private fun stage(p: Float, from: Float, to: Float) = ((p - from) / (to - from)).coerceIn(0f, 1f)

/**
 * The logo assembles itself:
 * 1. a glowing brass pen traces the plinth, the short tower, the bridge, the tall tower and the door;
 * 2. the brass fills in as the pen lines fade;
 * 3. the windows light up floor by floor, then settle until only the one warm window stays lit;
 * 4. the double ring closes clockwise around the towers, making it a seal.
 * Once complete, a light sweep crosses the brass every few seconds and the lit window glows softly.
 */
private fun DrawScope.drawLogoDrawing(c: Offset, progress: Float, shimmer: Float) {
    val u = density
    val unit = SealUnitDp * u
    val markUnit = unit * BrandMark.SEAL_MARK_SCALE
    val trace = stage(progress, 0f, 0.55f)
    val fillIn = stage(progress, 0.45f, 0.68f)
    val lights = stage(progress, 0.58f, 0.9f)
    val ring = stage(progress, 0.66f, 1f)

    // 1. the pen
    val strokes = BrandMark.drawOrder.map { brandPath(it, c, markUnit) }
    val measures = strokes.map { PathMeasure().apply { setPath(it, false) } }
    val total = measures.sumOf { it.length.toDouble() }.toFloat()
    var remaining = total * trace
    val penAlpha = 1f - fillIn
    val stroke = Stroke(2.2f * markUnit, cap = StrokeCap.Round, join = StrokeJoin.Round)
    var pen: Offset? = null
    if (penAlpha > 0f) measures.forEach { m ->
        if (remaining <= 0f) return@forEach
        val len = minOf(m.length, remaining)
        val seg = Path()
        m.getSegment(0f, len, seg, true)
        drawPath(seg, BrassC.copy(alpha = 0.25f * penAlpha), style = Stroke(stroke.width * 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(seg, BrassC.copy(alpha = penAlpha), style = stroke)
        if (len < m.length) pen = m.getPosition(len)
        remaining -= m.length
    }

    // 2. the brass
    if (fillIn > 0f) drawBrandMark(c, markUnit, BrassC.copy(alpha = fillIn), twoTone = true)

    // 3. windows light up floor by floor (bottom first), then all but one settle
    if (lights > 0f && lights < 1f) {
        val windows = (BrandMark.shortWindows + BrandMark.tallWindows).sortedByDescending { it.t }
        windows.forEachIndexed { i, w ->
            if (w == BrandMark.litWindow) return@forEachIndexed
            val on = stage(lights, i * 0.06f, i * 0.06f + 0.2f)
            val off = stage(lights, 0.7f, 1f)
            val a = on * (1f - off)
            if (a > 0f) drawPath(brandPath(BrandMark.box(w), c, markUnit), LitWindow.copy(alpha = 0.9f * a))
        }
    }
    if (progress >= 1f) {
        // the lit window breathes gently
        val glow = 0.5f + 0.5f * sin(2 * PI.toFloat() * shimmer)
        val lw = BrandMark.litWindow
        val wc = Offset(c.x + ((lw.l + lw.r) / 2 - BrandMark.CENTER) * markUnit, c.y + ((lw.t + lw.b) / 2 - (BrandMark.bounds.t + BrandMark.bounds.b) / 2) * markUnit)
        drawCircle(Brush.radialGradient(listOf(LitWindow.copy(alpha = 0.28f * glow), Color.Transparent), wc, 16 * markUnit), 16 * markUnit, wc)
    }

    // 4. the ring
    drawSealRings(c, unit, BrassC, ring)
    if (ring in 0.001f..0.999f) {
        val angle = (-90f + 360f * ring) * PI.toFloat() / 180f
        val r = BrandMark.RING_OUTER * unit
        pen = Offset(c.x + cos(angle) * r, c.y + sin(angle) * r)
    }

    // the glowing pen tip while drawing
    pen?.let { p ->
        drawCircle(Brush.radialGradient(listOf(BrassLight, BrassC.copy(alpha = 0f)), p, 16 * u), 16 * u, p)
        drawCircle(Color.White, 2.6f * u, p)
    }

    // once complete: a light sweep across the brass every few seconds
    if (progress >= 1f) {
        val sweep = (shimmer * 1.6f - 0.3f)
        if (sweep in 0f..1f) {
            val span = BrandMark.VIEWBOX * markUnit
            val left = c.x - span / 2
            val top = c.y - span / 2
            val x = left - span * 0.3f + sweep * span * 1.6f
            val band = Brush.linearGradient(
                listOf(Color.Transparent, Color.White.copy(alpha = 0.55f), Color.Transparent),
                start = Offset(x, top), end = Offset(x + span * 0.35f, top + span),
            )
            clipPath(brandPath(BrandMark.silhouette, c, markUnit, evenOdd = true)) { drawRect(band) }
        }
    }
}

// -------------------------------------------------------------------------------------
//  Seal glint (on tap). Everything runs off one 0..1 progress so it stays in step.
// -------------------------------------------------------------------------------------

private const val GLINT_MS = 1_500

private fun easeOut(t: Float) = 1f - (1f - t) * (1f - t) * (1f - t)
private fun easeInOut(t: Float) = if (t < 0.5f) 4 * t * t * t else 1 - (-2 * t + 2).let { it * it * it } / 2

/**
 * Scale of the seal: a quick 4% press, then a soft damped spring back to rest,
 * like a brass seal being stamped.
 */
internal fun sealPress(p: Float): Float {
    if (p >= 1f) return 1f
    val down = 0.1f
    return if (p < down) 1f - 0.04f * easeOut(p / down)
    else {
        val q = (p - down) / (1f - down)
        1f - 0.04f * exp(-5.5f * q) * cos(9f * q)
    }
}

/** Two fine gold rings ripple outwards from the seal and fade, the second a beat behind. */
private fun DrawScope.drawGlintWaves(c: Offset, p: Float) {
    val u = density
    val start = BrandMark.RING_OUTER * SealUnitDp * u
    listOf(0.08f to 1f, 0.22f to 0.6f).forEach { (delay, strength) ->
        val t = stage(p, delay, delay + 0.62f)
        if (t <= 0f || t >= 1f) return@forEach
        val e = easeOut(t)
        val r = start + e * 74 * u
        val a = (1f - t) * (1f - t) * strength
        drawCircle(BrassLight.copy(alpha = 0.18f * a), r, c, style = Stroke((10f - 7f * e) * u))
        drawCircle(BrassLight.copy(alpha = 0.85f * a), r, c, style = Stroke(1.2f * u))
    }
    // a soft bloom behind the seal at the moment of the press
    val bloom = stage(p, 0.05f, 0.6f)
    if (bloom in 0.0001f..0.9999f) {
        val a = sin(PI.toFloat() * bloom) * 0.35f
        drawCircle(Brush.radialGradient(listOf(BrassLight.copy(alpha = a), Color.Transparent), c, start * 1.25f), start * 1.25f, c)
    }
}

/** A bright, narrow band of light sweeps diagonally across the brass towers. */
private fun DrawScope.drawGlintSweep(c: Offset, p: Float) {
    val t = stage(p, 0.12f, 0.62f)
    if (t <= 0f || t >= 1f) return
    val markUnit = SealUnitDp * density * BrandMark.SEAL_MARK_SCALE
    val span = BrandMark.VIEWBOX * markUnit
    val left = c.x - span / 2
    val top = c.y - span / 2
    val x = left - span * 0.45f + easeInOut(t) * span * 1.7f
    val band = Brush.linearGradient(
        0f to Color.Transparent, 0.42f to Color.White.copy(alpha = 0.35f), 0.5f to Color.White.copy(alpha = 0.95f),
        0.58f to Color.White.copy(alpha = 0.35f), 1f to Color.Transparent,
        start = Offset(x, top), end = Offset(x + span * 0.32f, top + span),
    )
    scale(sealPress(p), c) {
        clipPath(brandPath(BrandMark.silhouette, c, markUnit, evenOdd = true)) { drawRect(band) }
    }
}

/**
 * A few four-pointed glints twinkle on the ring, one after another, after the sweep passes.
 * [taps] turns the starting point so repeated taps don't look identical.
 */
private fun DrawScope.drawGlintStars(c: Offset, p: Float, taps: Int) {
    val u = density
    val r = BrandMark.RING_OUTER * SealUnitDp * u
    val count = 5
    for (i in 0 until count) {
        val start = 0.3f + i * 0.08f
        val t = stage(p, start, start + 0.32f)
        if (t <= 0f || t >= 1f) continue
        val angle = (-60f + taps * 47f + i * 72f + (i % 2) * 14f) * PI.toFloat() / 180f
        val radius = r + (if (i % 2 == 0) 2f else 16f) * u
        val at = Offset(c.x + cos(angle) * radius, c.y + sin(angle) * radius)
        val k = sin(PI.toFloat() * t)                       // grows then shrinks
        val arm = (if (i % 2 == 0) 11f else 7f) * u * k
        drawCircle(Brush.radialGradient(listOf(BrassLight.copy(alpha = 0.55f * k), Color.Transparent), at, arm * 1.3f), arm * 1.3f, at)
        rotate(t * 45f, at) { drawSparkle(at, arm, Color.White.copy(alpha = k)) }
    }
}

/** A slim four-pointed star centred on [at]. */
private fun DrawScope.drawSparkle(at: Offset, arm: Float, colour: Color) {
    if (arm <= 0f) return
    val w = arm * 0.16f
    drawPath(Path().apply {
        moveTo(at.x, at.y - arm)
        quadraticTo(at.x + w, at.y - w, at.x + arm, at.y)
        quadraticTo(at.x + w, at.y + w, at.x, at.y + arm)
        quadraticTo(at.x - w, at.y + w, at.x - arm, at.y)
        quadraticTo(at.x - w, at.y - w, at.x, at.y - arm)
        close()
    }, colour)
}

// =====================================================================================
//  Cards
// =====================================================================================

@Composable
private fun PrivacyPolicySheet(onDismiss: () -> Unit) {
    AppSheet(onDismiss, "Privacy policy", subtitle = "Last updated ${PrivacyPolicy.UPDATED}", primaryLabel = "Close", onPrimary = onDismiss, secondaryLabel = null, testTag = "privacy_sheet") {
        PrivacyPolicy.sections.forEach { section ->
            Text(
                section.title, style = MaterialTheme.typography.titleMedium, color = Brand.Ink,
                modifier = Modifier.padding(top = 14.dp, bottom = 2.dp).semantics { heading() },
            )
            section.points.forEach {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = Brand.Muted, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}

@Composable
private fun CreditsCard() {
    AppCard(Modifier.fillMaxWidth().testTag("about_credits")) {
        Text("Built with", style = MaterialTheme.typography.titleMedium, color = Brand.Ink)
        Spacer(Modifier.height(4.dp))
        listOf(
            "Plus Jakarta Sans" to "SIL Open Font License 1.1",
            "Kotlin and Jetpack Compose" to "Apache License 2.0",
            "AndroidX Room, WorkManager, Biometric" to "Apache License 2.0",
            "ZXing (QR codes)" to "Apache License 2.0",
        ).forEachIndexed { i, (name, licence) ->
            if (i > 0) HorizontalDivider(color = Brand.Line)
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(name, style = MaterialTheme.typography.bodyMedium, color = Brand.Ink, modifier = Modifier.weight(1f))
                Text(licence, style = MaterialTheme.typography.bodySmall, color = Brand.Muted, textAlign = TextAlign.End, modifier = Modifier.weight(0.7f))
            }
        }
    }
}
