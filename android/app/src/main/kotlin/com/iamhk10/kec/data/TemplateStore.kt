package com.iamhk10.kec.data

import android.content.Context
import com.iamhk10.kec.core.Template
import com.iamhk10.kec.core.Templates

/** Reads the ready-made timetables bundled in assets/timetables. */
object TemplateStore {
    fun load(ctx: Context): List<Template> {
        val am = ctx.applicationContext.assets
        val names = try { am.list("timetables").orEmpty() } catch (e: Exception) { emptyArray() }
        return names.filter { it.endsWith(".json") }.sorted().mapNotNull { n ->
            try {
                val text = am.open("timetables/$n").bufferedReader().use { it.readText() }
                Templates.parse(text).template
            } catch (e: Exception) { null }
        }
    }
}
