package app.fiche.apkg

import java.io.File
import java.sql.DriverManager

/** JVM driver backed by sqlite-jdbc, used by pure-JVM tests for both parsing and export. */
class JdbcSqlDriver : SqlDriver {
    override fun open(dbFile: File): SqlSession {
        dbFile.parentFile?.mkdirs()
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

            override fun exec(sql: String, args: List<Any?>) {
                connection.prepareStatement(sql).use { statement ->
                    args.forEachIndexed { index, value ->
                        when (value) {
                            null -> statement.setObject(index + 1, null)
                            is Int -> statement.setInt(index + 1, value)
                            is Long -> statement.setLong(index + 1, value)
                            is Double -> statement.setDouble(index + 1, value)
                            is Float -> statement.setFloat(index + 1, value)
                            is Boolean -> statement.setBoolean(index + 1, value)
                            is ByteArray -> statement.setBytes(index + 1, value)
                            else -> statement.setString(index + 1, value.toString())
                        }
                    }
                    statement.executeUpdate()
                }
            }

            override fun close() {
                connection.close()
            }
        }
    }
}
