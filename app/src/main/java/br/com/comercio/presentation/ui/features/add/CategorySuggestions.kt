package br.com.comercio.presentation.ui.features.add

import br.com.comercio.domain.repository.TransactionRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

class CategorySuggestions(
    private val repository: TransactionRepository
) {
    private val _categories = MutableStateFlow<List<String>>(emptyList())
    val categories: StateFlow<List<String>> = _categories.asStateFlow()
    private val dbCategories = MutableStateFlow<List<String>>(emptyList())
    private val localCategories = mutableListOf<String>()

    fun observe(scope: CoroutineScope) {
        scope.launch {
            repository.observeCategories()
                .catch { emit(emptyList()) }
                .collect { fromDb ->
                    dbCategories.value = fromDb
                    publish()
                }
        }
    }

    fun add(category: String): String? {
        val trimmed = category.trim()
        if (trimmed.isEmpty()) return null
        if (localCategories.none { it.equals(trimmed, ignoreCase = true) }) {
            localCategories.add(trimmed)
        }
        publish()
        return trimmed
    }

    private fun publish() {
        _categories.value = (dbCategories.value + localCategories)
            .distinctBy { it.trim().lowercase() }
    }
}
