package com.tenura.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tenura.app.ui.dashboard.SkyClock
import com.tenura.app.ui.theme.Brand

// =====================================================================================
//  The hero sky, edge to edge.
//
//  Each hero is drawn from the very top of the screen, so its time-of-day sky (and its stars, sun or moon) runs
//  behind Android's clock and battery icons with no seam. Only once the hero has scrolled up past the status bar
//  does a band of the same sky fade in there, so cards never slide under the icons.
// =====================================================================================

private val upperSkyDepth = 64.dp
internal val skylineTextBackground = Color(0xFF123F49).copy(alpha = 0.86f)

/** Darkens a scene that has text all over it (small headers, or heroes at large text sizes) so the words stay readable. */
internal val skylineScrim = Color(0xFF0A3540).copy(alpha = 0.55f)

/** Night-ward colour the dark theme leans the sky toward, so the hero sits calmly on a dark page. */
private val DarkThemeSky = Color(0xFF04141B)

/** Sky colours (top, horizon) for [phase]. In the dark theme they're dimmed so a midday sky doesn't glare. */
internal fun heroSkyColors(phase: Float, dark: Boolean): Pair<Color, Color> {
    val (top, bottom) = SkyClock.sky(phase)
    return if (!dark) top to bottom else lerp(top, DarkThemeSky, 0.30f) to lerp(bottom, DarkThemeSky, 0.42f)
}

/** Where this screen's hero ends on screen, shared by the hero (which reports it) and the status-bar band. */
internal class StatusSkyModel : ViewModel() {
    /** Bottom edge of the hero in root coordinates. 0 until a hero is laid out, so the band covers loading states. */
    var heroBottom by mutableFloatStateOf(0f)
}

@Composable
internal fun statusSkyModel(): StatusSkyModel? =
    LocalViewModelStoreOwner.current?.let { viewModel<StatusSkyModel>(viewModelStoreOwner = it, key = "status_sky") }

/** Lets the screen's status-bar band know where the hero is. Used by [StreetHero]. */
@Composable
internal fun Modifier.reportsHeroBottom(): Modifier {
    val model = statusSkyModel() ?: return this
    return onGloballyPositioned { model.heroBottom = it.positionInRoot().y + it.size.height }
}

/**
 * Applied to a tab screen's viewport: content runs edge to edge under the status bar, and a band of the current sky
 * fades in behind the status icons once the hero has scrolled away (or while there's no hero yet).
 * Pass [heroList] when a lazy list's first item is a hero that yields its inset to a sticky header.
 */
@Composable
internal fun Modifier.skylineStatusBar(clockPhase: Float, heroList: LazyListState? = null): Modifier {
    val model = statusSkyModel()
    val density = LocalDensity.current
    val insets = WindowInsets.statusBars
    val dark = Brand.isDark
    val sky = remember(clockPhase, dark) { heroSkyColors(clockPhase, dark) }
    val cover by remember(model, density, heroList) {
        derivedStateOf {
            val inset = insets.getTop(density)
            val heroBottom = if (heroList == null) {
                model?.heroBottom ?: 0f
            } else {
                // A fling can remove the item before its hero receives another position update.
                heroList.layoutInfo.visibleItemsInfo.firstOrNull { it.index == 0 }
                    ?.let { (it.offset + it.size + inset).toFloat() } ?: 0f
            }
            heroBottom < inset + with(density) { 28.dp.toPx() }
        }
    }
    val alpha by animateFloatAsState(if (cover) 1f else 0f, tween(220), label = "status-sky")
    return drawWithContent {
        drawContent()
        val inset = insets.getTop(this).toFloat()
        if (alpha > 0.01f && inset > 0f) drawStatusBand(sky, inset, alpha)
    }.windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
}

/** The sky as it looks behind the status icons: the same colours the hero's own top edge has. */
internal fun DrawScope.drawStatusBand(sky: Pair<Color, Color>, inset: Float, alpha: Float = 1f) {
    val top = sky.first
    drawRect(
        Brush.verticalGradient(listOf(heroStatusBarColor(top), top), startY = 0f, endY = inset + upperSkyDepth.toPx()),
        size = Size(size.width, inset), alpha = alpha,
    )
    drawSkylineShade(height = inset, alpha = alpha)
}

/**
 * For a list with a sticky bar under its hero: the hero item gives up the status-bar height at its bottom, and the
 * bar starts with [StickyBarInset]. Below the hero the two overlap (the inset is clear, so the hero shows through);
 * once the bar sticks at the top, its controls sit just under the status icons instead of behind them.
 */
@Composable
internal fun Modifier.yieldsStatusInsetToStickyBar(): Modifier {
    val insets = WindowInsets.statusBars
    return layout { measurable, constraints ->
        val p = measurable.measure(constraints)
        layout(p.width, (p.height - insets.getTop(this)).coerceAtLeast(0)) { p.place(0, 0) }
    }
}

/** Clear space the height of the status bar, at the top of a sticky bar (see [yieldsStatusInsetToStickyBar]). */
@Composable
internal fun StickyBarInset() = Spacer(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars))

/** Sky behind a hero, from the very top of the screen. A split pane uses the full screen width for the text shade. */
@Composable
internal fun BoxScope.SkylineSkyBackground(clockPhase: Float, paneWidthFraction: Float = 1f) {
    val dark = Brand.isDark
    val sky = remember(clockPhase, dark) { heroSkyColors(clockPhase, dark) }
    val golden = SkyClock.golden(clockPhase) * if (dark) 0.7f else 1f
    val statusInset = WindowInsets.statusBars.getTop(LocalDensity.current).toFloat()
    Canvas(Modifier.matchParentSize()) {
        drawSkylineGradient(sky, statusInset)
        drawSkylineWarmth(golden)
        drawSkylineShade(width = size.width / paneWidthFraction)
    }
}

/** Darker behind the status icons, the sky's own top colour just below them, the horizon near the hero's bottom. */
internal fun DrawScope.drawSkylineGradient(sky: Pair<Color, Color>, statusInset: Float, height: Float = size.height) {
    val (skyTop, skyBottom) = sky
    val upperEnd = statusInset + upperSkyDepth.toPx()
    val lowerEnd = (height - 20.dp.toPx()).coerceAtLeast(upperEnd + 1f)
    drawRect(
        Brush.verticalGradient(
            0f to heroStatusBarColor(skyTop), upperEnd / lowerEnd to skyTop, 1f to skyBottom,
            startY = 0f, endY = lowerEnd,
        ),
        size = Size(size.width, height),
    )
}

internal fun DrawScope.drawSkylineWarmth(golden: Float, height: Float = size.height) {
    if (golden <= 0.02f) return
    drawRect(
        Brush.verticalGradient(
            listOf(Color.Transparent, Color(0xFFF2A15E).copy(alpha = 0.22f * golden)),
            startY = height * 0.45f, endY = height,
        ),
        size = Size(size.width, height),
    )
}

/** The shade on the left that keeps white text readable, continuous from the status bar down. */
internal fun DrawScope.drawSkylineShade(height: Float = size.height, left: Float = 0f, width: Float = size.width, alpha: Float = 1f) {
    if (width <= 0f) return
    val shade = Color(0xFF07313A)
    drawRect(
        Brush.horizontalGradient(
            listOf(shade.copy(alpha = 0.62f), shade.copy(alpha = 0.30f), shade.copy(alpha = 0f)),
            startX = left, endX = left + width * 0.72f,
        ),
        size = Size(size.width, height), alpha = alpha,
    )
}
