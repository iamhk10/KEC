package com.iamhk10.kec.data

import android.content.Context
import com.iamhk10.kec.core.Backup
import com.iamhk10.kec.core.Db
import com.iamhk10.kec.core.Lunch
import org.json.JSONObject
import java.io.File

/** Persists the whole [Db] as one JSON file (atomic write: temp file + rename). */
class Store(context: Context) {
    private val dir = context.applicationContext.filesDir
    private val file = File(dir, "kec.json")
    private val tmp = File(dir, "kec.json.tmp")

    fun load(): Db {
        if (!file.exists()) return Db()
        return try {
            migrate(Backup.sanitize(JSONObject(file.readText())))
        } catch (e: Exception) {
            // keep the unreadable file so nothing is lost, start fresh
            runCatching { file.copyTo(File(dir, "kec.corrupt.${System.currentTimeMillis()}.json"), overwrite = true) }
            Db()
        }
    }

    /** v2.0/2.1 saved the old default lunch (1:00-1:45 PM); the college lunch is 1:20-2:00 PM. */
    private fun migrate(db: Db): Db {
        val l = db.settings.lunch
        return if (l.start == 13 * 60 && l.end == 13 * 60 + 45) db.copy(settings = db.settings.copy(lunch = Lunch(on = l.on))) else db
    }

    @Synchronized
    fun save(db: Db) {
        tmp.writeText(Backup.toStorage(db))
        if (!tmp.renameTo(file)) {
            file.writeText(tmp.readText())
            tmp.delete()
        }
    }
}
