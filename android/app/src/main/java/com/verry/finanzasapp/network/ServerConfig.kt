package com.verry.finanzasapp.network

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object ServerConfig {
    private const val PREF_NAME = "verry_finanzas_prefs"
    private const val KEY_SERVER_URL = "server_url"
    private const val KEY_USD_RATE = "usd_exchange_rate"
    private const val KEY_DOLAR_SOURCE = "dolar_source"

    // IP por defecto actual de tu notebook
    private const val DEFAULT_URL = "http://192.168.68.51:3000"
    private const val DEFAULT_USD_RATE = 1650.0
    private const val DEFAULT_DOLAR_SOURCE = "oficial"

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    }

    fun getServerUrl(context: Context): String {
        return getPrefs(context).getString(KEY_SERVER_URL, DEFAULT_URL) ?: DEFAULT_URL
    }

    fun setServerUrl(context: Context, url: String) {
        val cleanUrl = url.trim().removeSuffix("/")
        getPrefs(context).edit().putString(KEY_SERVER_URL, cleanUrl).apply()
    }

    fun getDolarSource(context: Context): String {
        val raw = (getPrefs(context).getString(KEY_DOLAR_SOURCE, DEFAULT_DOLAR_SOURCE) ?: DEFAULT_DOLAR_SOURCE)
            .trim()
            .lowercase()
        return when (raw) {
            "blue", "mep", "oficial" -> raw
            else -> DEFAULT_DOLAR_SOURCE
        }
    }

    fun setDolarSource(context: Context, source: String) {
        val normalized = when (source.trim().lowercase()) {
            "blue", "mep", "oficial" -> source.trim().lowercase()
            else -> DEFAULT_DOLAR_SOURCE
        }
        getPrefs(context).edit().putString(KEY_DOLAR_SOURCE, normalized).apply()
    }

    fun getExchangeRate(context: Context): Double {
        val raw = getPrefs(context).getString(KEY_USD_RATE, null)?.toDoubleOrNull()
        return if (raw != null && raw > 0.0) raw else DEFAULT_USD_RATE
    }

    fun setExchangeRate(context: Context, rate: Double) {
        if (rate > 0.0) {
            getPrefs(context).edit().putString(KEY_USD_RATE, rate.toString()).apply()
        }
    }

    /**
     * Consulta la cotización de venta según la fuente ("oficial", "blue", "mep")
     * y actualiza la caché local. Si falla la red, devuelve la última guardada.
     */
    suspend fun fetchAndCacheDollarRate(
        context: Context,
        source: String = getDolarSource(context)
    ): Double = withContext(Dispatchers.IO) {
        val normalizedSource = when (source.trim().lowercase()) {
            "blue", "mep", "oficial" -> source.trim().lowercase()
            else -> DEFAULT_DOLAR_SOURCE
        }
        setDolarSource(context, normalizedSource)

        val fetchedRate = runCatching {
            val endpoint = "https://dolarapi.com/v1/dolares/$normalizedSource"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 2500
                readTimeout = 2500
            }
            conn.inputStream.bufferedReader().use { reader ->
                val jsonText = reader.readText()
                val jsonObj = JSONObject(jsonText)
                val venta = jsonObj.optDouble("venta", Double.NaN)
                if (!venta.isNaN() && venta > 0.0) venta else null
            }
        }.getOrNull()

        if (fetchedRate != null && fetchedRate > 0.0) {
            setExchangeRate(context, fetchedRate)
            fetchedRate
        } else {
            getExchangeRate(context)
        }
    }
}