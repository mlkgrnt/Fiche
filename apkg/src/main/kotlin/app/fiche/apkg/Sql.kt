package app.fiche.apkg

import java.io.File

/** Minimal row-level SQL abstraction so the parser runs on Android's SQLite and on JDBC in tests. */
interface SqlSession : AutoCloseable {
    /**
     * Runs [sql] and returns every row as a list of column values (Long, Double, String, ByteArray or null).
     */
    fun query(sql: String): List<List<Any?>>

    /** Executes a statement that returns no rows (DDL, PRAGMA, UPDATE on sqlite_master). */
    fun exec(sql: String)

    /** Executes a parameterized statement (INSERT/UPDATE) with values bound by the driver. */
    fun exec(sql: String, args: List<Any?>)
}

interface SqlDriver {
    fun open(dbFile: File): SqlSession
}
