package com.tenura.app.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Small custom icons not in the core Material icon set (QR, chart, meter, theme, text size, sparkle, paste, contacts). 24×24 grid, tinted by Icon(). */
object AppIcons {

    /** QR code: three finder squares and a few modules. */
    val Qr: ImageVector by lazy {
        ImageVector.Builder("Qr", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                // finder squares (outer ring + centre)
                finder(3f, 3f); finder(14f, 3f); finder(3f, 14f)
                // modules bottom-right
                rect(14f, 14f, 3f, 3f); rect(18f, 18f, 3f, 3f); rect(18f, 14f, 3f, 2f); rect(14f, 19f, 2f, 2f)
            }
        }.build()
    }

    /** A phone with a line through it: "block screenshots". */
    val NoScreenshot: ImageVector by lazy {
        ImageVector.Builder("NoScreenshot", 24.dp, 24.dp, 24f, 24f).apply {
            // phone outline (outer minus inner)
            path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
                moveTo(7f, 2f); lineTo(17f, 2f); lineTo(17f, 22f); lineTo(7f, 22f); close()
                moveTo(9f, 5f); lineTo(15f, 5f); lineTo(15f, 18f); lineTo(9f, 18f); close()
            }
            // slash from top-left to bottom-right
            path(fill = SolidColor(Color.Black)) {
                moveTo(3.4f, 4.8f); lineTo(4.8f, 3.4f); lineTo(20.6f, 19.2f); lineTo(19.2f, 20.6f); close()
            }
        }.build()
    }

    /** Chat bubble with a tail (open a WhatsApp chat). */
    val Chat: ImageVector by lazy {
        ImageVector.Builder("Chat", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
                moveTo(12f, 3f)
                curveTo(6.9f, 3f, 3f, 6.6f, 3f, 11f)
                curveTo(3f, 13.1f, 3.9f, 15f, 5.4f, 16.4f)
                lineTo(4.4f, 20.6f); lineTo(8.6f, 18.4f)
                curveTo(9.7f, 18.8f, 10.8f, 19f, 12f, 19f)
                curveTo(17.1f, 19f, 21f, 15.4f, 21f, 11f)
                curveTo(21f, 6.6f, 17.1f, 3f, 12f, 3f); close()
                // three dots
                rect(7.6f, 10f, 1.8f, 1.8f); rect(11.1f, 10f, 1.8f, 1.8f); rect(14.6f, 10f, 1.8f, 1.8f)
            }
        }.build()
    }

    /** Bar chart for the Money tab. */
    val Chart: ImageVector by lazy {
        ImageVector.Builder("Chart", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                rect(4f, 12f, 4f, 8f); rect(10f, 6f, 4f, 14f); rect(16f, 9f, 4f, 11f)
                rect(3f, 20.5f, 18f, 1.5f)
            }
        }.build()
    }

    /** Meter dial for electricity / water readings. */
    val Meter: ImageVector by lazy {
        ImageVector.Builder("Meter", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                // lightning bolt
                moveTo(13f, 2f); lineTo(5f, 13.5f); lineTo(11f, 13.5f); lineTo(10f, 22f); lineTo(19f, 9.5f); lineTo(13f, 9.5f); close()
            }
        }.build()
    }

    /** Half-filled circle: light / dark theme. */
    val Theme: ImageVector by lazy {
        ImageVector.Builder("Theme", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
                // ring
                moveTo(12f, 2.5f); arcTo(9.5f, 9.5f, 0f, true, true, 11.99f, 2.5f); close()
                moveTo(12f, 4.5f); arcTo(7.5f, 7.5f, 0f, true, false, 12.01f, 4.5f); close()
            }
            path(fill = SolidColor(Color.Black)) {
                // filled right half
                moveTo(12f, 4.5f); arcTo(7.5f, 7.5f, 0f, false, true, 12f, 19.5f); close()
            }
        }.build()
    }

    /** Large and small "A": display size. */
    val TextSize: ImageVector by lazy {
        ImageVector.Builder("TextSize", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                // big A
                moveTo(7.2f, 4f); lineTo(9.8f, 4f); lineTo(15f, 19f); lineTo(12.6f, 19f); lineTo(11.4f, 15.4f); lineTo(5.6f, 15.4f)
                lineTo(4.4f, 19f); lineTo(2f, 19f); close()
                moveTo(8.5f, 6.9f); lineTo(6.3f, 13.4f); lineTo(10.7f, 13.4f); close()
                // small A
                moveTo(17.3f, 10f); lineTo(19.1f, 10f); lineTo(22.5f, 19f); lineTo(20.8f, 19f); lineTo(20.1f, 17f); lineTo(16.3f, 17f)
                lineTo(15.6f, 19f); lineTo(14.6f, 19f); lineTo(15.3f, 17.2f); close()
                moveTo(18.2f, 12f); lineTo(16.8f, 15.6f); lineTo(19.6f, 15.6f); close()
            }
        }.build()
    }

    /** Four-point sparkle: marks suggestions the app learned from your records. */
    val Sparkle: ImageVector by lazy {
        ImageVector.Builder("Sparkle", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(10f, 2f); quadTo(11f, 9f, 18f, 10f); quadTo(11f, 11f, 10f, 18f); quadTo(9f, 11f, 2f, 10f); quadTo(9f, 9f, 10f, 2f); close()
                moveTo(18.5f, 14f); quadTo(19f, 17f, 22f, 17.5f); quadTo(19f, 18f, 18.5f, 21f); quadTo(18f, 18f, 15f, 17.5f); quadTo(18f, 17f, 18.5f, 14f); close()
            }
        }.build()
    }

    /** Clipboard: paste a copied reference. */
    val Paste: ImageVector by lazy {
        ImageVector.Builder("Paste", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
                moveTo(6f, 4f); lineTo(9f, 4f); lineTo(9f, 3f); lineTo(15f, 3f); lineTo(15f, 4f); lineTo(18f, 4f); quadTo(20f, 4f, 20f, 6f)
                lineTo(20f, 20f); quadTo(20f, 22f, 18f, 22f); lineTo(6f, 22f); quadTo(4f, 22f, 4f, 20f); lineTo(4f, 6f); quadTo(4f, 4f, 6f, 4f); close()
                moveTo(6f, 6f); lineTo(6f, 20f); lineTo(18f, 20f); lineTo(18f, 6f); lineTo(15f, 6f); lineTo(15f, 7f); lineTo(9f, 7f); lineTo(9f, 6f); close()
                moveTo(8f, 11f); lineTo(16f, 11f); lineTo(16f, 12.6f); lineTo(8f, 12.6f); close()
                moveTo(8f, 15f); lineTo(13f, 15f); lineTo(13f, 16.6f); lineTo(8f, 16.6f); close()
            }
        }.build()
    }

    /** Address book: pick a phone contact. */
    val Contacts: ImageVector by lazy {
        ImageVector.Builder("Contacts", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
                moveTo(6f, 2f); lineTo(18f, 2f); quadTo(20f, 2f, 20f, 4f); lineTo(20f, 20f); quadTo(20f, 22f, 18f, 22f); lineTo(6f, 22f)
                quadTo(4f, 22f, 4f, 20f); lineTo(4f, 4f); quadTo(4f, 2f, 6f, 2f); close()
                // head
                moveTo(12f, 6.5f); arcTo(2.8f, 2.8f, 0f, true, true, 11.99f, 6.5f); close()
                // shoulders
                moveTo(6.8f, 17.5f); quadTo(7.3f, 13.6f, 12f, 13.6f); quadTo(16.7f, 13.6f, 17.2f, 17.5f); close()
            }
        }.build()
    }
}

private fun androidx.compose.ui.graphics.vector.PathBuilder.rect(x: Float, y: Float, w: Float, h: Float) {
    moveTo(x, y); lineTo(x + w, y); lineTo(x + w, y + h); lineTo(x, y + h); close()
}

/** 7×7 finder pattern: outer ring 1 unit thick, 3×3 centre. */
private fun androidx.compose.ui.graphics.vector.PathBuilder.finder(x: Float, y: Float) {
    rect(x, y, 7f, 1.2f); rect(x, y + 5.8f, 7f, 1.2f); rect(x, y, 1.2f, 7f); rect(x + 5.8f, y, 1.2f, 7f)
    rect(x + 2.3f, y + 2.3f, 2.4f, 2.4f)
}
