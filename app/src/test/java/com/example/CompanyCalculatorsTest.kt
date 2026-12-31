package com.example

import com.example.data.model.BillingCycle
import com.example.data.model.OperatingMode
import com.example.data.model.TaxRegime
import com.example.domain.CompanyCalculators
import com.example.domain.CustomPlanInput
import com.example.domain.InvoiceLineDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompanyCalculatorsTest {

    @Test
    fun gstIntraStateSplitsCgstAndSgstEvenly() {
        val totals = CompanyCalculators.calculateInvoiceTotals(
            lines = listOf(InvoiceLineDraft(quantity = 2, unitPriceMinor = 100_000, discountMinor = 0, taxRateBps = 1800)),
            taxRegime = TaxRegime.GST,
            interStateGst = false
        )
        assertEquals(200_000L, totals.subtotalMinor)
        assertEquals(36_000L, totals.taxMinor)
        assertEquals(18_000L, totals.cgstMinor)
        assertEquals(18_000L, totals.sgstMinor)
        assertEquals(0L, totals.igstMinor)
        assertEquals(236_000L, totals.grandTotalMinor)
    }

    @Test
    fun gstInterStateAppliesFullIgst() {
        val totals = CompanyCalculators.calculateInvoiceTotals(
            lines = listOf(InvoiceLineDraft(quantity = 1, unitPriceMinor = 100_000, discountMinor = 10_000, taxRateBps = 1800)),
            taxRegime = TaxRegime.GST,
            interStateGst = true
        )
        assertEquals(90_000L * 18 / 100, totals.igstMinor)
        assertEquals(0L, totals.cgstMinor)
        assertEquals(0L, totals.sgstMinor)
        assertEquals(106_200L, totals.grandTotalMinor)
    }

    @Test
    fun customPlanScalesWithEmployeesAndInventorySkus() {
        val small = CompanyCalculators.calculateCustomPlan(
            CustomPlanInput(employeeCount = 50, skuCapacity = 2_000, branchCount = 2, monthlyInvoiceVolume = 1_000, workspaceCount = 1)
        )
        val large = CompanyCalculators.calculateCustomPlan(
            CustomPlanInput(
                employeeCount = 500, skuCapacity = 50_000, branchCount = 10,
                monthlyInvoiceVolume = 10_000, workspaceCount = 5,
                extendedAuditRetention = true, billingCycle = BillingCycle.ANNUAL
            )
        )
        assertTrue(large.grossMonthlyMinor > small.grossMonthlyMinor)
        assertEquals(10L, large.volumeDiscountPercent)
        assertEquals(15L, large.annualDiscountPercent)
        assertEquals(large.netMonthlyMinor * 12L, large.netAnnualMinor)
    }

    @Test
    fun categoryRecommendsExpectedOperatingMode() {
        assertEquals(OperatingMode.RETAIL_POS, CompanyCalculators.recommendOperatingMode("General Store / Kirana"))
        assertEquals(OperatingMode.RETAIL_POS, CompanyCalculators.recommendOperatingMode("Medical / Pharmacy"))
        assertEquals(OperatingMode.COMMERCE, CompanyCalculators.recommendOperatingMode("Retail & Wholesale"))
        assertEquals(OperatingMode.SERVICES, CompanyCalculators.recommendOperatingMode("Services & Agency"))
        assertEquals(OperatingMode.MANUFACTURING, CompanyCalculators.recommendOperatingMode("Manufacturing & Distribution"))
        assertEquals("walk_in", CompanyCalculators.WALK_IN_CUSTOMER_ID)
    }

    @Test
    fun employeeRoleStartsWithZeroAdminPermissions() {
        val emp = CompanyCalculators.defaultRoleConfigs("co_1").first { it.roleKey == "EMPLOYEE" }
        assertEquals(false, emp.financialDataRead)
        assertEquals(false, emp.payrollRead)
        assertEquals(false, emp.inventoryRead)
        assertEquals(false, emp.invoicesRead)
        assertEquals(false, emp.settingsWrite)
    }

    @Test
    fun barcodeScanningEnabledOnlyForRelevantBusinessesAndModes() {
        assertTrue(CompanyCalculators.supportsBarcodeScanning("General Store / Kirana", OperatingMode.RETAIL_POS))
        assertTrue(CompanyCalculators.supportsBarcodeScanning("Medical / Pharmacy", OperatingMode.RETAIL_POS))
        assertTrue(CompanyCalculators.supportsBarcodeScanning("Retail & Wholesale", OperatingMode.COMMERCE))
        assertTrue(CompanyCalculators.supportsBarcodeScanning("Manufacturing & Distribution", OperatingMode.MANUFACTURING))
        assertTrue(CompanyCalculators.supportsBarcodeScanning("Hospitality & Food", OperatingMode.BALANCED))

        assertFalse(CompanyCalculators.supportsBarcodeScanning("Services & Agency", OperatingMode.SERVICES))
        assertFalse(CompanyCalculators.supportsBarcodeScanning("Technology & SaaS", OperatingMode.SERVICES))
        assertFalse(CompanyCalculators.supportsBarcodeScanning("Healthcare & Clinic", OperatingMode.SERVICES))
        assertFalse(CompanyCalculators.supportsBarcodeScanning("Other", OperatingMode.BALANCED))

        // Explicit mode switch overrides service category
        assertTrue(CompanyCalculators.supportsBarcodeScanning("Services & Agency", OperatingMode.RETAIL_POS))
    }

    @Test
    fun barcodeNormalizationCleansWhitespaceAndCase() {
        assertEquals("8901234567890", CompanyCalculators.normalizeScannedBarcode("  8901 2345 67890 \n"))
        assertEquals("MED-ABC-99", CompanyCalculators.normalizeScannedBarcode("med-abc-99"))
        assertEquals(60, CompanyCalculators.normalizeScannedBarcode("a".repeat(90)).length)
    }
}
