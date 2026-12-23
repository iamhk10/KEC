package com.iamhk10.kec.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Line icons (24x24, 1.8 stroke) shared with the web version of KEC. */
object KIcons {
    private fun circ(cx: Float, cy: Float, r: Float) = "M${cx - r},${cy}a$r,$r 0 1,0 ${2 * r},0a$r,$r 0 1,0 ${-2 * r},0z"
    private fun rr(x: Float, y: Float, w: Float, h: Float, r: Float) =
        "M${x + r},${y}h${w - 2 * r}a$r,$r 0 0 1 $r,${r}v${h - 2 * r}a$r,$r 0 0 1 ${-r},${r}h${-(w - 2 * r)}a$r,$r 0 0 1 ${-r},${-r}v${-(h - 2 * r)}a$r,$r 0 0 1 $r,${-r}z"

    private fun build(name: String, vararg paths: String): ImageVector {
        val b = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        for (p in paths) {
            b.addPath(
                pathData = addPathNodes(p),
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        return b.build()
    }

    val Sun = build("sun", circ(12f, 12f, 4f), "M12 2.5v2M12 19.5v2M4.6 4.6l1.4 1.4M18 18l1.4 1.4M2.5 12h2M19.5 12h2M4.6 19.4L6 18M18 6l1.4-1.4")
    val Moon = build("moon", "M20.5 13.5A8.5 8.5 0 1 1 10.5 3.5a6.8 6.8 0 0 0 10 10z")
    val Today = build("today", rr(3.5f, 4.5f, 17f, 16f, 2.5f), "M3.5 9.5h17M8 2.5v4M16 2.5v4M8.5 14.5l2.5 2.5 4.5-4.5")
    val Table = build("table", rr(3f, 3.5f, 18f, 17f, 2.5f), "M3 9h18M9 9v11.5M3 14.5h18")
    val Stats = build("stats", "M5 20V12M12 20V4M19 20v-6M3 20.5h18")
    val Calc = build("calc", rr(5f, 2.5f, 14f, 19f, 2.5f), "M8.5 7h7M8.5 12h.01M12 12h.01M15.5 12h.01M8.5 16h.01M12 16h.01M15.5 16h.01")
    val More = build("more", "M4 7h16M4 12h16M4 17h10")
    val Plus = build("plus", "M12 5v14M5 12h14")
    val Minus = build("minus", "M5 12h14")
    val Check = build("check", "M5 12.5l4.5 4.5L19 7.5")
    val X = build("x", "M6 6l12 12M18 6L6 18")
    val Ban = build("ban", circ(12f, 12f, 8.5f), "M6 6l12 12")
    val Duty = build("duty", "M12 3l7.5 2.8v5.6c0 4.4-3.1 8-7.5 9.6-4.4-1.6-7.5-5.2-7.5-9.6V5.8L12 3z", "M12 8.5v6M9 11.5h6")
    val Shield = build("shield", "M12 3l7.5 2.8v5.6c0 4.4-3.1 8-7.5 9.6-4.4-1.6-7.5-5.2-7.5-9.6V5.8L12 3z", "M8.8 12l2.2 2.2 4.2-4.4")
    val Download = build("download", "M12 3.5v11M7.5 10l4.5 4.5 4.5-4.5M4.5 20h15")
    val Upload = build("upload", "M12 15.5v-12M7.5 8L12 3.5 16.5 8M4.5 20h15")
    val Trash = build("trash", "M4 7h16M10 11v6M14 11v6M6 7l1 13h10l1-13M9 7V4h6v3")
    val Edit = build("edit", "M4 20h4L19.5 8.5l-4-4L4 16v4zM13.5 6.5l4 4")
    val Swap = build("swap", "M7 8h12l-3-3.5M17 16H5l3 3.5")
    val Left = build("left", "M14.5 5l-7 7 7 7")
    val Right = build("right", "M9.5 5l7 7-7 7")
    val Info = build("info", circ(12f, 12f, 9f), "M12 11v6M12 7.5v.01")
    val Flame = build("flame", "M12 3c.8 3.8 5 5.2 5 10a5 5 0 0 1-10 0c0-2 .8-3.2 2-4.2 0 2 .8 3 2 3 .2-3-1-5 1-8.8z")
    val Copy = build("copy", rr(9f, 9f, 11f, 11f, 2f), "M5 15V6.5A2.5 2.5 0 0 1 7.5 4H16")
    val Print = build("print", "M7 9V3.5h10V9M7 17.5H4.5v-8h15v8H17M7.5 14h9v6.5h-9z")
    val Clock = build("clock", circ(12f, 12f, 9f), "M12 7v5.5l3.5 2")
    val Lunch = build("lunch", "M7 3.5v7M4 3.5v4.5a3 3 0 0 0 6 0V3.5M7 11v9.5M17 3.5c-2.2 2-3 4.8-3 8h3v9")
    val Alert = build("alert", "M12 4l9 15.5H3L12 4zM12 10v4.5M12 17.2v.01")
    val Target = build("target", circ(12f, 12f, 9f), circ(12f, 12f, 5f))
    val Reset = build("reset", "M4.5 12a7.5 7.5 0 1 0 2.4-5.5M4.5 4.5v4h4")
    val Share = build("share", circ(6f, 12f, 2.4f), circ(18f, 6f, 2.4f), circ(18f, 18f, 2.4f), "M8.2 10.8l7.6-3.6M8.2 13.2l7.6 3.6")
    val Heart = build("heart", "M12 20s-7.5-4.6-7.5-10.2A4.2 4.2 0 0 1 12 7.4a4.2 4.2 0 0 1 7.5 2.4C19.5 15.4 12 20 12 20z")
    val Book = build("book", "M4.5 4.5h9A3.5 3.5 0 0 1 17 8v12.5H8A3.5 3.5 0 0 1 4.5 17V4.5zM17 8h2.5v12.5H17")
    val Spark = build("spark", "M12 3l1.8 5.2L19 10l-5.2 1.8L12 17l-1.8-5.2L5 10l5.2-1.8L12 3z")
    val Cal = build("cal", rr(3.5f, 4.5f, 17f, 16f, 2.5f), "M3.5 9.5h17M8 2.5v4M16 2.5v4")
    val List = build("list", "M8.5 6.5h11M8.5 12h11M8.5 17.5h11M4.5 6.5h.01M4.5 12h.01M4.5 17.5h.01")
    val Dots = build("dots", "M5 12h.01M12 12h.01M19 12h.01")
    val Bell = build("bell", "M6 9a6 6 0 0 1 12 0c0 6 2.5 7.5 2.5 7.5h-17S6 15 6 9zM10 20a2 2 0 0 0 4 0")
    val Undo = build("undo", "M9 7L4.5 11.5 9 16M5 11.5h9.5a5 5 0 0 1 0 10H11")
    val Chart = build("chart", "M3.5 18l5-6 4 3.5 6-8", "M15.5 7.5h3v3")
    val Widget = build("widget", rr(3.5f, 3.5f, 7f, 7f, 1.5f), rr(13.5f, 3.5f, 7f, 7f, 1.5f), rr(3.5f, 13.5f, 7f, 7f, 1.5f), rr(13.5f, 13.5f, 7f, 7f, 1.5f))
    val Down = build("down", "M5 9.5l7 7 7-7")
    val Person = build("person", circ(12f, 8f, 4f), "M4.5 20.5c.6-4 3.6-6 7.5-6s6.9 2 7.5 6")
    val Flask = build("flask", "M9.5 3h5M10.5 3v6.2L5 18.4A2 2 0 0 0 6.7 21.5h10.6A2 2 0 0 0 19 18.4L13.5 9.2V3", "M7.8 15h8.4")
    val Fingerprint = build(
        "fingerprint", "M12 4a7 7 0 0 0-7 7v1.5", "M19 12.5V11a7 7 0 0 0-3-5.7", "M12 8a3 3 0 0 0-3 3v1.5c0 2-.6 3.7-1.6 5.2",
        "M12 11v1.5c0 3-1 5.2-2.4 7", "M15 11.5c0 3.2-.8 5.6-2 7.5", "M18.5 14.5c-.2 1.8-.7 3.2-1.5 4.5",
    )
    val Camera = build("camera", "M4 8.5h3l1.6-2.5h6.8L17 8.5h3v11H4z", circ(12f, 14f, 3.2f))
    val Refresh = build("refresh", "M20 11.5a8 8 0 1 0-1.4 5.5M20 4.5v6h-6")
    val Report = build("report", "M6.5 3h8l4 4v14h-12z", "M14.5 3v4h4", "M9 13h6.5M9 17h6.5M9 9.5h2.5")
    val Grad = build("grad", "M2.5 9.5L12 5l9.5 4.5L12 14 2.5 9.5z", "M6.5 12v4.5c0 1 2.5 2.5 5.5 2.5s5.5-1.5 5.5-2.5V12", "M21.5 9.5V15")
    val Mess = build("mess", "M3.5 12.5h17c0 4.4-3.8 7.5-8.5 7.5s-8.5-3.1-8.5-7.5z", "M8 21h8", "M8.5 4.2c-1 1.2 1 2.3 0 3.6M12 3c-1 1.4 1 2.6 0 4.2M15.5 4.2c-1 1.2 1 2.3 0 3.6")
    val Rupee = build("rupee", "M7 5h10M7 9.5h10M8 5c4.5 0 5.5 2.2 5.5 4.5S12 14 8 14l7.5 6")
    val Receipt = build("receipt", "M6 3.5h12v17l-3-2-3 2-3-2-3 2z", "M9 8.5h6M9 12.5h4")
    val Medical = build("medical", rr(3.5f, 3.5f, 17f, 17f, 4f), "M12 8v8M8 12h8")
    val Hostel = build("hostel", "M3.5 11L12 4l8.5 7M5.5 9.5V20h13V9.5M10 20v-5h4v5")
    val Cup = build("cup", "M5 8h11v5a5 5 0 0 1-5 5h-1a5 5 0 0 1-5-5z", "M16 9.5h1.5a2.5 2.5 0 0 1 0 5H15.5", "M8 3.5c-.8 1 .8 1.6 0 2.6M11.5 3.5c-.8 1 .8 1.6 0 2.6")
    val Cookie = build("cookie", circ(12f, 12f, 8.5f), "M9 9.5h.01M14.5 10.5h.01M10.5 14.5h.01M15 15h.01")
}
