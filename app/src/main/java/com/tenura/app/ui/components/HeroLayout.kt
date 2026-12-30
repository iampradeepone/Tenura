package com.tenura.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Every tab hero (Home, Money, Units, Tenants, Settings) and the tenant page is exactly this tall below the status
 * bar, so switching tabs never makes the header jump. Only the largest system text sizes make one taller.
 */
internal val StreetHeroHeight = 300.dp

/** Gap kept between the hero's top and bottom blocks when the text is large enough to fill the hero. */
private val StreetHeroGap = 12.dp

/** Aligns the top label and controls. A taller title can grow the row. */
@Composable
internal fun HeroHeading(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/**
 * The shared hero: the time-of-day sky (drawn from the top of the screen, behind the status bar), a street [scene] on the right,
 * the heading at the [top] and the key numbers pinned to the [bottom]. The picture lives in the space between.
 *
 * @param coveredBottom height at the bottom that a card overlaps (Home's trend card); the content stays above it.
 */
@Composable
internal fun StreetHero(
    clockPhase: Float,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    paneWidthFraction: Float = 1f,
    coveredBottom: Dp = 0.dp,
    /** False for a hero that isn't the screen's own (the tenant page shown beside the tenants list). */
    reportsToStatusBar: Boolean = true,
    scene: @Composable BoxScope.() -> Unit,
    top: @Composable ColumnScope.() -> Unit,
    bottom: @Composable ColumnScope.() -> Unit,
) {
    // On a phone held sideways the two blocks sit side by side, so the list below gets half the screen.
    val short = isShortWindow()
    val bottomPadding = 20.dp + coveredBottom
    TealHeader(
        modifier = if (reportsToStatusBar) modifier.reportsHeroBottom() else modifier,
        bottomPadding = bottomPadding,
        minimumHeight = if (short) 0.dp else StreetHeroHeight,
        onClick = onClick,
        background = {
            SkylineSkyBackground(clockPhase, paneWidthFraction)
            scene()
            if (short || isLargeText()) Box(Modifier.matchParentSize().background(skylineScrim))
        },
    ) {
        PinnedTopBottom(if (short) 0.dp else StreetHeroHeight - 12.dp - bottomPadding, sideBySide = short, top, bottom)
    }
}

/** Places [top] at the top and [bottom] at the bottom of at least [minHeight]; grows when they need more room. */
@Composable
private fun PinnedTopBottom(
    minHeight: Dp,
    sideBySide: Boolean,
    top: @Composable ColumnScope.() -> Unit,
    bottom: @Composable ColumnScope.() -> Unit,
) {
    val topBlock: @Composable () -> Unit = { Column(Modifier.fillMaxWidth(), content = top) }
    val bottomBlock: @Composable () -> Unit = { Column(Modifier.fillMaxWidth(), content = bottom) }
    Layout(
        contents = listOf(topBlock, bottomBlock),
        modifier = Modifier.fillMaxWidth(),
    ) { (topPart, bottomPart), constraints ->
        val loose = constraints.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity)
        val gap = StreetHeroGap.roundToPx()
        val half = if (sideBySide) loose.copy(minWidth = 0, maxWidth = (constraints.maxWidth - gap) / 2) else loose
        val t = topPart.first().measure(half)
        val b = bottomPart.first().measure(half)
        if (sideBySide) {
            val height = maxOf(t.height, b.height)
            return@Layout layout(constraints.maxWidth, height) {
                t.place(0, 0)
                b.place(half.maxWidth + gap, height - b.height)
            }
        }
        val height = maxOf(minHeight.roundToPx(), t.height + StreetHeroGap.roundToPx() + b.height)
        layout(constraints.maxWidth, height) {
            t.place(0, 0)
            b.place(0, height - b.height)
        }
    }
}
