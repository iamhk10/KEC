package com.iamhk10.kec.widget

import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.iamhk10.kec.MainActivity
import com.iamhk10.kec.core.Core
import com.iamhk10.kec.core.Status
import com.iamhk10.kec.core.ThemeMode
import com.iamhk10.kec.data.Store
import com.iamhk10.kec.ui.theme.colorsFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Home-screen widget: overall attendance + today's classes. Follows the app's Light / AMOLED theme. */
class KecWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val db = withContext(Dispatchers.IO) { Store(context).load() }
        val c = colorsFor(db.settings.theme, db.settings.accent)
        val today = LocalDate.now()
        val sum = Core.summary(db)
        val o = sum.overall
        val plan = Core.dayPlan(db, today)
        val h24 = db.settings.h24

        fun style(color: Color, size: Int, bold: Boolean = false) =
            TextStyle(color = ColorProvider(color), fontSize = size.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, fontFamily = FontFamily.Serif)

        val pctColor = when {
            o.pct == null -> c.ink3
            o.pct!! >= o.target -> c.ok
            o.pct!! >= o.target - 5 -> c.warn
            else -> c.bad
        }

        provideContent {
            Column(
                GlanceModifier.fillMaxSize().background(ColorProvider(c.surface)).cornerRadius(22.dp).padding(14.dp)
                    .clickable(actionStartActivity(Intent(context, MainActivity::class.java))),
            ) {
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(GlanceModifier.defaultWeight()) {
                        Text("KEC", style = style(c.ink3, 11, true))
                        Text(Core.fmtPct(o.pct), style = style(pctColor, 30, true))
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        val a = o.advice
                        Text(
                            when {
                                o.tot == 0 -> "Koi data nahi"
                                a.state == com.iamhk10.kec.core.AdviceState.LOW -> if (a.need == null) "Recover nahi" else "Recover: ${a.need}"
                                else -> "Safe bunk: ${a.bunk}"
                            },
                            style = style(c.ink, 13, true),
                        )
                        Text("${o.att}/${o.tot} · target ${o.target}%", style = style(c.ink3, 11))
                    }
                }
                Spacer(GlanceModifier.height(8.dp))
                if (plan.holiday.isNotEmpty()) {
                    Text("Aaj holiday: ${plan.holiday}", style = style(c.ink2, 13))
                } else if (plan.items.isEmpty()) {
                    Text(if (db.subjects.isEmpty()) "App kholke subjects add karo" else "Aaj koi class nahi", style = style(c.ink2, 13))
                } else {
                    plan.items.take(4).forEach { item ->
                        val name = db.subject(item.sid)?.let { it.code.ifEmpty { it.name } } ?: "—"
                        val (mark, col) = when (item.st) {
                            Status.P -> "P" to c.ok
                            Status.A -> "A" to c.bad
                            Status.C -> "C" to c.ink3
                            Status.D -> "D" to c.duty
                            null -> "·" to c.ink3
                        }
                        Row(GlanceModifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(item.start?.let { Core.fmtTime(it, h24) } ?: "", style = style(c.ink3, 12), modifier = GlanceModifier.width(62.dp))
                            Text(name, style = style(c.ink, 13), modifier = GlanceModifier.defaultWeight(), maxLines = 1)
                            Text(mark, style = style(col, 14, true))
                        }
                    }
                    if (plan.items.size > 4) Text("+${plan.items.size - 4} aur", style = style(c.ink3, 11))
                }
            }
        }
    }
}

class KecWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = KecWidget()
}
