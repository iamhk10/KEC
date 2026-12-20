package com.iamhk10.kec.data

import android.content.Context
import com.iamhk10.kec.core.Backup
import com.iamhk10.kec.core.Db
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
            Backup.sanitize(JSONObject(file.readText()))
        } catch (e: Exception) {
            // keep the unreadable file so nothing is lost, start fresh
            runCatching { file.copyTo(File(dir, "kec.corrupt.${System.currentTimeMillis()}.json"), overwrite = true) }
            Db()
        }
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
