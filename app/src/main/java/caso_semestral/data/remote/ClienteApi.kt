package com.example.caso_semestral.data.remote

import com.example.caso_semestral.data.CuentaApi
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object ClienteApi {

    // Servidor desplegado en Render (debe terminar en "/api/")
    const val BASE_URL = "https://app-esfocar.onrender.com/api/"

    // 60 s: el plan gratuito de Render duerme el servidor y la primera llamada tarda en despertarlo
    private val http = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(http)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    val api: EsfocarApi by lazy { retrofit.create(EsfocarApi::class.java) }

    val descarga: QuizDescargaApi by lazy { retrofit.create(QuizDescargaApi::class.java) }

    val personales: DocumentoPersonalApi by lazy { retrofit.create(DocumentoPersonalApi::class.java) }

    val fotos: FotoPerfilApi by lazy { retrofit.create(FotoPerfilApi::class.java) }

    val cuenta: CuentaApi by lazy { retrofit.create(CuentaApi::class.java) }

    val casos: CasoApi by lazy { retrofit.create(CasoApi::class.java) }

    val unidades: UnidadApi by lazy { retrofit.create(UnidadApi::class.java) }
}