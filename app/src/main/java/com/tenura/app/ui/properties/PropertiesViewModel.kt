package com.tenura.app.ui.properties

import com.tenura.app.ui.components.UndoCenter
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tenura.app.data.RentException
import com.tenura.app.data.RentRepository
import com.tenura.app.domain.PropertyInfo
import com.tenura.app.domain.PropertyKind
import com.tenura.app.domain.PropertyLocation
import com.tenura.app.domain.UnitPlanner
import com.tenura.app.domain.UnitType
import com.tenura.app.domain.UnitView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PropertyGroup(val property: PropertyInfo, val units: List<UnitView>)

data class PropertiesUiState(val loading: Boolean = true, val groups: List<PropertyGroup> = emptyList())

class PropertiesViewModel(private val repository: RentRepository) : ViewModel() {

    val state: StateFlow<PropertiesUiState> = repository.portfolio.map { portfolio ->
        PropertiesUiState(
            loading = false,
            groups = portfolio.properties.map { p -> PropertyGroup(p, portfolio.units.filter { it.property.id == p.id }) },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PropertiesUiState())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun clearMessage() { _message.value = null }

    /** [onResult] gets null once saved, or the reason it wasn't, so the sheet can stay open and show it. */
    private fun save(success: String, onResult: (String?) -> Unit, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                _message.value = success
                onResult(null)
            } catch (e: RentException) {
                onResult(e.message)
            }
        }
    }

    private fun perform(success: String?, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                if (success != null) _message.value = success
            } catch (e: RentException) {
                _message.value = e.message
            }
        }
    }

    fun saveProperty(id: Long?, name: String, kind: PropertyKind, address: String, location: PropertyLocation?, onResult: (String?) -> Unit) = save(if (id == null) "Property added" else "Saved", onResult) {
        if (id == null) repository.addProperty(name, kind, address, location) else repository.updateProperty(id, name, kind, address, location)
    }

    fun deleteProperty(id: Long) = perform(null) {
        val removed = repository.deleteProperty(id)
        UndoCenter.offer("${removed.property.name} deleted", "${removed.property.name} restored") { repository.restoreProperty(removed) }
    }

    /** Adds the units built in the "Add units" sheet. Units that already exist are skipped and reported. */
    fun addUnits(propertyId: Long, drafts: List<UnitPlanner.Draft>) = perform(null) {
        if (drafts.isEmpty()) throw RentException("Add at least one unit")
        val skipped = mutableListOf<String>()
        drafts.forEach { d ->
            try {
                repository.addUnit(propertyId, d.label, d.type, d.floor)
            } catch (e: RentException) {
                skipped += d.label
            }
        }
        val added = drafts.size - skipped.size
        _message.value = buildString {
            append(if (added == 1) "1 unit added" else "$added units added")
            if (skipped.isNotEmpty()) append(" · skipped ${skipped.joinToString()} (already exists)")
        }
    }

    fun updateUnit(id: Long, label: String, type: UnitType, floor: String, onResult: (String?) -> Unit) = save("Unit saved", onResult) { repository.updateUnit(id, label, type, floor) }

    fun deleteUnit(id: Long) = perform(null) {
        val removed = repository.deleteUnit(id)
        UndoCenter.offer("Unit ${removed.label} deleted", "Unit ${removed.label} restored") { repository.restoreUnit(removed) }
    }

    companion object {
        fun parseLabels(text: String): List<String> =
            text.split(',', '\n').map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
    }
}
