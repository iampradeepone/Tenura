package com.tenura.app.ui.components

import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.composed
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.drawText
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.Layout
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tenura.app.ui.theme.Brand

// ====================================================================== text that fits

/**
 * One line of text that shrinks (down to [minFontSize]) instead of being cut off. Used for money: "₹12,45,0…" would
 * be misleading, so amounts are never ellipsized. [fitTo] is the text whose width decides the size; pass the final
 * value while a number counts up so the size doesn't jump on every frame.
 */
@Composable
fun FitText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    minFontSize: TextUnit = 11.sp,
    fitTo: String = text,
    textAlign: TextAlign? = null,
) {
    // A plain Layout (not BoxWithConstraints): it answers intrinsic-size questions, so it can sit inside rows sized
    // with IntrinsicSize.Min (equal-height tiles). BoxWithConstraints can't, and crashed the app there.
    val measurer = rememberTextMeasurer()
    val textStyle = style.merge(TextStyle(color = color))
    val holder = remember { arrayOfNulls<androidx.compose.ui.text.TextLayoutResult>(1) }
    fun fittedStyle(max: Int): TextStyle {
        var s = textStyle
        if (max != Constraints.Infinity && s.fontSize != TextUnit.Unspecified) {
            var tries = 0
            while (tries < 14 && s.fontSize.value > minFontSize.value &&
                measurer.measure(fitTo, s, maxLines = 1, softWrap = false).size.width > max
            ) {
                s = s.copy(fontSize = (s.fontSize.value * 0.92f).coerceAtLeast(minFontSize.value).sp)
                tries++
            }
        }
        return s
    }
    fun layoutFor(max: Int) = measurer.measure(
        text, fittedStyle(max), maxLines = 1, softWrap = false,
        constraints = if (max == Constraints.Infinity) Constraints() else Constraints(maxWidth = max),
    )
    Layout(
        content = {},
        modifier = modifier
            .semantics(mergeDescendants = true) { this.text = androidx.compose.ui.text.AnnotatedString(text) }
            .drawBehind {
                val r = holder[0] ?: return@drawBehind
                val free = size.width - r.size.width
                val x = when (textAlign) {
                    TextAlign.Center -> free / 2
                    TextAlign.End, TextAlign.Right -> free
                    else -> 0f
                }.coerceAtLeast(0f)
                drawText(r, topLeft = androidx.compose.ui.geometry.Offset(x, 0f))
            },
        measurePolicy = object : androidx.compose.ui.layout.MeasurePolicy {
            override fun androidx.compose.ui.layout.MeasureScope.measure(
                measurables: List<androidx.compose.ui.layout.Measurable>, constraints: Constraints,
            ): androidx.compose.ui.layout.MeasureResult {
                val r = layoutFor(constraints.maxWidth)
                holder[0] = r
                val w = if (textAlign != null && constraints.hasBoundedWidth) constraints.maxWidth else r.size.width.coerceIn(constraints.minWidth, constraints.maxWidth)
                val h = r.size.height.coerceIn(constraints.minHeight, constraints.maxHeight)
                return layout(w, h) {}
            }

            override fun androidx.compose.ui.layout.IntrinsicMeasureScope.maxIntrinsicWidth(
                measurables: List<androidx.compose.ui.layout.IntrinsicMeasurable>, height: Int,
            ): Int = measurer.measure(fitTo, textStyle, maxLines = 1, softWrap = false).size.width

            override fun androidx.compose.ui.layout.IntrinsicMeasureScope.minIntrinsicWidth(
                measurables: List<androidx.compose.ui.layout.IntrinsicMeasurable>, height: Int,
            ): Int = measurer.measure(fitTo, fittedStyle(1), maxLines = 1, softWrap = false).size.width

            override fun androidx.compose.ui.layout.IntrinsicMeasureScope.minIntrinsicHeight(
                measurables: List<androidx.compose.ui.layout.IntrinsicMeasurable>, width: Int,
            ): Int = layoutFor(width).size.height

            override fun androidx.compose.ui.layout.IntrinsicMeasureScope.maxIntrinsicHeight(
                measurables: List<androidx.compose.ui.layout.IntrinsicMeasurable>, width: Int,
            ): Int = layoutFor(width).size.height
        },
    )
}

// ====================================================================== segmented tabs

/**
 * Equal-width segmented tabs with a sliding indicator. Every tab gets the same width whatever its label length,
 * so the row never overflows or looks uneven. [tags] gives each tab its test tag.
 */
@Composable
fun SegmentedTabs(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    tags: List<String> = options.indices.map { "segment_$it" },
) {
    val shape = RoundedCornerShape(16.dp)
    val haptics = rememberHaptics()
    val indicatorColor = if (Brand.isDark) Brand.Teal else Brand.Card
    BoxWithConstraints(
        modifier.fillMaxWidth().height(fontAwareHeight(48.dp)).clip(shape).background(Brand.Segment).padding(4.dp),
    ) {
        val tabWidth = maxWidth / options.size.coerceAtLeast(1)
        val x by animateDpAsState(tabWidth * selected, tween(260, easing = FastOutSlowInEasing), label = "segment")
        Box(
            Modifier.offset(x = x).width(tabWidth).fillMaxHeight()
                .shadow(if (Brand.isDark) 0.dp else 3.dp, RoundedCornerShape(12.dp), clip = false)
                .clip(RoundedCornerShape(12.dp)).background(indicatorColor),
        )
        Row(Modifier.fillMaxWidth().fillMaxHeight()) {
            options.forEachIndexed { i, label ->
                val isSelected = i == selected
                val fg by animateColorAsState(
                    when {
                        isSelected && Brand.isDark -> Color.White
                        isSelected -> Brand.TealLink
                        else -> Brand.Muted
                    },
                    tween(200), label = "segment-fg",
                )
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(12.dp))
                        .clickable { if (!isSelected) haptics.tap(); onSelect(i) }
                        .semantics { this.selected = isSelected; role = Role.Tab }
                        .testTag(tags.getOrElse(i) { "segment_$i" }),
                    contentAlignment = Alignment.Center,
                ) {
                    // Three tabs share one line, so their names grow only as far as they stay whole.
                    CapFontScale(if (options.size > 2) 1.35f else 1.6f) {
                        Text(label, color = fg, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 4.dp))
                    }
                }
            }
        }
    }
}

// ====================================================================== search

/** Search box with a magnifier and a one-tap clear button. */
@Composable
fun SearchField(value: String, onValueChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier, testTag: String = "") {
    val focus = LocalFocusManager.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, color = Brand.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = Brand.Muted) },
        trailingIcon = {
            AnimatedVisibility(value.isNotEmpty(), enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
                IconButton(onClick = { onValueChange("") }, modifier = Modifier.testTag("${testTag}_clear")) {
                    Icon(Icons.Filled.Close, contentDescription = "Clear search", tint = Brand.Muted)
                }
            }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, capitalization = KeyboardCapitalization.None),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Brand.TealLink, unfocusedBorderColor = Brand.Outline, cursorColor = Brand.TealLink,
            focusedContainerColor = Brand.Card, unfocusedContainerColor = Brand.Card,
        ),
        modifier = modifier.fillMaxWidth().testTag(testTag),
    )
}

// ====================================================================== switch

/** Brand switch, readable in both themes. [label] is what a screen reader calls it: the words beside the switch. */
@Composable
fun AppSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, label: String, modifier: Modifier = Modifier) {
    val haptics = rememberHaptics()
    Switch(
        checked = checked,
        onCheckedChange = { haptics.tap(); onCheckedChange(it) },
        colors = SwitchDefaults.colors(
            checkedTrackColor = Brand.Control, checkedThumbColor = Brand.OnControl, checkedBorderColor = Brand.Control,
            uncheckedTrackColor = Brand.Segment, uncheckedThumbColor = Brand.Muted, uncheckedBorderColor = Brand.Outline,
        ),
        modifier = modifier.semantics { contentDescription = label },
    )
}

/** Lets a tap anywhere on a row work its switch. The labelled switch itself stays the one control for screen readers. */
fun Modifier.tapToToggle(onTap: () -> Unit): Modifier = composed {
    val tap by rememberUpdatedState(onTap)
    pointerInput(Unit) { detectTapGestures { tap() } }
}

// ====================================================================== smart suggestions

/**
 * A row of suggestions the app worked out from your own records (marked with a brass sparkle), so a common
 * value is one tap instead of typing. Scrolls sideways when there are many.
 */
@Composable
fun SuggestionRow(modifier: Modifier = Modifier, label: String? = null, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(AppIcons.Sparkle, contentDescription = "Suggestions", tint = Brand.BrassText, modifier = Modifier.size(16.dp))
        if (label != null) Text(label, style = MaterialTheme.typography.labelMedium, color = Brand.BrassText, maxLines = 1)
        content()
    }
}

/** One suggestion: brass-tinted so it reads as "from the app", distinct from the owner's own selections. */
@Composable
fun SuggestChip(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, selected: Boolean = false) {
    val shape = RoundedCornerShape(19.dp)
    val haptics = rememberHaptics()
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, tween(140), label = "suggest-press")
    val bg by animateColorAsState(if (selected) Brand.Brass else Brand.BrassTint, tween(180), label = "suggest-bg")
    val fg by animateColorAsState(if (selected) Brand.TealDeep else Brand.BrassText, tween(180), label = "suggest-fg")
    Row(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .heightIn(min = 40.dp)
            .clip(shape)
            .background(bg)
            .border(1.dp, Brand.Brass.copy(alpha = if (selected) 0f else 0.45f), shape)
            .clickable(interactionSource = source, indication = androidx.compose.material3.ripple()) { haptics.tap(); onClick() }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, color = fg, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}


// ====================================================================== status bar

/**
 * A band behind the status bar that fades in once content scrolls underneath it, so cards never slide under the
 * clock and battery icons. (Screens draw edge-to-edge for their headers.) With [clockPhase] the band is the current
 * sky, matching a sky header; otherwise it's teal.
 */
@Composable
fun BoxScope.StatusBarScrim(visible: Boolean, clockPhase: Float? = null) {
    val alpha by animateFloatAsState(if (visible) 1f else 0f, tween(200), label = "status-scrim")
    val dark = Brand.isDark
    val sky = remember(clockPhase, dark) { clockPhase?.let { heroSkyColors(it, dark) } }
    Box(
        Modifier.align(Alignment.TopCenter).fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars)
            .graphicsLayer { this.alpha = alpha }
            .then(if (sky == null) Modifier.background(Brand.Teal) else Modifier.drawBehind { drawStatusBand(sky, size.height) })
            .testTag("status_scrim"),
    )
}

/**
 * A LazyColumn that starts under the status bar (behind its header) and shows [StatusBarScrim] once scrolled.
 * With [heroFirst] the band waits until the first item (a sky hero) has scrolled up past the status bar, so the
 * hero's own sky shows behind the icons for as long as it can.
 */
@Composable
fun ScrimLazyColumn(
    modifier: Modifier = Modifier,
    clockPhase: Float? = null,
    heroFirst: Boolean = false,
    content: LazyListScope.() -> Unit,
) {
    val state = rememberLazyListState()
    val density = LocalDensity.current
    val insets = WindowInsets.statusBars
    val under by remember(heroFirst) {
        derivedStateOf {
            if (!heroFirst) return@derivedStateOf state.firstVisibleItemIndex > 0 || state.firstVisibleItemScrollOffset > 4
            val hero = state.layoutInfo.visibleItemsInfo.firstOrNull { it.index == 0 } ?: return@derivedStateOf true
            hero.offset + hero.size < insets.getTop(density) + with(density) { 28.dp.toPx() }
        }
    }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(modifier, state = state, content = content)
        StatusBarScrim(under, clockPhase)
    }
}

/** A scrolling Column with the same status-bar behaviour as [ScrimLazyColumn]. */
@Composable
fun ScrimScrollColumn(
    modifier: Modifier = Modifier,
    imePadding: Boolean = false,
    clockPhase: Float? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val state = rememberScrollState()
    val under by remember { derivedStateOf { state.value > 4 } }
    Box(Modifier.fillMaxSize()) {
        Column(modifier.verticalScroll(state).then(if (imePadding) Modifier.imePadding() else Modifier), content = content)
        StatusBarScrim(under, clockPhase)
    }
}

// ====================================================================== large text

/** True on a phone held sideways (or any window this short), where a tall header would leave no room for the content. */
@Composable
fun isShortWindow(): Boolean = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 480

/**
 * True when the on-screen keyboard leaves too little height for a pinned title and button (a phone held sideways).
 * Forms then let those scroll with the fields, so the field being typed in stays visible.
 */
@Composable
fun isTypingInShortWindow(): Boolean {
    val density = androidx.compose.ui.platform.LocalContext.current.resources.displayMetrics.density
    val units = androidx.compose.ui.platform.LocalDensity.current
    val height = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp
    val ime = WindowInsets.ime
    // Derived, so the form redraws once when the answer changes and not on every frame of the keyboard sliding in.
    val cramped by androidx.compose.runtime.remember(ime, units, density, height) {
        androidx.compose.runtime.derivedStateOf { val keyboard = ime.getBottom(units) / density; keyboard > 0 && height - keyboard < 360 }
    }
    return cramped
}

/**
 * Lets a whole form scroll while [cramped]; otherwise it measures like a plain full-height box. The scroll container is
 * always there: adding or removing one around a focused text field breaks Compose's focus and crashes the app.
 */
@Composable
fun Modifier.scrollWhenCramped(cramped: Boolean): Modifier {
    var offset by androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    var max by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val state = androidx.compose.foundation.gestures.rememberScrollableState { delta ->
        val before = offset.coerceIn(0f, max.toFloat())
        offset = (before + delta).coerceIn(0f, max.toFloat())
        offset - before
    }
    return clipToBounds()
        .scrollable(state, androidx.compose.foundation.gestures.Orientation.Vertical, enabled = cramped, reverseDirection = true)
        .layout { measurable, constraints ->
            val content = measurable.measure(
                if (cramped) constraints.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity) else constraints,
            )
            val height = content.height.coerceAtMost(constraints.maxHeight)
            max = content.height - height
            layout(content.width, height) { content.place(0, -offset.coerceIn(0f, max.toFloat()).toInt()) }
        }
}

/** The fields inside [scrollWhenCramped]: they scroll on their own between title and buttons, except while cramped. */
@Composable
fun Modifier.formFields(cramped: Boolean): Modifier =
    heightIn(max = 8000.dp).verticalScroll(androidx.compose.foundation.rememberScrollState(), enabled = !cramped)

/** For places that can't grow (a tab bar, chart labels): text follows the phone's font size only up to [max]. */
@Composable
fun CapFontScale(max: Float, content: @Composable () -> Unit) {
    val d = androidx.compose.ui.platform.LocalDensity.current
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, minOf(d.fontScale, max)), content = content,
    )
}

/** True when the phone's font size is large (130% or more) and layouts should give text more room. */
@Composable
fun isLargeText(): Boolean = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.3f

/**
 * A fixed control height that grows with the phone's font size, so a one-line label never gets clipped at the
 * largest setting (200%): 48 dp stays 48 dp at normal size and becomes about 70 dp at 200%.
 */
@Composable
fun fontAwareHeight(base: androidx.compose.ui.unit.Dp): androidx.compose.ui.unit.Dp {
    val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    return base * (1f + (scale - 1f).coerceAtLeast(0f) * 0.45f)
}

