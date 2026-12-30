package com.tenura.app.domain

import java.time.LocalDate
import java.time.YearMonth

/**
 * Realistic, made-up records from the start of the previous financial year so the owner can explore every screen before entering real data.
 * Built relative to [today], deterministic (same input → same data), and clearly labelled "(sample)".
 *
 * Tenants have different habits so every status shows up: always on time, usually late, part-payer,
 * stopped paying, newly moved in, and one who moved out with a deposit settlement. Several units stay vacant.
 */
object SampleData {

    const val RECEIPT_PREFIX = "DEMO"
    /** Every sample property and general sample expense ends with this, which is how "Erase sample data" finds them. */
    const val SUFFIX = "(sample)"

    fun isSampleName(name: String): Boolean = name.trim().endsWith(SUFFIX)

    enum class Habit { ON_TIME, LATE, PART_PAYER, STOPPED_PAYING, NEW, MOVED_OUT }

    data class Property(val key: String, val name: String, val kind: PropertyKind, val address: String, val location: PropertyLocation? = null)
    data class Unit(val key: String, val propertyKey: String, val label: String, val type: UnitType, val floor: String)
    data class Tenant(val key: String, val name: String, val phone: String, val idProof: String)
    data class Lease(
        val key: String, val unitKey: String, val tenantKey: String, val habit: Habit,
        val start: LocalDate, val end: LocalDate?, val billingStart: YearMonth,
        val rent: Long, val maintenance: Long, val deposit: Long, val dueDay: Int,
        val mode: PaymentMode, val escalationBp: Int = 0, val escalationFrom: YearMonth? = null,
        val movedOutOn: LocalDate? = null,
        val type: TenancyType = TenancyType.RENTAL,
        /** Parking charge per month, billed as its own line from [billingStart]. */
        val parking: Long = 0,
        val openingBalance: Long = 0,
    ) {
        val monthly: Long get() = rent + maintenance
    }
    data class Payment(val leaseKey: String, val amount: Long, val date: LocalDate, val mode: PaymentMode, val reference: String, val forPeriod: YearMonth, val receiptNo: String, val note: String = "Sample", val reversalReason: String = "")
    data class Extra(val leaseKey: String, val kind: ExtraKind, val period: YearMonth, val amount: Long, val chargedOn: LocalDate, val dueDate: LocalDate,
                     val title: String, val detail: String, val meterPrevious: Long? = null, val meterCurrent: Long? = null, val ratePaise: Long? = null,
                     val waived: Boolean = false)
    data class Expense(val propertyKey: String?, val category: ExpenseCategory, val amount: Long, val date: LocalDate, val mode: PaymentMode, val vendor: String, val note: String = "")
    data class Paper(val leaseKey: String, val kind: DocumentKind, val title: String, val lines: List<String> = emptyList())
    data class Reminder(val leaseKey: String, val date: LocalDate, val amount: Long)
    data class SampleVehicle(val leaseKey: String, val type: VehicleType, val number: String, val slot: String)
    data class Settlement(val leaseKey: String, val movedOutOn: LocalDate, val deductions: List<Deduction>, val result: SettlementResult, val refundMode: PaymentMode)

    data class Plan(
        val properties: List<Property>,
        val units: List<Unit>,
        val tenants: List<Tenant>,
        val leases: List<Lease>,
        val payments: List<Payment>,
        val extras: List<Extra>,
        val expenses: List<Expense>,
        val reminders: List<Reminder>,
        val settlements: List<Settlement>,
        val vehicles: List<SampleVehicle> = emptyList(),
        /** Contact, work and emergency details by tenant key. */
        val details: Map<String, TenantDetails> = emptyMap(),
        val papers: List<Paper> = emptyList(),
    )

    /** Small deterministic generator so the sample looks varied but is identical every time. */
    private class Dice(seed: Long) {
        private var s = seed
        fun next(n: Int): Int { s = s * 6364136223846793005L + 1442695040888963407L; return ((s ushr 33) % n).toInt() }
        fun digits(count: Int) = (1..count).joinToString("") { next(10).toString() }
    }

    fun build(today: LocalDate): Plan {
        val dice = Dice(2026)
        val current = YearMonth.from(today)
        val first = YearMonth.from(FinancialYear.of(today).previous().start)
        val gardenBillingStart = current.minusMonths(8)

        val properties = listOf(
            Property("RES", "Lakeview Residences (sample)", PropertyKind.BUILDING, "12th Cross, Sample Layout, Bengaluru"),
            Property("VIL", "Maple Court Villa (sample)", PropertyKind.HOUSE, "4th Main, Sample Nagar, Bengaluru"),
            Property("GRN", "Skyline Heights (sample)", PropertyKind.BUILDING,
                "18, Garden Walk, Sample Layout, Bengaluru, Karnataka 560001", PropertyLocation(12.9779, 77.5951)),
        )
        val units = listOf(
            Unit("101", "RES", "101", UnitType.BHK1, "1"), Unit("102", "RES", "102", UnitType.BHK2, "1"), Unit("103", "RES", "103", UnitType.BHK2, "1"),
            Unit("201", "RES", "201", UnitType.RK1, "2"), Unit("202", "RES", "202", UnitType.BHK2, "2"), Unit("203", "RES", "203", UnitType.BHK3, "2"),
            Unit("301", "RES", "301", UnitType.BHK2, "3"), Unit("302", "RES", "302", UnitType.BHK2, "3"), Unit("303", "RES", "303", UnitType.BHK3, "3"),
            Unit("401", "RES", "401", UnitType.BHK4, "4"),
            Unit("VG", "VIL", "Ground", UnitType.BHK3, "Ground"), Unit("VF", "VIL", "First", UnitType.INDEPENDENT_FLOOR, "First"),
            Unit("SG1", "GRN", "Studio G1", UnitType.STUDIO, "Ground"),
            Unit("D2", "GRN", "Duplex 2", UnitType.DUPLEX, "2–3"),
            Unit("PH", "GRN", "Penthouse", UnitType.PENTHOUSE, "4"),
            Unit("RH", "GRN", "Row House A", UnitType.ROW_HOUSE, "Ground"),
            Unit("R1", "GRN", "Room 1", UnitType.ROOM, "First"),
        )
        val tenants = listOf(
            Tenant("RAMESH", "Ramesh Kumar", "9845012301", "Aadhaar ••••4821"),
            Tenant("PRIYA", "Priya Sharma", "9845012302", "Aadhaar ••••1937"),
            Tenant("IMRAN", "Mohammed Imran", "9845012303", "PAN ••••512K"),
            Tenant("ANIL", "Anil Hegde", "9845012304", "Driving licence"),
            Tenant("SNEHA", "Sneha Rao", "9845012305", "Aadhaar ••••7710"),
            Tenant("VENKY", "Venkatesh Iyer", "9845012306", "Aadhaar ••••3092"),
            Tenant("FARHAN", "Farhan Ali", "9845012307", "Passport"),
            Tenant("LAKSHMI", "Lakshmi Narayan", "9845012308", "Aadhaar ••••6604"),
            Tenant("KAVYA", "Kavya Menon", "9845012309", "Aadhaar ••••2275"),
            Tenant("DEEPAK", "Deepak Joshi", "9845012310", "Aadhaar ••••9143"),
            Tenant("ARJUN", "Arjun Shetty", "9845012311", "Aadhaar ••••5508"),
            Tenant("NILA", "Nila Nair", "9845012312", "Sample ID on file"),
            Tenant("VIKRAM", "Vikram Rao", "9845012313", "Sample driving licence"),
            Tenant("MEERA", "Meera Das", "9845012314", "Sample ID on file"),
            Tenant("ASHA", "Asha Patel", "9845012315", ""),
        )
        val movedOut = current.minusMonths(2).atEndOfMonth()
        val studioMoveOut = current.minusMonths(4).atEndOfMonth()
        fun r(rupees: Long) = Money.rupees(rupees)
        val leases = listOf(
            // agreement ends in 25 days → "ending soon" alert on Home and "renew soon" on the tenant page
            Lease("L1", "101", "RAMESH", Habit.ON_TIME, first.minusMonths(8).atDay(1), today.plusDays(25), first, r(12_000), r(1_000), r(36_000), 5, PaymentMode.UPI),
            Lease("L2", "102", "PRIYA", Habit.LATE, first.minusMonths(4).atDay(1), today.plusMonths(7), first,
                r(18_500), r(1_500), r(55_000), 5, PaymentMode.UPI, escalationBp = 500, escalationFrom = current.minusMonths(4)),
            Lease("L3", "103", "IMRAN", Habit.PART_PAYER, first.minusMonths(6).atDay(10), null, first, r(17_500), r(1_500), r(50_000), 10, PaymentMode.CASH),
            Lease("L4", "201", "ANIL", Habit.ON_TIME, first.minusMonths(3).atDay(1), null, first, r(9_000), r(500), r(25_000), 1, PaymentMode.UPI),
            Lease("L5", "202", "SNEHA", Habit.STOPPED_PAYING, first.minusMonths(5).atDay(5), null, first, r(18_000), r(1_500), r(54_000), 5, PaymentMode.UPI),
            Lease("L6", "203", "VENKY", Habit.ON_TIME, first.minusMonths(12).atDay(7), first.minusMonths(12).atDay(7).plusYears(2), first,
                r(26_000), r(2_000), r(80_000), 7, PaymentMode.BANK),
            Lease("L7", "302", "FARHAN", Habit.NEW, current.minusMonths(1).atDay(3), current.minusMonths(1).atDay(3).plusMonths(11), current.minusMonths(1),
                r(19_000), r(1_500), r(60_000), 5, PaymentMode.UPI),
            Lease("L8", "303", "LAKSHMI", Habit.ON_TIME, first.minusMonths(2).atDay(1), null, first, r(25_000), r(2_000), r(75_000), 5, PaymentMode.CHEQUE),
            Lease("L9", "VG", "KAVYA", Habit.ON_TIME, first.minusMonths(9).atDay(3), null, first, r(32_000), 0, r(1_00_000), 3, PaymentMode.UPI),
            Lease("L10", "401", "DEEPAK", Habit.MOVED_OUT, first.minusMonths(2).atDay(1), null, first, r(38_000), r(2_500), r(1_20_000), 5, PaymentMode.BANK,
                movedOutOn = movedOut),
            // a lease: ₹8 lakh paid once, refunded at the end; only maintenance is billed monthly
            Lease("L11", "VF", "ARJUN", Habit.ON_TIME, first.minusMonths(14).atDay(1), first.minusMonths(14).atDay(1).plusYears(3).minusDays(1), first,
                0, r(1_000), r(8_00_000), 5, PaymentMode.UPI, type = TenancyType.LEASE),
            Lease("L12", "SG1", "NILA", Habit.NEW, current.minusMonths(1).atDay(1), current.plusMonths(10).atEndOfMonth(),
                current.minusMonths(1), r(14_000), r(1_200), r(40_000), 5, PaymentMode.UPI),
            // Agreement expired but the tenant remains. Prior arrears were carried in and collected with the first bill.
            Lease("L13", "D2", "VIKRAM", Habit.ON_TIME, gardenBillingStart.minusMonths(3).atDay(1), today.minusDays(8), gardenBillingStart,
                r(33_000), r(2_500), r(1_00_000), 4, PaymentMode.BANK, openingBalance = r(4_500)),
            Lease("L14", "SG1", "MEERA", Habit.MOVED_OUT, gardenBillingStart.atDay(1), null, gardenBillingStart,
                r(13_000), r(1_000), r(40_000), 5, PaymentMode.UPI, movedOutOn = studioMoveOut),
            // Rent due at the end of the month demonstrates due-day clamping, including February.
            Lease("L15", "R1", "ASHA", Habit.ON_TIME, current.minusMonths(2).atDay(1), null, current.minusMonths(2),
                r(6_500), 0, r(15_000), 31, PaymentMode.CASH),
        ).map { l ->
            // parking: a car slot for Venkatesh, a two-wheeler slot for Lakshmi
            when (l.key) { "L6" -> l.copy(parking = r(1_000)); "L8" -> l.copy(parking = r(500)); else -> l }
        }
        val vehicles = listOf(
            SampleVehicle("L6", VehicleType.FOUR_WHEELER, "KA 03 MN 4521", "B1-07"),
            SampleVehicle("L8", VehicleType.TWO_WHEELER, "KA 01 HX 0932", "S-12"),
            SampleVehicle("L1", VehicleType.TWO_WHEELER, "KA 05 JQ 7781", ""),
            SampleVehicle("L11", VehicleType.FOUR_WHEELER, "KA 51 MD 2210", "Porch"),
        )
        val details = mapOf(
            "RAMESH" to TenantDetails(email = "ramesh.k@example.com", occupation = OccupationType.EMPLOYED, occupationDetail = "Infosys, Electronic City",
                permanentAddress = "14, Temple Street, Mysuru 570001", emergencyName = "Suresh Kumar", emergencyRelation = "Brother", emergencyPhone = "9845099001"),
            "PRIYA" to TenantDetails(occupation = OccupationType.STUDENT, occupationDetail = "Christ University",
                permanentAddress = "22, MG Road, Bhopal 462001", emergencyName = "Anita Sharma", emergencyRelation = "Mother", emergencyPhone = "9845099002"),
            "ARJUN" to TenantDetails(email = "arjun.shetty@example.com", pan = "ABCPS1234K", occupation = OccupationType.SELF_EMPLOYED,
                occupationDetail = "Shetty Traders", permanentAddress = "7, Car Street, Udupi 576101",
                emergencyName = "Meera Shetty", emergencyRelation = "Spouse", emergencyPhone = "9845099003"),
        )

        // ---- electricity for three flats: read on the 2nd, billed for the previous month
        val extras = mutableListOf<Extra>()
        val power = mutableMapOf<Pair<String, YearMonth>, Long>()   // (lease, month billed in) → amount
        listOf("L1" to 1240L, "L2" to 3310L, "L6" to 5120L).forEach { (leaseKey, startReading) ->
            var reading = startReading
            var month = first
            while (!month.isAfter(current.minusMonths(1))) {
                val used = 80L + dice.next(90)
                val chargedOn = month.plusMonths(1).atDay(2)
                if (chargedOn.isAfter(today)) break
                val amount = Money.rupees(used * 8)
                extras += Extra(leaseKey, ExtraKind.ELECTRICITY, month, amount, chargedOn, chargedOn.plusDays(10),
                    "Electricity · " + Periods.shortLabel(month), "$reading → ${reading + used} = $used units × ₹8.00", reading, reading + used, 800)
                power[leaseKey to month.plusMonths(1)] = amount
                reading += used
                month = month.plusMonths(1)
            }
        }

        val waterPeriod = current.minusMonths(1)
        extras += Extra("L12", ExtraKind.WATER, waterPeriod, r(525), waterPeriod.atDay(12), waterPeriod.atDay(20),
            "Water · " + Periods.shortLabel(waterPeriod), "310 → 325 = 15 units × ₹35.00", 310, 325, 3_500)
        extras += Extra("L12", ExtraKind.OTHER, waterPeriod, r(650), waterPeriod.atDay(14), waterPeriod.atDay(20),
            "Replacement access card", "Waived when the original card was found", waived = true)
        extras += Extra("L13", ExtraKind.OTHER, waterPeriod, r(1_250), waterPeriod.atDay(10), waterPeriod.atDay(20),
            "Move-in lift protection", "One-time common area charge")

        // ---- parking, billed on the 1st with the rent
        val parkingBill = mutableMapOf<Pair<String, YearMonth>, Long>()
        leases.filter { it.parking > 0 }.forEach { lease ->
            val last = lease.movedOutOn?.let { YearMonth.from(it) } ?: current
            generateSequence(lease.billingStart) { it.plusMonths(1) }.takeWhile { !it.isAfter(last) }.forEach { m ->
                val due = m.atDay(minOf(lease.dueDay, m.lengthOfMonth()))
                extras += Extra(lease.key, ExtraKind.PARKING, m, lease.parking, minOf(m.atDay(1), today), due, "Parking · " + Periods.shortLabel(m),
                    vehicles.filter { it.leaseKey == lease.key }.joinToString(", ") { it.number })
                parkingBill[lease.key to m] = lease.parking
            }
        }

        // ---- payments, by habit
        val payments = mutableListOf<Payment>()
        fun pay(lease: Lease, amount: Long, date: LocalDate, period: YearMonth, mode: PaymentMode = lease.mode,
                reference: String? = null, note: String = "Sample", reversalReason: String = "") {
            if (date.isAfter(today) || amount <= 0) return
            val ref = reference ?: when (mode) {
                PaymentMode.UPI -> "UTR" + dice.digits(10)
                PaymentMode.BANK -> "NEFT" + dice.digits(8)
                PaymentMode.CHEQUE -> "CHQ " + (400_000 + dice.next(99_999))
                else -> ""
            }
            payments += Payment(lease.key, amount, date, mode, ref, period, receiptNo = "", note = note, reversalReason = reversalReason)
        }
        fun dueOn(lease: Lease, m: YearMonth) = m.atDay(minOf(lease.dueDay, m.lengthOfMonth()))
        val reminders = mutableListOf<Reminder>()
        val settlements = mutableListOf<Settlement>()

        for (lease in leases) {
            val last = lease.movedOutOn?.let { YearMonth.from(it) } ?: current
            val months = generateSequence(lease.billingStart) { it.plusMonths(1) }.takeWhile { !it.isAfter(last) }.toList()
            var arrears = 0L
            months.forEachIndexed { i, m ->
                val escalation = lease.escalationFrom?.let { Escalation(lease.escalationBp, 12, it) }
                val bill = RentEscalation.rentFor(lease.rent, escalation, m) + lease.maintenance +
                    (power[lease.key to m] ?: 0) + (parkingBill[lease.key to m] ?: 0)
                val opening = lease.openingBalance.takeIf { i == 0 } ?: 0L
                val due = dueOn(lease, m)
                when (lease.habit) {
                    Habit.ON_TIME, Habit.NEW -> if (lease.key != "L12" || m != current) {
                        pay(lease, bill + opening, due.minusDays(dice.next(4).toLong()).coerceAtLeast(m.atDay(1)), m)
                    }
                    Habit.LATE -> pay(lease, bill, due.plusDays(9L + dice.next(8)), m)
                    Habit.PART_PAYER -> {
                        val part = (bill * 7 / 10 / 50_000) * 50_000            // ~70%, rounded to ₹500
                        pay(lease, part, due.plusDays(2), m)
                        arrears += bill - part
                        if (i % 3 == 2 && m != current) { pay(lease, arrears, due.plusDays(20), m, PaymentMode.UPI); arrears = 0 }   // catches up every few months, never this month
                    }
                    Habit.STOPPED_PAYING -> if (i < months.size - 3) pay(lease, bill, due.plusDays(dice.next(3).toLong()), m) else {
                        val feeDay = due.plusDays(6)
                        if (!feeDay.isAfter(today) && m != current) {
                            extras += Extra(lease.key, ExtraKind.LATE_FEE, m, Money.rupees(500), feeDay, feeDay,
                                "Late fee · " + Periods.shortLabel(m), "Rent unpaid 5 days after " + Periods.dateLabel(due))
                        }
                    }
                    Habit.MOVED_OUT -> if (m != last) pay(lease, bill, due.minusDays(1), m)
                }
            }
        }

        val nila = leases.first { it.key == "L12" }
        pay(nila, r(5_250), waterPeriod.atDay(17), waterPeriod, reference = "DEMO-UPI-REVERSED",
            note = "Sample: amount entered incorrectly", reversalReason = "₹525 entered as ₹5,250")
        pay(nila, r(525), waterPeriod.atDay(17), waterPeriod, reference = "DEMO-UPI-WATER",
            note = "Sample: corrected water bill payment")
        pay(nila, r(18_000), waterPeriod.atDay(26), current, reference = "DEMO-UPI-ADVANCE",
            note = "Sample: next month's rent plus an advance")
        val vikram = leases.first { it.key == "L13" }
        pay(vikram, r(1_250), waterPeriod.atDay(15), waterPeriod, reference = "DEMO-NEFT-LIFT",
            note = "Sample: one-time lift charge")

        // ---- reminders sent to the tenants who are behind
        val sneha = leases.first { it.key == "L5" }
        reminders += Reminder("L5", today.minusDays(9), sneha.monthly * 2)
        reminders += Reminder("L5", today.minusDays(2), sneha.monthly * 3)
        reminders += Reminder("L2", today.minusDays(6), leases.first { it.key == "L2" }.monthly)

        // ---- the move-out: last month unpaid, painting and cleaning deducted from the deposit
        val deepak = leases.first { it.key == "L10" }
        val deductions = listOf(Deduction("Painting", Money.rupees(15_000)), Deduction("Deep cleaning", Money.rupees(3_000)))
        val lastMonth = YearMonth.from(movedOut)
        deductions.forEach {
            extras += Extra("L10", ExtraKind.DEDUCTION, lastMonth, it.amount, movedOut, movedOut, it.label, "Deducted from deposit")
        }
        val result = DepositSettlement.compute(deepak.deposit, deepak.monthly, deductions)
        if (result.adjusted > 0) pay(deepak, result.adjusted, movedOut, lastMonth, PaymentMode.DEPOSIT)
        settlements += Settlement("L10", movedOut, deductions, result, PaymentMode.BANK)

        // The previous studio tenant paid the last bill and received both the deposit and unused advance.
        val meera = leases.first { it.key == "L14" }
        val studioLastMonth = YearMonth.from(studioMoveOut)
        val studioAdvance = r(2_000)
        pay(meera, meera.monthly + studioAdvance, studioLastMonth.atDay(5), studioLastMonth)
        val studioResult = DepositSettlement.compute(meera.deposit, -studioAdvance, emptyList())
        extras += Extra("L14", ExtraKind.ADVANCE_REFUND, studioLastMonth, studioResult.advanceReturned,
            studioMoveOut, studioMoveOut, "Unused rent advance", "Returned with the deposit")
        settlements += Settlement("L14", studioMoveOut, emptyList(), studioResult, PaymentMode.UPI)

        // ---- running costs
        val expenses = mutableListOf<Expense>()
        fun spend(prop: String?, cat: ExpenseCategory, amount: Long, date: LocalDate, mode: PaymentMode, vendor: String, note: String = "") {
            if (!date.isAfter(today)) expenses += Expense(prop, cat, amount, date, mode, vendor, note)
        }
        generateSequence(first) { it.plusMonths(1) }.takeWhile { !it.isAfter(current) }.forEachIndexed { i, m ->
            spend("RES", ExpenseCategory.SALARIES, Money.rupees(9_000), m.atDay(1), PaymentMode.CASH, "Ravi (watchman)")
            spend("RES", ExpenseCategory.SALARIES, Money.rupees(3_000), m.atDay(2), PaymentMode.UPI, "Sunita (housekeeping)")
            spend("RES", ExpenseCategory.ELECTRICITY, Money.rupees(2_100L + dice.next(9) * 100), m.atDay(8), PaymentMode.UPI, "BESCOM", "Common areas and lift")
            spend("VIL", ExpenseCategory.REPAIRS, Money.rupees(800), m.atDay(5), PaymentMode.CASH, "Gardener")
            if (i == 0 || i == 12) {
                spend("RES", ExpenseCategory.PROPERTY_TAX, Money.rupees(18_600), m.atDay(25), PaymentMode.BANK, "BBMP")
                spend("VIL", ExpenseCategory.PROPERTY_TAX, Money.rupees(9_400), m.atDay(26), PaymentMode.BANK, "BBMP")
            }
            if (i == 1) spend("RES", ExpenseCategory.REPAIRS, Money.rupees(1_850), m.atDay(14), PaymentMode.UPI, "Sri Sai Plumbing", "Leak in 202 bathroom")
            if (i == 2) {
                spend("RES", ExpenseCategory.INSURANCE, Money.rupees(7_200), m.atDay(3), PaymentMode.BANK, "New India Assurance")
                spend(null, ExpenseCategory.LOAN_INTEREST, Money.rupees(22_000), m.atDay(5), PaymentMode.BANK, "Home loan (sample)")
            }
            if (i == 3) {
                spend("RES", ExpenseCategory.REPAIRS, Money.rupees(12_000), m.atDay(20), PaymentMode.UPI, "Ganesh Painters", "Staircase painting")
                spend("RES", ExpenseCategory.BROKERAGE, Money.rupees(9_500), m.atDay(24), PaymentMode.UPI, "Sample Realty", "New tenant for 302")
            }
            if (i == 4) spend("RES", ExpenseCategory.REPAIRS, Money.rupees(4_500), m.atDay(9), PaymentMode.CASH, "Manju Electricals", "Water pump motor")
            if (i % 3 == 2 && i > 2) spend(null, ExpenseCategory.LOAN_INTEREST, r(22_000), m.atDay(5), PaymentMode.BANK, "Home loan (sample)")
            if (!m.isBefore(gardenBillingStart)) {
                spend("GRN", ExpenseCategory.SOCIETY, r(2_400), m.atDay(7), PaymentMode.UPI, "Gardens association")
                if (i % 2 == 0) spend("GRN", ExpenseCategory.WATER, r(1_700), m.atDay(12), PaymentMode.BANK, "Water board", "Common supply")
                if (m == gardenBillingStart) spend("GRN", ExpenseCategory.LEGAL, r(2_100), m.atDay(18), PaymentMode.CHEQUE, "Sample legal services", "Agreement review")
            }
            if (i == 6) spend(null, ExpenseCategory.OTHER, r(600), m.atDay(21), PaymentMode.CASH, "Printing (sample)", "Tenant welcome packs")
        }

        val papers = listOf(
            Paper("L1", DocumentKind.AGREEMENT, "Rental agreement (sample)",
                listOf("Tenant: Ramesh Kumar", "Property: Lakeview Residences, Unit 101", "Monthly rent: INR 12,000", "Maintenance: INR 1,000", "Deposit: INR 36,000", "Rent due: 5th of the month")),
            Paper("L1", DocumentKind.ID_PROOF, "Identity checklist (sample)",
                listOf("Tenant: Ramesh Kumar", "Proof reviewed at move-in.", "No government ID number is stored in this sample file.")),
            Paper("L1", DocumentKind.PHOTO, "Tenant photo placeholder (sample)"),
            Paper("L1", DocumentKind.POLICE_VERIFICATION, "Verification checklist (sample)",
                listOf("Tenant: Ramesh Kumar", "Demonstrates a completed checklist.", "No submission was made to any authority.")),
            Paper("L2", DocumentKind.AGREEMENT, "Current agreement (sample)",
                listOf("Tenant: Priya Sharma", "Property: Lakeview Residences, Unit 102", "Rent review: 5% every 12 months")),
            Paper("L2", DocumentKind.OCCUPATION_PROOF, "Student proof placeholder (sample)",
                listOf("Tenant: Priya Sharma", "Example of an optional supporting document.")),
            Paper("L12", DocumentKind.OTHER, "Move-in inventory (sample)",
                listOf("Tenant: Nila Nair", "Studio G1: 2 keys and 1 access card", "Electricity and water readings recorded at handover.")),
        )

        // receipt numbers follow the payment dates, like real ones would
        val numbered = payments.sortedBy { it.date }.mapIndexed { i, p -> p.copy(receiptNo = ReceiptNumbers.format(RECEIPT_PREFIX, p.date.year, i + 1)) }
        return Plan(properties, units, tenants, leases, numbered, extras, expenses, reminders, settlements, vehicles, details, papers)
    }
}
