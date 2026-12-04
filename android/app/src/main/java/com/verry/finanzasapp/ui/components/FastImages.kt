package com.verry.finanzasapp.ui.components

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import com.verry.finanzasapp.network.ServerConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import com.verry.finanzasapp.R

object FastImages {
    @Volatile
    private var loader: ImageLoader? = null

    fun loader(context: Context): ImageLoader {
        val appContext = context.applicationContext
        return loader ?: synchronized(this) {
            loader ?: ImageLoader.Builder(appContext)
                .okHttpClient {
                    OkHttpClient.Builder()
                        .connectTimeout(1500, TimeUnit.MILLISECONDS)
                        .readTimeout(2500, TimeUnit.MILLISECONDS)
                        .writeTimeout(2500, TimeUnit.MILLISECONDS)
                        .retryOnConnectionFailure(true)
                        .build()
                }
                .memoryCache {
                    MemoryCache.Builder(appContext)
                        .maxSizePercent(0.20)
                        .build()
                }
                .diskCache {
                    DiskCache.Builder()
                        .directory(appContext.cacheDir.resolve("fast_images_cache"))
                        .maxSizeBytes(32L * 1024L * 1024L) // 32 MB
                        .build()
                }
                .respectCacheHeaders(false)
                .build()
                .also { loader = it }
        }
    }

    /**
     * Opcional: mapeá acá nombres clave o rutas estándar a drawables locales
     * (por ejemplo: "galicia" -> R.drawable.ic_galicia) para carga instantánea.
     */
    @DrawableRes
    fun presetDrawableRes(iconValue: String?): Int? {
        if (iconValue.isNullOrBlank()) return null
        val key = iconValue.lowercase()
        return when {
            //CUENTAS
            key == "tc_pesos" || key.contains("tc_pesos.")  -> R.drawable.tc_pesos
            key == "tc_dolares" || key.startsWith("tc_dolares.") || key.contains("tc_dolares") -> R.drawable.tc_dolares
            key == "tc_mp_pesos" || key.contains("tc_mp_pesos.")  -> R.drawable.tc_mp_pesos
            key == "cuenta_pesos" || key.contains("cuenta_pesos.") || key.contains("cuenta_pesos") -> R.drawable.cuenta_pesos
            key == "cuenta_dolares" || key.contains("cuenta_dolares.") || key.contains("cuenta_dolares") -> R.drawable.cuenta_dolares

            // CATEGORIAS
            key == "transporte" || key.contains("transporte.")  -> R.drawable.transporte
            key == "sueldo" || key.startsWith("sueldo.") || key.contains("sueldo") -> R.drawable.sueldo
            key == "san_sebastian" || key.contains("san_sebastian.")  -> R.drawable.san_sebastian
            key == "salud" || key.contains("salud.") || key.contains("salud") -> R.drawable.salud
            key == "salida" || key.contains("salida.") || key.contains("salida") -> R.drawable.salida
            key == "pizza_hamburguesa_reparto" || key.contains("pizza_hamburguesa_reparto.")  -> R.drawable.pizza_hamburguesa_reparto
            key == "personal" || key.contains("personal.")  -> R.drawable.personal
            key == "perdidas" || key.contains("perdidas.")  -> R.drawable.perdidas
            key == "otros" || key.contains("otros.")  -> R.drawable.otros
            key == "ocio" || key.contains("ocio.")  -> R.drawable.ocio
            key == "mobi" || key.contains("mobi.")  -> R.drawable.mobi
            key == "jeep" || key.contains("Jeep.")  -> R.drawable.jeep
            key == "hogar" || key.contains("hogar") -> R.drawable.hogar
            key == "gv" || key.contains("gv.")  -> R.drawable.gv
            key == "familia" || key.contains("familia.")  -> R.drawable.familia
            key == "educacion" || key.startsWith("educacion.") || key.contains("sueldo") -> R.drawable.educacion
            key == "compras" || key.contains("compras.")  -> R.drawable.compras
            key == "club" || key.contains("club.") || key.contains("club") -> R.drawable.club
            //SUBCATEGORIAS
            key == "aca" || key.contains("aca.")  -> R.drawable.aca
            key == "agip" || key.startsWith("agip.") || key.contains("agip") -> R.drawable.agip
            key == "aysa" || key.contains("aysa.")  -> R.drawable.aysa
            key == "expensas" || key.contains("expensas.") || key.contains("expensas") -> R.drawable.expensas
            key == "patente" || key.contains("patente.") || key.contains("patente") -> R.drawable.patente

            else -> null
        }
    }

    fun resolveUrl(context: Context, iconValue: String?): String? {
        if (iconValue.isNullOrBlank() || !looksLikeFile(iconValue)) return null
        val base = ServerConfig.getServerUrl(context).removeSuffix("/")
        return if (iconValue.startsWith("http")) {
            iconValue
        } else {
            val normalized = if (iconValue.startsWith("/")) iconValue else "/$iconValue"
            "$base$normalized"
        }
    }

    fun request(
        context: Context,
        iconValue: String?,
        targetPx: Int = 160
    ): ImageRequest? {
        val resolved = resolveUrl(context, iconValue) ?: return null
        return ImageRequest.Builder(context.applicationContext)
            .data(resolved)
            .size(targetPx)
            .precision(Precision.INEXACT)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .networkCachePolicy(CachePolicy.ENABLED)
            .crossfade(false)
            .build()
    }

    fun preloadIcons(
        context: Context,
        iconValues: Collection<String?>,
        scope: CoroutineScope
    ) {
        val appContext = context.applicationContext
        val imgLoader = loader(appContext)
        val uniqueValues = iconValues
            .mapNotNull { it?.trim() }
            .filter { it.isNotBlank() && presetDrawableRes(it) == null && looksLikeFile(it) }
            .distinct()

        if (uniqueValues.isEmpty()) return

        scope.launch(Dispatchers.IO) {
            uniqueValues.forEach { raw ->
                val req = request(appContext, raw, targetPx = 160) ?: return@forEach
                imgLoader.enqueue(req)
            }
        }
    }

    @Composable
    fun Image(
        iconValue: String?,
        contentDescription: String?,
        modifier: Modifier = Modifier,
        contentScale: ContentScale = ContentScale.Crop
    ) {
        val context = LocalContext.current
        val presetRes = presetDrawableRes(iconValue)
        if (presetRes != null) {
            androidx.compose.foundation.Image(
                painter = painterResource(id = presetRes),
                contentDescription = contentDescription,
                modifier = modifier,
                contentScale = contentScale
            )
            return
        }

        val req = request(context, iconValue) ?: return
        AsyncImage(
            model = req,
            imageLoader = loader(context),
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale
        )
    }

    fun looksLikeFile(iconValue: String): Boolean {
        val value = iconValue.lowercase()
        return value.contains("uploads/") ||
                value.startsWith("http") ||
                value.endsWith(".png") ||
                value.endsWith(".jpg") ||
                value.endsWith(".jpeg") ||
                value.endsWith(".webp") ||
                value.endsWith(".svg")
    }
}