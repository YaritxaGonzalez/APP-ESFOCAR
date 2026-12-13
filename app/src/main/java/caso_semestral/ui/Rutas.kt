package com.example.caso_semestral.ui

import com.example.caso_semestral.model.Rol

object Rutas {
    const val BIENVENIDA = "bienvenida"       // elegir: estudiante o docente
    const val LOGIN = "login/{rol}"           // el rol elegido viaja en la ruta
    const val REGISTRO = "registro/{rol}"
    const val INICIO = "inicio"
    const val DOCUMENTOS = "documentos"
    const val PERFIL = "perfil"
    const val VISOR = "visor/{id}"

    // docente
    const val QUIZZES = "quizzes"             // lista de quizzes del docente
    const val QUIZ_FORM = "quiz_form/{id}"    // formulario; id = 0 es un quiz nuevo

    // alumno
    const val QUIZZES_ALUMNO = "quizzes_alumno"
    const val QUIZ_RESOLVER = "quiz_resolver/{id}"
    const val QUIZ_RESULTADO = "quiz_resultado"
    const val MATERIAL_ALUMNO = "material_alumno"
    const val CASOS_ALUMNO = "casos_alumno"

    fun visor(id: Int) = "visor/$id"
    fun quizForm(id: Long) = "quiz_form/$id"
    fun quizResolver(id: Long) = "quiz_resolver/$id"
    fun login(rol: Rol) = "login/${rol.name.lowercase()}"
    fun registro(rol: Rol) = "registro/${rol.name.lowercase()}"

    // convierte el texto de la ruta ("docente" / "estudiante") otra vez en Rol
    fun rolDe(texto: String?): Rol = if (texto == "docente") Rol.DOCENTE else Rol.ESTUDIANTE

    val publicas = listOf(BIENVENIDA, LOGIN, REGISTRO)
    val pestanas = listOf(INICIO, DOCUMENTOS, CASOS_ALUMNO, PERFIL)

    // pantallas que muestran la flecha de volver en vez del menú
    val conFlecha = listOf(VISOR, QUIZZES, QUIZ_FORM, QUIZZES_ALUMNO, QUIZ_RESOLVER, QUIZ_RESULTADO, MATERIAL_ALUMNO)
}