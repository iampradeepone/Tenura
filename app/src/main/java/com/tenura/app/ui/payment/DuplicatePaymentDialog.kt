package com.tenura.app.ui.payment

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.tenura.app.data.PaymentEntity
import com.tenura.app.domain.Money
import com.tenura.app.domain.Periods
import com.tenura.app.ui.components.AppSheet
import com.tenura.app.ui.components.LinkButton
import com.tenura.app.ui.theme.Brand
import java.time.LocalDate

data class PaymentWarning(
    val existing: PaymentEntity,
    /** True: the UPI or bank reference was used before. False: same tenant, amount and day. */
    val sameReference: Boolean = true,
    val recordAnyway: () -> Unit,
)

/** Possible double entry. Going back is the main button, because recording twice is the costly mistake. */
@Composable
fun DuplicatePaymentDialog(warning: PaymentWarning?, onDismiss: () -> Unit) {
    val existing = warning?.existing ?: return
    val amount = Money.format(existing.amountPaise)
    val date = Periods.dateLabel(LocalDate.ofEpochDay(existing.paidOnEpochDay))
    AppSheet(
        onDismiss = onDismiss,
        title = if (warning.sameReference) "Reference already recorded" else "Same payment again?",
        primaryLabel = "Go back",
        onPrimary = onDismiss,
        secondaryLabel = null,
    ) {
        Text(
            if (warning.sameReference) "Receipt ${existing.receiptNo} already uses this reference for $amount on $date. Check the reference before recording another payment."
            else "Receipt ${existing.receiptNo} already records $amount from this tenant on $date. Record it again only if they paid twice.",
            style = MaterialTheme.typography.bodyLarge, color = Brand.Muted,
        )
        LinkButton("Record anyway", warning.recordAnyway, Modifier.fillMaxWidth())
    }
}
