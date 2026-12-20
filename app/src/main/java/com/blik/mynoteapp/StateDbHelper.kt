package com.blik.mynoteapp
import android.content.*
import android.database.sqlite.*
class StateDbHelper(context: Context) : SQLiteOpenHelper(context.applicationContext, "app_state.db", null, 1) {
    init { setWriteAheadLoggingEnabled(true) }
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS kv_state (k TEXT PRIMARY KEY, v TEXT NOT NULL)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}
    fun getItem(key: String): String {
        readableDatabase.rawQuery("SELECT v FROM kv_state WHERE k = ?", arrayOf(key)).use { c ->
            if (c.moveToFirst()) return c.getString(0)
        }
        return "null"
    }
    fun setItem(key: String, rawJson: String) {
        val cv = ContentValues().apply { put("k", key); put("v", rawJson) }
        writableDatabase.insertWithOnConflict("kv_state", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }
    fun removeItem(key: String) { writableDatabase.delete("kv_state", "k = ?", arrayOf(key)) }
    fun getAllRawMap(): Map<String, String> {
        val map = linkedMapOf<String, String>()
        readableDatabase.rawQuery("SELECT k, v FROM kv_state", null).use { c ->
            while (c.moveToNext()) map[c.getString(0)] = c.getString(1)
        }
        return map
    }
}
