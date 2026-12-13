package com.example.caso_semestral

// Mismas reglas que valida el backend. null = el valor es válido.
fun errorTituloCaso(texto: String): String? =
    if (texto.trim().length in 3..150) null else "Entre 3 y 150 caracteres"

fun errorSituacionCaso(texto: String): String? =
    if (texto.trim().length in 10..1000) null else "Entre 10 y 1000 caracteres"

fun errorAlternativaCaso(texto: String): String? = when {
    texto.isBlank() -> "Escribe la alternativa"
    texto.length > 500 -> "Máximo 500 caracteres"
    else -> null
}

fun errorRetroalimentacion(texto: String): String? = when {
    texto.isBlank() -> "Escribe la retroalimentación"
    texto.length > 1000 -> "Máximo 1000 caracteres"
    else -> null
}