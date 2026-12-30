package com.tenura.app.ui

import com.tenura.app.ui.components.skylineStatusBar
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasAnyAncestor
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tenura.app.domain.LeaseField
import com.tenura.app.domain.LeaseForm
import com.tenura.app.domain.Money
import com.tenura.app.domain.PaymentMode
import com.tenura.app.ui.dashboard.DashboardContent
import com.tenura.app.ui.dashboard.DashboardUiState
import com.tenura.app.ui.dashboard.DashboardViewModel
import com.tenura.app.ui.lease.AddLeaseForm
import com.tenura.app.ui.lease.AddLeaseUiState
import com.tenura.app.ui.onboarding.OnboardingScreen
import com.tenura.app.ui.payment.PaymentForm
import com.tenura.app.ui.payment.PaymentFormActions
import com.tenura.app.ui.payment.PaymentUiState
import com.tenura.app.ui.payment.RecordPaymentForm
import com.tenura.app.ui.theme.TenuraTheme
import com.tenura.app.ui.units.UnitsContent
import com.tenura.app.ui.units.UnitsViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import com.tenura.app.domain.UnitType
import com.tenura.app.domain.UnitPlanner
import com.tenura.app.domain.PropertyInfo
import com.tenura.app.domain.PropertyKind
import com.tenura.app.ui.properties.AddUnitsSheet
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.platform.LocalDensity
import androidx.test.platform.app.InstrumentationRegistry
import com.tenura.app.ui.theme.Brand
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Density
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.YearMonth
import com.tenura.app.ui.about.AboutContent
import com.tenura.app.ui.components.SheetHostLayer
import com.tenura.app.ui.tenants.TenantsHero
import com.tenura.app.ui.tenants.TenantsUiState
import com.tenura.app.domain.BulkReminders
import com.tenura.app.domain.DocumentInfo
import com.tenura.app.domain.DocumentKind
import com.tenura.app.domain.ReminderRun
import com.tenura.app.domain.ReminderTone
import com.tenura.app.ui.documents.DocumentActions
import com.tenura.app.ui.documents.DocumentViewerActions
import com.tenura.app.ui.documents.DocumentsSection
import com.tenura.app.ui.remind.RemindAllActions
import com.tenura.app.ui.remind.RemindAllContent
import com.tenura.app.ui.remind.RemindAllUiState
import com.tenura.app.domain.ExpenseField
import com.tenura.app.domain.ExpenseForm
import com.tenura.app.domain.FinancialYear
import com.tenura.app.domain.LeaseForm as LF
import com.tenura.app.domain.DepositSettlement
import com.tenura.app.receipt.PdfBusiness
import com.tenura.app.ui.finance.ExpenseEditor
import com.tenura.app.ui.finance.ExpenseSheet
import com.tenura.app.ui.finance.FinanceActions
import com.tenura.app.ui.finance.FinanceContent
import com.tenura.app.ui.finance.FinanceTab
import com.tenura.app.ui.finance.FinanceViewModel
import com.tenura.app.ui.settlement.DeductionRow
import com.tenura.app.ui.settlement.SettlementActions
import com.tenura.app.ui.settlement.SettlementContent
import com.tenura.app.ui.settlement.SettlementForm
import com.tenura.app.ui.settlement.SettlementUiState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import java.time.LocalDate
import com.tenura.app.data.ReceiptData
import com.tenura.app.ui.receipt.ReceiptCard

/** Compose UI tests of the stateless screens. Run on a device/emulator. */
@RunWith(AndroidJUnit4::class)
class ScreensUiTest {

    @get:Rule val compose = createComposeRule()

    private val portfolio = TestFixtures.portfolio()

    // ---------------------------------------------------------------- dashboard

    @Test fun dashboardShowsCollectionAndOverdueTenant() {
        val state = DashboardViewModel.toState(portfolio, "Lakeview Rentals", "", YearMonth.of(2026, 11))
        var reminded: String? = null
        var opened: Long? = null
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                DashboardContent(state, {}, {}, onOpenLease = { opened = it }, onOpenUnits = {}, onAddProperty = {}, onAddTenant = {},
                    onRemind = { reminded = it.tenantName }, animateScene = false)
            }
        }
        compose.onNodeWithTag("collected_amount").assertTextContains("₹12,000")
        compose.onNodeWithTag("skyline_scene").assertExists()
        compose.onNodeWithTag("month_label").assertTextContains("November 2026")
        compose.onNodeWithTag("dashboard_list").performScrollToNode(hasText("Ramesh Kumar"))
        compose.onNodeWithText("Ramesh Kumar").assertIsDisplayed()
        compose.onNodeWithText("Overdue 12 days").assertIsDisplayed()

        compose.onNodeWithContentDescription("Send WhatsApp reminder to Ramesh Kumar").performClick()
        assertEquals("Ramesh Kumar", reminded)
        compose.onNodeWithText("Ramesh Kumar").performClick()
        assertEquals(1L, opened)
    }

    @Test fun everyTabHeroHasTheSameHeightAndAlignedControls() {
        var tab by mutableStateOf("Home")
        val home = DashboardViewModel.toState(portfolio, "Lakeview Rentals", "", YearMonth.of(2026, 11))
        val money = financeState()
        val units = UnitsViewModel.build(portfolio, null, null)
        val tenants = TenantsUiState(loading = false, total = 3)
        compose.setContent {
            TenuraTheme(scale = 0.9f, sceneMotion = false) {
                when (tab) {
                    "Home" -> DashboardContent(home, {}, {}, {}, {}, {}, {}, {}, animateScene = false)
                    "Money" -> FinanceContent(money, FinanceTab.OVERVIEW, {}, FinanceActions())
                    "Units" -> UnitsContent(units, {}, {}, {}, {}, {})
                    "Tenants" -> Box(Modifier.skylineStatusBar(0.2f)) {
                        TenantsHero(tenants, clockPhase = 0.2f, onAddTenant = {})
                    }
                }
            }
        }
        fun height(tag: String) = compose.onNodeWithTag(tag).assertIsDisplayed().fetchSemanticsNode().size.height
        fun controlCenter(label: String) = compose.onNodeWithContentDescription(label)
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot.center.y

        // 3.16: one hero height on every tab (300 dp below the status bar), so switching tabs never jumps.
        val homeHeight = height("home_hero")
        compose.runOnIdle { tab = "Money" }
        assertEquals(homeHeight.toFloat(), height("money_hero").toFloat(), 1f)
        compose.runOnIdle { tab = "Units" }
        assertEquals(homeHeight.toFloat(), height("units_hero").toFloat(), 1f)
        val unitsControl = controlCenter("Manage properties and units")
        compose.runOnIdle { tab = "Tenants" }
        assertEquals(homeHeight.toFloat(), height("tenants_hero").toFloat(), 1f)
        assertEquals(unitsControl, controlCenter("Add tenant"), 1f)
        // 300 dp at the 90% display size, plus the status bar of the device the test runs on.
        with(compose.density) { assertTrue(homeHeight in (270.dp.roundToPx() - 1)..(330.dp.roundToPx())) }
    }

    @Test fun dashboardEmptyStateGuidesFirstSetup() {
        var addProperty = false
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                DashboardContent(DashboardUiState(loading = false, isEmpty = true), {}, {}, {}, {}, onAddProperty = { addProperty = true }, onAddTenant = {}, onRemind = {})
            }
        }
        compose.onNodeWithTag("dashboard_empty").assertIsDisplayed()
        compose.onNodeWithText("Add property & units").performClick()
        assertTrue(addProperty)
    }

    // ---------------------------------------------------------------- units

    @Test fun unitGridOpensLeaseOrAddsTenantForVacantUnit() {
        val state = UnitsViewModel.build(portfolio, null, null)
        var openedLease: Long? = null
        var addTo: Long? = null
        var managesProperties = false
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                UnitsContent(state, {}, {}, onOpenLease = { openedLease = it }, onAddTenantToUnit = { addTo = it }, onManageProperties = { managesProperties = true })
            }
        }
        val hero = compose.onNodeWithTag("units_hero").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val list = compose.onNodeWithTag("units_grid").fetchSemanticsNode().boundsInRoot
        assertEquals(list.left, hero.left, 1f)
        assertEquals(list.right, hero.right, 1f)
        compose.onNodeWithTag("scene_units").assertExists()
        compose.onNodeWithContentDescription("Manage properties and units").performClick()
        assertTrue(managesProperties)
        compose.onNodeWithTag("units_grid").performScrollToNode(hasTestTag("unit_A-203"))
        compose.onNodeWithTag("unit_A-203").performClick()
        assertEquals(1L, openedLease)
        compose.onNodeWithTag("units_grid").performScrollToNode(hasTestTag("unit_A-202"))
        compose.onNodeWithTag("unit_A-202").performClick()
        assertEquals(12L, addTo)
        compose.onNodeWithText("Ready to let").assertIsDisplayed()
    }

    // ---------------------------------------------------------------- record payment

    private fun paymentState(amount: String, error: String? = null, saving: Boolean = false): PaymentUiState {
        val lease = portfolio.leases.getValue(1)
        return PaymentUiState(
            loading = false,
            form = PaymentForm(leaseId = 1, amountText = amount, mode = PaymentMode.UPI, paidOn = TestFixtures.today, error = error, saving = saving),
            lease = lease,
            choices = portfolio.activeLeases,
        )
    }

    @Test fun paymentFormQuickAmountsAndBalancePreview() {
        var amount: String? = null
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                RecordPaymentForm(paymentState("9250"), onBack = {}, actions = PaymentFormActions(setAmount = { amount = it }))
            }
        }
        compose.onNodeWithTag("balance_after").assertTextContains("₹9,250 pending")
        compose.onNodeWithTag("quick_full").performClick()
        assertEquals(Money.toInputText(Money.rupees(18_500)), amount)
        compose.onNodeWithTag("save_payment").assertTextContains("Save · ₹9,250")
    }

    @Test fun paymentFormShowsErrorsAndBlocksDoubleSave() {
        var saves = 0
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                RecordPaymentForm(paymentState("0", error = "Amount must be more than ₹0", saving = true), onBack = {}, actions = PaymentFormActions(save = { saves++ }))
            }
        }
        compose.onNodeWithTag("payment_error").assertTextContains("Amount must be more than ₹0")
        compose.onNodeWithTag("save_payment").assertIsNotEnabled()
        assertEquals(0, saves)
    }

    @Test fun paymentFormModeSelectionAndChequeReference() {
        var mode by mutableStateOf(PaymentMode.UPI)
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                val state = paymentState("18500")
                RecordPaymentForm(state.copy(form = state.form.copy(mode = mode)), onBack = {},
                    actions = PaymentFormActions(setMode = { mode = it }))
            }
        }
        compose.onNodeWithTag("reference_input").assertIsDisplayed()
        compose.onNodeWithTag("mode_CHEQUE").performClick()
        assertEquals(PaymentMode.CHEQUE, mode)
        compose.onNodeWithText("Cheque no. & bank").assertIsDisplayed()
        compose.onNodeWithTag("balance_after").assertTextEquals("₹0 · fully paid")
    }

    // ---------------------------------------------------------------- add tenant

    @Test fun addLeaseFormShowsValidationErrors() {
        val state = AddLeaseUiState(
            loading = false,
            form = LeaseForm(tenantName = "R"),
            errors = mapOf(LeaseField.NAME to "Enter the tenant's name", LeaseField.PHONE to "Enter a valid 10-digit mobile number"),
            vacantUnits = portfolio.units.filter { it.lease == null },
            hasAnyUnits = true,
            generalError = "Please fix the highlighted fields",
        )
        var saved = false
        compose.setContent { TenuraTheme(sceneMotion = false) { AddLeaseForm(state, {}, {}, {}, {}, onSave = { saved = true }) } }
        compose.onNodeWithText("Enter the tenant's name").assertIsDisplayed()
        compose.onNodeWithText("Enter a valid 10-digit mobile number").assertIsDisplayed()
        compose.onNodeWithTag("save_lease").performClick()
        assertTrue(saved)
    }

    @Test fun addLeaseWithNoVacantUnitsPointsToPropertySetup() {
        var manage = false
        val state = AddLeaseUiState(loading = false, vacantUnits = emptyList(), hasAnyUnits = false)
        compose.setContent { TenuraTheme(sceneMotion = false) { AddLeaseForm(state, {}, onManageProperties = { manage = true }, {}, {}, {}) } }
        compose.onNodeWithText("Add units first").assertIsDisplayed()
        compose.onNodeWithText("Manage properties & units").performClick()
        assertTrue(manage)
    }

    // ---------------------------------------------------------------- welcome slides

    @Test fun welcomeSlidesStepThroughToGetStarted() {
        var finished = 0
        compose.setContent { TenuraTheme(sceneMotion = false) { OnboardingScreen(onFinish = { finished++ }) } }
        compose.onNodeWithTag("onboarding_step").assertTextContains("01 / 04")
        compose.onNodeWithContentDescription("All your homes, in one calm place").assertIsDisplayed()

        repeat(3) { compose.onNodeWithTag("onboarding_next").performClick() }
        compose.onNodeWithTag("onboarding_step").assertTextContains("04 / 04")
        compose.onNodeWithTag("onboarding_skip").assertDoesNotExist()
        assertEquals(0, finished)

        compose.onNodeWithTag("onboarding_start").performClick()
        assertEquals(1, finished)
    }

    @Test fun welcomeSlidesCanBeSkippedAndGoBack() {
        var finished = false
        compose.setContent { TenuraTheme(sceneMotion = false) { OnboardingScreen(onFinish = { finished = true }) } }
        compose.onNodeWithTag("onboarding_next").performClick()
        compose.onNodeWithTag("onboarding_step").assertTextContains("02 / 04")
        compose.onNodeWithContentDescription("Previous").performClick()
        compose.onNodeWithTag("onboarding_step").assertTextContains("01 / 04")
        compose.onNodeWithTag("onboarding_skip").performClick()
        assertTrue(finished)
    }

    @Test fun addLeaseQuickPicksFillDepositAndDueDay() {
        var form by mutableStateOf(LeaseForm(unitId = 12, rent = "18000", dueDay = "5"))
        val vacantUnits = portfolio.units.filter { it.lease == null }
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                val state = AddLeaseUiState(loading = false, form = form, vacantUnits = vacantUnits, hasAnyUnits = true)
                AddLeaseForm(state, {}, {}, onChange = { change -> form = change(form) }, onStartDate = {}, onSave = {})
            }
        }
        compose.onNodeWithTag("add_lease_fields").performScrollToNode(hasText("2 months · ₹36,000"))
        compose.onNodeWithText("2 months · ₹36,000").performScrollTo().performClick()
        assertEquals("36000", form.deposit)
        compose.onNodeWithTag("add_lease_fields").performScrollToNode(hasTestTag("due_10"))
        compose.onNodeWithTag("due_10").performScrollTo().performClick()
        assertEquals("10", form.dueDay)
    }

    @Test fun propertyCanSaveAManualAddressAndAnIndependentPin() {
        var savedAddress: String? = null
        var savedPin: com.tenura.app.domain.PropertyLocation? = null
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                com.tenura.app.ui.properties.PropertySheet(
                    property = null, onDismiss = {},
                    onSave = { _, _, address, location -> savedAddress = address; savedPin = location },
                    onDelete = null,
                )
            }
        }
        compose.onNodeWithTag("property_name").performTextInput("Sample residency")
        compose.onNodeWithTag("property_address").performScrollTo().performTextInput("12th Cross, Bengaluru")
        compose.onNodeWithTag("pick_property_location").performScrollTo().performClick()
        compose.onNodeWithTag("property_map_picker").assertIsDisplayed()
        compose.onNodeWithText("Enter coordinates instead").performScrollTo().performClick()
        compose.onNodeWithTag("confirm_property_pin").assertIsNotEnabled()
        compose.onNodeWithTag("map_coordinates_input").performScrollTo().performTextInput("12.9716, 77.5946")
        compose.onNodeWithTag("confirm_property_pin").assertIsDisplayed().performClick()
        compose.onNodeWithTag("property_pin_saved").assertTextContains("12.971600, 77.594600")
        compose.onNodeWithTag("sheet_primary").performClick()
        assertEquals("12th Cross, Bengaluru", savedAddress)
        assertEquals("12.971600, 77.594600", savedPin?.coordinates)
    }

    @Test fun propertyCardShowsAddressLinesAndSharesTheExactDirectionsLink() {
        var intent: android.content.Intent? = null
        val pin = requireNotNull(com.tenura.app.domain.PropertyLocation.parse("12.9716, 77.5946"))
        val property = PropertyInfo(1, "Sample residency", PropertyKind.BUILDING, "12th Cross, Bengaluru", pin)
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                val context = androidx.compose.ui.platform.LocalContext.current
                val capture = remember(context) {
                    object : android.content.ContextWrapper(context) {
                        override fun startActivity(request: android.content.Intent) { intent = request }
                    }
                }
                CompositionLocalProvider(androidx.compose.ui.platform.LocalContext provides capture) {
                    com.tenura.app.ui.properties.PropertyCard(
                        com.tenura.app.ui.properties.PropertyGroup(property, emptyList()), Modifier, {}, {}, {},
                    )
                }
            }
        }
        val street = compose.onNodeWithText("12th Cross").assertIsDisplayed().fetchSemanticsNode().positionInRoot.y
        val city = compose.onNodeWithText("Bengaluru").assertIsDisplayed().fetchSemanticsNode().positionInRoot.y
        assertTrue(city > street)
        compose.onNodeWithTag("property_directions_1").performClick()
        assertEquals(pin.directionsUrl, intent?.dataString)
        compose.onNodeWithTag("share_property_location_1").performClick()
        val share = androidx.core.content.IntentCompat.getParcelableExtra(
            requireNotNull(intent), android.content.Intent.EXTRA_INTENT, android.content.Intent::class.java,
        )
        assertEquals(android.content.Intent.ACTION_SEND, share?.action)
        assertEquals(property.directionsMessage(), share?.getStringExtra(android.content.Intent.EXTRA_TEXT))
    }

    // ---------------------------------------------------------------- add units (bottom sheet)

    @Test fun floorPlanGeneratesUnitsAndAllowsRemoval() {
        var saved: List<UnitPlanner.Draft>? = null
        val property = PropertyInfo(1, "Residency A", PropertyKind.BUILDING)
        compose.setContent { TenuraTheme(sceneMotion = false) { AddUnitsSheet(property, existingLabels = emptySet(), onDismiss = {}, onSave = { saved = it }) } }

        compose.onNodeWithTag("sheet_primary").assertTextContains("Add 9 units")   // floors 1–3 × 3
        compose.onNodeWithContentDescription("Increase To floor").performClick()
        compose.onNodeWithTag("sheet_primary").assertTextContains("Add 12 units")

        compose.onNodeWithTag("preview_102").performScrollTo().performClick()
        compose.onNodeWithText("Remove this unit").performScrollTo().performClick()
        compose.onNodeWithTag("sheet_primary").assertTextContains("Add 11 units")

        compose.onNodeWithTag("sheet_primary").performClick()
        assertEquals(11, saved!!.size)
        assertTrue(saved!!.none { it.label == "102" })
        assertEquals("401", saved!!.first { it.floor == "4th" }.label)
    }

    @Test fun oneByOneSuggestsNextNumber() {
        var saved: List<UnitPlanner.Draft>? = null
        val property = PropertyInfo(2, "Residency B", PropertyKind.BUILDING)
        compose.setContent { TenuraTheme(sceneMotion = false) { AddUnitsSheet(property, existingLabels = setOf("a-100"), onDismiss = {}, onSave = { saved = it }) } }

        compose.onNodeWithTag("mode_manual").performClick()
        compose.onNodeWithText("Duplex").performScrollTo().performClick()
        compose.onNodeWithTag("unit_label").performScrollTo().performTextInput("A-101")
        compose.onNodeWithTag("add_one").performClick()
        compose.onNodeWithTag("unit_label").assertTextContains("A-102")
        compose.onNodeWithTag("add_one").performClick()
        compose.onNodeWithTag("sheet_primary").assertTextContains("Add 2 units").performClick()
        assertEquals(listOf("A-101", "A-102"), saved!!.map { it.label })
        assertTrue(saved!!.all { it.type == UnitType.DUPLEX })
    }

    // ---------------------------------------------------------------- appearance

    @Test fun darkThemeAndDisplaySizeApply() {
        var density = 0f
        compose.setContent {
            TenuraTheme(dark = true, scale = 0.85f, sceneMotion = false) {
                density = LocalDensity.current.density
                DashboardContent(DashboardViewModel.toState(portfolio, "Lakeview Rentals", "", YearMonth.of(2026, 11)), {}, {}, {}, {}, {}, {}, {}, animateScene = false)
            }
        }
        compose.onNodeWithTag("collected_amount").assertTextContains("₹12,000")
        assertTrue(Brand.isDark)
        val systemDensity = InstrumentationRegistry.getInstrumentation().targetContext.resources.displayMetrics.density
        assertEquals(systemDensity * 0.85f, density, 0.01f)
    }

    @Test fun lightThemeIsDefault() {
        compose.setContent { TenuraTheme(sceneMotion = false) { DashboardContent(DashboardUiState(loading = false, isEmpty = true), {}, {}, {}, {}, {}, {}, {}) } }
        compose.onNodeWithTag("dashboard_empty").assertIsDisplayed()
        assertTrue(!Brand.isDark)
    }

    // ---------------------------------------------------------------- receipt

    private fun receipt(reversed: Boolean, rentPart: Long? = 1_200_000, maintenancePart: Long? = 100_000) = ReceiptData(
        paymentId = 1, receiptNo = "RCPT/2026/0042", businessName = "Lakeview Rentals", businessAddress = "Bengaluru",
        businessPhone = "9876543210", date = LocalDate.of(2026, 11, 5), tenantName = "Ravi Kumar", tenantPhone = "9812345678",
        unitLabel = "A-101", unitType = "2BHK", propertyName = "Lakeview Residences", periodLabel = "Nov 2026",
        amount = 1_300_000, amountInWords = "Rupees Thirteen Thousand Only", mode = PaymentMode.UPI, reference = "UTR123",
        note = "", rentPart = rentPart, maintenancePart = maintenancePart, reversed = reversed,
    )

    @Test fun receiptCardShowsPaidSealAndBreakdown() {
        compose.setContent { TenuraTheme(sceneMotion = false) { ReceiptCard(receipt(reversed = false)) } }
        compose.onNodeWithTag("receipt_no").assertTextContains("RCPT/2026/0042")
        compose.onNodeWithTag("status_badge").assertTextContains("Payment received")
        compose.onNodeWithText("Maintenance").assertExists()
        compose.onNodeWithText("Total received").assertExists()
        compose.onNodeWithText("UTR123").assertExists()
        compose.onNodeWithTag("stamp").assertTextContains("PAID", substring = true)
        compose.onNodeWithTag("receipt_seal").assertExists()          // brand seal in the header
    }

    @Test fun receiptShowsAddressAndContactAsSeparateLines() {
        val data = receipt(reversed = false).copy(businessAddress = "12th Cross, Jayanagar\nBengaluru, Pin: 560011", businessEmail = "owner@example.com")
        compose.setContent { TenuraTheme(sceneMotion = false) { ReceiptCard(data) } }
        val lines = listOf("12th Cross, Jayanagar", "Bengaluru, Pin: 560011", "Ph: +91 98765 43210", "Email: owner@example.com")
        val positions = lines.map { compose.onNodeWithText(it).assertIsDisplayed().fetchSemanticsNode().positionInRoot.y }
        assertTrue(positions.zipWithNext().all { (upper, lower) -> upper < lower })
    }

    @Test fun reversedReceiptIsMarkedOnBadgeAndSeal() {
        compose.setContent { TenuraTheme(dark = true, sceneMotion = false) { ReceiptCard(receipt(reversed = true, rentPart = null, maintenancePart = null)) } }
        compose.onNodeWithTag("status_badge").assertTextContains("Reversed")
        compose.onNodeWithTag("stamp").assertTextContains("REVERSED", substring = true)
        compose.onNodeWithText("Rent & dues · Nov 2026").assertExists()
    }

    @Test fun generalRentReceiptListsRentAndDuesOnceInItsBreakdown() {
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                ReceiptCard(receipt(reversed = false, rentPart = null, maintenancePart = null).copy(periodLabel = "Rent & dues"))
            }
        }
        compose.onNodeWithText("Rent & dues · Rent & dues").assertDoesNotExist()
    }

    // ---------------------------------------------------------------- Phase 2: money tab

    private fun financeState() = FinanceViewModel.build(
        portfolio, emptyList(), FinancialYear(2026), YearMonth.of(2026, 11), PdfBusiness("Lakeview Rentals", "", ""),
    )

    @Test fun moneyTabShowsNetIncomeAndSwitchesTabs() {
        var exported: Pair<com.tenura.app.receipt.ReportKind, com.tenura.app.receipt.ExportFormat>? = null
        var openedHistory = false
        compose.setContent {
            var tab by remember { mutableStateOf(FinanceTab.OVERVIEW) }
            TenuraTheme(sceneMotion = false) {
                FinanceContent(financeState(), tab, { tab = it }, FinanceActions(
                    onExport = { k, f -> exported = k to f }, onOpenHistory = { openedHistory = true },
                ))
            }
        }
        compose.onNodeWithText("Received by date").assertIsDisplayed()
        compose.onNodeWithTag("finance_list").performScrollToNode(hasTestTag("open_payment_history"))
        compose.onNodeWithTag("open_payment_history").performClick()
        assertTrue(openedHistory)
        compose.onNodeWithTag("net_income").assertTextContains("₹12,000")
        compose.onNodeWithTag("year_label").assertTextContains("FY 2026-27")
        compose.onNodeWithTag("finance_tab_REPORTS").performClick()
        compose.onNodeWithTag("finance_list").performScrollToNode(hasTestTag("export_COLLECTION_CSV"))
        compose.onNodeWithTag("collection_month").assertTextContains("November 2026")
        compose.onNodeWithTag("export_COLLECTION_CSV").performClick()
        assertEquals(com.tenura.app.receipt.ReportKind.COLLECTION to com.tenura.app.receipt.ExportFormat.CSV, exported)
        compose.onNodeWithTag("finance_list").performScrollToNode(hasTestTag("finance_tab_EXPENSES"))
        compose.onNodeWithTag("finance_tab_EXPENSES").performClick()
        compose.onNodeWithText("No expenses in FY 2026-27").assertExists()
    }

    @Test fun expenseSheetShowsErrors() {
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                ExpenseSheet(
                    ExpenseEditor(ExpenseForm(), errors = mapOf(ExpenseField.CATEGORY to "Choose what this expense was for", ExpenseField.AMOUNT to "Enter the amount spent")),
                    listOf(1L to "Residency A"), {}, {}, {}, {},
                )
            }
        }
        compose.onNodeWithText("Choose what this expense was for").assertIsDisplayed()
        compose.onNodeWithText("Enter the amount spent").assertExists()
        compose.onNodeWithTag("category_REPAIRS").assertExists()
    }

    // ---------------------------------------------------------------- Phase 2: deposit settlement

    private fun settlementState(deposit: Long, deductions: List<DeductionRow> = emptyList()): SettlementUiState {
        val base = portfolio.leases.getValue(1)          // owes ₹18,500
        val lv = base.copy(lease = base.lease.copy(deposit = deposit))
        val parsed = (DepositSettlement.parse(deductions.map { it.label to it.amount }) as DepositSettlement.Parsed.Ok).deductions
        return SettlementUiState(
            loading = false, lease = lv, form = SettlementForm(movedOutOn = TestFixtures.today, deductions = deductions),
            balance = lv.allocation.outstanding, preview = DepositSettlement.compute(deposit, lv.allocation.outstanding, parsed),
        )
    }

    @Test fun settlementShowsRefundAfterDuesAndDeductions() {
        compose.setContent {
            TenuraTheme(sceneMotion = false) { SettlementContent(settlementState(Money.rupees(40_000), listOf(DeductionRow("Painting", "5000"))), SettlementActions()) }
        }
        compose.onNodeWithTag("settlement_outcome").assertTextContains("₹16,500")
        compose.onNodeWithText("Refund to tenant").assertExists()
        compose.onNodeWithTag("deduction_label_0").assertExists()
    }

    @Test fun settlementShowsAmountStillOwedAndQuickDeductions() {
        var added: String? = null
        compose.setContent {
            TenuraTheme(sceneMotion = false) { SettlementContent(settlementState(Money.rupees(10_000)), SettlementActions(onAddDeduction = { added = it })) }
        }
        compose.onNodeWithTag("settlement_outcome").assertTextContains("₹8,500")
        compose.onNodeWithText("Tenant still owes").assertExists()
        compose.onNodeWithTag("quick_Painting").performScrollTo().performClick()
        assertEquals("Painting", added)
    }

    // ---------------------------------------------------------------- Phase 2: rent increase when adding a tenant

    @Test fun addLeaseShowsFirstIncreasePreview() {
        val state = AddLeaseUiState(
            loading = false,
            form = LF(unitId = 12, tenantName = "Asha", phone = "9876543210", startDate = TestFixtures.today, rent = "10000", escalationBp = 500),
            vacantUnits = portfolio.units.filter { it.lease == null }, hasAnyUnits = true,
        )
        compose.setContent { TenuraTheme(sceneMotion = false) { AddLeaseForm(state, {}, {}, {}, {}, {}) } }
        compose.onNodeWithTag("escalation_preview").performScrollTo().assertTextContains("₹10,500", substring = true)
    }

    // ---------------------------------------------------------------- Phase 3: remind all

    private fun remindState(selected: Set<Long>? = null, tone: ReminderTone = ReminderTone.GENTLE, run: ReminderRun? = null): RemindAllUiState {
        val candidates = BulkReminders.candidates(portfolio, emptyMap())
        return RemindAllUiState(
            loading = false, today = TestFixtures.today, candidates = candidates,
            selected = selected ?: candidates.map { it.leaseId }.toSet(), tone = tone, businessName = "Lakeview Rentals",
            run = run, runCandidates = if (run != null) candidates else emptyList(),
        )
    }

    @Test fun remindAllListsOverdueTenantsWithPreview() {
        var started = false
        var toggled: Long? = null
        compose.setContent { TenuraTheme(sceneMotion = false) { RemindAllContent(remindState(), RemindAllActions(onStart = { started = true }, onToggle = { toggled = it })) } }
        compose.onNodeWithTag("remind_summary").assertTextContains("1 overdue", substring = true)
        compose.onNodeWithTag("remind_preview").assertTextContains("gentle reminder", substring = true)
        compose.onNodeWithTag("candidate_1").performClick()
        assertEquals(1L, toggled)
        compose.onNodeWithTag("start_reminders").assertTextContains("Start · 1 reminder").performClick()
        assertTrue(started)
    }

    @Test fun remindAllFirmToneAndNothingSelected() {
        compose.setContent { TenuraTheme(sceneMotion = false) { RemindAllContent(remindState(selected = emptySet(), tone = ReminderTone.FIRM), RemindAllActions()) } }
        compose.onNodeWithTag("start_reminders").assertIsNotEnabled()
    }

    @Test fun remindAllRunShowsCurrentTenant() {
        var opened = false
        compose.setContent {
            TenuraTheme(sceneMotion = false) { RemindAllContent(remindState(run = ReminderRun(listOf(1L))), RemindAllActions(onOpenCurrent = { opened = true }), autoAdvance = false) }
        }
        compose.onNodeWithTag("run_progress").assertTextContains("1 of 1")
        compose.onNodeWithTag("run_current").assertExists()
        compose.onNodeWithTag("open_current").performClick()
        assertTrue(opened)
    }

    @Test fun remindAllFinishedSummary() {
        compose.setContent {
            TenuraTheme(sceneMotion = false) { RemindAllContent(remindState(run = ReminderRun(listOf(1L)).markSent()), RemindAllActions(), autoAdvance = false) }
        }
        compose.onNodeWithTag("run_done").assertExists()
        compose.onNodeWithText("Ramesh Kumar", substring = true).assertExists()
    }

    // ---------------------------------------------------------------- Phase 3: documents

    @Test fun documentChecklistShowsMissingPapers() {
        var addKind: DocumentKind? = DocumentKind.OTHER
        val docs = listOf(DocumentInfo(1, 1, DocumentKind.ID_PROOF, "Aadhaar", "lease_1/a.jpg", "image/jpeg", 120_000, TestFixtures.today))
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    DocumentsSection(docs, { java.io.File("/nonexistent/${it.fileName}") }, DocumentActions(onAdd = { addKind = it }), editable = true)
                }
            }
        }
        compose.onNodeWithText("3 required papers missing").assertExists()
        compose.onNodeWithTag("doc_1").assertExists()
        compose.onNodeWithText("Agreement").assertExists()
        compose.onNodeWithTag("check_PAN").assertExists()                 // recommended papers listed too
        compose.onNodeWithTag("add_document").performScrollTo().performClick()
        assertEquals(null, addKind)
    }

    @Test fun documentsOnFileAreGroupedAboveTheChecklist() {
        var opened: Long? = null
        val idProof = DocumentInfo(1, 1, DocumentKind.ID_PROOF, "ID front", "lease_1/a.jpg", "image/jpeg", 120_000, TestFixtures.today)
        val agreement = DocumentInfo(2, 1, DocumentKind.AGREEMENT, "Signed lease", "lease_1/b.pdf", "application/pdf", 210_000, TestFixtures.today)
        val secondProof = idProof.copy(id = 3, title = "ID back", fileName = "lease_1/c.jpg")
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    DocumentsSection(
                        listOf(idProof, agreement, secondProof), { java.io.File("/nonexistent/${it.fileName}") },
                        DocumentActions(onOpen = { opened = it }), editable = true,
                    )
                }
            }
        }
        val idGroup = hasAnyAncestor(hasTestTag("doc_group_ID_PROOF"))
        val agreementGroup = hasAnyAncestor(hasTestTag("doc_group_AGREEMENT"))
        compose.onNodeWithText("Documents on file").assertIsDisplayed()
        val lastDocument = compose.onNodeWithTag("doc_3").fetchSemanticsNode()
        val checklist = compose.onNodeWithTag("doc_checklist").fetchSemanticsNode()
        assertTrue(lastDocument.positionInRoot.y + lastDocument.size.height <= checklist.positionInRoot.y)
        compose.onNode(hasTestTag("doc_1") and idGroup).assertTextContains("ID front")
        compose.onNode(hasTestTag("doc_2") and agreementGroup).assertTextContains("Signed lease")
        compose.onNodeWithTag("doc_group_OTHER").assertDoesNotExist()
        compose.onNode(hasTestTag("doc_3") and idGroup).performScrollTo().performClick()
        assertEquals(3L, opened)
    }

    @Test fun documentViewerShowsAllFourActionsOnANarrowScreenWithLargeText() {
        val invoked = mutableListOf<String>()
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                    Box(Modifier.width(320.dp)) {
                        DocumentViewerActions(
                            onShare = { invoked += "Share" },
                            onOpenIn = { invoked += "Open in…" },
                            onRename = { invoked += "Rename" },
                            onDelete = { invoked += "Delete" },
                        )
                    }
                }
            }
        }
        val labels = listOf("Share", "Open in…", "Rename", "Delete")
        val actions = labels.map { label -> compose.onNodeWithTag("viewer_$label").assertIsDisplayed().assertTextContains(label) }
        val (share, openIn, rename, delete) = actions.map { it.fetchSemanticsNode().boundsInRoot }
        assertTrue(share.right <= openIn.left && rename.right <= delete.left)
        assertTrue(share.bottom <= rename.top && openIn.bottom <= delete.top)
        actions.forEach { it.performClick() }
        assertEquals(labels, invoked)
    }

    // ---------------------------------------------------------------- hero scenes

    @Test fun tenantsHeroShowsCountsBesideTheDoorstepScene() {
        val state = TenantsUiState(loading = false, total = 3, overdue = 1, missingDocuments = mapOf(1L to listOf(DocumentKind.AGREEMENT)))
        var added = false
        compose.setContent { TenuraTheme(sceneMotion = false) { TenantsHero(state, onAddTenant = { added = true }) } }
        compose.onNodeWithTag("scene_tenants").assertExists()
        compose.onNodeWithTag("add_tenant").assertIsDisplayed().performClick()
        assertTrue(added)
        compose.onNodeWithText("3").assertExists()
        compose.onNodeWithText("1 overdue").assertExists()
        compose.onNodeWithText("1 needs papers").assertExists()
    }

    @Test fun moneyHeaderKeepsTheSkylineAndTotalsVisible() {
        compose.setContent {
            TenuraTheme(sceneMotion = false) { FinanceContent(financeState(), FinanceTab.OVERVIEW, {}, FinanceActions()) }
        }
        compose.onNodeWithTag("scene_money").assertIsDisplayed()
        compose.onNodeWithTag("year_label").assertIsDisplayed()
        compose.onNodeWithTag("net_income").assertIsDisplayed()
        compose.onNodeWithText("Received by date").assertIsDisplayed()
        compose.onNodeWithText("Kept").assertIsDisplayed()
    }

    // ---------------------------------------------------------------- sample data

    @Test fun emptyHomeOffersSampleData() {
        var loaded = false
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                DashboardContent(DashboardUiState(loading = false, isEmpty = true), {}, {}, {}, {}, {}, {}, {}, animateScene = false, onLoadSample = { loaded = true })
            }
        }
        compose.onNodeWithTag("empty_secondary").assertTextContains("Explore with sample data").performClick()
        assertTrue(loaded)
    }

    @Test fun sampleBannerOffersErase() {
        var erase = false
        val state = DashboardViewModel.toState(portfolio, "Lakeview Rentals", "", YearMonth.of(2026, 11)).copy(hasSampleData = true)
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                DashboardContent(state, {}, {}, {}, {}, {}, {}, {}, animateScene = false, onEraseSample = { erase = true })
            }
        }
        compose.onNodeWithTag("dashboard_list").performScrollToNode(hasTestTag("sample_banner"))
        compose.onNodeWithText("You're exploring sample data").assertExists()
        compose.onNodeWithTag("erase_sample").performClick()
        assertTrue(erase)
    }

    // ---------------------------------------------------------------- about

    @Test fun aboutOpensThePrivacyPolicy() {
        compose.setContent { TenuraTheme(sceneMotion = false) { SheetHostLayer { AboutContent("3.0.0", onBack = {}) } } }
        compose.onNodeWithTag("about_privacy").performScrollTo().performClick()
        compose.onNodeWithText("When data leaves your phone").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Changes and contact").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Close").performClick()
        compose.onNodeWithText("Changes and contact").assertDoesNotExist()
    }

    @Test fun aboutPageShowsVersionAndCredits() {
        var back = false
        compose.setContent {
            TenuraTheme(sceneMotion = false) { AboutContent("3.0.0", onBack = { back = true }) }
        }
        compose.onNodeWithTag("about_hero_scene").assertExists()
        compose.onNodeWithTag("about_version").assertTextContains("Version 3.0.0")
        compose.onNodeWithTag("about_logo").performClick()          // seal glint (no-op without motion)
        compose.onNodeWithTag("about_numbers").assertDoesNotExist()   // removed in 3.10.8
        compose.onNodeWithText("Your homes in numbers").assertDoesNotExist()
        compose.onNodeWithText("Your data stays yours").assertDoesNotExist()
        val credits = compose.onNodeWithTag("about_credits").performScrollTo()
        val footer = compose.onNodeWithTag("about_footer")
        assertTrue(footer.fetchSemanticsNode().positionInRoot.y > credits.fetchSemanticsNode().positionInRoot.y)
        footer.performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("ZXing (QR codes)").assertExists()
        compose.onNodeWithTag("about_journey").assertDoesNotExist()   // "The journey" was removed
        compose.onNodeWithText("The journey").assertDoesNotExist()
        compose.onNodeWithContentDescription("Back").performScrollTo().performClick()
        assertTrue(back)
    }

    // ---------------------------------------------------------------- settings controls

    @Test fun reminderAppChoicesAreAllTheSameSize() {
        var picked = 0
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                com.tenura.app.ui.settings.TwoLineOptionRow(
                    com.tenura.app.data.WhatsAppApp.entries.map { it.title to it.caption }, picked, "wa",
                ) { picked = it }
            }
        }
        val sizes = (0..2).map { compose.onNodeWithTag("wa_$it").fetchSemanticsNode().size }
        assertEquals("same height", 1, sizes.map { it.height }.toSet().size)
        val widths = sizes.map { it.width }
        assertTrue("equal shares may differ by one physical pixel", widths.max() - widths.min() <= 1)
        compose.onNodeWithText("Business").assertExists()
        compose.onNodeWithTag("wa_2").performClick()
        assertEquals(2, picked)
    }

    @Test fun settingsEditPillIsVisibleAndTappable() {
        var opened = false
        compose.setContent { TenuraTheme(sceneMotion = false) { com.tenura.app.ui.settings.EditPill { opened = true } } }
        compose.onNodeWithTag("edit_business").assertIsDisplayed().assertTextContains("Edit")
        val h = compose.onNodeWithTag("edit_business").fetchSemanticsNode().size.height
        val minPx = with(compose.density) { 36.dp.roundToPx() }
        assertTrue("touch-friendly height", h >= minPx)
        compose.onNodeWithTag("edit_business").performClick()
        assertTrue(opened)
    }

    @Test fun partPaymentReceiptShowsTheBalanceAndIsNotStampedPaid() {
        compose.setContent { TenuraTheme(sceneMotion = false) { ReceiptCard(receipt(reversed = false).copy(balanceDue = 500_000)) } }
        compose.onNodeWithTag("stamp").assertTextContains("RECEIVED", substring = true)
        compose.onNodeWithText("Balance still due").assertExists()
        compose.onNodeWithText("₹5,000").assertExists()
    }

    @Test fun remindAllAsksWhetherEachMessageWasSent() {
        var sent = false; var reopened = false
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                RemindAllContent(remindState(run = ReminderRun(listOf(1L))).copy(confirming = true), RemindAllActions(onSent = { sent = true }, onOpenCurrent = { reopened = true }))
            }
        }
        compose.onNodeWithTag("sent_question").assertTextContains("Did you send it?")
        compose.onNodeWithTag("reopen_chat").performClick()
        assertTrue(reopened && !sent)
        compose.onNodeWithTag("confirm_sent").performClick()
        assertTrue(sent)
    }
}
