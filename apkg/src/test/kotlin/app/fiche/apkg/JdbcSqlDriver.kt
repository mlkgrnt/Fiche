package app.fiche.apkg

import java.io.File
import java.sql.DriverManager

/** JVM test driver backed by sqlite-jdbc; Android will supply its own [SqlDriver] later. */
class JdbcSqlDriver : SqlDriver {
    override fun open(dbFile: File): SqlSession {
        val connection = DriverManager.getConnection("jdbc:sqlite:${dbFile.absolutePath}")
        return object : SqlSession {
            override fun query(sql: String): List<List<Any?>> {
                connection.createStatement().use { statement ->
                    statement.executeQuery(sql).use { rs ->
                        val cols = rs.metaData.columnCount
                        val rows = ArrayList<List<Any?>>()
                        while (rs.next()) {
                            val row = ArrayList<Any?>(cols)
                            for (i in 1..cols) {
                                val v = rs.getObject(i)
                                row += when (v) {
                                    null -> null
                                    is Int -> v.toLong()
                                    is Short -> v.toLong()
                                    is Byte -> v.toLong()
                                    is Boolean -> if (v) 1L else 0L
                                    else -> v
                                }
                            }
                            rows += row
                        }
                        return rows
                    }
                }
            }

            override fun exec(sql: String) {
                connection.createStatement().use { it.execute(sql) }
            }

            override fun close() {
                connection.close()
            }
        }
    }
}
