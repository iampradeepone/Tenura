package com.tenura.app.ui.receipt

import com.tenura.app.ui.components.UndoCenter
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tenura.app.data.ReceiptData
import com.tenura.app.domain.BusinessProfile
import com.tenura.app.data.RentException
import com.tenura.app.data.RentRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ReceiptUiState(
    val loading: Boolean = true,
    val data: ReceiptData? = null,
    /** False until the owner has entered a business name; receipts would say "Your business name". */
    val named: Boolean = true,
)

class ReceiptViewModel(savedStateHandle: SavedStateHandle, private val repository: RentRepository) : ViewModel() {

    private val paymentId: Long = checkNotNull(savedStateHandle.get<Long>("paymentId"))
    /** True right after recording: share automatically once. */
    val shareOnOpen: Boolean = savedStateHandle.get<Boolean>("fresh") ?: false
    /** True right after recording: show the "Payment saved" check once. */
    val justSaved: Boolean = savedStateHandle.get<Boolean>("saved") ?: false

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    val state: StateFlow<ReceiptUiState> = combine(repository.observePayment(paymentId), repository.settings) { _, settings -> settings }
        .map { settings -> ReceiptUiState(loading = false, data = repository.receiptData(paymentId), named = settings.businessName.isNotBlank()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReceiptUiState())

    fun reverse(reason: String) {
        viewModelScope.launch {
            try {
                repository.reversePayment(paymentId, reason)
                UndoCenter.offer("Payment reversed · balance updated", "Reversal undone · payment counts again") {
                    repository.undoReversal(paymentId)
                }
            } catch (e: RentException) {
                _message.value = e.message
            }
        }
    }

    /** Saves the name printed on receipts, then hands back this receipt with it. */
    fun saveBusinessName(name: String, onSaved: (ReceiptData) -> Unit) {
        viewModelScope.launch {
            repository.saveSettings { it.copy(businessName = name.trim().take(BusinessProfile.NAME_MAX)) }
            repository.receiptData(paymentId)?.let(onSaved)
        }
    }

    fun clearMessage() { _message.value = null }
}
