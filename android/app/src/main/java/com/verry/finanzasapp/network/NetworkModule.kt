package com.verry.finanzasapp.network

import android.content.Context
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Interceptor inteligente con Fallback automático:
 * 1. Intenta conectarse a la IP de red local configurada (ej. Wi-Fi).
 * 2. Si falla por falta de conexión/timeout, reintenta automáticamente
 *    contra localhost (aprovechando el túnel USB con 'adb reverse').
 */
class SmartFallbackInterceptor(private val context: Context) : Interceptor {
    private val usbFallbackUrl = "http://localhost:3000".toHttpUrlOrNull()!!

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val configuredUrlStr = ServerConfig.getServerUrl(context)
        val primaryBaseUrl = configuredUrlStr.toHttpUrlOrNull() ?: usbFallbackUrl

        // Construir la petición usando la IP principal configurada (ej. Wi-Fi)
        val primaryRequest = originalRequest.newBuilder()
            .url(
                originalRequest.url.newBuilder()
                    .scheme(primaryBaseUrl.scheme)
                    .host(primaryBaseUrl.host)
                    .port(primaryBaseUrl.port)
                    .build()
            )
            .build()

        return try {
            chain.proceed(primaryRequest)
        } catch (e: IOException) {
            // Solo reintenta por USB si el host principal no es local.
            // Timeouts cortos evitan que el modo calle se quede esperando dos IPs.
            if (primaryBaseUrl.host != "localhost" && primaryBaseUrl.host != "127.0.0.1") {
                val fallbackRequest = originalRequest.newBuilder()
                    .url(
                        originalRequest.url.newBuilder()
                            .scheme(usbFallbackUrl.scheme)
                            .host(usbFallbackUrl.host)
                            .port(usbFallbackUrl.port)
                            .build()
                    )
                    .build()
                chain.proceed(fallbackRequest)
            } else {
                throw e
            }
        }
    }
}

object NetworkModule {
    private var retrofitInstance: Retrofit? = null

    fun provideApiService(context: Context): ApiService {
        if (retrofitInstance == null) {
            val client = OkHttpClient.Builder()
                .addInterceptor(SmartFallbackInterceptor(context.applicationContext))
                .connectTimeout(1200, TimeUnit.MILLISECONDS)
                .readTimeout(3, TimeUnit.SECONDS)
                .writeTimeout(3, TimeUnit.SECONDS)
                .callTimeout(6, TimeUnit.SECONDS)
                .retryOnConnectionFailure(false)
                .build()

            retrofitInstance = Retrofit.Builder()
                .baseUrl("http://localhost:3000/")
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
        }
        return retrofitInstance!!.create(ApiService::class.java)
    }
}