package com.example.ui.executive

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.BillingCycle
import com.example.data.model.CompanySubscription
import com.example.data.model.CustomPlanQuote
import com.example.data.model.PlanTier
import com.example.domain.CompanyCalculators
import com.example.domain.CustomPlanInput
import com.example.ui.components.BadgeTone
import com.example.ui.components.CompanyCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.Amber50
import com.example.ui.theme.Amber700
import com.example.ui.theme.Emerald700
import com.example.ui.theme.Indigo50
import com.example.ui.theme.Indigo900
import com.example.ui.theme.MonoCodeSmall
import com.example.ui.theme.MonoMetricLarge
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate600
import com.example.ui.theme.Slate900

fun LazyListScope.subscriptionAndCustomPlanContent(
    currentSub: CompanySubscription?,
    savedQuotes: List<CustomPlanQuote>,
    isOwner: Boolean,
    onSelectFixedPlan: (PlanTier, BillingCycle) -> Unit,
    onSaveCustomQuote: (CustomPlanInput, submitRequest: Boolean, notes: String) -> Unit
) {
    item {
        SectionHeader("Plans & Usage-Based Pricing")
        val isDark = com.example.ui.theme.LocalCompanyOsDarkMode.current
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (isDark) com.example.ui.theme.Amber700.copy(alpha = 0.16f) else Amber50,
            border = BorderStroke(1.dp, Amber700.copy(alpha = if (isDark) 0.45f else 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                Icon(Icons.Outlined.Info, contentDescription = null, tint = if (isDark) com.example.ui.theme.GoldAccent else Amber700)
                Text(
                    "Payment gateway is intentionally deferred. No card is charged. CompanyOS stores your chosen tier limits and dynamic custom quotes securely on the free Firebase Spark tier.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    item {
        var cycle by remember { mutableStateOf(BillingCycle.fromRaw(currentSub?.billingCycle)) }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = cycle == BillingCycle.MONTHLY, onClick = { cycle = BillingCycle.MONTHLY }, label = { Text("Monthly") })
                FilterChip(selected = cycle == BillingCycle.ANNUAL, onClick = { cycle = BillingCycle.ANNUAL }, label = { Text("Annual (-15% Custom)") })
            }

            CompanyCalculators.fixedPlans.forEach { spec ->
                val isCurrent = currentSub?.planTier == spec.tier.name
                val priceMinor = if (cycle == BillingCycle.ANNUAL) spec.annualMonthlyPriceMinor else spec.monthlyPriceMinor
                CompanyCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text(spec.tier.label, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                                Text(
                                    if (priceMinor == 0L) "Free forever" else "${CompanyCalculators.formatCurrencyRef(priceMinor)}/mo ref",
                                    style = MonoMetricMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (isCurrent) {
                                StatusBadge("Active Plan", BadgeTone.EMERALD)
                            } else if (spec.tier == PlanTier.PREMIUM) {
                                StatusBadge("Best Value", BadgeTone.INDIGO)
                            }
                        }
                        spec.highlights.forEach { h ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Check, contentDescription = null, tint = Emerald700)
                                Text(h, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (isOwner && !isCurrent) {
                            Button(
                                onClick = { onSelectFixedPlan(spec.tier, cycle) },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) { Text("Select ${spec.tier.label}") }
                        }
                    }
                }
            }
        }
    }

    item {
        CustomPlanCalculatorCard(
            isOwner = isOwner,
            onSaveQuote = onSaveCustomQuote
        )
    }

    if (savedQuotes.isNotEmpty()) {
        item { SectionHeader("Saved Custom Plan Quotes") }
        items(savedQuotes, key = { it.id }) { q ->
            CompanyCard(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(14.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${q.employeeCount} staff · ${q.skuCapacity} SKUs · ${q.branchCount} branches", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Text("${CompanyCalculators.formatCurrencyRef(q.estimatedMonthlyMinor)}/mo est. (${q.billingCycle})", style = MonoCodeSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusBadge(q.status.replace("_", " "), if (q.status == "QUOTE_REQUESTED") BadgeTone.INDIGO else BadgeTone.SLATE)
                }
            }
        }
    }
}

@Composable
private fun CustomPlanCalculatorCard(
    isOwner: Boolean,
    onSaveQuote: (CustomPlanInput, submitRequest: Boolean, notes: String) -> Unit
) {
    var employees by remember { mutableFloatStateOf(120f) }
    var skus by remember { mutableFloatStateOf(10000f) }
    var branches by remember { mutableFloatStateOf(5f) }
    var invoices by remember { mutableFloatStateOf(3000f) }
    var workspaces by remember { mutableFloatStateOf(3f) }
    var auditAddon by remember { mutableStateOf(false) }
    var approvalAddon by remember { mutableStateOf(false) }
    var roleAddon by remember { mutableStateOf(false) }
    var billingCycle by remember { mutableStateOf(BillingCycle.MONTHLY) }
    var notes by remember { mutableStateOf("") }

    val input = CustomPlanInput(
        employeeCount = employees.toLong(),
        skuCapacity = skus.toLong(),
        branchCount = branches.toLong(),
        monthlyInvoiceVolume = invoices.toLong(),
        workspaceCount = workspaces.toLong(),
        extendedAuditRetention = auditAddon,
        multiLevelApprovals = approvalAddon,
        customRoleTemplates = roleAddon,
        billingCycle = billingCycle
    )
    val estimate = remember(input) { CompanyCalculators.calculateCustomPlan(input) }

    CompanyCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Custom Enterprise Plan", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                    Text("Usage-based pricing calculated live by headcount, inventory size, and scale — never a fixed fee.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                StatusBadge("Dynamic", BadgeTone.INDIGO)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = billingCycle == BillingCycle.MONTHLY, onClick = { billingCycle = BillingCycle.MONTHLY }, label = { Text("Monthly") })
                FilterChip(selected = billingCycle == BillingCycle.ANNUAL, onClick = { billingCycle = BillingCycle.ANNUAL }, label = { Text("Annual (-15%)") })
            }

            CalcSlider("Employee Seats", "${employees.toLong()} staff", employees, 25f..2500f) { employees = it }
            CalcSlider("Inventory SKU Capacity", "${skus.toLong()} SKUs", skus, 1000f..150000f) { skus = it }
            CalcSlider("Branches / Warehouses", "${branches.toLong()} locations", branches, 1f..50f) { branches = it }
            CalcSlider("Monthly Invoices", "${invoices.toLong()}/mo", invoices, 500f..50000f) { invoices = it }
            CalcSlider("Company Workspaces", "${workspaces.toLong()} companies", workspaces, 1f..25f) { workspaces = it }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            AddonRow("Extended audit retention (+$19/mo)", auditAddon) { auditAddon = it }
            AddonRow("Multi-level approval workflows (+$24/mo)", approvalAddon) { approvalAddon = it }
            AddonRow("Custom role templates (+$15/mo)", roleAddon) { roleAddon = it }

            val isDark = com.example.ui.theme.LocalCompanyOsDarkMode.current
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isDark) com.example.ui.theme.RoyalBlue600.copy(alpha = 0.18f) else Indigo50)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text("Itemized Estimate (Ref. USD — No Charge)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                estimate.items.forEach { item ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(item.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(CompanyCalculators.formatCurrencyRef(item.monthlyAmountMinor), style = MonoCodeSmall, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
                if (estimate.volumeDiscountPercent > 0L) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Volume Discount", style = MaterialTheme.typography.bodySmall, color = Emerald700)
                        Text("-${estimate.volumeDiscountPercent}%", style = MonoCodeSmall, color = Emerald700)
                    }
                }
                if (estimate.annualDiscountPercent > 0L) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Annual Billing Discount", style = MaterialTheme.typography.bodySmall, color = Emerald700)
                        Text("-${estimate.annualDiscountPercent}%", style = MonoCodeSmall, color = Emerald700)
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                    Text("Estimated Monthly", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    Text(CompanyCalculators.formatCurrencyRef(estimate.netMonthlyMinor), style = MonoMetricLarge, color = MaterialTheme.colorScheme.primary)
                }
                Text("Annualized total: ${CompanyCalculators.formatCurrencyRef(estimate.netAnnualMinor)} / yr", style = MonoCodeSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            if (isOwner) {
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Custom requirements / notes (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onSaveQuote(input, false, notes) },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("Save Draft") }
                    Button(
                        onClick = { onSaveQuote(input, true, notes) },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1.3f).height(48.dp).testTag("request_custom_plan_button")
                    ) { Text("Request Quote") }
                }
            } else {
                Text("Only the Company Owner can change plans or submit custom quotes.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun CalcSlider(label: String, valueText: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = MaterialTheme.colorScheme.onSurface)
            Text(valueText, style = MonoCodeSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.primary, activeTrackColor = MaterialTheme.colorScheme.primary)
        )
    }
}

@Composable
private fun AddonRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
