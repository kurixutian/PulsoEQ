package com.kurixutian.pulso.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.group
import androidx.compose.ui.unit.dp

/**
 * Offline-bundled Lucide geometric stroke icons (1.85dp uniform stroke, 0.83 optical scale)
 * matching Himig's `LucideIcons.kt` (ISC/MIT — https://lucide.dev).
 */
object PulsoIcons {
    private val stroke = SolidColor(Color.Black)

    private fun icon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = "Pulso.$name",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            group(scaleX = 0.86f, scaleY = 0.86f, pivotX = 12f, pivotY = 12f) { block() }
        }.build()

    private fun ImageVector.Builder.p(d: String) {
        addPath(
            pathData = addPathNodes(d),
            pathFillType = PathFillType.NonZero,
            fill = null,
            stroke = stroke,
            strokeLineWidth = 1.85f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        )
    }

    val Add by lazy { icon("Add") { p("M5 12h14"); p("M12 5v14") } }
    val Apps by lazy {
        icon("Apps") {
            p("M4,4 h6 v6 h-6 Z")
            p("M14,4 h6 v6 h-6 Z")
            p("M14,14 h6 v6 h-6 Z")
            p("M4,14 h6 v6 h-6 Z")
        }
    }
    val AlertTriangle by lazy {
        icon("AlertTriangle") {
            p("m21.73 18-8-14a2 2 0 0 0-3.48 0l-8 14A2 2 0 0 0 4 21h16a2 2 0 0 0 1.73-3")
            p("M12 9v4"); p("M12 17h.01")
        }
    }
    val BluetoothAudio by lazy {
        icon("BluetoothAudio") {
            p("m7 7 10 10-5 5V2l5 5L7 17"); p("M18,12 L21,12"); p("M3,12 L6,12")
        }
    }
    val Bookmark by lazy {
        icon("Bookmark") {
            p("m19 21-7-4-7 4V5a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2v16z")
        }
    }
    val BookmarkPlus by lazy {
        icon("BookmarkPlus") {
            p("m19 21-7-4-7 4V5a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2v16z")
            p("M12 7v6"); p("M9 10h6")
        }
    }
    val CheckCircle by lazy {
        icon("CheckCircle") {
            p("M2,12 a10,10 0 1,0 20,0 a10,10 0 1,0 -20,0 Z")
            p("m16 9-5.5 5.5L8 12")
        }
    }
    val Close by lazy { icon("Close") { p("M18 6 6 18"); p("m6 6 12 12") } }
    val Copy by lazy {
        icon("Copy") {
            p("M10,8 h10 a2,2 0 0,1 2,2 v10 a2,2 0 0,1 -2,2 h-10 a2,2 0 0,1 -2,-2 v-10 a2,2 0 0,1 2,-2 Z")
            p("M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2")
        }
    }
    val Delete by lazy {
        icon("Delete") {
            p("M10 11v6"); p("M14 11v6")
            p("M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6")
            p("M3 6h18"); p("M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2")
        }
    }
    val Download by lazy {
        icon("Download") {
            p("M12 15V3"); p("M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"); p("m7 10 5 5 5-5")
        }
    }
    val Upload by lazy {
        icon("Upload") {
            p("M12 3v12"); p("M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"); p("m17 8-5-5-5 5")
        }
    }
    val ExpandLess by lazy { icon("ExpandLess") { p("m18 15-6-6-6 6") } }
    val ExpandMore by lazy { icon("ExpandMore") { p("m6 9 6 6 6-6") } }
    val GraphicEq by lazy {
        icon("GraphicEq") {
            p("M2 10v3"); p("M6 6v11"); p("M10 3v18"); p("M14 8v7"); p("M18 5v13"); p("M22 10v3")
        }
    }
    val Headphones by lazy {
        icon("Headphones") {
            p("M3 14h3a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-7a9 9 0 0 1 18 0v7a2 2 0 0 1-2 2h-1a2 2 0 0 1-2-2v-3a2 2 0 0 1 2-2h3")
        }
    }
    val Hub by lazy {
        icon("Hub") {
            p("m10.586 5.414-5.172 5.172"); p("m18.586 13.414-5.172 5.172"); p("M6 12h12")
            p("M10,20 a2,2 0 1,0 4,0 a2,2 0 1,0 -4,0 Z")
            p("M10,4 a2,2 0 1,0 4,0 a2,2 0 1,0 -4,0 Z")
            p("M18,12 a2,2 0 1,0 4,0 a2,2 0 1,0 -4,0 Z")
            p("M2,12 a2,2 0 1,0 4,0 a2,2 0 1,0 -4,0 Z")
        }
    }
    val Lock by lazy {
        icon("Lock") {
            p("M5,11 h14 a2,2 0 0,1 2,2 v7 a2,2 0 0,1 -2,2 h-14 a2,2 0 0,1 -2,-2 v-7 a2,2 0 0,1 2,-2 Z")
            p("M7 11V7a5 5 0 0 1 10 0v4")
        }
    }
    val Memory by lazy {
        icon("Memory") {
            p("M12 20v2"); p("M12 2v2"); p("M17 20v2"); p("M17 2v2")
            p("M2 12h2"); p("M2 17h2"); p("M2 7h2"); p("M20 12h2"); p("M20 17h2"); p("M20 7h2")
            p("M7 20v2"); p("M7 2v2")
            p("M6,4 h12 a2,2 0 0,1 2,2 v12 a2,2 0 0,1 -2,2 h-12 a2,2 0 0,1 -2,-2 v-12 a2,2 0 0,1 2,-2 Z")
            p("M9,8 h6 a1,1 0 0,1 1,1 v6 a1,1 0 0,1 -1,1 h-6 a1,1 0 0,1 -1,-1 v-6 a1,1 0 0,1 1,-1 Z")
        }
    }
    val Power by lazy {
        icon("Power") {
            p("M12 2v10")
            p("M18.4 6.6a9 9 0 1 1-12.77.04")
        }
    }
    val Save by lazy {
        icon("Save") {
            p("M15.2 3a2 2 0 0 1 1.4.6l3.8 3.8a2 2 0 0 1 .6 1.4V19a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z")
            p("M17 21v-7a1 1 0 0 0-1-1H8a1 1 0 0 0-1 1v7"); p("M7 3v4a1 1 0 0 0 1 1h7")
        }
    }
    val Search by lazy {
        icon("Search") {
            p("m21 21-4.34-4.34")
            p("M3,11 a8,8 0 1,0 16,0 a8,8 0 1,0 -16,0 Z")
        }
    }
    val Settings by lazy {
        icon("Settings") {
            p("M9.671 4.136a2.34 2.34 0 0 1 4.659 0 2.34 2.34 0 0 0 3.319 1.915 2.34 2.34 0 0 1 2.33 4.033 2.34 2.34 0 0 0 0 3.831 2.34 2.34 0 0 1-2.33 4.033 2.34 2.34 0 0 0-3.319 1.915 2.34 2.34 0 0 1-4.659 0 2.34 2.34 0 0 0-3.32-1.915 2.34 2.34 0 0 1-2.33-4.033 2.34 2.34 0 0 0 0-3.831A2.34 2.34 0 0 1 6.35 6.051a2.34 2.34 0 0 0 3.319-1.915")
            p("M9,12 a3,3 0 1,0 6,0 a3,3 0 1,0 -6,0 Z")
        }
    }
    val Shield by lazy {
        icon("Shield") {
            p("M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1-1c2 0 4.5-1.2 6.24-2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z")
        }
    }
    val Speaker by lazy {
        icon("Speaker") {
            p("M6,2 h12 a2,2 0 0,1 2,2 v16 a2,2 0 0,1 -2,2 h-12 a2,2 0 0,1 -2,-2 v-16 a2,2 0 0,1 2,-2 Z")
            p("M12 6h.01"); p("M8,14 a4,4 0 1,0 8,0 a4,4 0 1,0 -8,0 Z"); p("M12 14h.01")
        }
    }
    val Tune by lazy {
        icon("Tune") {
            p("M10 5H3"); p("M12 19H3"); p("M14 3v4"); p("M16 17v4")
            p("M21 12h-9"); p("M21 19h-5"); p("M21 5h-7"); p("M8 10v4"); p("M8 12H3")
        }
    }
    val Usb by lazy {
        icon("Usb") {
            p("M9,7 a1,1 0 1,0 2,0 a1,1 0 1,0 -2,0 Z")
            p("M3,20 a1,1 0 1,0 2,0 a1,1 0 1,0 -2,0 Z")
            p("M4.7 19.3 19 5"); p("m21 3-3 1 2 2Z")
            p("M9.26 7.68 5 12l2 5"); p("m10 14 5 2 3.5-3.5"); p("m18 12 1-1 1 1-1 1Z")
        }
    }
    val Undo by lazy {
        icon("Undo") {
            p("M3 7v6h6")
            p("M21 17a9 9 0 0 0-9-9 9 9 0 0 0-6 2.3L3 13")
        }
    }
    val Redo by lazy {
        icon("Redo") {
            p("M21 7v6h-6")
            p("M3 17a9 9 0 0 1 9-9 9 9 0 0 1 6 2.3l3 2.7")
        }
    }
}
