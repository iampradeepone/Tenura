@file:OptIn(ExperimentalMaterial3Api::class)

package com.tenura.app.ui.components

import kotlinx.coroutines.delay
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.ui.graphics.TransformOrigin
import kotlin.coroutines.cancellation.CancellationException
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.currentCompositionLocalContext
import androidx.compose.runtime.key
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.CompositionLocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.tenura.app.domain.StatusShape
import com.tenura.app.domain.StatusCues
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.draggable
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tenura.app.domain.InputFormat
import com.tenura.app.domain.Money
import com.tenura.app.domain.Periods
import com.tenura.app.domain.RentStatus
import com.tenura.app.domain.StatusCounts
import com.tenura.app.domain.StatusResult
import com.tenura.app.ui.theme.Brand
import com.tenura.app.ui.theme.statusColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

// ====================================================================== motion & depth

/** Soft teal-tinted shadow: gives white cards depth without looking heavy. */
fun Modifier.premiumShadow(shape: Shape, elevation: Dp = 10.dp): Modifier =
    shadow(elevation, shape, clip = false, ambientColor = Brand.Teal.copy(alpha = 0.10f), spotColor = Brand.Teal.copy(alpha = 0.16f))

/** Remembers press state and returns a scale that dips slightly while pressed. */
@Composable
internal fun rememberPressScale(source: MutableInteractionSource, pressed: Float = 0.97f): Float {
    val isPressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (isPressed) pressed else 1f, tween(140), label = "press")
    return scale
}

// ====================================================================== brand

// LogoMark and LogoSeal live in BrandLogo.kt.

// ====================================================================== surfaces

/**
 * White card with a soft tinted shadow and hairline border.
 * Pass [onClick] (rather than a clickable modifier) so the press animation and ripple stay inside the card.
 */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    padding: Dp = 18.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = MaterialTheme.shapes.large
    val source = remember { MutableInteractionSource() }
    val pressScale = rememberPressScale(source, 0.98f)
    val scale = if (onClick != null) pressScale else 1f
    Column(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .premiumShadow(shape, 8.dp)
            .clip(shape)
            .background(Brand.Card)
            .border(1.dp, Brand.Line, shape)
            .then(if (onClick != null) Modifier.clickable(interactionSource = source, indication = ripple(color = Brand.TealLink), onClick = onClick) else Modifier)
            .padding(padding),
        content = content,
    )
}

/** Form section: a card with a small teal heading. */
@Composable
fun SectionCard(title: String, modifier: Modifier = Modifier, subtitle: String? = null, content: @Composable ColumnScope.() -> Unit) {
    AppCard(modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = Brand.TealLink)
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Brand.Muted, modifier = Modifier.padding(top = 2.dp))
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp), content = content)
    }
}

/** Teal header with rounded bottom corners. By default it shows the time-of-day sky and a quiet street (see [QuietStreetScene]). */
@Composable
fun TealHeader(
    modifier: Modifier = Modifier,
    bottomPadding: Dp = 24.dp,
    watermark: Boolean = true,
    minimumHeight: Dp = 0.dp,
    onClick: (() -> Unit)? = null,
    /** Optional full-bleed background drawn behind the content (e.g. the animated skyline on Home). Replaces the default sky. */
    background: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
            .background(Brand.Teal)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        if (background != null) {
            background()
        } else if (watermark) {
            // Every teal header shares the heroes' time-of-day sky, with a quiet street along its bottom.
            val phase = com.tenura.app.ui.dashboard.rememberSkylinePhase()
            SkylineSkyBackground(phase)
            QuietStreetScene(phase)
            Box(Modifier.matchParentSize().background(skylineScrim.copy(alpha = 0.7f)))
        }
        Column(
            Modifier.fillMaxWidth().statusBarsPadding().heightIn(min = minimumHeight)
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = bottomPadding),
            content = content,
        )
    }
}

// ====================================================================== status

/**
 * Status chip: a shape and words, never colour alone (✓ paid, ! overdue, ◔ part paid, clock for due, empty square
 * for vacant). Overdue is the loudest: solid, bold, with the number of days late.
 */
@Composable
fun StatusPill(status: StatusResult, modifier: Modifier = Modifier) {
    val c = statusColors(status.status)
    val overdue = status.status == RentStatus.OVERDUE
    // Solid for overdue in light theme (white on deep red passes contrast); in dark theme the tint already stands out.
    val solid = overdue && !Brand.isDark
    val bg by animateColorAsState(if (solid) Brand.DangerText else c.tint, label = "pill-bg")
    val fg = if (solid) Color.White else c.text
    Row(
        modifier
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .padding(start = 5.dp, end = 8.dp, top = 3.dp, bottom = 3.dp)
            .testTag("status_pill")
            .semantics(mergeDescendants = true) { contentDescription = StatusCues.spoken(status) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusGlyph(status.status, 13.dp, onSolid = solid)
        Spacer(Modifier.width(4.dp))
        Text(
            text = status.shortLabel,
            style = if (overdue) MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold) else MaterialTheme.typography.labelSmall,
            color = fg,
            maxLines = 1,
        )
    }
}

/** Kept for existing callers: now draws the status shape, at least 12 dp so it can be told apart. */
@Composable
fun StatusDot(status: RentStatus, size: Dp = 12.dp) {
    StatusGlyph(status, if (size < 12.dp) 12.dp else size)
}

/**
 * The shape for each status, drawn so it reads without colour:
 * PAID ✓ in a filled circle · OVERDUE ! in a triangle · PART_PAID half-filled circle · DUE_SOON clock · VACANT dashed square.
 */
@Composable
fun StatusGlyph(status: RentStatus, size: Dp = 14.dp, modifier: Modifier = Modifier, onSolid: Boolean = false) {
    val c = statusColors(status)
    val main = if (onSolid) Color.White else c.dot
    val mark = if (onSolid) Brand.DangerText else Color.White
    androidx.compose.foundation.Canvas(modifier.size(size).testTag("glyph_${status.name}")) {
        val w = this.size.width
        val stroke = w * 0.13f
        when (StatusCues.shape(status)) {
            StatusShape.CHECK -> {
                drawCircle(main)
                val p = androidx.compose.ui.graphics.Path().apply { moveTo(w * 0.27f, w * 0.52f); lineTo(w * 0.44f, w * 0.68f); lineTo(w * 0.74f, w * 0.35f) }
                drawPath(p, mark, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
            }
            StatusShape.ALERT -> {
                val tri = androidx.compose.ui.graphics.Path().apply { moveTo(w / 2, w * 0.04f); lineTo(w * 0.98f, w * 0.92f); lineTo(w * 0.02f, w * 0.92f); close() }
                drawPath(tri, main)
                drawLine(mark, androidx.compose.ui.geometry.Offset(w / 2, w * 0.36f), androidx.compose.ui.geometry.Offset(w / 2, w * 0.6f), stroke, androidx.compose.ui.graphics.StrokeCap.Round)
                drawCircle(mark, stroke * 0.62f, androidx.compose.ui.geometry.Offset(w / 2, w * 0.76f))
            }
            StatusShape.HALF -> {
                drawCircle(main, radius = w / 2 - stroke / 2, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
                drawArc(main, -90f, 180f, true)
            }
            StatusShape.CLOCK -> {
                drawCircle(main, radius = w / 2 - stroke / 2, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
                drawLine(main, center, androidx.compose.ui.geometry.Offset(w / 2, w * 0.26f), stroke, androidx.compose.ui.graphics.StrokeCap.Round)
                drawLine(main, center, androidx.compose.ui.geometry.Offset(w * 0.7f, w / 2), stroke, androidx.compose.ui.graphics.StrokeCap.Round)
            }
            StatusShape.EMPTY -> {
                drawRoundRect(
                    main, topLeft = androidx.compose.ui.geometry.Offset(stroke / 2, stroke / 2),
                    size = androidx.compose.ui.geometry.Size(w - stroke, w - stroke),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.2f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(stroke, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(w * 0.18f, w * 0.12f))),
                )
            }
        }
    }
}

@Composable
fun Avatar(name: String, modifier: Modifier = Modifier, size: Dp = 44.dp, background: Color = Brand.TealTint, foreground: Color = Brand.TealLink) {
    Box(modifier.size(size).clip(RoundedCornerShape(size / 3)).background(background), contentAlignment = Alignment.Center) {
        Text(initials(name), color = foreground, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleSmall)
    }
}

fun initials(name: String): String =
    name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "?" }

/** Proportional bar of unit statuses with a legend. */
@Composable
fun StatusBar(counts: StatusCounts, modifier: Modifier = Modifier) {
    val parts = listOf(
        RentStatus.PAID to counts.paid,
        RentStatus.DUE_SOON to counts.dueSoon,
        RentStatus.PART_PAID to counts.partPaid,
        RentStatus.OVERDUE to counts.overdue,
        RentStatus.VACANT to counts.vacant,
    )
    Column(modifier.testTag("status_bar").semantics(mergeDescendants = true) { contentDescription = StatusCues.counts(counts) }) {
        Row(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            parts.filter { it.second > 0 }.forEach { (status, n) ->
                Box(Modifier.weight(n.toFloat()).height(12.dp).background(statusColors(status).dot))
            }
            if (counts.total == 0) Box(Modifier.weight(1f).height(12.dp).background(Brand.Line))
        }
        Spacer(Modifier.height(12.dp))
        val perRow = if (isLargeText()) 2 else 3
        parts.chunked(perRow).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                row.forEach { (status, n) ->
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        StatusGlyph(status, 14.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(status.label, style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        Spacer(Modifier.width(4.dp))
                        Text("$n", style = MaterialTheme.typography.labelMedium, color = Brand.Ink)
                    }
                }
                repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Amount that counts up smoothly when it first appears or changes. */
@Composable
fun AnimatedMoney(
    paise: Long,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    /** Home's headline counts up from ₹0 when it first appears; list amounts only move when they change. */
    countFromZero: Boolean = true,
    minFontSize: androidx.compose.ui.unit.TextUnit = 18.sp,
) {
    val motion = rememberSceneMotion()
    val rupees = remember { Animatable(if (countFromZero && motion) 0f else paise / 100f) }
    LaunchedEffect(paise) {
        if (motion) rupees.animateTo(paise / 100f, tween(900, easing = FastOutSlowInEasing)) else rupees.snapTo(paise / 100f)
    }
    val shown = if (rupees.isRunning) Money.rupees(rupees.value.toLong()) else paise
    FitText(Money.format(shown), style, color, modifier, fitTo = Money.format(maxOf(paise, Money.rupees(rupees.targetValue.toLong()))), minFontSize = minFontSize)
}

// ====================================================================== text & layout helpers

@Composable
fun SectionTitle(title: String, modifier: Modifier = Modifier, action: (@Composable RowScope.() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().heightIn(min = 40.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = Brand.Ink, modifier = Modifier.weight(1f))
        action?.invoke(this)
    }
}

@Composable
fun EmptyState(
    title: String,
    message: String,
    actionLabel: String?,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    secondaryLabel: String? = null,
    onSecondary: () -> Unit = {},
    /** Small line drawing in the twin-blocks style for this screen. */
    art: EmptyArt = EmptyArt.WELCOME,
) {
    Column(modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        EmptyArtwork(art)
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, color = Brand.Ink, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = Brand.Muted, textAlign = TextAlign.Center)
        if (actionLabel != null) {
            Spacer(Modifier.height(22.dp))
            PrimaryButton(actionLabel, onAction)
        }
        if (secondaryLabel != null) {
            Spacer(Modifier.height(10.dp))
            SecondaryButton(secondaryLabel, onSecondary, Modifier.testTag("empty_secondary"), tone = ButtonTone.Teal)
        }
    }
}

@Composable
fun InfoRow(label: String, value: String, modifier: Modifier = Modifier, valueColor: Color = Brand.Ink) {
    Row(modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.Top) {
        Text(label, color = Brand.Muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(end = 12.dp))
        Text(value, color = valueColor, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.End, modifier = Modifier.weight(1.4f))
    }
}

// ====================================================================== buttons & chips

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = Brand.Teal,
    /** Erase, reverse, move out…: a firmer buzz than the light tap every other main button gives. */
    destructive: Boolean = false,
) {
    val source = remember { MutableInteractionSource() }
    val scale = rememberPressScale(source)
    val shape = RoundedCornerShape(16.dp)
    val haptics = rememberHaptics()
    Button(
        onClick = { if (destructive) haptics.heavy() else haptics.tap(); onClick() },
        // Less side padding than Material's default, so longer labels ("Connect Google Drive") fit on narrow buttons.
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        enabled = enabled,
        interactionSource = source,
        modifier = modifier
            .heightIn(min = 54.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .then(if (enabled) Modifier.shadow(8.dp, shape, clip = false, ambientColor = containerColor.copy(alpha = 0.25f), spotColor = containerColor.copy(alpha = 0.35f)) else Modifier),
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor, contentColor = Color.White,
            disabledContainerColor = containerColor.copy(alpha = 0.45f), disabledContentColor = Color.White.copy(alpha = 0.85f),
        ),
    ) { Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center) }
}

@Composable
fun BrassButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    val scale = rememberPressScale(source)
    val haptics = rememberHaptics()
    Button(
        onClick = { haptics.tap(); onClick() },
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        interactionSource = source,
        modifier = modifier.heightIn(min = 54.dp).graphicsLayer { scaleX = scale; scaleY = scale },
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Brand.Brass, contentColor = Brand.TealDeep),
    ) { Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center) }
}

/** How a secondary or link button reads: everyday, brand teal, or destructive (erase, delete, move out). */
enum class ButtonTone { Neutral, Teal, Danger }

private fun toneColor(tone: ButtonTone): Color = when (tone) {
    ButtonTone.Neutral -> Brand.Ink
    ButtonTone.Teal -> Brand.TealLink
    ButtonTone.Danger -> Brand.DangerText
}

/**
 * The app's one secondary button: white with a hairline outline, the same height and corners as [PrimaryButton],
 * a slight press dip and a haptic tick (a firmer one for [ButtonTone.Danger]). Use it beside a primary button
 * ("Cancel", "Discard") or for a second action ("Choose PDF", "Renew"). [compact] makes it 44 dp for dense grids.
 */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    tone: ButtonTone = ButtonTone.Neutral,
    compact: Boolean = false,
    /** On a dark surface (PDF preview, document viewer): see-through with a light outline and white text. */
    onDark: Boolean = false,
) {
    val source = remember { MutableInteractionSource() }
    val scale = rememberPressScale(source)
    val haptics = rememberHaptics()
    val shape = RoundedCornerShape(if (compact) 14.dp else 16.dp)
    val color = toneColor(tone)
    OutlinedButton(
        onClick = { if (tone == ButtonTone.Danger) haptics.heavy() else haptics.tap(); onClick() },
        enabled = enabled,
        interactionSource = source,
        shape = shape,
        border = BorderStroke(1.dp, when {
            onDark -> Color.White.copy(alpha = 0.32f)
            tone == ButtonTone.Danger -> Brand.DangerText.copy(alpha = 0.45f)
            else -> Brand.Outline
        }),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = if (compact) 6.dp else 10.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (onDark) Color.White.copy(alpha = 0.06f) else Brand.Card, contentColor = if (onDark) Color.White else color,
            disabledContainerColor = if (onDark) Color.Transparent else Brand.Card, disabledContentColor = Brand.Muted.copy(alpha = 0.7f),
        ),
        modifier = modifier.heightIn(min = if (compact) 44.dp else 54.dp).graphicsLayer { scaleX = scale; scaleY = scale },
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

/**
 * A text-only action ("View all", "Change", "Delete unit"): brand teal by default, red for [ButtonTone.Danger],
 * muted for [ButtonTone.Neutral]. Always at least 48 dp tall so it's easy to hit.
 */
@Composable
fun LinkButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    tone: ButtonTone = ButtonTone.Teal,
) {
    val haptics = rememberHaptics()
    val color = when (tone) { ButtonTone.Neutral -> Brand.Muted; else -> toneColor(tone) }
    TextButton(
        onClick = { if (tone == ButtonTone.Danger) haptics.heavy() else haptics.tap(); onClick() },
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.textButtonColors(contentColor = color, disabledContentColor = Brand.Muted.copy(alpha = 0.6f)),
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * A filter you tap to change ("Property · All", "Status · Reversed"): a pill with the current choice and a chevron.
 * Highlighted when it narrows the list.
 */
@Composable
fun FilterPill(label: String, value: String, onClick: () -> Unit, modifier: Modifier = Modifier, active: Boolean = false) {
    val source = remember { MutableInteractionSource() }
    val scale = rememberPressScale(source, 0.96f)
    val haptics = rememberHaptics()
    val shape = RoundedCornerShape(19.dp)
    val bg by animateColorAsState(if (active) Brand.TealTint else Brand.Card, tween(180), label = "filter-bg")
    Row(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .heightIn(min = 40.dp)
            .clip(shape)
            .background(bg)
            .border(1.dp, if (active) Brand.TealLink.copy(alpha = 0.5f) else Brand.Outline, shape)
            .clickable(interactionSource = source, indication = ripple(), onClickLabel = "Change $label") { haptics.tap(); onClick() }
            .padding(start = 14.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("$label · ", color = Brand.Muted, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        Text(value, color = if (active) Brand.TealLink else Brand.Ink, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false))
        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = Brand.Muted, modifier = Modifier.size(18.dp))
    }
}

/** Selectable pill used for filters, payment modes, quick picks. Colours animate on selection. */
@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, dotStatus: RentStatus? = null, onDark: Boolean = false) {
    val targetBg = when {
        selected && onDark -> Brand.Brass
        selected -> Brand.Teal
        onDark -> Color.White.copy(alpha = 0.12f)
        else -> Brand.Card
    }
    val targetFg = when {
        selected && onDark -> Brand.TealDeep
        selected -> Color.White
        onDark -> Color.White.copy(alpha = 0.88f)
        else -> Brand.Ink
    }
    val bg by animateColorAsState(targetBg, tween(180), label = "chip-bg")
    val fg by animateColorAsState(targetFg, tween(180), label = "chip-fg")
    val source = remember { MutableInteractionSource() }
    val scale = rememberPressScale(source, 0.95f)
    val shape = RoundedCornerShape(19.dp)
    val haptics = rememberHaptics()
    Row(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .heightIn(min = 40.dp)
            .clip(shape)
            .background(bg)
            .then(if (!selected && !onDark) Modifier.border(1.dp, Brand.Outline, shape) else Modifier)
            .clickable(interactionSource = source, indication = ripple()) { haptics.tap(); onClick() }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dotStatus != null) {
            StatusDot(dotStatus, 8.dp)
            Spacer(Modifier.width(7.dp))
        }
        Text(text, color = fg, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

// ====================================================================== inputs

private class GroupingTransformation(private val format: (String) -> InputFormat.Formatted) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val f = format(text.text)
        return TransformedText(AnnotatedString(f.text), object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int = f.rawToShown[offset.coerceIn(0, f.rawToShown.lastIndex)]
            override fun transformedToOriginal(offset: Int): Int = f.shownToRaw[offset.coerceIn(0, f.shownToRaw.lastIndex)]
        })
    }
}

/** Shows "125000" as "1,25,000" while typing. */
val AmountTransformation: VisualTransformation = GroupingTransformation(InputFormat::groupAmount)

/** Shows "9876543210" as "98765 43210" while typing. */
val PhoneTransformation: VisualTransformation = GroupingTransformation(InputFormat::groupPhone)

@Composable
private fun fieldColors(filledByApp: Boolean = false) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Brand.TealLink,
    unfocusedBorderColor = Brand.Outline,
    focusedLabelColor = Brand.TealLink,
    cursorColor = Brand.TealLink,
    focusedContainerColor = Brand.Card,
    unfocusedContainerColor = if (filledByApp) Brand.Background else Brand.Card,
    errorContainerColor = Brand.Card,
    focusedPrefixColor = Brand.TealLink,
    unfocusedPrefixColor = Brand.Muted,
)

/**
 * Standard text field. Keyboard "Next" moves to the following field; "Done" closes the keyboard.
 *
 * The form kit: [helper] says what goes in, [maxLength] adds a "17 / 40" counter (and stops typing past it),
 * [valid] shows a green tick, [suffix] names the unit ("per kWh"), [filledByApp] marks a value the app
 * filled in (still editable). With [deferError], an error only shows once the owner has left the field,
 * so nobody is told off while still typing.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun TextInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    placeholder: String? = null,
    testTag: String = "",
    imeAction: ImeAction = ImeAction.Next,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.Sentences,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    prefix: String? = null,
    helper: String? = null,
    maxLength: Int? = null,
    valid: Boolean = false,
    suffix: String? = null,
    filledByApp: Boolean = false,
    deferError: Boolean = false,
    singleLine: Boolean = true,
    minLines: Int = 1,
    trailing: (@Composable () -> Unit)? = null,
) {
    val focus = LocalFocusManager.current
    var left by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    val showError = error != null && (!deferError || left)
    // When the form rearranges itself for the keyboard (phone held sideways), keep the field being typed in on screen.
    val intoView = remember { BringIntoViewRequester() }
    val cramped = isTypingInShortWindow()
    LaunchedEffect(cramped) { if (focused && !cramped) { delay(350); intoView.bringIntoView() } }
    if (cramped && focused) {
        // The keyboard changes height when its suggestion bar appears; follow it.
        val keyboard = WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current)
        // Asked more than once because Compose drops a request while the keyboard is still moving; it does nothing
        // when the field is already in view.
        LaunchedEffect(keyboard) { repeat(3) { delay(200); intoView.bringIntoView() } }
    }
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(if (maxLength != null) it.take(maxLength) else it) },
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it, color = Brand.Muted.copy(alpha = 0.7f)) } },
        prefix = prefix?.let { { Text(it) } },
        suffix = suffix?.let { { Text(it, style = MaterialTheme.typography.labelMedium, color = Brand.Muted) } },
        isError = showError,
        supportingText = when {
            showError -> { { Text(error!!, modifier = Modifier.testTag("${testTag}_error")) } }
            helper != null || maxLength != null -> {
                {
                    Row(Modifier.fillMaxWidth()) {
                        Text(helper.orEmpty(), modifier = Modifier.weight(1f).testTag("${testTag}_helper"))
                        if (maxLength != null) Text("${value.length} / $maxLength", modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
            else -> null
        },
        trailingIcon = when {
            trailing != null -> trailing
            showError -> { { Icon(Icons.Filled.Info, contentDescription = "Needs fixing", tint = Brand.DangerText, modifier = Modifier.size(20.dp)) } }
            filledByApp -> { { AutoBadge(Modifier.padding(end = 8.dp)) } }
            valid && value.isNotBlank() -> { { Icon(Icons.Filled.Check, contentDescription = "Looks right", tint = Brand.SuccessText, modifier = Modifier.size(20.dp).testTag("${testTag}_ok")) } }
            else -> null
        },
        singleLine = singleLine,
        minLines = minLines,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction, capitalization = capitalization),
        keyboardActions = KeyboardActions(
            onNext = { focus.moveFocus(FocusDirection.Down) },
            onDone = { focus.clearFocus() },
            onSearch = { focus.clearFocus() },
        ),
        visualTransformation = visualTransformation,
        colors = fieldColors(filledByApp),
        modifier = modifier
            .fillMaxWidth()
            .bringIntoViewRequester(intoView)
            .onFocusChanged { state ->
                if (focused && !state.isFocused) left = true
                focused = state.isFocused
            }
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
    )
}

/** Rupee field: digits only, grouped Indian-style as you type. */
@Composable
fun MoneyField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    testTag: String = "",
    imeAction: ImeAction = ImeAction.Next,
    /** Unit after the amount, e.g. "per month" or "per kWh". */
    suffix: String? = null,
    helper: String? = null,
    /** "One lakh eighty-five thousand rupees" under the field, so a missing zero is obvious. */
    showWords: Boolean = false,
) {
    TextInput(
        value = value,
        onValueChange = { onValueChange(InputFormat.sanitizeAmount(it)) },
        label = label,
        modifier = modifier,
        error = error,
        keyboardType = KeyboardType.Decimal,
        testTag = testTag,
        imeAction = imeAction,
        capitalization = KeyboardCapitalization.None,
        visualTransformation = AmountTransformation,
        prefix = "₹ ",
        suffix = suffix,
        helper = (if (showWords) com.tenura.app.domain.MoneyWords.hint(value) else null) ?: helper,
    )
}

/** Indian mobile field: 10 digits, shown as "98765 43210". */
@Composable
fun PhoneField(value: String, onValueChange: (String) -> Unit, label: String = "Mobile number", modifier: Modifier = Modifier, error: String? = null, testTag: String = "", imeAction: ImeAction = ImeAction.Next) {
    TextInput(
        value = value,
        onValueChange = { onValueChange(InputFormat.sanitizePhone(it)) },
        label = label,
        modifier = modifier,
        error = error,
        keyboardType = KeyboardType.Phone,
        testTag = testTag,
        imeAction = imeAction,
        capitalization = KeyboardCapitalization.None,
        visualTransformation = PhoneTransformation,
        prefix = "+91 ",
    )
}

/** A tappable read-only field showing a date; opens a date picker. */
@Composable
fun DateField(label: String, date: LocalDate?, onPick: (LocalDate) -> Unit, modifier: Modifier = Modifier, error: String? = null, allowClear: Boolean = false, onClear: () -> Unit = {}) {
    var open by remember { mutableStateOf(false) }
    val clearButton: (@Composable () -> Unit)? =
        if (allowClear && date != null) {
            { TextButton(onClick = onClear) { Text("Clear", color = Brand.TealLink) } }
        } else null
    Box(modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = date?.let { Periods.dateLabel(it) } ?: "",
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            isError = error != null,
            supportingText = error?.let { { Text(it) } },
            colors = fieldColors(),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            trailingIcon = clearButton,
        )
        // Transparent layer that captures taps (a read-only text field doesn't report clicks).
        Box(Modifier.matchParentSize().padding(end = if (allowClear && date != null) 72.dp else 0.dp).clickable { open = true })
    }
    if (open) {
        DatePickerPopup(date ?: LocalDate.now(), onPick = { onPick(it); open = false }, onDismiss = { open = false })
    }
}

/** Calendar in a bottom sheet, styled in brand colours. */
@Composable
fun DatePickerPopup(initial: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(initialSelectedDateMillis = initial.toEpochDay() * 86_400_000L)
    AppSheet(
        onDismiss = onDismiss,
        title = "Choose date",
        primaryLabel = "Done",
        onPrimary = {
            state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) } ?: onDismiss()
        },
    ) {
        DatePicker(
            state = state,
            title = null,
            headline = null,
            showModeToggle = false,
            colors = DatePickerDefaults.colors(
                containerColor = Brand.Card,
                selectedDayContainerColor = Brand.Control,
                selectedDayContentColor = Brand.OnControl,
                selectedYearContainerColor = Brand.Control,
                selectedYearContentColor = Brand.OnControl,
                todayDateBorderColor = Brand.Brass,
                todayContentColor = Brand.TealLink,
                dayContentColor = Brand.Ink,
                weekdayContentColor = Brand.Muted,
                navigationContentColor = Brand.Ink,
                yearContentColor = Brand.Ink,
                subheadContentColor = Brand.Muted,
            ),
        )
    }
}

// ====================================================================== bottom sheets

/** Centered grab handle shown at the top of every sheet. */
@Composable
fun SheetHandle() {
    Box(Modifier.padding(top = 12.dp, bottom = 8.dp).width(44.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(Brand.Outline))
}

/**
 * The app's standard pop-up: a sheet that rises from the bottom with a centered handle,
 * a title, scrollable content and (optionally) Cancel / primary buttons at the bottom.
 */
@Composable
fun AppSheet(
    onDismiss: () -> Unit,
    title: String,
    subtitle: String? = null,
    primaryLabel: String? = null,
    onPrimary: (() -> Unit)? = null,
    destructive: Boolean = false,
    secondaryLabel: String? = "Cancel",
    testTag: String = "",
    /**
     * Form sheets: a [SaveBar] replaces the buttons. While it has unsaved changes, swiping the sheet away, tapping
     * outside or pressing Back asks "Discard changes?" instead of silently losing what was typed.
     */
    saveBar: SaveBarState? = null,
    onSave: (() -> Unit)? = null,
    dismissEnabled: Boolean = true,
    /** Sheets without a [saveBar]: true once something was typed, so closing asks "Discard changes?" first. */
    unsaved: Boolean = false,
    /** Why the last save failed, shown just above the buttons. */
    error: String? = null,
    primaryEnabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dirty = unsaved || (saveBar != null && saveBar.changes > 0)
    val dirtyNow by rememberUpdatedState(dirty)
    var askDiscard by remember { mutableStateOf(false) }
    var allowHide by remember { mutableStateOf(false) }
    // Slides up when first shown; closing slides it down first, then tells the caller.
    val shown = remember { MutableTransitionState(false).apply { targetState = true } }
    val onDismissNow by rememberUpdatedState(onDismiss)
    LaunchedEffect(shown.isIdle, shown.currentState) {
        if (shown.isIdle && !shown.currentState && !shown.targetState) onDismissNow()
    }
    fun close() {
        allowHide = true
        shown.targetState = false
    }
    fun requestDismiss() {
        if (dismissEnabled) {
            if (dirtyNow && !allowHide) askDiscard = true else close()
        }
    }
    if (askDiscard) {
        DiscardChangesDialog(
            changes = saveBar?.changes ?: 0, what = title,
            onDiscard = { askDiscard = false; close() },
            onKeep = { askDiscard = false },
        )
    }
    // Back closes the sheet (or asks first when there are unsaved changes). On Android 14+ the back swipe is
    // "predictive": while your finger moves, the sheet shrinks a little and leans away from the edge you swipe
    // from, so you can see it's about to close. Let go to close it, or swipe back in to keep it.
    val backSwipe = remember { Animatable(0f) }
    var backFromLeft by remember { mutableStateOf(true) }
    val backScope = rememberCoroutineScope()
    PredictiveBackHandler { events ->
        try {
            events.collect { e ->
                backFromLeft = e.swipeEdge == BackEventCompat.EDGE_LEFT
                backSwipe.snapTo(e.progress)
            }
            requestDismiss()
            if (askDiscard || !dismissEnabled) backScope.launch { backSwipe.animateTo(0f, tween(200)) }
        } catch (e: CancellationException) {
            backScope.launch { backSwipe.animateTo(0f, tween(200)) }
        }
    }
    // The sheet is drawn in the app's own window, above everything (see SheetHostLayer), not in a separate dialog
    // window: the app window is edge-to-edge and knows exactly where the navigation bar and keyboard are, so the
    // sheet's buttons always sit just above them and long lists always have a height to scroll in.
    val surface: @Composable () -> Unit = {
        val density = LocalDensity.current
        val dragOffset = remember { Animatable(0f) }
        val scope = rememberCoroutineScope()
        val dismissDistance = with(density) { 120.dp.toPx() }
        Box(Modifier.fillMaxSize()) {
            val scrim by animateFloatAsState(if (shown.targetState) 0.45f else 0f, tween(220), label = "scrim")
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = scrim * (1f - 0.4f * backSwipe.value)))
                    .clickable(interactionSource = null, indication = null) { requestDismiss() }
                    .testTag("sheet_scrim"),
            )
            Box(Modifier.fillMaxSize().statusBarsPadding().padding(top = 12.dp), contentAlignment = Alignment.BottomCenter) {
                AnimatedVisibility(
                    shown,
                    enter = slideInVertically(tween(280)) { it },
                    exit = slideOutVertically(tween(220)) { it },
                ) {
                    val dragState = rememberDraggableState { delta ->
                        scope.launch { dragOffset.snapTo((dragOffset.value + delta).coerceAtLeast(0f)) }
                    }
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .widthIn(max = 640.dp)
                            .graphicsLayer {
                                val p = backSwipe.value
                                transformOrigin = TransformOrigin(0.5f, 1f)
                                scaleX = 1f - 0.08f * p
                                scaleY = 1f - 0.08f * p
                                translationX = (if (backFromLeft) 1f else -1f) * p * 16.dp.toPx()
                                translationY = p * 28.dp.toPx()
                            }
                            .offset { IntOffset(0, dragOffset.value.roundToInt()) }
                            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                            .background(Brand.Card)
                            // The colour runs to the very bottom edge; the content stops above the navigation bar or keyboard.
                            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime).only(WindowInsetsSides.Bottom))
                            .testTag(testTag),
                    ) {
                        // Drag the handle (or title) down to close, like any Android sheet.
                        Column(
                            Modifier.fillMaxWidth().heightIn(min = 32.dp).draggable(
                                dragState, Orientation.Vertical,
                                enabled = dismissEnabled,
                                onDragStopped = { velocity ->
                                    if (dismissEnabled && (dragOffset.value > dismissDistance || velocity > 1800f)) {
                                        if (dirtyNow && !allowHide) { askDiscard = true; dragOffset.animateTo(0f) } else close()
                                    } else {
                                        dragOffset.animateTo(0f)
                                    }
                                },
                            ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) { SheetHandle() }
        // Phone held sideways with the keyboard up: title and buttons scroll with the fields, or nothing else would fit.
        val cramped = isTypingInShortWindow()
        Column(Modifier.fillMaxWidth().scrollWhenCramped(cramped).padding(start = 20.dp, end = 20.dp, bottom = 16.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = Brand.Ink)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Brand.Muted, modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.height(14.dp))
            Column(
                (if (cramped) Modifier else Modifier.weight(1f, fill = false)).formFields(cramped),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content,
            )
            if (error != null) FormErrorBanner(error, Modifier.padding(top = 12.dp).testTag("sheet_error"))
            if (saveBar != null && onSave != null) {
                Spacer(Modifier.height(14.dp))
                SaveBar(saveBar, onDiscard = { if (dirty) askDiscard = true else close() }, onSave = onSave)
            } else if (primaryLabel != null && onPrimary != null) {
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (secondaryLabel != null) {
                        SecondaryButton(secondaryLabel, { requestDismiss() }, Modifier.weight(1f), enabled = dismissEnabled)
                    }
                    PrimaryButton(
                        primaryLabel, onPrimary, Modifier.weight(1f).testTag("sheet_primary"),
                        containerColor = if (destructive) Color(0xFFB63E14) else Brand.Teal,
                        destructive = destructive, enabled = primaryEnabled,
                    )
                }
            }
        }
                    } // sheet
                } // slide in/out
            } // pinned to the bottom
        } // full screen
    }
    ShowInSheetHost(surface)
}

// ====================================================================== sheet host

/** One sheet being shown: its content plus the CompositionLocals of the screen that opened it. */
class SheetEntry internal constructor(val id: Long) {
    var content: (@Composable () -> Unit) by mutableStateOf({})
    var locals: CompositionLocalContext? by mutableStateOf(null)
}

/** Sheets open right now, bottom to top. One per app, provided by [SheetHostLayer]. */
class SheetHost {
    internal val sheets = mutableStateListOf<SheetEntry>()
    private var next = 0L
    internal fun newEntry() = SheetEntry(++next)
}

val LocalSheetHost = staticCompositionLocalOf<SheetHost?> { null }

/** Wrap the whole app in this once: every AppSheet is drawn here, over everything, inside the app's window. */
@Composable
fun SheetHostLayer(content: @Composable () -> Unit) {
    val host = remember { SheetHost() }
    CompositionLocalProvider(LocalSheetHost provides host) {
        Box(Modifier.fillMaxSize()) {
            content()
            host.sheets.forEach { entry ->
                key(entry.id) {
                    val locals = entry.locals
                    if (locals != null) CompositionLocalProvider(locals) { entry.content() } else entry.content()
                }
            }
        }
    }
}

/** Puts [surface] in the app's sheet layer while this is in composition; without a layer (tests), draws it here. */
@Composable
internal fun ShowInSheetHost(surface: @Composable () -> Unit) {
    val host = LocalSheetHost.current
    if (host == null) {
        surface()
        return
    }
    val entry = remember { host.newEntry() }
    val locals = currentCompositionLocalContext
    SideEffect {
        entry.content = surface
        entry.locals = locals
    }
    DisposableEffect(host) {
        host.sheets.add(entry)
        onDispose { host.sheets.remove(entry) }
    }
}


/** Pick one item from a list, in a sheet. */
@Composable
fun <T> ChoiceDialog(title: String, options: List<T>, label: (T) -> String, sublabel: (T) -> String = { "" }, onPick: (T) -> Unit, onDismiss: () -> Unit) {
    AppSheet(onDismiss = onDismiss, title = title, secondaryLabel = null) {
        if (options.isEmpty()) {
            Text("Nothing to choose from yet.", color = Brand.Muted)
        }
        options.forEach { option ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brand.Background)
                    .clickable { onPick(option) }
                    .padding(vertical = 14.dp, horizontal = 16.dp)
            ) {
                Text(label(option), style = MaterialTheme.typography.titleSmall, color = Brand.Ink)
                val sub = sublabel(option)
                if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
        }
    }
}

@Composable
fun ConfirmDialog(title: String, message: String, confirmLabel: String, onConfirm: () -> Unit, onDismiss: () -> Unit, destructive: Boolean = true) {
    AppSheet(onDismiss = onDismiss, title = title, primaryLabel = confirmLabel, onPrimary = onConfirm, destructive = destructive) {
        Text(message, style = MaterialTheme.typography.bodyLarge, color = Brand.Muted)
    }
}
