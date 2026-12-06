package com.receiptsense.ui.screens.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.receiptsense.data.db.entity.PurchaseEntity
import com.receiptsense.data.repository.PurchaseRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val purchaseRepository: PurchaseRepository,
) : ViewModel() {

    data class UiState(
        val query: String = "",
        val results: List<PurchaseEntity> = emptyList(),
        val recent: List<PurchaseEntity> = emptyList(),
        val quickMerchants: List<String> = emptyList(),
        val searching: Boolean = false,
    )

    private val query = MutableStateFlow("")
    private val recentPurchases = purchaseRepository.observeRecent(8)

    private val searchResults = query.flatMapLatest { text ->
        val match = toMatchQuery(text)
        if (match.isEmpty()) flowOf(emptyList()) else purchaseRepository.search(match)
    }

    val state: StateFlow<UiState> = combine(query, searchResults, recentPurchases) { text, results, recent ->
        val merchants = recent
            .map { it.merchantName.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(5)
        UiState(
            query = text,
            results = results,
            recent = recent.take(5),
            quickMerchants = merchants,
            searching = text.isNotBlank(),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UiState(),
    )

    fun setQuery(value: String) {
        query.value = value
    }

    /**
     * Turns what someone types into a safe FTS4 expression: every word becomes a quoted
     * prefix term, so punctuation and operators cannot produce a syntax error.
     */
    private fun toMatchQuery(input: String): String {
        val tokens = input.trim()
            .split(Regex("\\s+"))
            .map { it.replace("\"", "").trim() }
            .filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return ""
        return tokens.joinToString(" ") { "\"$it\"*" }
    }
}
