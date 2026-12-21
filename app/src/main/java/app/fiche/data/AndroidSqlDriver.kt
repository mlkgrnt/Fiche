package app.fiche.data

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import app.fiche.apkg.SqlDriver
import app.fiche.apkg.SqlSession
import java.io.File

/** [SqlDriver] backed by Android's framework SQLite, used only while reading a package's database. */
class AndroidSqlDriver : SqlDriver {
    override fun open(dbFile: File): SqlSession {
        val db = SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READWRITE)
        return object : SqlSession {
            override fun query(sql: String): List<List<Any?>> {
                val rows = ArrayList<List<Any?>>()
                db.rawQuery(sql, null).use { c ->
                    val columns = c.columnCount
                    while (c.moveToNext()) {
                        rows.add(List(columns) { i ->
                            when (c.getType(i)) {
                                Cursor.FIELD_TYPE_NULL -> null
                                Cursor.FIELD_TYPE_INTEGER -> c.getLong(i)
                                Cursor.FIELD_TYPE_FLOAT -> c.getDouble(i)
                                Cursor.FIELD_TYPE_BLOB -> c.getBlob(i)
                                else -> c.getString(i)
                            }
                        })
                    }
                }
                return rows
            }

            override fun exec(sql: String) {
                db.execSQL(sql)
            }

            override fun close() {
                db.close()
            }
        }
    }
}
