package com.jesuslcorominas.aim.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** The stroke icons of the design, drawn here to avoid the large material-icons dependency. */
object AimIcons {
    val Add = icon("M12 5v14M5 12h14")
    val Refresh = icon("M21 12a9 9 0 1 1-2.64-6.36M21 3v6h-6")
    val Edit = icon("M12 20h9M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4Z")
    val Delete = icon("M3 6h18M8 6V4h8v2M19 6l-1 14H6L5 6")
    val Camera =
        icon(
            "M3 8a2 2 0 0 1 2-2h2.5l1.5-2h6l1.5 2H19a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2ZM12 10a3.5 3.5 0 1 0 0 7a3.5 3.5 0 1 0 0-7Z",
        )

    val History = icon("M3 12a9 9 0 1 0 2.64-6.36M3 3v6h6M12 7v5l3 2")
    val Trophy = icon("M8 21h8M12 17v4M7 4h10v5a5 5 0 0 1-10 0ZM7 6H4v1a3 3 0 0 0 3 3M17 6h3v1a3 3 0 0 1-3 3")
    val Back = icon("M19 12H5M12 19l-7-7 7-7")
    val ChevronUp = icon("M6 15l6-6 6 6")
    val Close = icon("M18 6L6 18M6 6l12 12")

    /** Turn a ticket over: two arrows going round. */
    val Flip = icon("M17 2l4 4-4 4M3 11V9a3 3 0 0 1 3-3h15M7 22l-4-4 4-4M21 13v2a3 3 0 0 1-3 3H3")

    /** Share: three nodes joined. */
    val Share =
        icon(
            "M18 2a3 3 0 1 0 0 6a3 3 0 1 0 0-6ZM6 9a3 3 0 1 0 0 6a3 3 0 1 0 0-6ZM18 16a3 3 0 1 0 0 6a3 3 0 1 0 0-6ZM8.59 13.51l6.83 3.98M15.41 6.51l-6.82 3.98",
        )
    val More = icon("M12 5.5v.01M12 12v.01M12 18.5v.01", strokeWidth = 3f)
    val Image =
        icon(
            "M3 5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2ZM21 15l-5-5L5 21M9 7.5a1.5 1.5 0 1 0 0 3a1.5 1.5 0 1 0 0-3Z",
        )

    private fun icon(
        path: String,
        strokeWidth: Float = 2f,
    ): ImageVector =
        ImageVector
            .Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .addPath(
                pathData = PathParser().parsePathString(path).toNodes(),
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = strokeWidth,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ).build()
}
