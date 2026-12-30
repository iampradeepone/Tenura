package com.tenura.app.ui.onboarding

import com.tenura.app.ui.components.whatsAppStyled
import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tenura.app.domain.Money
import com.tenura.app.domain.WelcomeStory
import com.tenura.app.domain.WelcomeStory.easeOut
import com.tenura.app.domain.WelcomeStory.easeOutBack
import com.tenura.app.domain.WelcomeStory.stage
import com.tenura.app.ui.components.BrassButton
import com.tenura.app.ui.components.HeroSky
import com.tenura.app.ui.components.LogoMark
import com.tenura.app.ui.components.rememberHaptics
import com.tenura.app.ui.components.rememberHeroSky
import com.tenura.app.ui.components.rememberLoop
import com.tenura.app.ui.components.rememberSceneMotion
import com.tenura.app.ui.theme.Brand
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/** Remembers whether the welcome slides were already shown. */
object OnboardingPrefs {
    private const val FILE = "app_prefs"
    private const val KEY_DONE = "onboarding_done"

    fun isDone(context: Context): Boolean =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY_DONE, false)

    fun markDone(context: Context) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY_DONE, true).apply()
    }
}

private data class Slide(val title: String, val body: String)

private val slides = listOf(
    Slide("All your homes,\nin one calm place", "Apartments, houses and more — every unit and tenant organised the way you think about them."),
    Slide("Know who has paid,\nin five seconds", "This month's collection, overdue tenants and vacant units — the moment you open the app."),
    Slide("Professional receipts\nin one tap", "Every payment gets a numbered PDF receipt to share on WhatsApp — UPI, cash, bank or cheque."),
    Slide("Gentle reminders,\nright on time", "A polite WhatsApp nudge with the exact amount, plus alerts before agreements end."),
)

/**
 * First-launch tour: four swipeable slides over the real time-of-day sky, with a white text sheet.
 *
 * Each slide plays a short story (about two seconds, [WelcomeStory.STORY_MS]) when it comes into view, then rests:
 * the property card draws itself; the month adds itself up; a receipt prints, is stamped and sent; a reminder goes
 * out at 9 AM. Swiping back replays a slide. While dragging, the layers move at different speeds (parallax).
 * With the phone's "Remove animations" on (or in UI tests) every slide simply shows its finished picture.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    val pager = rememberPagerState(pageCount = { slides.size })
    val scope = rememberCoroutineScope()
    val page = pager.currentPage
    val last = page == slides.lastIndex
    val motion = rememberSceneMotion()
    val haptics = rememberHaptics()

    // One story clock per slide: plays when the slide becomes current, rewinds once it's fully off screen.
    val stories = remember { List(slides.size) { Animatable(if (motion) 0f else 1f) } }
    stories.forEachIndexed { i, story ->
        LaunchedEffect(page == i, motion) {
            if (!motion) story.snapTo(1f)
            else if (page == i && story.value < 1f) {
                story.animateTo(1f, tween(((1f - story.value) * WelcomeStory.STORY_MS).toInt().coerceAtLeast(1), easing = LinearEasing))
            }
        }
    }
    LaunchedEffect(pager.settledPage, motion) {
        if (motion) stories.forEachIndexed { i, s -> if (i != pager.settledPage) s.snapTo(0f) }
    }
    // The title rises word by word each time the slide changes.
    val textIn = remember { Animatable(1f) }
    LaunchedEffect(page, motion) {
        if (motion) { textIn.snapTo(0f); textIn.animateTo(1f, tween(WelcomeStory.TEXT_MS, easing = LinearEasing)) } else textIn.snapTo(1f)
    }
    // Get started: a short burst of light from the logo, then Home.
    val burst = remember { Animatable(0f) }
    var leaving by remember { mutableStateOf(false) }
    fun start() {
        if (leaving) return
        leaving = true
        if (!motion) { onFinish(); return }
        haptics.confirm()
        scope.launch { burst.animateTo(1f, tween(WelcomeStory.BURST_MS)); onFinish() }
    }

    val sky = rememberHeroSky()
    BoxWithConstraints(Modifier.fillMaxSize().background(Brand.Teal).testTag("onboarding")) {
        val landscape = maxWidth > maxHeight
        val pageWidth = with(LocalDensity.current) { maxWidth.toPx() * if (landscape) 0.45f else 1f }
        val portraitPanelHeight = maxHeight * 0.65f
        // The sky drifts at a fifth of the swipe speed; read during drawing only, so swiping doesn't recompose.
        Canvas(Modifier.fillMaxSize()) { drawWelcomeSky(sky, pager.currentPage + pager.currentPageOffsetFraction) }
        LogoMark(
            Modifier.size(520.dp).offset(x = (-90).dp, y = 60.dp)
                .graphicsLayer { translationX = -(pager.currentPage + pager.currentPageOffsetFraction) * pageWidth * 0.12f },
            color = Brand.Brass.copy(alpha = 0.05f),
        )

        Column(Modifier.fillMaxSize().displayCutoutPadding()) {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = if (landscape) 4.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (page > 0) {
                    IconButton(
                        onClick = { scope.launch { pager.animateScrollToPage(page - 1) } },
                        modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.1f)),
                    ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous", tint = Color.White) }
                } else {
                    LogoMark(Modifier.size(28.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Tenura", color = Color.White, style = MaterialTheme.typography.titleSmall)
                }
                Spacer(Modifier.weight(1f))
                if (!last) {
                    TextButton(
                        onClick = onFinish,
                        modifier = Modifier.clip(RoundedCornerShape(22.dp)).background(Color.White.copy(alpha = 0.1f)).testTag("onboarding_skip"),
                    ) { Text("Skip", color = Color.White, style = MaterialTheme.typography.labelLarge) }
                }
            }

            val illustrations: @Composable (Modifier) -> Unit = { modifier ->
                HorizontalPager(state = pager, modifier = modifier) { index ->
                    // The back layers lag behind the mock-up to give the swipe depth.
                    val lag = Modifier.graphicsLayer { translationX = pager.offsetOf(index) * pageWidth * 0.4f }
                    val p = stories[index].value
                    val density = LocalDensity.current
                    val illustrationScale = if (landscape) density.fontScale.coerceAtMost(1.15f) else density.fontScale
                    Box(Modifier.fillMaxSize().padding(horizontal = if (landscape) 12.dp else 24.dp), contentAlignment = Alignment.Center) {
                        // Keep text drawn into the mock-ups inside their frame. The reading panel uses system scaling.
                        CompositionLocalProvider(LocalDensity provides Density(density.density, illustrationScale)) {
                            when (index) {
                                0 -> HomesVignette(p, lag)
                                1 -> CollectionVignette(p, lag)
                                2 -> ReceiptVignette(p, lag, onStamp = { if (motion) haptics.tap() })
                                else -> ReminderVignette(p, lag)
                            }
                        }
                    }
                }
            }
            val captions: @Composable (Modifier) -> Unit = { modifier ->
                WelcomePanel(
                    page = page,
                    textProgress = textIn.value,
                    storyProgress = stories[page].value,
                    motion = motion,
                    compact = landscape,
                    onNext = { scope.launch { pager.animateScrollToPage(page + 1) } },
                    onStart = { start() },
                    modifier = modifier,
                )
            }

            if (landscape) {
                Row(Modifier.weight(1f).fillMaxWidth().navigationBarsPadding()) {
                    illustrations(Modifier.weight(0.45f).fillMaxHeight())
                    captions(Modifier.weight(0.55f).fillMaxHeight().padding(end = 8.dp, bottom = 8.dp))
                }
            } else {
                illustrations(Modifier.weight(1f).fillMaxWidth().clipToBounds())
                captions(Modifier.fillMaxWidth().heightIn(max = portraitPanelHeight))
            }
        }

        // The send-off: warm light blooming from where the logo sits, over everything.
        if (burst.value > 0f) {
            Canvas(Modifier.fillMaxSize()) {
                val b = burst.value
                val c = Offset(size.width / 2, size.height * 0.30f)
                val r = size.maxDimension * (0.15f + 1.1f * easeOut(b))
                drawCircle(Brush.radialGradient(listOf(Color(0xFFFFE0A6).copy(alpha = 0.95f), Brand.Brass.copy(alpha = 0.55f), Color.Transparent), c, r), r, c)
                drawRect(Color(0xFFFFF4DC).copy(alpha = stage(b, 0.55f, 1f) * 0.9f))
            }
        }
    }
}

/** Scroll the copy on short screens while keeping the slide actions in reach. */
@Composable
private fun WelcomePanel(
    page: Int,
    textProgress: Float,
    storyProgress: Float,
    motion: Boolean,
    compact: Boolean,
    onNext: () -> Unit,
    onStart: () -> Unit,
    modifier: Modifier,
) {
    val last = page == slides.lastIndex
    val shape = if (compact) RoundedCornerShape(24.dp) else RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    Column(
        modifier.clip(shape).background(Brand.Card).navigationBarsPadding()
            .padding(
                start = if (compact) 16.dp else 26.dp,
                end = if (compact) 16.dp else 26.dp,
                top = if (compact) 12.dp else 30.dp,
                bottom = if (compact) 8.dp else 26.dp,
            ),
    ) {
        val copyScroll = rememberScrollState()
        LaunchedEffect(page) { copyScroll.scrollTo(0) }
        Column(Modifier.weight(1f, fill = false).verticalScroll(copyScroll)) {
            Text(
                "0${page + 1} / 0${slides.size}", color = Brand.BrassText,
                style = MaterialTheme.typography.labelMedium, letterSpacing = 2.sp,
                modifier = Modifier.testTag("onboarding_step"),
            )
            Spacer(Modifier.height(10.dp))
            RisingTitle(slides[page].title, textProgress)
            Spacer(Modifier.height(10.dp))
            val bodyIn = stage(textProgress, 0.45f, 1f)
            Text(
                slides[page].body, style = MaterialTheme.typography.bodyLarge, color = Brand.Muted, lineHeight = 23.sp,
                modifier = Modifier.heightIn(min = if (compact) 0.dp else 72.dp)
                    .graphicsLayer { alpha = bodyIn; translationY = (1 - bodyIn) * 10.dp.toPx() },
            )
        }
        Spacer(Modifier.height(if (compact) 8.dp else 18.dp))
        if (last) {
            Dots(page, storyProgress)
            Spacer(Modifier.height(if (compact) 8.dp else 16.dp))
            GlowingStart(motion, onStart)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Dots(page, storyProgress)
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = onNext,
                    modifier = Modifier.size(if (compact) 52.dp else 60.dp)
                        .clip(RoundedCornerShape(20.dp)).background(Brand.Teal).testTag("onboarding_next"),
                ) { Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next", tint = Brand.Brass) }
            }
        }
    }
}

/** How far slide [index] is from the middle of the screen: 0 centred, ±1 one page away. */
@OptIn(ExperimentalFoundationApi::class)
private fun PagerState.offsetOf(index: Int): Float = (currentPage - index) + currentPageOffsetFraction

/** The time-of-day sky (same clock as Home), with a few stars at night that drift slowly as you swipe. */
private fun DrawScope.drawWelcomeSky(sky: HeroSky, scroll: Float) {
    drawRect(Brush.verticalGradient(listOf(sky.top, sky.bottom, Brand.TealDeep), 0f, size.height))
    if (sky.golden > 0.05f) {
        drawRect(Brush.radialGradient(listOf(Color(0xFFF2A15E).copy(alpha = 0.20f * sky.golden), Color.Transparent),
            Offset(size.width * 0.8f, size.height * 0.45f), size.width))
    }
    if (sky.night > 0.3f) {
        val span = size.width * 1.6f
        var seed = 29
        repeat(26) { i ->
            seed = (seed * 1103515245 + 12345) and 0x7fffffff
            val sx = (seed % 1000) / 1000f
            seed = (seed * 1103515245 + 12345) and 0x7fffffff
            val sy = (seed % 1000) / 1000f
            val x = ((sx * span - scroll * size.width * 0.2f) % span + span) % span - size.width * 0.3f
            drawCircle(Color.White.copy(alpha = sky.night * (0.3f + (i % 3) * 0.2f)), (0.7f + (i % 3) * 0.4f) * density, Offset(x, sy * size.height * 0.55f))
        }
    }
}

/** The title rises in word by word; TalkBack reads it as one heading. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RisingTitle(title: String, progress: Float) {
    // Each word with its position in the whole title, worked out once (not while composing).
    val lines = remember(title) {
        var n = 0
        title.split('\n').map { line -> line.split(' ').map { word -> word to n++ } }
    }
    val total = lines.sumOf { it.size }
    Column(Modifier.clearAndSetSemantics { contentDescription = title.replace('\n', ' '); heading() }) {
        lines.forEach { line ->
            FlowRow {
                line.forEach { (word, index) ->
                    val w = WelcomeStory.word(progress, index, total)
                    Text(
                        "$word ", style = MaterialTheme.typography.headlineMedium, color = Brand.Ink, lineHeight = 32.sp,
                        modifier = Modifier.graphicsLayer { alpha = w; translationY = (1 - easeOut(w)) * 14.dp.toPx() },
                    )
                }
            }
        }
    }
}

/** Page dots; the current one fills like a progress bar while its story plays. */
@Composable
private fun Dots(current: Int, progress: Float) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        slides.indices.forEach { i ->
            val active = i == current
            Box(
                Modifier.width(if (active) 26.dp else 8.dp).height(8.dp).clip(RoundedCornerShape(4.dp))
                    .background(if (active) Brand.TealTint else Brand.Outline)
                    .drawBehind { if (active) drawRect(Brand.TealLink, size = Size(size.width * progress.coerceIn(0.15f, 1f), size.height)) },
            )
        }
    }
}

/** Get started, with a soft brass glow breathing around it. */
@Composable
private fun GlowingStart(motion: Boolean, onClick: () -> Unit) {
    val breathe = rememberLoop(2_400, motion)
    Box(
        Modifier.fillMaxWidth().drawBehind {
            val g = if (motion) 0.5f + 0.5f * sin(2f * PI.toFloat() * breathe.value) else 0.6f
            val spread = (4 + 6 * g) * density
            drawRoundRect(
                Brand.Brass.copy(alpha = 0.18f + 0.14f * g), Offset(-spread, -spread),
                Size(size.width + 2 * spread, size.height + 2 * spread), CornerRadius(18.dp.toPx() + spread),
            )
        },
    ) {
        BrassButton("Get started", onClick, Modifier.fillMaxWidth().heightIn(min = 58.dp).testTag("onboarding_start"))
    }
}

// ---------------------------------------------------------------- vignettes (mini app scenes)

@Composable
private fun WhiteCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(modifier = modifier.shadow(24.dp, RoundedCornerShape(24.dp), clip = false), shape = RoundedCornerShape(24.dp), color = Brand.Card) {
        content()
    }
}

@Composable
private fun StatusDotSmall(color: Color) = Box(Modifier.size(8.dp).clip(CircleShape).background(color))

/** Slide 1: a brass pen traces the property card, unit tiles pop in, the cards behind rise, then the chips. */
@Composable
private fun HomesVignette(p: Float, lag: Modifier) {
    val outline = stage(p, 0f, 0.26f)
    val fill = stage(p, 0.2f, 0.36f)
    val percent = WelcomeStory.countUp(86, stage(p, 0.3f, 0.62f))
    val back = easeOut(stage(p, 0.58f, 0.82f))
    val chips = easeOut(stage(p, 0.74f, 0.96f))
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.TopCenter) {
            // Two softer cards peeking behind the main one, like a stack of properties.
            Box(lag.graphicsLayer { alpha = back; translationY = (1 - back) * 26.dp.toPx() }, contentAlignment = Alignment.TopCenter) {
                Box(Modifier.width(250.dp).height(60.dp).clip(RoundedCornerShape(22.dp)).background(Color.White.copy(alpha = 0.07f)))
                Box(Modifier.padding(top = 14.dp).width(275.dp).height(64.dp).clip(RoundedCornerShape(22.dp)).background(Color.White.copy(alpha = 0.12f)))
            }
            Box(Modifier.padding(top = 30.dp).width(300.dp)) {
                WhiteCard(Modifier.fillMaxWidth().graphicsLayer { alpha = fill }) {
                    Column(Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).background(Brand.TealTint), contentAlignment = Alignment.Center) {
                                LogoMark(Modifier.size(26.dp), color = Brand.TealLink)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Lakeview Residences", style = MaterialTheme.typography.titleMedium, color = Brand.Ink)
                                Text("12 units · 10 let", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                            }
                            Text("$percent%", style = MaterialTheme.typography.titleLarge, color = Brand.TealLink)
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("1RK" to Color(0xFF2E9E6A), "2BHK" to Color(0xFF2E9E6A), "3BHK" to Color(0xFFE2572B), "4BHK" to Color(0xFF9FB1B3))
                                .forEachIndexed { i, (label, color) ->
                                    val t = stage(p, 0.34f + i * 0.08f, 0.5f + i * 0.08f)
                                    Column(
                                        Modifier.weight(1f)
                                            .graphicsLayer { alpha = t; val s = 0.6f + 0.4f * easeOutBack(t); scaleX = s; scaleY = s }
                                            .clip(RoundedCornerShape(12.dp)).background(Brand.Background).padding(vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        StatusDotSmall(color)
                                        Spacer(Modifier.height(4.dp))
                                        Text(label, style = MaterialTheme.typography.labelSmall, color = Brand.Ink)
                                    }
                                }
                        }
                    }
                }
                // The pen drawing the card's outline, fading as the card fills in.
                if (fill < 1f) {
                    Canvas(Modifier.matchParentSize()) {
                        val inset = 1.dp.toPx()
                        val r = 24.dp.toPx()
                        val path = Path().apply {
                            addRoundRect(androidx.compose.ui.geometry.RoundRect(inset, inset, size.width - inset, size.height - inset, CornerRadius(r)))
                        }
                        val m = PathMeasure().apply { setPath(path, false) }
                        val seg = Path()
                        m.getSegment(0f, m.length * outline, seg, true)
                        val a = 1f - fill
                        drawPath(seg, Brand.Brass.copy(alpha = 0.3f * a), style = Stroke(6.dp.toPx(), cap = StrokeCap.Round))
                        drawPath(seg, Brand.Brass.copy(alpha = a), style = Stroke(2.2f.dp.toPx(), cap = StrokeCap.Round))
                        if (outline in 0.001f..0.999f) {
                            val pen = m.getPosition(m.length * outline)
                            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFE0A6), Brand.Brass.copy(alpha = 0f)), pen, 16.dp.toPx()), 16.dp.toPx(), pen)
                            drawCircle(Color.White, 2.6f.dp.toPx(), pen)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Row(
            lag.graphicsLayer { alpha = chips; translationY = (1 - chips) * 16.dp.toPx() },
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Skyline Heights · 10", color = Color.White, style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.1f)).padding(horizontal = 14.dp, vertical = 8.dp))
            Text("Houses · 12", color = Brand.TealDeep, style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(Brand.Brass).padding(horizontal = 14.dp, vertical = 8.dp))
        }
    }
}

/** Slide 2: the amount counts up as the ring sweeps and the bar fills; then the overdue tenant slides in and pulses. */
@Composable
private fun CollectionVignette(p: Float, lag: Modifier) {
    val grow = stage(p, 0.1f, 0.56f)
    val amount = WelcomeStory.countUp(378_500, grow, 500)
    val ring = 0.83f * easeOut(grow)
    val toCollect = stage(p, 0.5f, 0.62f)
    val bar = stage(p, 0.2f, 0.62f)
    val legend = stage(p, 0.55f, 0.7f)
    val row = easeOut(stage(p, 0.62f, 0.82f))
    val pulse = WelcomeStory.pulse(stage(p, 0.82f, 1f), times = 2)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        WhiteCard(Modifier.width(310.dp)) {
            Column(Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Collected · November", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                        Text(Money.format(Money.rupees(amount)), style = MaterialTheme.typography.headlineMedium, color = Brand.TealLink)
                        Text("₹80,000 to collect", style = MaterialTheme.typography.labelMedium, color = Brand.BrassText,
                            modifier = Modifier.graphicsLayer { alpha = toCollect })
                    }
                    Box(Modifier.size(70.dp), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.size(70.dp)) {
                            val stroke = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                            val inset = stroke.width / 2
                            val arcSize = Size(size.width - stroke.width, size.height - stroke.width)
                            drawArc(Brand.TealTint, 0f, 360f, false, topLeft = Offset(inset, inset), size = arcSize, style = stroke)
                            if (ring > 0.001f) drawArc(Brand.Brass, -90f, 360f * ring, false, topLeft = Offset(inset, inset), size = arcSize, style = stroke)
                        }
                        Text("${(ring * 100).roundToInt()}%", style = MaterialTheme.typography.titleSmall, color = Brand.TealLink)
                    }
                }
                Spacer(Modifier.height(16.dp))
                // Paid · part paid · due soon · overdue · vacant, filling left to right.
                val segments = listOf(25f to Color(0xFF2E9E6A), 2f to Color(0xFF8C8A99), 2f to Color(0xFFE0A21B), 2f to Color(0xFFE2572B), 3f to Brand.Outline)
                val total = segments.sumOf { it.first.toDouble() }.toFloat()
                Row(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    var before = 0f
                    segments.forEach { (w, c) ->
                        val local = ((bar * total - before) / w).coerceIn(0f, 1f)
                        before += w
                        Box(Modifier.weight(w).height(10.dp).background(Brand.Line).drawBehind {
                            drawRect(c, size = Size(size.width * local, size.height))
                        })
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth().graphicsLayer { alpha = legend }, horizontalArrangement = Arrangement.SpaceBetween) {
                    listOf("Paid" to "25", "Overdue" to "2", "Vacant" to "3").forEach { (k, v) ->
                        Row { Text("$k ", style = MaterialTheme.typography.bodySmall, color = Brand.Muted); Text(v, style = MaterialTheme.typography.labelMedium, color = Brand.Ink) }
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(
            lag.graphicsLayer { alpha = row; translationX = (1 - row) * 140.dp.toPx() }
                .width(290.dp).clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.1f)).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(Brand.Brass), contentAlignment = Alignment.Center) {
                Text("RK", style = MaterialTheme.typography.labelMedium, color = Brand.TealDeep)
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text("Ramesh Kumar · A-203", style = MaterialTheme.typography.labelLarge, color = Color.White)
                Text(
                    "Overdue 12 days · ₹18,500", style = MaterialTheme.typography.labelMedium, color = Color(0xFFFFB48F),
                    modifier = Modifier.drawBehind {
                        if (pulse > 0f) {
                            val grow = (2 + 6 * pulse) * density
                            drawRoundRect(Color(0xFFFFB48F).copy(alpha = 0.22f * pulse), Offset(-grow, -grow / 2),
                                Size(size.width + 2 * grow, size.height + grow), CornerRadius(size.height))
                        }
                    },
                )
            }
        }
    }
}

/** Slide 3: a receipt prints out of a slot, the PAID stamp thumps down, and a paper-plane copy flies off to WhatsApp. */
@Composable
private fun ReceiptVignette(p: Float, lag: Modifier, onStamp: () -> Unit) {
    val print = stage(p, 0f, 0.34f)
    val slot = 1f - stage(p, 0.36f, 0.46f)
    val tilt = -3f * easeOut(stage(p, 0.34f, 0.44f))
    val stampT = stage(p, 0.44f, 0.58f)
    val ink = stage(p, 0.56f, 0.74f)
    val plane = stage(p, 0.6f, 0.92f)
    val sent = easeOut(stage(p, 0.8f, 0.96f))
    val stamped = p >= 0.56f
    LaunchedEffect(stamped) { if (stamped && p < 1f) onStamp() }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.width(300.dp), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.width(260.dp).height(12.dp).graphicsLayer { alpha = slot }.clip(RoundedCornerShape(6.dp)).background(Color(0xFF06222A)))
            Box(Modifier.padding(top = 6.dp).then(if (print < 1f) Modifier.clipToBounds() else Modifier)) {
                WhiteCard(
                    Modifier.padding(top = 4.dp).width(270.dp).graphicsLayer {
                        translationY = -(1 - print) * size.height
                        rotationZ = tilt
                    },
                ) {
                    Column {
                        Row(Modifier.fillMaxWidth().background(Brand.BrassTint).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(Brand.Teal), contentAlignment = Alignment.Center) {
                                LogoMark(Modifier.size(20.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("Lakeview Rentals", style = MaterialTheme.typography.labelLarge, color = Brand.TealLink)
                                Text("Rent receipt · LR/2026/1187", style = MaterialTheme.typography.labelSmall, color = Brand.BrassText)
                            }
                        }
                        Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Amount received", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                            Text("₹18,500", style = MaterialTheme.typography.displaySmall, color = Brand.TealLink)
                            Text("Rupees Eighteen Thousand Five Hundred only", style = MaterialTheme.typography.labelSmall, color = Brand.Muted, fontStyle = FontStyle.Italic, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(12.dp))
                            Box(Modifier.fillMaxWidth().height(1.dp).background(Brand.Line))
                            Spacer(Modifier.height(10.dp))
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Ramesh Kumar", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                                    Text("A-203 · UPI", style = MaterialTheme.typography.labelLarge, color = Brand.Ink)
                                }
                                Box(Modifier.size(62.dp), contentAlignment = Alignment.Center) {
                                    // ring of ink spreading as the stamp lands
                                    if (ink in 0.001f..0.999f) {
                                        Box(Modifier.size(62.dp).graphicsLayer { val s = 1f + 0.5f * ink; scaleX = s; scaleY = s; alpha = (1 - ink) * 0.6f }
                                            .border(2.dp, Color(0xFF2E9E6A), CircleShape))
                                    }
                                    Box(
                                        Modifier.size(62.dp).graphicsLayer {
                                            alpha = stage(stampT, 0f, 0.3f)
                                            val s = 1f + 0.7f * (1f - easeOutBack(stampT))
                                            scaleX = s; scaleY = s; rotationZ = -12f
                                        }.border(2.dp, Color(0xFF2E9E6A), CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) { Text("PAID", style = MaterialTheme.typography.labelLarge, color = Brand.SuccessText) }
                                }
                            }
                        }
                    }
                }
            }
            // A paper-plane copy leaves from the receipt's corner along a dotted trail.
            if (plane in 0.001f..0.999f) {
                Canvas(Modifier.matchParentSize()) {
                    val a = Offset(size.width * 0.78f, size.height * 0.62f)
                    val c = Offset(size.width * 1.05f, size.height * 0.30f)
                    val b = Offset(size.width * 1.25f, -size.height * 0.15f)
                    fun at(t: Float) = Offset(
                        (1 - t) * (1 - t) * a.x + 2 * (1 - t) * t * c.x + t * t * b.x,
                        (1 - t) * (1 - t) * a.y + 2 * (1 - t) * t * c.y + t * t * b.y,
                    )
                    val f = easeOut(plane)
                    val trail = Path().apply {
                        moveTo(a.x, a.y)
                        var t = 0f
                        while (t < f) { t = minOf(f, t + 0.03f); val q = at(t); lineTo(q.x, q.y) }
                    }
                    val fade = 1f - stage(plane, 0.75f, 1f)
                    drawPath(trail, Brand.Brass.copy(alpha = 0.8f * fade),
                        style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 7.dp.toPx()))))
                    val pos = at(f)
                    val ahead = at((f + 0.02f).coerceAtMost(1f))
                    val angle = kotlin.math.atan2(ahead.y - pos.y, ahead.x - pos.x)
                    val u = 9.dp.toPx() * (1f + 0.4f * f)
                    fun rot(dx: Float, dy: Float) = Offset(pos.x + dx * kotlin.math.cos(angle) - dy * kotlin.math.sin(angle), pos.y + dx * kotlin.math.sin(angle) + dy * kotlin.math.cos(angle))
                    val nose = rot(u * 1.6f, 0f); val left = rot(-u, -u); val tail = rot(-u * 0.4f, 0f); val right = rot(-u, u * 0.7f)
                    drawPath(Path().apply { moveTo(nose.x, nose.y); lineTo(left.x, left.y); lineTo(tail.x, tail.y); close() }, Color.White.copy(alpha = fade))
                    drawPath(Path().apply { moveTo(nose.x, nose.y); lineTo(tail.x, tail.y); lineTo(right.x, right.y); close() }, Color(0xFFDCE6E6).copy(alpha = fade))
                }
            }
        }
        Spacer(Modifier.height(22.dp))
        Row(
            lag.graphicsLayer { alpha = sent; translationY = (1 - sent) * 12.dp.toPx() }
                .clip(RoundedCornerShape(20.dp)).background(Color(0x382E9E6A)).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = Color(0xFFA7F0CB), modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text("Sent to Ramesh on WhatsApp", style = MaterialTheme.typography.labelLarge, color = Color(0xFFA7F0CB))
        }
    }
}

/** Slide 4: a clock ticks to 9:00, the notification drops in, the app "types", the reminder lands, the agreement pill flips. */
@Composable
private fun ReminderVignette(p: Float, lag: Modifier) {
    val clockT = stage(p, 0f, 0.2f)
    val clockAlpha = stage(p, 0f, 0.05f) * (1f - stage(p, 0.2f, 0.28f))
    val drop = stage(p, 0.2f, 0.34f)
    val chat = easeOut(stage(p, 0.32f, 0.44f))
    val typing = stage(p, 0.4f, 0.45f) * (1f - stage(p, 0.6f, 0.64f))
    val bubbleT = stage(p, 0.62f, 0.74f)
    val read = stage(p, 0.8f, 0.86f)
    val agreement = stage(p, 0.78f, 0.84f)
    val flip = easeOut(stage(p, 0.84f, 1f))
    Box(contentAlignment = Alignment.TopCenter) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                Modifier.graphicsLayer { alpha = drop; translationY = -(1 - easeOutBack(drop)) * 40.dp.toPx() }
                    .width(310.dp).clip(RoundedCornerShape(20.dp)).background(Color.White.copy(alpha = 0.12f)).padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(Brand.Brass), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Notifications, contentDescription = null, tint = Brand.TealDeep, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("2 tenants have overdue rent", style = MaterialTheme.typography.labelLarge, color = Color.White)
                    Text("Total pending ₹30,500 · 9:00 AM", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.7f))
                }
            }
            WhiteCard(Modifier.width(310.dp).graphicsLayer { alpha = chat; translationY = (1 - chat) * 20.dp.toPx() }) {
                Column(Modifier.background(Brand.ChatBackground).padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(32.dp).clip(CircleShape).background(Brand.Teal), contentAlignment = Alignment.Center) {
                            Text("RK", style = MaterialTheme.typography.labelSmall, color = Brand.Brass)
                        }
                        Spacer(Modifier.width(10.dp))
                        Text("Ramesh Kumar", style = MaterialTheme.typography.labelLarge, color = Brand.Ink)
                    }
                    Spacer(Modifier.height(12.dp))
                    Box {
                        Column(
                            Modifier.padding(start = 30.dp)
                                .graphicsLayer {
                                    alpha = stage(bubbleT, 0f, 0.5f)
                                    val s = 0.85f + 0.15f * easeOutBack(bubbleT); scaleX = s; scaleY = s
                                    transformOrigin = TransformOrigin(1f, 1f)
                                }
                                .clip(RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp)).background(Brand.ChatBubble).padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Text(
                                whatsAppStyled("Hi Ramesh 🙏 Your rent is pending.\n📅 *November 2026* · 🏠 *A-203*\n💰 Amount due: *₹18,500*\nUPI ID: ```lakeview@okhdfcbank```"),
                                style = MaterialTheme.typography.bodySmall, color = Brand.Ink, lineHeight = 18.sp,
                            )
                            Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                                Text("9:02 AM", style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
                                Spacer(Modifier.width(3.dp))
                                // double tick, grey → blue once read
                                Canvas(Modifier.size(16.dp, 10.dp)) {
                                    val c = lerp(Color(0xFF8C9A9B), Color(0xFF53BDEB), read)
                                    val w = 1.6f.dp.toPx()
                                    val u = size.width / 16f
                                    drawLine(c, Offset(1 * u, 5 * u), Offset(4 * u, 8 * u), w, StrokeCap.Round)
                                    drawLine(c, Offset(4 * u, 8 * u), Offset(9 * u, 2 * u), w, StrokeCap.Round)
                                    drawLine(c, Offset(7 * u, 8 * u), Offset(14 * u, 1 * u), w, StrokeCap.Round)
                                }
                            }
                        }
                        // three typing dots before the message arrives
                        if (typing > 0f) {
                            Row(
                                Modifier.padding(start = 30.dp).graphicsLayer { alpha = typing }
                                    .clip(RoundedCornerShape(14.dp, 14.dp, 14.dp, 4.dp)).background(Color.White).padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                repeat(3) { k ->
                                    val hop = maxOf(0f, sin((p * 14f - k * 0.35f) * PI.toFloat()))
                                    Box(Modifier.size(6.dp).graphicsLayer { translationY = -hop * 3.dp.toPx() }.clip(CircleShape).background(Color(0xFF8C9A9B)))
                                }
                            }
                        }
                    }
                }
            }
            Row(
                lag.graphicsLayer { alpha = agreement }
                    .width(310.dp).clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.08f)).padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Agreement · Priya, B-104", style = MaterialTheme.typography.labelLarge, color = Color.White, modifier = Modifier.weight(1f))
                // flips down like a calendar page
                Text(
                    "Ends in 15 days", style = MaterialTheme.typography.labelMedium, color = Brand.TealDeep,
                    modifier = Modifier.graphicsLayer {
                        rotationX = -90f * (1f - flip)
                        transformOrigin = TransformOrigin(0.5f, 0f)
                        cameraDistance = 12f * density
                    }.clip(RoundedCornerShape(10.dp)).background(Brand.Brass).padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
        // A small brass clock ticking to nine, where the notification is about to appear.
        if (clockAlpha > 0f) {
            Canvas(Modifier.padding(top = 4.dp).size(52.dp).graphicsLayer { alpha = clockAlpha }) {
                val c = center
                val r = size.minDimension / 2 - 2.dp.toPx()
                drawCircle(Color(0xFF0B2E36).copy(alpha = 0.6f), r, c)
                drawCircle(Brand.Brass, r, c, style = Stroke(2.5f.dp.toPx()))
                // minute hand sweeps up to 12, hour hand points at 9
                val minute = (-90f - 60f * (1f - clockT)) * PI.toFloat() / 180f
                val hour = 180f * PI.toFloat() / 180f
                drawLine(Color.White, c, Offset(c.x + kotlin.math.cos(minute) * r * 0.75f, c.y + kotlin.math.sin(minute) * r * 0.75f), 2.5f.dp.toPx(), StrokeCap.Round)
                drawLine(Brand.Brass, c, Offset(c.x + kotlin.math.cos(hour) * r * 0.5f, c.y + kotlin.math.sin(hour) * r * 0.5f), 2.5f.dp.toPx(), StrokeCap.Round)
            }
        }
    }
}
