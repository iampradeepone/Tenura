package com.tenura.app.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.tenura.app.TenuraApp
import com.tenura.app.data.RentRepository
import com.tenura.app.ui.dashboard.DashboardViewModel
import com.tenura.app.ui.finance.FinanceViewModel
import com.tenura.app.ui.finance.PaymentHistoryViewModel
import com.tenura.app.ui.remind.RemindAllViewModel
import com.tenura.app.ui.documents.DocumentViewerViewModel
import com.tenura.app.ui.settlement.SettlementViewModel
import com.tenura.app.ui.lease.AddLeaseViewModel
import com.tenura.app.ui.lease.EditTenancyViewModel
import com.tenura.app.ui.ledger.LedgerViewModel
import com.tenura.app.ui.payment.RecordPaymentViewModel
import com.tenura.app.ui.properties.PropertiesViewModel
import com.tenura.app.ui.receipt.ReceiptViewModel
import com.tenura.app.ui.settings.SettingsViewModel
import com.tenura.app.ui.tenants.TenantsViewModel
import com.tenura.app.ui.units.UnitsViewModel

object AppViewModelProvider {
    val Factory = viewModelFactory {
        initializer { DashboardViewModel(repository(), application().container.documents, application().container.messaging.reminders) }
        initializer { UnitsViewModel(repository()) }
        initializer { TenantsViewModel(repository()) }
        initializer { PropertiesViewModel(repository()) }
        initializer { SettingsViewModel(repository(), application().container.documents) }
        initializer { LedgerViewModel(createSavedStateHandle(), repository(), application().container.documents, application().container.messaging.reminders) }
        initializer { RecordPaymentViewModel(createSavedStateHandle(), repository()) }
        initializer { com.tenura.app.ui.payment.QuickPayViewModel(repository()) }
        initializer { ReceiptViewModel(createSavedStateHandle(), repository()) }
        initializer { AddLeaseViewModel(createSavedStateHandle(), repository()) }
        initializer { EditTenancyViewModel(createSavedStateHandle(), repository()) }
        initializer { FinanceViewModel(repository()) }
        initializer { PaymentHistoryViewModel(repository()) }
        initializer { SettlementViewModel(createSavedStateHandle(), repository()) }
        initializer { RemindAllViewModel(repository(), application().container.messaging.reminders) }
        initializer { com.tenura.app.ui.backup.DriveBackupViewModel(application()) }
        initializer { DocumentViewerViewModel(createSavedStateHandle(), repository(), application().container.documents) }
    }
}

fun CreationExtras.application(): TenuraApp =
    this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as TenuraApp

fun CreationExtras.repository(): RentRepository = application().container.repository
