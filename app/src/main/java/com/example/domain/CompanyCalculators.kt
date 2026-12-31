package com.example.domain

import com.example.data.model.BillingCycle
import com.example.data.model.CompanyRole
import com.example.data.model.OperatingMode
import com.example.data.model.PlanTier
import com.example.data.model.RoleConfig
import com.example.data.model.TaxRegime
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToLong

data class InvoiceLineDraft(
    val productId: String = "",
    val description: String = "",
    val sku: String = "",
    val quantity: Long = 1L,
    val unitPriceMinor: Long = 0L,
    val discountMinor: Long = 0L,
    val taxRateBps: Long = 0L
)

data class InvoiceTotals(
    val subtotalMinor: Long,
    val discountMinor: Long,
    val cgstMinor: Long,
    val sgstMinor: Long,
    val igstMinor: Long,
    val taxMinor: Long,
    val grandTotalMinor: Long,
    val lineTotalsMinor: List<Long>
)

data class FixedPlanSpec(
    val tier: PlanTier,
    val monthlyPriceMinor: Long,
    val annualMonthlyPriceMinor: Long,
    val maxEmployees: Long,
    val maxProducts: Long,
    val maxBranches: Long,
    val maxMonthlyInvoices: Long,
    val maxWorkspaces: Long,
    val highlights: List<String>
)

data class CustomPlanInput(
    val employeeCount: Long = 50L,
    val skuCapacity: Long = 5000L,
    val branchCount: Long = 3L,
    val monthlyInvoiceVolume: Long = 1000L,
    val workspaceCount: Long = 2L,
    val extendedAuditRetention: Boolean = false,
    val multiLevelApprovals: Boolean = false,
    val customRoleTemplates: Boolean = false,
    val billingCycle: BillingCycle = BillingCycle.MONTHLY
)

data class CustomPlanLineItem(
    val label: String,
    val detail: String,
    val monthlyAmountMinor: Long
)

data class CustomPlanEstimate(
    val items: List<CustomPlanLineItem>,
    val grossMonthlyMinor: Long,
    val volumeDiscountPercent: Long,
    val netMonthlyMinor: Long,
    val annualDiscountPercent: Long,
    val netAnnualMinor: Long
)

object CompanyCalculators {

    const val WALK_IN_CUSTOMER_ID = "walk_in"

    val businessCategories = listOf(
        "General Store / Kirana",
        "Medical / Pharmacy",
        "Retail & Wholesale",
        "Services & Agency",
        "Manufacturing & Distribution",
        "Technology & SaaS",
        "Healthcare & Clinic",
        "Hospitality & Food",
        "Construction & Trades",
        "Other"
    )

    val supportedCurrencies = listOf(
        Triple("INR", "₹", "Indian Rupee"),
        Triple("USD", "$", "US Dollar"),
        Triple("EUR", "€", "Euro"),
        Triple("GBP", "£", "British Pound"),
        Triple("AED", "AED", "UAE Dirham"),
        Triple("SGD", "S$", "Singapore Dollar")
    )

    fun recommendOperatingMode(category: String): OperatingMode = when {
        category.contains("General Store", ignoreCase = true) -> OperatingMode.RETAIL_POS
        category.contains("Kirana", ignoreCase = true) -> OperatingMode.RETAIL_POS
        category.contains("Medical", ignoreCase = true) -> OperatingMode.RETAIL_POS
        category.contains("Pharmacy", ignoreCase = true) -> OperatingMode.RETAIL_POS
        category.contains("Retail", ignoreCase = true) -> OperatingMode.COMMERCE
        category.contains("Hospitality", ignoreCase = true) -> OperatingMode.COMMERCE
        category.contains("Manufacturing", ignoreCase = true) -> OperatingMode.MANUFACTURING
        category.contains("Construction", ignoreCase = true) -> OperatingMode.MANUFACTURING
        category.contains("Services", ignoreCase = true) -> OperatingMode.SERVICES
        category.contains("Technology", ignoreCase = true) -> OperatingMode.SERVICES
        category.contains("Healthcare", ignoreCase = true) -> OperatingMode.SERVICES
        else -> OperatingMode.BALANCED
    }

    /**
     * Enables barcode scanning for inventory- and product-heavy business categories or operating modes
     * (General Store / Kirana, Medical / Pharmacy, Retail & Wholesale, Manufacturing, Hospitality & Food).
     * Pure service/software workspaces can opt in anytime by switching Operating Mode in Settings.
     */
    fun supportsBarcodeScanning(category: String, operatingMode: OperatingMode): Boolean {
        if (operatingMode == OperatingMode.RETAIL_POS ||
            operatingMode == OperatingMode.COMMERCE ||
            operatingMode == OperatingMode.MANUFACTURING
        ) {
            return true
        }
        val cat = category.lowercase(Locale.ROOT)
        return listOf(
            "general store", "kirana", "medical", "pharmacy", "retail",
            "wholesale", "manufacturing", "distribution", "hospitality",
            "food", "grocery", "supermarket", "hardware"
        ).any { cat.contains(it) }
    }

    fun normalizeScannedBarcode(raw: String): String =
        raw.trim()
            .replace(Regex("\\s+"), "")
            .uppercase(Locale.ROOT)
            .take(60)

    /**
     * Exact minor-unit invoice math avoiding floating-point rounding drift.
     * taxRateBps: 1800 = 18.00%
     */
    fun calculateInvoiceTotals(
        lines: List<InvoiceLineDraft>,
        taxRegime: TaxRegime,
        interStateGst: Boolean
    ): InvoiceTotals {
        var subtotal = 0L
        var discountTotal = 0L
        var cgst = 0L
        var sgst = 0L
        var igst = 0L
        var totalTax = 0L
        val lineTotals = mutableListOf<Long>()

        for (line in lines) {
            val safeQty = max(0L, line.quantity)
            val lineGross = safeQty * max(0L, line.unitPriceMinor)
            val lineDiscount = line.discountMinor.coerceIn(0L, lineGross)
            val taxable = lineGross - lineDiscount
            val rate = if (taxRegime == TaxRegime.NONE) 0L else line.taxRateBps.coerceIn(0L, 5000L)
            val lineTax = (taxable * rate) / 10_000L

            when (taxRegime) {
                TaxRegime.GST -> {
                    if (interStateGst) {
                        igst += lineTax
                    } else {
                        val half = lineTax / 2L
                        cgst += half
                        sgst += (lineTax - half)
                    }
                }
                TaxRegime.SALES_TAX, TaxRegime.VAT -> Unit
                TaxRegime.NONE -> Unit
            }

            subtotal += lineGross
            discountTotal += lineDiscount
            totalTax += lineTax
            lineTotals += (taxable + lineTax)
        }

        val grand = (subtotal - discountTotal) + totalTax
        return InvoiceTotals(
            subtotalMinor = subtotal,
            discountMinor = discountTotal,
            cgstMinor = cgst,
            sgstMinor = sgst,
            igstMinor = igst,
            taxMinor = totalTax,
            grandTotalMinor = grand,
            lineTotalsMinor = lineTotals
        )
    }

    /**
     * Fixed subscription catalog (amounts expressed in USD-equivalent minor cents for transparent reference;
     * live payment gateway is intentionally deferred). Pro & Premium stay closely priced with Premium offering stronger limits.
     */
    val fixedPlans: List<FixedPlanSpec> = listOf(
        FixedPlanSpec(
            tier = PlanTier.FREE,
            monthlyPriceMinor = 0L,
            annualMonthlyPriceMinor = 0L,
            maxEmployees = 5L,
            maxProducts = 100L,
            maxBranches = 1L,
            maxMonthlyInvoices = 50L,
            maxWorkspaces = 1L,
            highlights = listOf(
                "1 company workspace & Employee Portal",
                "Up to 5 employees & 100 SKUs",
                "50 invoices/month with PDF export",
                "Core tasks, attendance & audit log"
            )
        ),
        FixedPlanSpec(
            tier = PlanTier.PRO,
            monthlyPriceMinor = 2900L,
            annualMonthlyPriceMinor = 2400L,
            maxEmployees = 25L,
            maxProducts = 1500L,
            maxBranches = 3L,
            maxMonthlyInvoices = 500L,
            maxWorkspaces = 3L,
            highlights = listOf(
                "Up to 3 companies & 25 employees",
                "1,500 SKUs & low-stock alerts",
                "500 GST/tax invoices per month",
                "Payroll runs, leave & finance ledger"
            )
        ),
        FixedPlanSpec(
            tier = PlanTier.PREMIUM,
            monthlyPriceMinor = 3900L,
            annualMonthlyPriceMinor = 3200L,
            maxEmployees = 75L,
            maxProducts = 10000L,
            maxBranches = 10L,
            maxMonthlyInvoices = 3000L,
            maxWorkspaces = 10L,
            highlights = listOf(
                "Up to 10 companies & 75 employees",
                "10,000 SKUs & 10 branches",
                "3,000 invoices/month & full reports",
                "Configurable RBAC & priority limits"
            )
        )
    )

    /**
     * Dynamic usage-based pricing calculator for large companies (no fixed enterprise fee).
     * All unit rates in reference minor units (cents):
     * - Base platform fee: $49/mo
     * - Employee seat rate: $2.50/seat (20% lower past 200 seats, 35% lower past 1000 seats)
     * - Inventory SKU blocks: $6 per 1,000 SKUs
     * - Warehouse/branch locations: $12 per branch
     * - Monthly invoice volume blocks: $5 per 1,000 invoices
     * - Extra company workspaces: $8 per workspace beyond the first
     * - Add-ons: Audit retention ($19), Multi-level approvals ($24), Custom role templates ($15)
     */
    fun calculateCustomPlan(input: CustomPlanInput): CustomPlanEstimate {
        val employees = input.employeeCount.coerceIn(1L, 50_000L)
        val skus = input.skuCapacity.coerceIn(100L, 1_000_000L)
        val branches = input.branchCount.coerceIn(1L, 1_000L)
        val invoices = input.monthlyInvoiceVolume.coerceIn(100L, 500_000L)
        val workspaces = input.workspaceCount.coerceIn(1L, 500L)

        val baseFee = 4900L

        val empTier1 = employees.coerceAtMost(200L) * 250L
        val empTier2 = (employees - 200L).coerceIn(0L, 800L) * 200L
        val empTier3 = (employees - 1000L).coerceAtLeast(0L) * 160L
        val empCost = empTier1 + empTier2 + empTier3

        val skuBlocks = (skus + 999L) / 1000L
        val skuCost = skuBlocks * 600L

        val branchCost = branches * 1200L

        val invoiceBlocks = (invoices + 999L) / 1000L
        val invoiceCost = invoiceBlocks * 500L

        val extraWorkspaces = (workspaces - 1L).coerceAtLeast(0L)
        val workspaceCost = extraWorkspaces * 800L

        val items = mutableListOf(
            CustomPlanLineItem("Enterprise platform base", "Isolated tenants & Employee Portal", baseFee),
            CustomPlanLineItem("Employee seats", "$employees active staff seats (tiered)", empCost),
            CustomPlanLineItem("Inventory SKU capacity", "$skus SKUs ($skuBlocks × 1k blocks)", skuCost),
            CustomPlanLineItem("Branches / warehouses", "$branches active locations", branchCost),
            CustomPlanLineItem("Invoice throughput", "$invoices/mo ($invoiceBlocks × 1k blocks)", invoiceCost)
        )
        if (extraWorkspaces > 0L) {
            items += CustomPlanLineItem("Extra company workspaces", "$extraWorkspaces additional companies", workspaceCost)
        }
        if (input.extendedAuditRetention) {
            items += CustomPlanLineItem("Extended audit retention", "Multi-year immutable compliance logs", 1900L)
        }
        if (input.multiLevelApprovals) {
            items += CustomPlanLineItem("Multi-level approvals", "Department & finance sign-off gates", 2400L)
        }
        if (input.customRoleTemplates) {
            items += CustomPlanLineItem("Custom role templates", "Tailored permission presets across entities", 1500L)
        }

        val grossMonthly = items.sumOf { it.monthlyAmountMinor }

        val volumeDiscountPct = when {
            employees >= 1000L || skus >= 100_000L -> 15L
            employees >= 250L || skus >= 25_000L -> 10L
            employees >= 100L || skus >= 10_000L -> 5L
            else -> 0L
        }

        val afterVolume = grossMonthly - ((grossMonthly * volumeDiscountPct) / 100L)
        val annualDiscountPct = if (input.billingCycle == BillingCycle.ANNUAL) 15L else 0L
        val effectiveMonthly = afterVolume - ((afterVolume * annualDiscountPct) / 100L)
        val annualTotal = effectiveMonthly * 12L

        return CustomPlanEstimate(
            items = items,
            grossMonthlyMinor = grossMonthly,
            volumeDiscountPercent = volumeDiscountPct,
            netMonthlyMinor = effectiveMonthly,
            annualDiscountPercent = annualDiscountPct,
            netAnnualMinor = annualTotal
        )
    }

    fun formatMinor(amountMinor: Long, currencySymbol: String = "₹", currencyCode: String = "INR"): String {
        val major = amountMinor / 100.0
        return try {
            val nf = NumberFormat.getNumberInstance(if (currencyCode == "INR") Locale.forLanguageTag("en-IN") else Locale.US)
            nf.minimumFractionDigits = 2
            nf.maximumFractionDigits = 2
            "$currencySymbol${nf.format(major)}"
        } catch (_: Exception) {
            "$currencySymbol${String.format(Locale.US, "%.2f", major)}"
        }
    }

    fun formatCurrencyRef(amountMinor: Long, currencyCode: String = "USD"): String = try {
        val fmt = NumberFormat.getCurrencyInstance(Locale.US)
        fmt.currency = Currency.getInstance(currencyCode)
        fmt.format(amountMinor / 100.0)
    } catch (_: Exception) {
        "$${String.format(Locale.US, "%.2f", amountMinor / 100.0)}"
    }

    fun parseMajorToMinor(raw: String): Long {
        val cleaned = raw.trim().replace(",", "")
        if (cleaned.isEmpty()) return 0L
        val parsed = cleaned.toDoubleOrNull() ?: return 0L
        return max(0L, (parsed * 100.0).roundToLong())
    }

    fun defaultRoleConfigs(companyId: String): List<RoleConfig> = listOf(
        RoleConfig(
            companyId = companyId,
            roleKey = CompanyRole.OWNER.name,
            label = "Owner",
            financialDataRead = true, financialDataWrite = true,
            employeesRead = true, employeesWrite = true,
            payrollRead = true, payrollWrite = true,
            inventoryRead = true, inventoryWrite = true,
            invoicesRead = true, invoicesWrite = true,
            reportsRead = true, settingsWrite = true
        ),
        RoleConfig(
            companyId = companyId,
            roleKey = CompanyRole.ADMINISTRATOR.name,
            label = "Administrator",
            financialDataRead = true, financialDataWrite = true,
            employeesRead = true, employeesWrite = true,
            payrollRead = true, payrollWrite = false,
            inventoryRead = true, inventoryWrite = true,
            invoicesRead = true, invoicesWrite = true,
            reportsRead = true, settingsWrite = true
        ),
        RoleConfig(
            companyId = companyId,
            roleKey = CompanyRole.MANAGER.name,
            label = "Manager",
            financialDataRead = false, financialDataWrite = false,
            employeesRead = true, employeesWrite = true,
            payrollRead = false, payrollWrite = false,
            inventoryRead = true, inventoryWrite = true,
            invoicesRead = true, invoicesWrite = true,
            reportsRead = true, settingsWrite = false
        ),
        // Employee role strictly isolated: ZERO access to admin/finance/inventory/payroll/settings
        RoleConfig(
            companyId = companyId,
            roleKey = CompanyRole.EMPLOYEE.name,
            label = "Employee",
            financialDataRead = false, financialDataWrite = false,
            employeesRead = false, employeesWrite = false,
            payrollRead = false, payrollWrite = false,
            inventoryRead = false, inventoryWrite = false,
            invoicesRead = false, invoicesWrite = false,
            reportsRead = false, settingsWrite = false
        )
    )
}
