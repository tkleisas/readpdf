package com.tkleisas.readpdf.core.data.testing

import com.tkleisas.readpdf.core.data.storage.RawStringStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class FakeRawStringStorage(initial: String? = null) : RawStringStorage {
    private val state = MutableStateFlow(initial)

    override val value = state.asStateFlow()

    override suspend fun write(value: String?) {
        state.value = value
    }
}
