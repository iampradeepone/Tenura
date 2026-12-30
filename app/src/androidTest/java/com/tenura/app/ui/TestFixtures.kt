package com.tenura.app.ui

import com.tenura.app.domain.ChargeLine
import com.tenura.app.domain.LeaseInfo
import com.tenura.app.domain.Money
import com.tenura.app.domain.PaymentLine
import com.tenura.app.domain.PaymentMode
import com.tenura.app.domain.Portfolio
import com.tenura.app.domain.PortfolioBuilder
import com.tenura.app.domain.PropertyInfo
import com.tenura.app.domain.PropertyKind
import com.tenura.app.domain.TenantInfo
import com.tenura.app.domain.UnitInfo
import com.tenura.app.domain.UnitType
import java.time.LocalDate
import java.time.YearMonth

/** A small, realistic portfolio for UI tests (no database needed). */
object TestFixtures {
    val today: LocalDate = LocalDate.of(2026, 11, 30)
    private val nov = YearMonth.of(2026, 11)

    fun portfolio(): Portfolio = PortfolioBuilder.build(
        today = today,
        properties = listOf(PropertyInfo(1, "Residency A", PropertyKind.BUILDING)),
        units = listOf(
            UnitInfo(10, 1, "A-203", UnitType.BHK2),
            UnitInfo(11, 1, "A-101", UnitType.BHK1),
            UnitInfo(12, 1, "A-202", UnitType.BHK1),
        ),
        tenants = listOf(TenantInfo(100, "Ramesh Kumar", "9876543210"), TenantInfo(101, "Priya Sharma", "9123456780")),
        leases = listOf(lease(1, 10, 100, 18_500, 18), lease(2, 11, 101, 12_000, 5)),
        charges = listOf(
            1L to ChargeLine(1, nov, Money.rupees(18_500), 0, LocalDate.of(2026, 11, 18)),
            2L to ChargeLine(2, nov, Money.rupees(12_000), 0, LocalDate.of(2026, 11, 5)),
        ),
        payments = listOf(2L to PaymentLine(1, Money.rupees(12_000), LocalDate.of(2026, 11, 4), PaymentMode.CASH, "", "RCPT/2026/0001", false)),
    )

    private fun lease(id: Long, unit: Long, tenant: Long, rent: Int, due: Int) = LeaseInfo(
        id = id, unitId = unit, tenantId = tenant, startDate = LocalDate.of(2026, 5, 1), endDate = LocalDate.of(2027, 3, 31),
        endedOn = null, billingStart = nov, rent = Money.rupees(rent.toLong()), maintenance = 0, deposit = 0, dueDay = due, openingBalance = 0,
    )
}
