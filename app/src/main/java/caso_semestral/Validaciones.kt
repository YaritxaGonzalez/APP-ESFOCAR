package com.example.caso_semestral

import com.example.caso_semestral.model.Rol

// Validaciones de los formularios.
// Todo es lógica pura (sin Compose): las pantallas solo muestran lo que estas funciones devuelven.
//
// Convención: las funciones error...() devuelven null si el campo está bien,
// o el mensaje que se muestra bajo el campo si hay un problema.

// Reglas que también aplica el backend (AuthController)
const val ALIAS_MIN = 4
const val ALIAS_MAX = 30
const val PASSWORD_MIN = 8
const val PASSWORD_MAX = 64
const val CODIGO_SECCION_MAX = 20

private val REGEX_ALIAS = Regex("^[A-Za-z0-9_.-]+$")

// Los docentes crean su cuenta con un alias del tipo Docente_[nombre], por ejemplo Docente_Maria.
const val PREFIJO_DOCENTE = "Docente_"

// ---------- Login ----------

fun errorAliasLogin(alias: String, rol: Rol): String? = when {
    alias.isBlank() -> "Ingresa tu usuario"
    rol == Rol.ESTUDIANTE && !validarAliasPorRol(alias, rol) ->
        "Ese alias es de docente: vuelve atrás e ingresa como docente"
    else -> null
}

fun errorPasswordLogin(password: String): String? =
    if (password.isBlank()) "Ingresa tu contraseña" else null

fun validarLogin(usuario: String, password: String): Boolean {
    return usuario.isNotBlank() && password.isNotBlank()
}

// ---------- Registro ----------

fun errorAlias(alias: String, rol: Rol): String? {
    val limpio = alias.trim()
    return when {
        limpio.isEmpty() -> "Ingresa un alias"
        limpio.length < ALIAS_MIN -> "Mínimo $ALIAS_MIN caracteres"
        limpio.length > ALIAS_MAX -> "Máximo $ALIAS_MAX caracteres"
        !REGEX_ALIAS.matches(limpio) -> "Solo letras, números, punto, guion y guion bajo"
        !validarAliasPorRol(limpio, rol) ->
            if (rol == Rol.DOCENTE) "Debe ser Docente_[nombre] (ej. Docente_Maria)"
            else "El prefijo Docente_ es solo para docentes"
        else -> null
    }
}

fun errorPassword(password: String): String? = when {
    password.isEmpty() -> "Ingresa una contraseña"
    password.length < PASSWORD_MIN -> "Mínimo $PASSWORD_MIN caracteres"
    password.length > PASSWORD_MAX -> "Máximo $PASSWORD_MAX caracteres"
    else -> null
}

fun errorRepetir(password: String, repetir: String): String? = when {
    repetir.isEmpty() -> "Repite la contraseña"
    repetir != password -> "Las contraseñas no coinciden"
    else -> null
}

fun errorCodigoSeccion(codigo: String): String? {
    val limpio = codigo.trim()
    return when {
        limpio.isEmpty() -> "Ingresa el código de sección"
        limpio.length > CODIGO_SECCION_MAX -> "Máximo $CODIGO_SECCION_MAX caracteres"
        limpio.any { it.isWhitespace() } -> "El código no lleva espacios"
        else -> null
    }
}

fun errorAsignaturas(ids: List<Int>): String? =
    if (ids.isEmpty()) "Elige al menos una asignatura" else null

// ¿se puede pasar del paso 1 al paso 2 del registro?
fun registroPaso1Valido(
    alias: String,
    password: String,
    repetir: String,
    codigoSeccion: String,
    rol: Rol
): Boolean =
    errorAlias(alias, rol) == null &&
            errorPassword(password) == null &&
            errorRepetir(password, repetir) == null &&
            (rol == Rol.DOCENTE || errorCodigoSeccion(codigoSeccion) == null)

// alias y contraseñas correctos según las reglas del servidor
fun validarRegistro(alias: String, password: String, repetir: String): Boolean {
    val limpio = alias.trim()
    return limpio.length in ALIAS_MIN..ALIAS_MAX &&
            REGEX_ALIAS.matches(limpio) &&
            password.length in PASSWORD_MIN..PASSWORD_MAX &&
            password == repetir
}

// Docente: el alias debe empezar con "Docente_" y tener un nombre después.
// Estudiante: no puede usar ese prefijo (es solo para docentes).
fun validarAliasPorRol(alias: String, rol: Rol): Boolean {
    val limpio = alias.trim()
    val empiezaConPrefijo = limpio.startsWith(PREFIJO_DOCENTE, ignoreCase = true)
    return if (rol == Rol.DOCENTE) {
        empiezaConPrefijo && limpio.length > PREFIJO_DOCENTE.length
    } else {
        !empiezaConPrefijo
    }
}

// ---------- Búsqueda de temas ----------

// al menos 3 caracteres (sin contar espacios sobrantes)
fun validarTema(tema: String): Boolean = tema.trim().length >= 3

fun errorTema(tema: String): String? =
    if (validarTema(tema)) null else "Escribe al menos 3 caracteres"