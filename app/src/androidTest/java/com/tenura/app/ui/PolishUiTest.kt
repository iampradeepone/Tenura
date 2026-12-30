package com.tenura.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tenura.app.domain.ExpenseCategory
import com.tenura.app.domain.ExpenseForm
import com.tenura.app.domain.ExpenseLine
import com.tenura.app.domain.LeaseForm
import com.tenura.app.domain.PaymentMode
import com.tenura.app.domain.SmartSuggest
import com.tenura.app.ui.components.FitText
import com.tenura.app.ui.components.SearchField
import com.tenura.app.ui.components.SegmentedTabs
import com.tenura.app.ui.finance.ExpenseEditor
import com.tenura.app.ui.finance.ExpenseSheet
import com.tenura.app.ui.lease.AddLeaseForm
import com.tenura.app.ui.lease.AddLeaseUiState
import com.tenura.app.ui.payment.PaymentFormActions
import com.tenura.app.ui.payment.PaymentForm
import com.tenura.app.ui.payment.PaymentUiState
import com.tenura.app.ui.payment.RecordPaymentForm
import com.tenura.app.ui.theme.TenuraTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Shared controls (tabs, fitting text, search) and the smart-input helpers on the forms. */
@RunWith(AndroidJUnit4::class)
class PolishUiTest {
    @get:Rule val compose = createComposeRule()
    private val portfolio = TestFixtures.portfolio()

    // ------------------------------------------------------------ controls

    @Test fun segmentedTabsAreEqualWidthAndSelectable() {
        var picked = 0
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                var selected by remember { mutableStateOf(0) }
                SegmentedTabs(listOf("Statement", "Lease", "Papers 2/3"), selected, { selected = it; picked = it }, tags = listOf("t0", "t1", "t2"))
            }
        }
        val widths = listOf("t0", "t1", "t2").map { compose.onNodeWithTag(it).fetchSemanticsNode().size.width }
        assertTrue("equal shares may differ by one physical pixel", widths.max() - widths.min() <= 1)
        compose.onNodeWithTag("t2").performClick()
        assertEquals(2, picked)
        compose.onNodeWithTag("t2").assertIsSelected()
    }

    @Test fun moneyShrinksToFitInsteadOfBeingCutOff() {
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                Box(Modifier.width(90.dp)) {
                    FitText("₹12,45,67,890", androidx.compose.material3.MaterialTheme.typography.headlineMedium,
                        androidx.compose.ui.graphics.Color.Black, Modifier.testTag("fit"))
                }
            }
        }
        compose.onNodeWithTag("fit").assertTextEquals("₹12,45,67,890")
        assertTrue("fits its box", compose.onNodeWithTag("fit").fetchSemanticsNode().size.width <= with(compose.density) { 90.dp.roundToPx() })
    }

    @Test fun searchClearButtonEmptiesTheQuery() {
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                var q by remember { mutableStateOf("") }
                SearchField(q, { q = it }, "Search", testTag = "search")
            }
        }
        compose.onNodeWithTag("search").performTextInput("Ramesh")
        compose.onNodeWithTag("search").assertTextContains("Ramesh")
        compose.onNodeWithTag("search_clear").performClick()
        compose.onNodeWithTag("search").assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
    }

    // ------------------------------------------------------------ payment: paste a reference from an SMS

    private class FakeClipboard(var text: String?) : ClipboardManager {
        override fun getText(): AnnotatedString? = text?.let { AnnotatedString(it) }
        override fun setText(annotatedString: AnnotatedString) { text = annotatedString.text }
    }

    private fun paymentState(mode: PaymentMode) = PaymentUiState(
        loading = false,
        form = PaymentForm(leaseId = 1, amountText = "18500", mode = mode, paidOn = TestFixtures.today),
        lease = portfolio.leases.getValue(1),
        choices = portfolio.activeLeases,
    )

    @Test fun pasteChipPicksTheUtrOutOfABankSms() {
        var reference: String? = null
        val clip = FakeClipboard("Rs.18500 credited by UPI ref 433512345678 on 30-11-26 -SBI")
        compose.setContent {
            CompositionLocalProvider(LocalClipboardManager provides clip) {
                TenuraTheme(sceneMotion = false) {
                    RecordPaymentForm(paymentState(PaymentMode.UPI), {}, PaymentFormActions(setReference = { reference = it }))
                }
            }
        }
        compose.onNodeWithText("Paste from SMS / UPI app").performScrollTo().performClick()
        assertEquals("433512345678", reference)
    }

    @Test fun pasteChipSaysSoWhenNothingLooksLikeAReference() {
        var reference: String? = null
        compose.setContent {
            CompositionLocalProvider(LocalClipboardManager provides FakeClipboard("see you tomorrow")) {
                TenuraTheme(sceneMotion = false) {
                    RecordPaymentForm(paymentState(PaymentMode.UPI), {}, PaymentFormActions(setReference = { reference = it }))
                }
            }
        }
        compose.onNodeWithText("Paste from SMS / UPI app").performScrollTo().performClick()
        compose.onNodeWithText("No reference in copied text").assertExists()
        assertEquals(null, reference)
    }

    @Test fun noPasteChipForCash() {
        compose.setContent {
            TenuraTheme(sceneMotion = false) { RecordPaymentForm(paymentState(PaymentMode.CASH), {}, PaymentFormActions()) }
        }
        compose.onNodeWithTag("paste_reference").assertDoesNotExist()
    }

    // ------------------------------------------------------------ add tenant: learned rent, maintenance, contacts

    @Test fun rentAndMaintenanceSuggestionsFillTheFields() {
        var form by mutableStateOf(LeaseForm(unitId = 12, startDate = TestFixtures.today))
        val defaults = SmartSuggest.LeaseDefaults(
            rentHints = listOf(SmartSuggest.RentHint("Last tenant", 15_000_00), SmartSuggest.RentHint("Similar 2BHK", 18_000_00)),
            maintenance = 1_500_00, dueDay = 10, depositMonths = 2,
        )
        var contactAsked = false
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                AddLeaseForm(
                    AddLeaseUiState(loading = false, form = form, vacantUnits = portfolio.units.filter { it.lease == null }, hasAnyUnits = true, defaults = defaults),
                    {}, {}, onChange = { change -> form = change(form) }, onStartDate = {}, onSave = {},
                    onPickContact = { contactAsked = true },
                )
            }
        }
        compose.onNodeWithTag("pick_contact").performClick()
        assertTrue(contactAsked)
        compose.onNodeWithTag("add_lease_fields").performScrollToNode(hasText("Similar 2BHK · ₹18,000"))
        compose.onNodeWithText("Similar 2BHK · ₹18,000").performScrollTo().performClick()
        assertEquals("18000", form.rent)
        compose.onNodeWithTag("add_lease_fields").performScrollToNode(hasText("Usual here · ₹1,500"))
        compose.onNodeWithText("Usual here · ₹1,500").performScrollTo().performClick()
        assertEquals("1500", form.maintenance)
    }

    // ------------------------------------------------------------ expenses: due again and vendor memory

    private val history = listOf(
        ExpenseLine(1, 1, ExpenseCategory.SALARIES, 8_000_00, LocalDate.now().minusMonths(2).withDayOfMonth(1), PaymentMode.CASH, "Watchman Suresh"),
        ExpenseLine(2, 1, ExpenseCategory.SALARIES, 8_500_00, LocalDate.now().minusMonths(1).withDayOfMonth(1), PaymentMode.CASH, "Watchman Suresh"),
        ExpenseLine(3, null, ExpenseCategory.REPAIRS, 1_200_00, LocalDate.now().minusDays(40), PaymentMode.UPI, "Raju plumber"),
    )

    @Test fun dueAgainChipFillsTheWholeExpense() {
        var form = ExpenseForm(date = LocalDate.now())
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                ExpenseSheet(ExpenseEditor(form), listOf(1L to "Residency A"), { change -> form = change(form) }, {}, {}, {}, history = history)
            }
        }
        compose.onNodeWithText("Watchman Suresh · ₹8,500").performClick()
        assertEquals("Watchman Suresh", form.vendor)
        assertEquals(ExpenseCategory.SALARIES, form.category)
        assertEquals("8500", form.amount)
        assertEquals(PaymentMode.CASH, form.mode)
        assertEquals(1L, form.propertyId)
    }

    @Test fun typingAVendorOffersPastOnesAndFillsCategory() {
        var form = ExpenseForm(date = LocalDate.now(), vendor = "ra")
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                ExpenseSheet(ExpenseEditor(form), emptyList(), { change -> form = change(form) }, {}, {}, {}, history = history)
            }
        }
        compose.onNodeWithTag("due_again").assertDoesNotExist()     // hidden once the owner starts typing a vendor
        compose.onNodeWithText("Raju plumber").performClick()
        assertEquals("Raju plumber", form.vendor)
        assertEquals(ExpenseCategory.REPAIRS, form.category)
        assertEquals("1200", form.amount)
        assertEquals(PaymentMode.UPI, form.mode)
    }
}
