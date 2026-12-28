package br.com.comercio.data.local.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import br.com.comercio.data.model.CategoryBudgetEntity
import kotlinx.coroutines.flow.Flow

@Dao
abstract class CategoryBudgetDao {

    @Query("SELECT * FROM category_budgets ORDER BY category COLLATE NOCASE ASC")
    abstract fun observeAll(): Flow<List<CategoryBudgetEntity>>

    @Query("SELECT * FROM category_budgets WHERE LOWER(category) = LOWER(:category) LIMIT 1")
    abstract suspend fun getByCategory(category: String): CategoryBudgetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsert(budget: CategoryBudgetEntity)

    @Query("DELETE FROM category_budgets WHERE category = :category")
    abstract suspend fun deleteByCategory(category: String): Int

    @Query("DELETE FROM category_budgets WHERE LOWER(category) = LOWER(:category)")
    abstract suspend fun deleteByCategoryIgnoreCase(category: String): Int

    @Transaction
    open suspend fun replaceIgnoringCase(budget: CategoryBudgetEntity) {
        deleteByCategoryIgnoreCase(budget.category)
        upsert(budget)
    }
}
