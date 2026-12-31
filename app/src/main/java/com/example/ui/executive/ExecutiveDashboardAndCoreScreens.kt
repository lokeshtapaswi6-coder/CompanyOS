package com.example.ui.executive

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.firebase.OperationsRepository
import com.example.data.model.AuditLog
import com.example.data.model.BusinessTask
import com.example.data.model.Company
import com.example.data.model.CompanyRole
import com.example.data.model.Employee
import com.example.data.model.Expense
import com.example.data.model.FinancialTransaction
import com.example.data.model.Invoice
import com.example.data.model.InvoiceStatus
import com.example.data.model.LeaveRequest
import com.example.data.model.LeaveStatus
import com.example.data.model.OperatingMode
import com.example.data.model.Product
import com.example.data.model.RoleConfig
import com.example.data.model.TaskStatus
import com.example.data.model.TaxRegime
import com.example.domain.CompanyCalculators
import com.example.ui.components.BadgeTone
import com.example.ui.components.CashFlowTrendCard
import com.example.ui.components.CompanyCard
import com.example.ui.components.DonutRingCard
import com.example.ui.components.DonutSegment
import com.example.ui.components.EmptyModuleState
import com.example.ui.components.HeroBannerCard
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.MetricProgressRow
import com.example.ui.components.PastelActionTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.Amber700
import com.example.ui.theme.Crimson50
import com.example.ui.theme.Crimson500
import com.example.ui.theme.Crimson700
import com.example.ui.theme.Cyan50
import com.example.ui.theme.Cyan700
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.Emerald50
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Emerald700
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.Indigo50
import com.example.ui.theme.LocalCompanyOsDarkMode
import com.example.ui.theme.MonoCodeSmall
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.Orange50
import com.example.ui.theme.Orange500
import com.example.ui.theme.Orange700
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBlue500
import com.example.ui.theme.RoyalBlue600
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate600
import com.example.ui.theme.Slate900
import com.example.ui.theme.Teal50
import com.example.ui.theme.Teal700
import com.example.ui.theme.Violet50
import com.example.ui.theme.Violet500
import com.example.ui.theme.Violet700

fun LazyListScope.dashboardContent(
    company: Company?,
    invoices: List<Invoice>,
    expenses: List<Expense>,
    products: List<Product>,
    employees: List<Employee>,
    tasks: List<BusinessTask>,
    leaves: List<LeaveRequest>,
    transactions: List<FinancialTransaction>,
    onQuickSale: () -> Unit,
    onNavigate: (ExecDestination) -> Unit
) {
    val sym = company?.currencySymbol ?: "₹"
    val code = company?.currencyCode ?: "INR"

    val activeInvoices = invoices.filter { it.status != InvoiceStatus.VOID.name }
    val totalRevenue = activeInvoices.sumOf { it.amountPaidMinor }
    val pendingPayments = activeInvoices
        .filter { it.status != InvoiceStatus.PAID.name }
        .sumOf { (it.grandTotalMinor - it.amountPaidMinor).coerceAtLeast(0L) }
    val totalExpenses = expenses.filter { it.status != "VOID" }.sumOf { it.amountMinor }
    val netProfit = totalRevenue - totalExpenses

    val activeProducts = products.filter { it.status == "ACTIVE" }
    val outOfStock = activeProducts.filter { it.stockQuantity <= 0L }
    val lowStockProducts = activeProducts.filter { it.stockQuantity in 1L..it.lowStockThreshold }
    val healthyProducts = activeProducts.filter { it.stockQuantity > it.lowStockThreshold }
    val alertProducts = (outOfStock + lowStockProducts).take(5)
    val totalUnits = activeProducts.sumOf { it.stockQuantity }
    val healthyPct = if (activeProducts.isEmpty()) 100 else ((healthyProducts.size * 100) / activeProducts.size)

    val pendingLeaves = leaves.count { it.status == LeaveStatus.PENDING.name }
    val openTasks = tasks.count { it.status != TaskStatus.DONE.name }
    val activeStaff = employees.count { it.employmentStatus == "ACTIVE" }

    // Live sparkline series derived purely from actual Firestore records
    val revSpark = activeInvoices.take(8).reversed().map { it.amountPaidMinor.toFloat() / 100f }
        .ifEmpty { listOf(0f, 0f, 0f, 0f) }
    val expSpark = expenses.take(8).reversed().map { it.amountMinor.toFloat() / 100f }
        .ifEmpty { listOf(0f, 0f, 0f, 0f) }
    val dueSpark = activeInvoices.take(8).reversed().map { (it.grandTotalMinor - it.amountPaidMinor).coerceAtLeast(0L).toFloat() / 100f }
        .ifEmpty { listOf(0f, 0f, 0f, 0f) }
    val stockSpark = activeProducts.take(8).map { it.stockQuantity.toFloat() }
        .ifEmpty { listOf(0f, 0f, 0f, 0f) }

    val modeLabel = OperatingMode.fromRaw(company?.operatingMode).label

    // Hero Skyline Banner matching user screenshots
    item {
        HeroBannerCard(
            title = "Welcome back!",
            subtitle = company?.name?.let { "$it · $modeLabel" } ?: "Your business. One control centre.",
            imageRes = R.drawable.img_dashboard_skyline_hero_1798711070020,
            badgeLabel = "LIVE · ${OperationsRepository.todayKey()}",
            trailingContent = {
                Surface(
                    onClick = onQuickSale,
                    shape = RoundedCornerShape(12.dp),
                    color = PureWhite.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.40f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Outlined.PointOfSale, contentDescription = "Quick Sale", tint = PureWhite, modifier = Modifier.size(18.dp))
                        Text("Quick Bill", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = PureWhite)
                    }
                }
            }
        )
    }

    // Vibrant KPI Cards with Gradient Badges + Real Mini Sparklines
    item {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            KpiMetricCard(
                title = "Total Sales",
                value = CompanyCalculators.formatMinor(totalRevenue, sym, code),
                subtitle = "${activeInvoices.size} bills",
                icon = Icons.Outlined.ShoppingCart,
                accentColor = RoyalBlue500,
                sparkline = revSpark,
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(ExecDestination.SALES) }
            )
            KpiMetricCard(
                title = "Expenses",
                value = CompanyCalculators.formatMinor(totalExpenses, sym, code),
                subtitle = "${expenses.size} entries",
                icon = Icons.Outlined.AccountBalanceWallet,
                accentColor = Emerald500,
                sparkline = expSpark,
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(ExecDestination.FINANCE) }
            )
        }
    }

    item {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            KpiMetricCard(
                title = "Net Profit",
                value = CompanyCalculators.formatMinor(netProfit, sym, code),
                subtitle = if (netProfit >= 0) "Live surplus" else "Live deficit",
                icon = Icons.AutoMirrored.Outlined.TrendingUp,
                accentColor = if (netProfit >= 0) Violet500 else Crimson500,
                sparkline = revSpark,
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(ExecDestination.REPORTS) }
            )
            KpiMetricCard(
                title = "Pending Dues",
                value = CompanyCalculators.formatMinor(pendingPayments, sym, code),
                subtitle = "Unpaid bills",
                icon = Icons.AutoMirrored.Outlined.ReceiptLong,
                accentColor = Orange500,
                sparkline = dueSpark,
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(ExecDestination.SALES) }
            )
        }
    }

    item {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            KpiMetricCard(
                title = "Current Stock",
                value = "$totalUnits Units",
                subtitle = "${activeProducts.size} SKUs",
                icon = Icons.Outlined.Inventory2,
                accentColor = Cyan700,
                sparkline = stockSpark,
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(ExecDestination.INVENTORY) }
            )
            KpiMetricCard(
                title = "Team & Tasks",
                value = "$activeStaff Staff",
                subtitle = "$openTasks open · $pendingLeaves leaves",
                icon = Icons.Outlined.People,
                accentColor = Teal700,
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(ExecDestination.STAFF) }
            )
        }
    }

    // Pastel Quick Actions Grid (includes Walk-in Quick Sale for General Stores & Medical!)
    item {
        CompanyCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Quick Actions",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    StatusBadge("No customer needed for POS", BadgeTone.EMERALD)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PastelActionTile(Icons.Outlined.PointOfSale, "Quick Sale", Emerald700, Emerald50, Modifier.weight(1f), onQuickSale)
                    PastelActionTile(Icons.Outlined.Inventory2, "Add Stock", RoyalBlue600, Indigo50, Modifier.weight(1f)) { onNavigate(ExecDestination.INVENTORY) }
                    PastelActionTile(Icons.AutoMirrored.Outlined.ReceiptLong, "Invoices", Violet700, Violet50, Modifier.weight(1f)) { onNavigate(ExecDestination.SALES) }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PastelActionTile(Icons.Outlined.AccountBalanceWallet, "Expense", Orange700, Orange50, Modifier.weight(1f)) { onNavigate(ExecDestination.FINANCE) }
                    PastelActionTile(Icons.Outlined.People, "Add Staff", Cyan700, Cyan50, Modifier.weight(1f)) { onNavigate(ExecDestination.STAFF) }
                    PastelActionTile(Icons.Outlined.Analytics, "Reports", Teal700, Teal50, Modifier.weight(1f)) { onNavigate(ExecDestination.REPORTS) }
                }
            }
        }
    }

    // Low Stock Alerts Card (Rose Header Wash matching screenshot)
    if (alertProducts.isNotEmpty() || pendingLeaves > 0) {
        item {
            val isDark = LocalCompanyOsDarkMode.current
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (isDark) DarkSurface else PureWhite,
                border = BorderStroke(1.dp, Crimson500.copy(alpha = 0.28f)),
                shadowElevation = if (isDark) 0.dp else 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    if (isDark) Crimson700.copy(alpha = 0.18f) else Crimson50,
                                    if (isDark) DarkSurface else PureWhite
                                )
                            )
                        )
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = Crimson700, modifier = Modifier.size(20.dp))
                            Text("Low Stock & Alerts", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
                        }
                        StatusBadge("${alertProducts.size + if (pendingLeaves > 0) 1 else 0} Items", BadgeTone.CRIMSON)
                    }
                    alertProducts.forEach { prod ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onNavigate(ExecDestination.INVENTORY) }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(prod.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
                                Text(
                                    if (prod.stockQuantity <= 0L) "Out of stock · ${prod.sku}" else "Only ${prod.stockQuantity} ${prod.unit} left",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Crimson700
                                )
                            }
                            StatusBadge(if (prod.stockQuantity <= 0L) "Empty" else "Reorder", BadgeTone.AMBER)
                        }
                    }
                    if (pendingLeaves > 0) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNavigate(ExecDestination.PAYROLL) }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("$pendingLeaves pending leave request(s)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                            StatusBadge("Review", BadgeTone.INDIGO)
                        }
                    }
                }
            }
        }
    }

    // Inventory Health Donut Chart (live Firestore counts)
    item {
        DonutRingCard(
            title = "Inventory Overview",
            centerHeadline = "$healthyPct%",
            centerSublabel = "Stock Healthy",
            segments = listOf(
                DonutSegment("In Stock", "${healthyProducts.size}", healthyProducts.size.toFloat(), Emerald500),
                DonutSegment("Low Stock", "${lowStockProducts.size}", lowStockProducts.size.toFloat(), Orange500),
                DonutSegment("Out of Stock", "${outOfStock.size}", outOfStock.size.toFloat(), Crimson500)
            )
        )
    }

    // Cash Flow Trend Chart (live Firestore inflows vs outflows)
    if (transactions.isNotEmpty() || expenses.isNotEmpty() || activeInvoices.isNotEmpty()) {
        item {
            val inflowPoints = transactions
                .filter { it.transactionType == "INCOME" || it.transactionType == "PAYMENT_RECEIVED" }
                .take(6).reversed()
                .map { it.amountMinor.toFloat() / 100f }
                .let { if (it.size >= 2) it else listOf(0f, totalRevenue.toFloat() / 100f) }
            val outflowPoints = transactions
                .filter { it.transactionType == "EXPENSE" || it.transactionType == "PAYROLL_PAYOUT" }
                .take(6).reversed()
                .map { it.amountMinor.toFloat() / 100f }
                .let { if (it.size >= 2) it else listOf(0f, totalExpenses.toFloat() / 100f) }
            val maxLen = maxOf(inflowPoints.size, outflowPoints.size)
            val labels = (1..maxLen).map { "T$it" }
            CashFlowTrendCard(
                title = "Business Analytics",
                primaryLabel = "Income",
                secondaryLabel = "Expenses",
                primarySeries = inflowPoints + List((maxLen - inflowPoints.size).coerceAtLeast(0)) { inflowPoints.lastOrNull() ?: 0f },
                secondarySeries = outflowPoints + List((maxLen - outflowPoints.size).coerceAtLeast(0)) { outflowPoints.lastOrNull() ?: 0f },
                labels = labels
            )
        }
    }

    // Top Value Inventory Items with colorful progress bars
    if (activeProducts.isNotEmpty()) {
        item {
            val sorted = activeProducts.sortedByDescending { it.sellingPriceMinor * it.stockQuantity.coerceAtLeast(1L) }.take(4)
            val maxVal = sorted.maxOfOrNull { it.sellingPriceMinor * it.stockQuantity.coerceAtLeast(1L) }?.coerceAtLeast(1L) ?: 1L
            CompanyCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Stock Value Highlights", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
                        StatusBadge("${activeProducts.size} Active", BadgeTone.INDIGO)
                    }
                    sorted.forEachIndexed { idx, prod ->
                        val v = prod.sellingPriceMinor * prod.stockQuantity.coerceAtLeast(1L)
                        val barColor = when (idx) {
                            0 -> RoyalBlue500
                            1 -> Emerald500
                            2 -> Violet500
                            else -> Orange500
                        }
                        MetricProgressRow(
                            title = "${prod.name} (${prod.stockQuantity} ${prod.unit})",
                            valueText = CompanyCalculators.formatMinor(v, sym, code),
                            fraction = v.toFloat() / maxVal.toFloat(),
                            color = barColor
                        )
                    }
                }
            }
        }
    }

    item { SectionHeader("Recent Transactions", "View Ledger", { onNavigate(ExecDestination.FINANCE) }) }
    if (transactions.isEmpty()) {
        item {
            EmptyModuleState(
                icon = Icons.Outlined.PointOfSale,
                title = "No sales or expenses yet",
                description = "Tap Quick Sale to record a walk-in bill immediately — no need to add a customer first.",
                actionLabel = "Record Quick Sale",
                onAction = onQuickSale
            )
        }
    } else {
        items(transactions.take(5), key = { it.id }) { tx ->
            CompanyCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(14.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isInflow = tx.transactionType == "INCOME" || tx.transactionType == "PAYMENT_RECEIVED"
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (isInflow) Emerald50 else Crimson50),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (isInflow) Icons.AutoMirrored.Outlined.TrendingUp else Icons.Outlined.AccountBalanceWallet,
                                contentDescription = null,
                                tint = if (isInflow) Emerald700 else Crimson700,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tx.summary, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text(tx.transactionType.replace("_", " "), style = MonoCodeSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Text(
                        text = "${if (isInflow) "+" else "-"}${CompanyCalculators.formatMinor(tx.amountMinor, sym, code)}",
                        style = MonoMetricMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (isInflow) Emerald700 else Crimson700
                    )
                }
            }
        }
    }

    item { SectionHeader("Active Tasks", "Manage", { onNavigate(ExecDestination.TASKS) }) }
    if (tasks.isEmpty()) {
        item {
            CompanyCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "No tasks created yet. Assign work to staff so it appears in their isolated Employee Portal.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }
    } else {
        items(tasks.take(4), key = { it.id }) { task ->
            CompanyCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(14.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(task.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Text("${task.assigneeName} · Due ${task.dueDate}", style = MonoCodeSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusBadge(
                        TaskStatus.fromRaw(task.status).label,
                        if (task.status == TaskStatus.DONE.name) BadgeTone.EMERALD else BadgeTone.INDIGO
                    )
                }
            }
        }
    }
}

fun LazyListScope.moreDirectoryContent(
    role: CompanyRole,
    isDarkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    onNavigate: (ExecDestination) -> Unit,
    onOpenSwitcher: () -> Unit,
    onSignOut: () -> Unit
) {
    val isAdminOrOwner = role == CompanyRole.OWNER || role == CompanyRole.ADMINISTRATOR
    item {
        HeroBannerCard(
            title = "All Modules",
            subtitle = "Operations, HR, payroll, custom plans, and workspace settings.",
            imageRes = R.drawable.img_finance_wave_hero_1798711070713,
            leadingIcon = Icons.Outlined.Business
        )
    }
    item { SectionHeader("Operations & Finance") }
    item { DirectoryTile(Icons.Outlined.AccountBalanceWallet, "Finance & Expenses", "Expenses, cash flow ledger, P&L summaries", Emerald500) { onNavigate(ExecDestination.FINANCE) } }
    item { DirectoryTile(Icons.Outlined.Badge, "Payroll & Attendance", "Attendance logs, leave approvals, payroll runs", Violet500) { onNavigate(ExecDestination.PAYROLL) } }
    item { DirectoryTile(Icons.Outlined.TaskAlt, "Task Management", "Assign & track tasks synced to Employee Portal", RoyalBlue500) { onNavigate(ExecDestination.TASKS) } }
    item { DirectoryTile(Icons.Outlined.Analytics, "Reports & Analytics", "Live database reports & revenue/expense charts", Cyan700) { onNavigate(ExecDestination.REPORTS) } }

    item { SectionHeader("Administration & Governance") }
    if (isAdminOrOwner) {
        item { DirectoryTile(Icons.Outlined.AdminPanelSettings, "Roles & Permissions (RBAC)", "Configure 7-module access & Employee isolation", Teal700) { onNavigate(ExecDestination.ROLES) } }
        item { DirectoryTile(Icons.Outlined.CreditCard, "Plans & Custom Pricing", "Free, Pro, Premium & usage-based enterprise calculator", GoldAccent) { onNavigate(ExecDestination.SUBSCRIPTION) } }
        item { DirectoryTile(Icons.Outlined.History, "Audit Logs", "Immutable record of sensitive company actions", Orange500) { onNavigate(ExecDestination.AUDIT) } }
    }
    item { DirectoryTile(Icons.Outlined.Settings, "Company Settings", "Currency, tax/GST regime, invoice prefix, POS mode", RoyalBlue600) { onNavigate(ExecDestination.SETTINGS) } }
    item { DirectoryTile(Icons.Outlined.Business, "Switch / Create Company", "Manage multiple isolated companies or shops", Emerald700) { onOpenSwitcher() } }

    item {
        CompanyCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(RoyalBlue500.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.DarkMode, contentDescription = null, tint = RoyalBlue500, modifier = Modifier.size(20.dp))
                    }
                    Column {
                        Text("Dark Mode", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
                        Text("Midnight navy dark surface theme", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Switch(checked = isDarkMode, onCheckedChange = onToggleDarkMode)
            }
        }
    }

    item {
        Spacer(Modifier.height(4.dp))
        OutlinedButton(
            onClick = onSignOut,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, tint = Crimson700, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Sign Out", color = Crimson700)
        }
    }
}

@Composable
private fun DirectoryTile(icon: ImageVector, title: String, subtitle: String, accent: Color, onClick: () -> Unit) {
    CompanyCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            modifier = Modifier.padding(14.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(listOf(accent, accent.copy(alpha = 0.72f)))),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = PureWhite, modifier = Modifier.size(21.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

fun LazyListScope.rolesRbacContent(
    roles: List<RoleConfig>,
    canEdit: Boolean,
    onUpdateRole: (RoleConfig) -> Unit
) {
    item {
        SectionHeader("Roles & Permissions Matrix")
        Text(
            "Every toggle is enforced by Cloud Firestore Security Rules. Employee Portal stays strictly fenced off from admin and confidential finance records.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    items(roles.sortedBy {
        when (it.roleKey) {
            "OWNER" -> 0; "ADMINISTRATOR" -> 1; "MANAGER" -> 2; else -> 3
        }
    }, key = { it.roleKey }) { role ->
        val editable = canEdit && role.roleKey != CompanyRole.OWNER.name
        CompanyCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(role.label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    StatusBadge(
                        if (role.roleKey == "OWNER") "Full Access (Locked)" else if (role.roleKey == "EMPLOYEE") "Isolated Portal" else "Configurable",
                        if (role.roleKey == "EMPLOYEE") BadgeTone.TEAL else BadgeTone.INDIGO
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                PermToggle("Financial Data (Read)", role.financialDataRead, editable) { onUpdateRole(role.copy(financialDataRead = it)) }
                PermToggle("Financial Data (Write)", role.financialDataWrite, editable) { onUpdateRole(role.copy(financialDataWrite = it)) }
                PermToggle("Employees (Read)", role.employeesRead, editable) { onUpdateRole(role.copy(employeesRead = it)) }
                PermToggle("Employees (Write)", role.employeesWrite, editable) { onUpdateRole(role.copy(employeesWrite = it)) }
                PermToggle("Payroll (Read)", role.payrollRead, editable) { onUpdateRole(role.copy(payrollRead = it)) }
                PermToggle("Payroll (Write)", role.payrollWrite, editable) { onUpdateRole(role.copy(payrollWrite = it)) }
                PermToggle("Inventory (Read)", role.inventoryRead, editable) { onUpdateRole(role.copy(inventoryRead = it)) }
                PermToggle("Inventory (Write)", role.inventoryWrite, editable) { onUpdateRole(role.copy(inventoryWrite = it)) }
                PermToggle("Invoices & Customers (Read)", role.invoicesRead, editable) { onUpdateRole(role.copy(invoicesRead = it)) }
                PermToggle("Invoices & Customers (Write)", role.invoicesWrite, editable) { onUpdateRole(role.copy(invoicesWrite = it)) }
                PermToggle("Reports (Read)", role.reportsRead, editable) { onUpdateRole(role.copy(reportsRead = it)) }
                PermToggle("Company Settings (Write)", role.settingsWrite, editable) { onUpdateRole(role.copy(settingsWrite = it)) }
            }
        }
    }
}

@Composable
private fun PermToggle(label: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

fun LazyListScope.auditLogsContent(logs: List<AuditLog>) {
    item { SectionHeader("Immutable Audit Trail") }
    if (logs.isEmpty()) {
        item {
            EmptyModuleState(
                icon = Icons.Outlined.History,
                title = "No audit logs yet",
                description = "All sensitive workspace mutations are logged permanently here."
            )
        }
    } else {
        items(logs, key = { it.id }) { log ->
            CompanyCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(log.action, style = MonoCodeSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.primary)
                        StatusBadge(log.actorRole, BadgeTone.SLATE)
                    }
                    Text(log.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                    Text("Target: ${log.targetType} · ${log.targetId}", style = MonoCodeSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun CompanySettingsSection(
    company: Company,
    onSave: (
        name: String, legalName: String, email: String, phone: String, address: String,
        taxId: String, currencyCode: String, currencySymbol: String, taxRegime: TaxRegime,
        defaultTaxBps: Long, prefix: String, mode: OperatingMode
    ) -> Unit
) {
    var name by remember(company.id) { mutableStateOf(company.name) }
    var legalName by remember(company.id) { mutableStateOf(company.legalName) }
    var email by remember(company.id) { mutableStateOf(company.contactEmail) }
    var phone by remember(company.id) { mutableStateOf(company.contactPhone) }
    var address by remember(company.id) { mutableStateOf(company.address) }
    var taxId by remember(company.id) { mutableStateOf(company.taxId) }
    var currencyCode by remember(company.id) { mutableStateOf(company.currencyCode) }
    var currencySymbol by remember(company.id) { mutableStateOf(company.currencySymbol) }
    var taxRegime by remember(company.id) { mutableStateOf(TaxRegime.fromRaw(company.taxRegime)) }
    var taxPercent by remember(company.id) { mutableStateOf((company.defaultTaxRateBps / 100.0).toString()) }
    var prefix by remember(company.id) { mutableStateOf(company.invoicePrefix) }
    var mode by remember(company.id) { mutableStateOf(OperatingMode.fromRaw(company.operatingMode)) }

    CompanyCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Company Profile & Tax Settings", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Company / Shop Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = legalName, onValueChange = { legalName = it }, label = { Text("Legal Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Contact Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Contact Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Business Address") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = taxId, onValueChange = { taxId = it }, label = { Text("Tax ID / GSTIN (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

            Text("Tax Structure", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TaxRegime.entries.forEach { r ->
                    FilterChip(
                        selected = taxRegime == r,
                        onClick = { taxRegime = r },
                        label = { Text(r.name.replace("_", " "), style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = taxPercent,
                    onValueChange = { taxPercent = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Default Tax %") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = prefix,
                    onValueChange = { prefix = it.uppercase().take(10) },
                    label = { Text("Invoice Prefix") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = currencyCode, onValueChange = { currencyCode = it.uppercase().take(3) }, label = { Text("Currency Code") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = currencySymbol, onValueChange = { currencySymbol = it.take(4) }, label = { Text("Symbol") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            Text("Operating Mode", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OperatingMode.entries.forEach { m ->
                    FilterChip(
                        selected = mode == m,
                        onClick = { mode = m },
                        label = { Text(m.label) }
                    )
                }
            }
            val barcodeActive = CompanyCalculators.supportsBarcodeScanning(company.category, mode)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (barcodeActive) {
                        "Barcode scanning enabled for Inventory & Quick Sale"
                    } else {
                        "Barcode scanning hidden for service-only mode"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                StatusBadge(
                    text = if (barcodeActive) "Barcode On" else "Off",
                    tone = if (barcodeActive) BadgeTone.TEAL else BadgeTone.SLATE
                )
            }
            Button(
                onClick = {
                    val bps = ((taxPercent.toDoubleOrNull() ?: 0.0) * 100.0).toLong().coerceIn(0L, 5000L)
                    onSave(name, legalName, email, phone, address, taxId, currencyCode, currencySymbol, taxRegime, bps, prefix, mode)
                },
                colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue600),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Text("Save Settings") }
        }
    }
}
