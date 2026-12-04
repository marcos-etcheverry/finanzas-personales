package com.verry.finanzasapp.data.repository

import com.verry.finanzasapp.db.CategoryDao
import com.verry.finanzasapp.db.CategoryEntity
import com.verry.finanzasapp.network.ApiService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class CategoryRepository(
    private val categoryDao: CategoryDao,
    private val apiService: ApiService
) {

    // 1. La UI observa directamente Room (Offline-First reactivo)
    val allCategories: Flow<List<CategoryEntity>> = categoryDao.observeCategories()

    // 2. Sincroniza desde el Backend (Web) y actualiza Room localmente
    suspend fun refreshCategories() {
        withContext(Dispatchers.IO) {
            try {
                // Petición HTTP a tu backend (donde ya se actualizaron las imágenes desde la web)
                val remoteCategories = apiService.getCategories()

                if (remoteCategories.isNotEmpty()) {
                    // Mapeamos los DTOs de la red a Entidades de Room
                    val entities = remoteCategories.map { dto ->
                        CategoryEntity(
                            uid = dto.uid,
                            title = dto.title ?: "Sin título",
                            parentUid = dto.parent_uid,
                            type = dto.type,
                            icon = dto.icon ?: dto.iconUrl // Prioriza el icono local o la URL del servidor
                        )
                    }

                    // Limpiamos y guardamos usando REPLACE para que las nuevas imágenes pisen a las viejas
                    categoryDao.clearCategories()
                    categoryDao.saveCategories(entities)
                }
            } catch (e: Exception) {
                // Si estás sin conexión o el backend está apagado, la app no se rompe:
                // sigue operando perfectamente con lo que ya tiene guardado en Room.
                e.printStackTrace()
            }
        }
    }
}