package br.com.comercio.data.repository

import android.content.Context
import br.com.comercio.data.local.preferences.EstablishmentNameStore
import br.com.comercio.domain.repository.EstablishmentRepository

class EstablishmentRepositoryImpl(
    context: Context
) : EstablishmentRepository {

    private val appContext = context.applicationContext

    override fun read(): String? = EstablishmentNameStore.read(appContext)

    override fun save(name: String): Result<Unit> = try {
        EstablishmentNameStore.write(appContext, name)
        Result.success(Unit)
    } catch (cause: Exception) {
        Result.failure(cause)
    }
}