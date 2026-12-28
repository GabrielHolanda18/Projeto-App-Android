package br.com.comercio.domain.repository

import br.com.comercio.data.model.CategoryBudgetEntity
import kotlinx.coroutines.flow.Flow

interface CategoryBudgetRepository {

    fun observeAll(): Flow<List<CategoryBudgetEntity>>

    suspend fun getByCategory(category: String): CategoryBudgetEntity?

    suspend fun upsert(
        category: String,
        monthlyLimitCents: Long,
        updatedAt: Long = System.currentTimeMillis()
    )

    suspend fun delete(category: String)
}
