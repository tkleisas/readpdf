package com.tkleisas.readpdf

import androidx.lifecycle.SavedStateHandle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MainViewModelTest {

    @Test
    fun `starts with no document`() {
        val viewModel = MainViewModel(SavedStateHandle())

        assertNull(viewModel.documentUri.value)
    }

    @Test
    fun `opening and closing update the route state`() {
        val viewModel = MainViewModel(SavedStateHandle())

        viewModel.openDocument("content://document")

        assertEquals("content://document", viewModel.documentUri.value)

        viewModel.closeDocument()

        assertNull(viewModel.documentUri.value)
    }

    @Test
    fun `route survives recreation through the saved state handle`() {
        val handle = SavedStateHandle()
        MainViewModel(handle).openDocument("content://document")

        val recreated = MainViewModel(handle)

        assertEquals("content://document", recreated.documentUri.value)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `blank uri is rejected`() {
        MainViewModel(SavedStateHandle()).openDocument(" ")
    }
}
