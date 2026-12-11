package esfocar_api

import org.mockito.Mockito
import org.mockito.stubbing.Answer
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.PreparedStatementCreator
import org.springframework.jdbc.core.RowMapper
import java.sql.ResultSet
import java.sql.Timestamp

class Llamada(val metodo: String, val sql: String, val parametros: List<Any?>)

// JdbcTemplate de mentira: registra cada llamada y responde según el fragmento de SQL.
// Las consultas ejecutan el RowMapper real del repositorio sobre filas simuladas.
class JdbcFalso {

    val llamadas = mutableListOf<Llamada>()
    private val reglas = mutableListOf<Pair<String, (List<Any?>) -> Any?>>()

    val jdbc: JdbcTemplate = Mockito.mock(JdbcTemplate::class.java, Answer<Any?> { inv ->
        val args = inv.arguments.toList()
        val primero = args.firstOrNull()
        val sql = when (primero) {
            is String -> primero
            is PreparedStatementCreator -> "PSC"
            else -> ""
        }
        llamadas += Llamada(
            inv.method.name, sql,
            args.drop(1).filter { it !is RowMapper<*> && it !is Class<*> }
        )
        val regla = reglas.firstOrNull { sql.contains(it.first) }
        val tipo = inv.method.returnType
        when {
            regla != null -> regla.second(args)
            List::class.java.isAssignableFrom(tipo) -> emptyList<Any?>()
            tipo == Int::class.javaPrimitiveType -> 0
            else -> null
        }
    })

    fun regla(fragmentoSql: String, respuesta: (List<Any?>) -> Any?) {
        reglas += (fragmentoSql to respuesta)
    }

    // query(sql, mapper, ...): aplica el mapper del repositorio a cada fila
    @Suppress("UNCHECKED_CAST")
    fun consulta(fragmentoSql: String, vararg filas: Map<String, Any?>) = regla(fragmentoSql) { args ->
        val mapper = args[1] as RowMapper<Any?>
        filas.mapIndexed { i, fila -> mapper.mapRow(resultSet(fila), i) }
    }

    // queryForObject(...): devuelve un valor fijo
    fun valor(fragmentoSql: String, valor: Any?) = regla(fragmentoSql) { valor }

    fun llamada(fragmentoSql: String): Llamada = llamadas.first { it.sql.contains(fragmentoSql) }
    fun llamadasA(fragmentoSql: String): List<Llamada> = llamadas.filter { it.sql.contains(fragmentoSql) }
}

// ResultSet de mentira construido desde un mapa columna -> valor (wasNull() se comporta como JDBC real)
fun resultSet(fila: Map<String, Any?>): ResultSet {
    var ultimo: Any? = null
    return Mockito.mock(ResultSet::class.java, Answer<Any?> { inv ->
        val columna = inv.arguments.firstOrNull() as? String ?: ""
        when (inv.method.name) {
            "getLong" -> { ultimo = fila[columna]; (ultimo as Number?)?.toLong() ?: 0L }
            "getInt" -> { ultimo = fila[columna]; (ultimo as Number?)?.toInt() ?: 0 }
            "getString" -> { ultimo = fila[columna]; ultimo as String? }
            "getBytes" -> { ultimo = fila[columna]; ultimo as ByteArray? }
            "getTimestamp" -> { ultimo = fila[columna]; ultimo as Timestamp? }
            "wasNull" -> ultimo == null
            else -> null
        }
    })
}