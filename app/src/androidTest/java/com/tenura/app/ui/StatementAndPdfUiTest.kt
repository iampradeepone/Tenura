package com.tenura.app.ui

import android.content.ContextWrapper
import android.content.Intent
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.core.content.IntentCompat
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.tenura.app.data.ReceiptData
import com.tenura.app.data.SettlementData
import com.tenura.app.domain.Deduction
import com.tenura.app.domain.DepositSettlement
import com.tenura.app.domain.ExpenseCategory
import com.tenura.app.domain.ExpenseLine
import com.tenura.app.domain.FinancialYear
import com.tenura.app.domain.LedgerCalculator
import com.tenura.app.domain.Money
import com.tenura.app.domain.PaymentMode
import com.tenura.app.domain.Periods
import com.tenura.app.domain.Reports
import com.tenura.app.domain.StatementView
import com.tenura.app.receipt.ExportFormat
import com.tenura.app.receipt.PdfBusiness
import com.tenura.app.receipt.ReceiptPdf
import com.tenura.app.receipt.ReportFiles
import com.tenura.app.receipt.Sharing
import com.tenura.app.ui.documents.PdfPreviewScreen
import com.tenura.app.ui.ledger.StatementFilter
import com.tenura.app.ui.ledger.StatementMonthCard
import com.tenura.app.ui.tenants.TenantRow
import com.tenura.app.ui.theme.TenuraTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import java.time.YearMonth

/** Month-grouped statement, the cleaner tenant rows, the PDFs themselves and the preview screen. */
@RunWith(AndroidJUnit4::class)
class StatementAndPdfUiTest {
    @get:Rule val compose = createComposeRule()
    private val portfolio = TestFixtures.portfolio()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val business = PdfBusiness("Lakeview Rentals", "12th Cross, Bengaluru", "98450 12345")

    private fun pageCount(file: File): Int =
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { PdfRenderer(it).use { r -> r.pageCount } }

    // ------------------------------------------------------------ statement

    @Test fun monthCardSeparatesBillsAndPayments() {
        val lease = portfolio.leases.values.first { it.payments.isNotEmpty() }
        val month = StatementView.months(lease.statement()).first { it.payments.isNotEmpty() && it.bills.isNotEmpty() }
        var toggled = false
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                StatementMonthCard(month, expanded = true, onToggle = { toggled = true }, filter = StatementFilter.ALL, onOpenReceipt = {}, onWaive = null)
            }
        }
        compose.onNodeWithText("BILLED").assertExists()
        compose.onNodeWithText("RECEIVED").assertExists()
        assertTrue(compose.onAllNodesWithTag("bill_line").fetchSemanticsNodes().isNotEmpty())
        assertTrue(compose.onAllNodesWithTag("payment_line").fetchSemanticsNodes().isNotEmpty())
        compose.onNodeWithText(com.tenura.app.domain.Periods.label(month.month)).performClick()
        assertTrue(toggled)
    }

    @Test fun billsFilterHidesPayments() {
        val lease = portfolio.leases.values.first { it.payments.isNotEmpty() }
        val month = StatementView.months(lease.statement()).first { it.payments.isNotEmpty() }
        compose.setContent {
            TenuraTheme(sceneMotion = false) {
                StatementMonthCard(month, expanded = true, onToggle = {}, filter = StatementFilter.BILLS, onOpenReceipt = {}, onWaive = null)
            }
        }
        assertEquals(0, compose.onAllNodesWithTag("payment_line").fetchSemanticsNodes().size)
    }

    // ------------------------------------------------------------ tenants list

    @Test fun tenantRowIsTwoLinesWithStatusAndPapersDot() {
        val lease = portfolio.leases.getValue(1)
        var opened = false
        compose.setContent { TenuraTheme(sceneMotion = false) { TenantRow(lease, papersMissing = true, onClick = { opened = true }) } }
        compose.onNodeWithText(lease.tenant.name).assertExists()
        compose.onNodeWithTag("papers_dot_1", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("tenant_row_1").performClick()
        assertTrue(opened)
    }

    // ------------------------------------------------------------ PDFs

    @Test fun tenantStatementPdfIsGenerated() {
        val lease = portfolio.leases.values.first { it.payments.isNotEmpty() }
        val file = ReportFiles.tenantStatement(context, business, lease, TestFixtures.today)
        assertTrue(file.length() > 1_000)
        assertTrue(pageCount(file) >= 1)
    }

    @Test fun longReportsRunOverSeveralPages() {
        val many = (1..80).map { Reports.dues(portfolio) }.flatten()
        val file = ReportFiles.dues(context, business, many, ExportFormat.PDF)
        assertTrue(pageCount(file) >= 2)
    }

    @Test fun receiptPdfIsOneA5Page() {
        val data = ReceiptData(
            1, "RCPT/2026/0042", "Lakeview Rentals", "Bengaluru", "98450 12345", TestFixtures.today, "Ramesh Kumar", "9876543210",
            "A-203", "2BHK", "Residency", "November 2026", Money.rupees(18_500), "Rupees eighteen thousand five hundred only",
            PaymentMode.UPI, "433512345678", "", Money.rupees(17_000), Money.rupees(1_500), false,
        )
        val file = ReceiptPdf.write(context, data)
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
            PdfRenderer(fd).use { r ->
                assertEquals(1, r.pageCount)
                r.openPage(0).use { p -> assertEquals(420, p.width); assertEquals(595, p.height) }
            }
        }
    }

    @SdkSuppress(minSdkVersion = 35)
    @Test fun allReportPdfExportsHaveASeparatePreparedDate() {
        val business = business.copy(
            address = "12th Cross, Jayanagar\nBengaluru 560011",
            email = "owner@example.com", pan = "ABCDE1234F",
        )
        val today = TestFixtures.today
        val year = FinancialYear(2026)
        val lease = portfolio.leases.values.first { it.payments.isNotEmpty() }
        val expenses = listOf(
            ExpenseLine(1, lease.property.id, ExpenseCategory.REPAIRS, Money.rupees(2_000), today, PaymentMode.BANK, "Local Electrical Services"),
        )
        val deductions = listOf(Deduction("Repairs and final electricity", Money.rupees(1_200)))
        val settlement = SettlementData(
            business.name, business.address, business.phone, lease.tenant.name, lease.tenant.phone,
            lease.unit.label, lease.unit.type.label, lease.property.name, lease.lease.startDate, today, today,
            DepositSettlement.compute(Money.rupees(60_000), Money.rupees(12_000), deductions),
            deductions, PaymentMode.BANK, "BANK-123", "Final account checked with tenant.",
        )
        val pdf = ExportFormat.PDF
        val files = listOf(
            ReportFiles.tenantStatement(context, business, lease, today),
            ReportFiles.settlement(context, settlement),
            ReportFiles.collection(context, business, Reports.collection(portfolio, YearMonth.from(today)), pdf),
            ReportFiles.dues(context, business, Reports.dues(portfolio), pdf),
            ReportFiles.income(context, business, Reports.income(portfolio, expenses, year.range), year, pdf),
            ReportFiles.payments(context, business, Reports.payments(portfolio, year.range), year, pdf),
            ReportFiles.expenses(context, business, expenses, { lease.property.name }, year, pdf),
            ReportFiles.dues(context, business, emptyList(), pdf).let { file ->
                file.copyTo(File(file.parentFile, "Dues-empty.pdf"), overwrite = true)
            },
        )
        // Both dues runs use the same default export name. Regenerate the populated report for inspection.
        ReportFiles.dues(context, business, Reports.dues(portfolio), pdf)
        val date = Periods.dateLabel(LocalDate.now())
        files.forEach { file ->
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                PdfRenderer(fd).use { renderer ->
                    renderer.openPage(0).use { page ->
                        val label = page.searchText("Prepared on").flatMap { it.bounds }.first()
                        val printedDate = page.searchText(date).flatMap { it.bounds }
                            .first { it.left > page.width * 0.65f && it.top < 95f }
                        assertTrue(file.name, printedDate.top > label.bottom)
                        assertEquals(file.name, label.right, printedDate.right, 3f)
                        val expected = when {
                            file.name.startsWith("Statement-") -> "Closing balance"
                            file.name.startsWith("Payments-") -> "Total received"
                            file.name == "Dues-list.pdf" -> "Days"
                            file.name == "Dues-empty.pdf" -> "Nothing to show for this period"
                            else -> null
                        }
                        if (expected != null) {
                            val characters = page.textContents.joinToString("") { it.text }.filterNot(Char::isWhitespace)
                            assertTrue(file.name, characters.contains(expected.filterNot(Char::isWhitespace)))
                        }
                    }
                }
            }
        }
    }

    @Test fun brandedPaymentImageContainsTheExactUpiRequest() {
        val uri = com.tenura.app.domain.Upi.payUri("owner@upi", "Lakeview Rentals", Money.rupees(12_500), "Rent A-203")
        val file = com.tenura.app.receipt.PaymentRequestImage.write(
            context, uri, "owner@upi", "Lakeview Rentals", "Ramesh Kumar", "A-203", "Rent for November 2026", Money.rupees(12_500),
        )
        val bitmap = android.graphics.BitmapFactory.decodeFile(file.path)
        try {
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            val image = com.google.zxing.RGBLuminanceSource(bitmap.width, bitmap.height, pixels)
            val qr = com.google.zxing.BinaryBitmap(com.google.zxing.common.HybridBinarizer(image))
            assertEquals(uri, com.google.zxing.qrcode.QRCodeReader().decode(qr).text)

            var opened: Intent? = null
            val recordingContext = object : ContextWrapper(context) {
                override fun startActivity(intent: Intent) { opened = intent }
            }
            Sharing.openUpi(recordingContext, uri)
            assertEquals(Intent.ACTION_VIEW, opened?.action)
            assertEquals(uri, opened?.dataString)

            val caption = "Hi Ramesh, rent is pending.\n$uri"
            Sharing.shareFile(recordingContext, file, "image/png", caption, "Share rent reminder", "com.whatsapp")
            val chooser = checkNotNull(opened)
            assertEquals(Intent.ACTION_CHOOSER, chooser.action)
            val send = checkNotNull(IntentCompat.getParcelableExtra(chooser, Intent.EXTRA_INTENT, Intent::class.java))
            assertEquals(Intent.ACTION_SEND, send.action)
            assertEquals("com.whatsapp", send.`package`)
            assertEquals("image/png", send.type)
            assertEquals(caption, send.getStringExtra(Intent.EXTRA_TEXT))
            assertEquals("content", send.clipData?.getItemAt(0)?.uri?.scheme)
            assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        } finally {
            bitmap.recycle()
            file.delete()
        }
    }

    @Test fun previewShowsPagesAndActions() {
        val lease = portfolio.leases.values.first { it.payments.isNotEmpty() }
        val file = ReportFiles.tenantStatement(context, business, lease, TestFixtures.today)
        compose.setContent { TenuraTheme(sceneMotion = false) { PdfPreviewScreen(file.absolutePath, "Statement", "", onBack = {}) } }
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("pdf_preview_pages").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("pdf_share").assertExists()
        compose.onNodeWithTag("pdf_save").assertExists()
        compose.onNodeWithTag("pdf_print").assertExists()
        compose.onNodeWithText("Statement").assertExists()
    }
}
