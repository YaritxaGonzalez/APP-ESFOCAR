package com.example.caso_semestral.data.remote

import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object ClienteWikipedia {

    private const val BASE_URL = "https://es.wikipedia.org/api/rest_v1/"

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        // Wikipedia pide que cada app se identifique con un User-Agent propio
        .addInterceptor(Interceptor { cadena ->
            cadena.proceed(
                cadena.request().newBuilder()
                    .header("User-Agent", "ESFOCAR-App/1.0 (proyecto universitario; Android)")
                    .header("Accept", "application/json")
                    .build()
            )
        })
        .build()

    val api: WikipediaApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(http)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(WikipediaApi::class.java)
    }
}