package com.example.caso_semestral.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.Gson
import kotlinx.coroutines.flow.first

private val Context.borradores by preferencesDataStore(name = "borradores")

// Guarda en el teléfono el quiz nuevo que el docente está escribiendo, para no perder el progreso
class BorradorStore(context: Context) {

    private val store = context.applicationContext.borradores
    private val gson = Gson()

    private fun clave(alias: String) = stringPreferencesKey("nuevo_$alias")

    suspend fun leer(alias: String): QuizForm? {
        val json = store.data.first()[clave(alias)] ?: return null
        return runCatching { gson.fromJson(json, QuizForm::class.java) }.getOrNull()
    }

    suspend fun guardar(alias: String, form: QuizForm) {
        store.edit { it[clave(alias)] = gson.toJson(form) }
    }

    suspend fun borrar(alias: String) {
        store.edit { it.remove(clave(alias)) }
    }
}