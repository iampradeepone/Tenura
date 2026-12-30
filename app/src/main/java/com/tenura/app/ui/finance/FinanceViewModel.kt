package com.tenura.app.ui.finance

import com.tenura.app.ui.components.UndoCenter
import com.tenura.app.domain.YearOverYear
import com.tenura.app.domain.YearComparison
import com.tenura.app.data.letterheadAddress
import com.tenura.app.data.documentName
import com.tenura.app.domain.BusinessProfile
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tenura.app.data.RentException
import com.tenura.app.data.RentRepository
import com.tenura.app.domain.CollectionReport
import com.tenura.app.domain.DueRow
import com.tenura.app.domain.ExpenseField
import com.tenura.app.domain.ExpenseForm
import com.tenura.app.domain.ExpenseLine
import com.tenura.app.domain.ExpenseValidator
import com.tenura.app.domain.FinancialYear
import com.tenura.app.domain.HousePropertyIncome
import com.tenura.app.domain.IncomeStatement
import com.tenura.app.domain.Money
import com.tenura.app.domain.PaymentRow
import com.tenura.app.domain.Portfolio
import com.tenura.app.domain.PropertyInfo
import com.tenura.app.domain.Reports
import com.tenura.app.receipt.PdfBusiness
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

enum class FinanceTab(val label: String) { OVERVIEW("Overview"), EXPENSES("Expenses"), REPORTS("Reports") }

data class FinanceUiState(
    val loading: Boolean = true,
    val year: FinancialYear = FinancialYear.of(LocalDate.now()),
    val statement: IncomeStatement? = null,
    val houseProperty: HousePropertyIncome? = null,
    val properties: List<PropertyInfo> = emptyList(),
    /** Expenses in the selected year, newest first. */
    val expenses: List<ExpenseLine> = emptyList(),
    /** Every expense ever recorded: what the expense form learns vendors and monthly bills from. */
    val allExpenses: List<ExpenseLine> = emptyList(),
    val collectionMonth: YearMonth = YearMonth.now(),
    val collection: CollectionReport? = null,
    val dues: List<DueRow> = emptyList(),
    val payments: List<PaymentRow> = emptyList(),
    val business: PdfBusiness = PdfBusiness(BusinessProfile.NAME_PLACEHOLDER, "", ""),
    /** This year vs last: the whole portfolio first, then each property (largest first). */
    val comparison: List<Pair<Long?, YearComparison>> = emptyList(),
) {
    fun propertyName(id: Long?): String = properties.firstOrNull { it.id == id }?.name ?: "General"
}

/** Expense being added or edited in the sheet. */
data class ExpenseEditor(
    val form: ExpenseForm,
    val errors: Map<ExpenseField, String> = emptyMap(),
    val saving: Boolean = false,
    /** The form as it was opened. */
    val original: ExpenseForm = form,
) {
    val changed: Boolean get() = form != original
    val isNew: Boolean get() = form.id == 0L
}

class FinanceViewModel(private val repository: RentRepository, private val today: () -> LocalDate = { LocalDate.now() }) : ViewModel() {

    private val year = MutableStateFlow(FinancialYear.of(today()))
    private val month = MutableStateFlow(YearMonth.from(today()))

    private val _editor = MutableStateFlow<ExpenseEditor?>(null)
    val editor: StateFlow<ExpenseEditor?> = _editor.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    val state: StateFlow<FinanceUiState> = combine(repository.portfolio, repository.expenses, repository.settings, year, month) { portfolio, expenses, settings, fy, ym ->
        build(portfolio, expenses, fy, ym, PdfBusiness(settings.documentName, settings.letterheadAddress, settings.phone, settings.email, settings.ownerPan), today())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FinanceUiState())

    fun previousYear() = year.update { it.previous() }
    fun nextYear() = year.update { if (it.next().start.isAfter(today())) it else it.next() }
    fun previousMonth() = month.update { it.minusMonths(1) }
    fun nextMonth() = month.update { if (it.plusMonths(1).isAfter(YearMonth.from(today()))) it else it.plusMonths(1) }

    // ------------------------------------------------------------ expenses

    fun startExpense(propertyId: Long? = null) {
        _editor.value = ExpenseEditor(ExpenseForm(propertyId = propertyId, date = today()))
    }

    fun editExpense(expense: ExpenseLine) {
        _editor.value = ExpenseEditor(
            ExpenseForm(expense.id, expense.propertyId, expense.category, Money.toInputText(expense.amount), expense.date, expense.mode, expense.vendor, expense.note)
        )
    }

    fun updateExpense(transform: (ExpenseForm) -> ExpenseForm) = _editor.update { e ->
        e?.let { val f = transform(it.form); it.copy(form = f, errors = it.errors.filterKeys { k -> fieldValue(it.form, k) == fieldValue(f, k) }) }
    }

    private fun fieldValue(f: ExpenseForm, field: ExpenseField): Any? = when (field) {
        ExpenseField.CATEGORY -> f.category
        ExpenseField.AMOUNT -> f.amount
        ExpenseField.DATE -> f.date
    }

    fun closeEditor() { _editor.value = null }

    fun saveExpense() {
        val current = _editor.value ?: return
        if (current.saving) return
        when (val r = ExpenseValidator.validate(current.form, today())) {
            is ExpenseValidator.Result.Invalid -> _editor.value = current.copy(errors = r.errors)
            is ExpenseValidator.Result.Ok -> {
                _editor.value = current.copy(saving = true)
                viewModelScope.launch {
                    try {
                        repository.saveExpense(r.expense)
                        _editor.value = null
                        _message.value = if (current.isNew) "Expense added" else "Expense updated"
                    } catch (e: RentException) {
                        _editor.value = current.copy(saving = false)
                        _message.value = e.message
                    }
                }
            }
        }
    }

    /** Deletes at once; the app-wide bar offers Undo for a few seconds instead of asking "Are you sure?" first. */
    fun deleteExpense(id: Long) {
        viewModelScope.launch {
            try {
                val removed = repository.deleteExpense(id)
                _editor.value = null
                UndoCenter.offer("Expense deleted", "Expense restored") { repository.restoreExpense(removed) }
            } catch (e: RentException) { _message.value = e.message }
        }
    }

    fun showMessage(text: String) { _message.value = text }
    fun clearMessage() { _message.value = null }

    companion object {
        fun build(portfolio: Portfolio, expenses: List<ExpenseLine>, fy: FinancialYear, month: YearMonth, business: PdfBusiness, today: LocalDate = LocalDate.now()): FinanceUiState {
            val statement = Reports.income(portfolio, expenses, fy.range)
            return FinanceUiState(
                loading = false,
                year = fy,
                statement = statement,
                houseProperty = Reports.houseProperty(statement),
                properties = portfolio.properties,
                expenses = expenses.filter { it.date in fy.range }.sortedWith(compareByDescending<ExpenseLine> { it.date }.thenByDescending { it.id }),
                allExpenses = expenses,
                collectionMonth = month,
                collection = Reports.collection(portfolio, month),
                dues = Reports.dues(portfolio),
                payments = Reports.payments(portfolio, fy.range),
                business = business,
                comparison = YearOverYear.compare(portfolio, fy, today),
            )
        }
    }
}
