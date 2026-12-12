package esfocar_api.auth

import esfocar_api.quizzes.ErrorApi
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.dao.DuplicateKeyException
import org.springframework.http.HttpStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.RowMapper
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.*
import java.util.concurrent.ConcurrentHashMap

// null o vacío = ese dato no se cambia
data class EditarPerfil(
    val alias: String,
    val passwordActual: String,
    val nuevoAlias: String? = null,
    val nuevaPassword: String? = null,
    val palabraClave: String? = null
)
data class Recuperar(val alias: String, val palabraClave: String, val nuevaPassword: String)

@Repository
class CuentaRepository(private val jdbc: JdbcTemplate) : ApplicationRunner {

    // la tabla se crea sola al arrancar el servidor
    override fun run(args: ApplicationArguments) {
        jdbc.execute(
            "CREATE TABLE IF NOT EXISTS palabra_clave (" +
                    "usuario_id BIGINT PRIMARY KEY REFERENCES usuario(id), hash VARCHAR(100) NOT NULL)"
        )
    }

    fun hashPalabra(usuarioId: Long): String? =
        jdbc.query(
            "SELECT hash FROM palabra_clave WHERE usuario_id = ?",
            RowMapper<String> { rs, _ -> rs.getString("hash") }, usuarioId
        ).firstOrNull()

    // null = ese campo no se toca; todo se guarda junto o nada
    @Transactional
    fun guardar(usuarioId: Long, alias: String?, passwordHash: String?, palabraHash: String?) {
        if (alias != null) jdbc.update("UPDATE usuario SET alias = ? WHERE id = ?", alias, usuarioId)
        if (passwordHash != null) jdbc.update("UPDATE usuario SET password_hash = ? WHERE id = ?", passwordHash, usuarioId)
        if (palabraHash != null) jdbc.update(
            "INSERT INTO palabra_clave (usuario_id, hash) VALUES (?, ?) " +
                    "ON CONFLICT (usuario_id) DO UPDATE SET hash = EXCLUDED.hash",
            usuarioId, palabraHash
        )
    }
}

@RestController
@RequestMapping("/api/cuenta")
class CuentaController(
    private val usuarios: UsuarioRepository,
    private val cuentas: CuentaRepository,
    private val encoder: PasswordEncoder
) {
    private val regexAlias = Regex("^[A-Za-z0-9_.-]{4,30}$")   // misma regla del registro
    private val fallos = ConcurrentHashMap<String, Int>()      // intentos fallidos de recuperación

    @PutMapping("/perfil")
    fun editar(@RequestBody e: EditarPerfil): Map<String, String> {
        val usuario = usuarios.buscarPorAlias(e.alias.trim())
        // pide la contraseña actual para que nadie cambie la cuenta solo sabiendo el alias
        if (usuario == null || !encoder.matches(e.passwordActual, usuario.passwordHash))
            fallar(HttpStatus.UNAUTHORIZED, "La contraseña actual no es correcta")

        val alias = e.nuevoAlias?.trim()?.takeIf { it.isNotEmpty() && it != usuario.alias }
        val clave = e.nuevaPassword?.takeIf { it.isNotEmpty() }
        val palabra = e.palabraClave?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }

        if (alias != null && !regexAlias.matches(alias)) fallar(HttpStatus.BAD_REQUEST, "Alias no válido (4 a 30 caracteres)")
        if (alias != null && usuarios.buscarPorAlias(alias) != null) fallar(HttpStatus.CONFLICT, "Ese alias ya está en uso")
        if (clave != null) validarPassword(clave)
        if (palabra != null && palabra.length !in 4..50) fallar(HttpStatus.BAD_REQUEST, "La palabra clave debe tener de 4 a 50 caracteres")

        try {
            cuentas.guardar(usuario.id, alias, clave?.let { encoder.encode(it) }, palabra?.let { encoder.encode(it) })
        } catch (ex: DuplicateKeyException) {
            fallar(HttpStatus.CONFLICT, "Ese alias ya está en uso")
        }
        return mapOf("alias" to (alias ?: usuario.alias))
    }

    @PostMapping("/recuperar")
    fun recuperar(@RequestBody r: Recuperar): Map<String, Boolean> {
        val alias = r.alias.trim()
        // máximo 5 intentos (el contador se reinicia al reiniciar el servidor)
        if ((fallos[alias] ?: 0) >= 5) fallar(HttpStatus.TOO_MANY_REQUESTS, "Demasiados intentos, prueba más tarde")
        validarPassword(r.nuevaPassword)

        val usuario = usuarios.buscarPorAlias(alias)
        val hash = usuario?.let { cuentas.hashPalabra(it.id) }
        if (usuario == null || hash == null || !encoder.matches(r.palabraClave.trim().lowercase(), hash)) {
            fallos.merge(alias, 1, Int::plus)
            fallar(HttpStatus.UNAUTHORIZED, "Alias o palabra clave incorrectos")   // no revela cuál falló
        }

        cuentas.guardar(usuario.id, null, encoder.encode(r.nuevaPassword), null)
        fallos.remove(alias)
        return mapOf("ok" to true)
    }

    private fun validarPassword(p: String) {
        if (p.length !in 8..64) fallar(HttpStatus.BAD_REQUEST, "La contraseña debe tener entre 8 y 64 caracteres")
    }

    private fun fallar(estado: HttpStatus, mensaje: String): Nothing = throw ErrorApi(estado, mensaje)
}