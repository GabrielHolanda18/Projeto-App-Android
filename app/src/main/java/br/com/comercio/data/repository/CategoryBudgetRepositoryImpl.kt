package br.com.comercio.data.repository

import br.com.comercio.data.local.database.dao.CategoryBudgetDao
import br.com.comercio.data.model.CategoryBudgetEntity
import br.com.comercio.domain.repository.CategoryBudgetRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged

class CategoryBudgetRepositoryImpl(
    private val dao: CategoryBudgetDao
) : CategoryBudgetRepository {

    override fun observeAll(): Flow<List<CategoryBudgetEntity>> =
        dao.observeAll().distinctUntilChanged()

    override suspend fun getByCategory(category: String): CategoryBudgetEntity? {
        val normalized = category.trim()
        if (normalized.isEmpty()) return null
        return dao.getByCategory(normalized)
    }

    override suspend fun upsert(
        category: String,
        monthlyLimitCents: Long,
        updatedAt: Long
    ) {
        val normalized = category.trim()
        require(normalized.isNotEmpty()) { "Categoria não pode estar em branco" }
        require(monthlyLimitCents > 0L) { "Limite mensal deve ser positivo" }
        dao.replaceIgnoringCase(
            CategoryBudgetEntity(
                category = normalized,
                monthlyLimitCents = monthlyLimitCents,
                updatedAt = updatedAt
            )
        )
    }

    override suspend fun delete(category: String) {
        val normalized = category.trim()
        if (normalized.isEmpty()) return
        dao.deleteByCategoryIgnoreCase(normalized)
    }
}
