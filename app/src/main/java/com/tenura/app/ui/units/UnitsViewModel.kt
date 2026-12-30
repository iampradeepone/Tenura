package com.tenura.app.ui.units

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tenura.app.data.RentRepository
import com.tenura.app.domain.Money
import com.tenura.app.domain.FloorPlan
import com.tenura.app.domain.PeriodSummaries
import com.tenura.app.domain.PeriodSummary
import com.tenura.app.domain.Portfolio
import com.tenura.app.domain.PropertyInfo
import com.tenura.app.domain.RentStatus
import com.tenura.app.domain.StatusCounts
import com.tenura.app.domain.StatusResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.YearMonth

data class UnitTile(
    val unitId: Long,
    val label: String,
    val type: String,
    val status: StatusResult,
    val leaseId: Long?,
    val tenantName: String?,
    val amountText: String,
    val propertyId: Long = 0,
    val propertyName: String = "",
    /** Floor number (0 = ground), or null when it can't be told from the unit. */
    val floor: Int? = null,
) {
    /** "Ramesh" on the tile; "Vacant" when nobody lives there. */
    val occupant: String get() = FloorPlan.firstName(tenantName) ?: "Vacant"
}

/** One floor of a building on the Units tab: its units left to right. */
data class PlanFloor(val floor: Int?, val tiles: List<UnitTile>) {
    val label: String get() = FloorPlan.label(floor)
    val short: String get() = FloorPlan.short(floor)
}

/** One property on the Units tab, floors top to bottom. A house or a property without floors has one unnamed row. */
data class PlanSection(val propertyId: Long, val propertyName: String, val floors: List<PlanFloor>) {
    val hasFloors: Boolean get() = floors.any { it.floor != null }
}

data class UnitsUiState(
    val loading: Boolean = true,
    val properties: List<PropertyInfo> = emptyList(),
    val selectedPropertyId: Long? = null,
    val filter: RentStatus? = null,
    val tiles: List<UnitTile> = emptyList(),
    val counts: StatusCounts = StatusCounts(0, 0, 0, 0, 0),
    val summary: PeriodSummary = PeriodSummary(YearMonth.now(), 0, 0),
    val totalUnits: Int = 0,
    val occupied: Int = 0,
    /** The same tiles laid out like the buildings: property → floor (top first) → units. */
    val sections: List<PlanSection> = emptyList(),
) {
    val selectedName: String get() = properties.firstOrNull { it.id == selectedPropertyId }?.name ?: "All properties"
}

class UnitsViewModel(repository: RentRepository) : ViewModel() {

    private val selectedProperty = MutableStateFlow<Long?>(null)
    private val filter = MutableStateFlow<RentStatus?>(null)

    val state: StateFlow<UnitsUiState> = combine(repository.portfolio, selectedProperty, filter) { portfolio, propertyId, status ->
        build(portfolio, propertyId, status)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UnitsUiState())

    fun selectProperty(id: Long?) {
        selectedProperty.value = id
        filter.value = null
    }

    fun setFilter(status: RentStatus?) {
        filter.value = status
    }

    companion object {
        /** Groups tiles by property (in the order they come) and then by floor, top floor first. */
        fun sections(tiles: List<UnitTile>): List<PlanSection> =
            tiles.groupBy { it.propertyId }.map { (id, inProp) ->
                PlanSection(id, inProp.first().propertyName, FloorPlan.group(inProp) { it.floor }.map { (floor, t) -> PlanFloor(floor, t) })
            }

        fun build(portfolio: Portfolio, propertyId: Long?, status: RentStatus?): UnitsUiState {
            val validProperty = propertyId?.takeIf { id -> portfolio.properties.any { it.id == id } }
            val inProperty = portfolio.units.filter { validProperty == null || it.property.id == validProperty }
            val tiles = inProperty
                .filter { status == null || it.status.status == status }
                .map { unit ->
                    val lease = unit.lease
                    UnitTile(
                        unitId = unit.unit.id,
                        label = unit.unit.label,
                        type = unit.unit.type.label,
                        status = unit.status,
                        leaseId = lease?.lease?.id,
                        tenantName = lease?.tenant?.name,
                        amountText = when {
                            lease == null -> "Ready to let"
                            unit.status.outstanding > 0 -> Money.format(unit.status.outstanding) + " due"
                            lease.lease.isLease && lease.lease.monthlyTotal == 0L -> "Lease"
                            else -> Money.format(lease.lease.monthlyTotal)
                        },
                        propertyId = unit.property.id,
                        propertyName = unit.property.name,
                        floor = FloorPlan.floorOf(unit.unit.label, unit.unit.floor),
                    )
                }
            val month = YearMonth.from(portfolio.today)
            val allocations = inProperty.mapNotNull { it.lease?.allocation }
            return UnitsUiState(
                loading = false,
                properties = portfolio.properties,
                selectedPropertyId = validProperty,
                filter = status,
                tiles = tiles,
                counts = StatusCounts.of(inProperty.map { it.status.status }),
                summary = PeriodSummaries.forPeriod(month, allocations),
                totalUnits = inProperty.size,
                occupied = inProperty.count { it.lease != null },
                sections = sections(tiles),
            )
        }
    }
}
