@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.tenura.app.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp

/** The app-wide shared-transition scope (set around the NavHost). Null in tests and previews: no shared motion. */
val LocalSharedScope = compositionLocalOf<SharedTransitionScope?> { null }

/** The navigation destination's enter/exit scope. Null where screens aren't navigated (e.g. the tablet detail pane). */
val LocalNavScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/** Keys shared between a tenant's row (Home, Tenants) and their page. */
object SharedKeys {
    fun card(leaseId: Long) = "tenant_card_$leaseId"
    fun avatar(leaseId: Long) = "tenant_avatar_$leaseId"
    fun name(leaseId: Long) = "tenant_name_$leaseId"
}

/** Length of the row → page morph. The screens' own cross-fade (Navigation) uses the same length. */
const val MORPH_MS = 420

/** Material 3 "emphasized" easing: quick to start, long gentle settle — reads as one smooth movement. */
private val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/**
 * Every moving piece uses the same duration and curve, so the card, the photo and the name arrive together
 * (springs with different settings arrived at different moments, which looked jittery).
 */
private val SameCurve = BoundsTransform { _: Rect, _: Rect -> tween(MORPH_MS, easing = Emphasized) }

/**
 * The row's card becomes the page's header. Its contents cross-fade (the old row fades out early, the header fades
 * in late) while the shape grows with rounded corners.
 */
@Composable
fun Modifier.sharedTenantBounds(key: String): Modifier {
    val shared = LocalSharedScope.current ?: return this
    val nav = LocalNavScope.current ?: return this
    if (!rememberSceneMotion()) return this
    return with(shared) {
        this@sharedTenantBounds.sharedBounds(
            rememberSharedContentState(key), nav,
            enter = fadeIn(tween(MORPH_MS / 2, delayMillis = MORPH_MS / 3)),
            exit = fadeOut(tween(MORPH_MS / 3)),
            boundsTransform = SameCurve,
            clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(22.dp)),
        )
    }
}

/**
 * Photo and name: drawn above the card while moving, and scaled rather than re-laid-out each frame, so the text
 * glides instead of re-wrapping. The two looks (small dark name → large white name) cross-fade on the way.
 */
@Composable
fun Modifier.sharedTenantElement(key: String): Modifier {
    val shared = LocalSharedScope.current ?: return this
    val nav = LocalNavScope.current ?: return this
    if (!rememberSceneMotion()) return this
    return with(shared) {
        this@sharedTenantElement.sharedBounds(
            rememberSharedContentState(key), nav,
            enter = fadeIn(tween(MORPH_MS / 2, delayMillis = MORPH_MS / 4)),
            exit = fadeOut(tween(MORPH_MS / 2)),
            boundsTransform = SameCurve,
            resizeMode = SharedTransitionScope.ResizeMode.ScaleToBounds(ContentScale.Fit, Alignment.CenterStart),
            zIndexInOverlay = 1f,
        )
    }
}
