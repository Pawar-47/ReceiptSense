package com.receiptsense.ui.screens.deadlines

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The filter the Home summary asked the deadlines screen to open with. Home sets it just
 * before navigating and the deadlines screen reads it once, so a tile opens its own list
 * and the next visit starts unfiltered unless Home asks again.
 */
@Singleton
class DeadlineFilterRequest @Inject constructor() {

    private val _filter = MutableStateFlow<String?>(null)

    fun set(filter: String?) {
        _filter.value = filter
    }

    /** Reads the request once; the Home summary asks again the next time it navigates. */
    fun take(): String? = _filter.value.also { _filter.value = null }

    val current: StateFlow<String?> = _filter.asStateFlow()
}
