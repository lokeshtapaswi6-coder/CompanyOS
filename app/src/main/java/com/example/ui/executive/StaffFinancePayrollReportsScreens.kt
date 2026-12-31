package com.example.ui.executive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.firebase.OperationsRepository
import com.example.data.model.AttendanceRecord
import com.example.data.model.BusinessTask
import com.example.data.model.Company
import com.example.data.model.CompanyRole
import com.example.data.model.Employee
import com.example.data.model.EmployeeCompensation
import com.example.data.model.Expense
import com.example.data.model.FinancialTransaction
import com.example.data.model.Invoice
import com.example.data.model.InvoiceStatus
import com.example.data.model.LeaveRequest
import com.example.data.model.LeaveStatus
import com.example.data.model.PayrollRun
import com.example.data.model.PayrollStatus
import com.example.data.model.Product
import com.example.data.model.TaskPriority
import com.example.data.model.TaskStatus
import com.example.domain.CompanyCalculators
import com.example.ui.components.BadgeTone
import com.example.ui.components.CompanyCard
import com.example.ui.components.EmptyModuleState
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.Amber700
import com.example.ui.theme.Crimson700
import com.example.ui.theme.Emerald700
import com.example.ui.theme.Indigo900
import com.example.ui.theme.MonoCodeSmall
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate600
import com.example.ui.theme.Slate900
import com.example.ui.theme.Teal700

fun LazyListScope.staffContent(
    company: Company?,
    employees: List<Employee>,
    compensations: List<EmployeeCompensation>,
    canSeeSalary: Boolean,
    onAddEmployee: () -> Unit,
    onEditEmployee: (Employee) -> Unit,
    onEditSalary: (Employee, EmployeeCompensation?) -> Unit,
    onGrantPortalAccess: (Employee) -> Unit
) {
    val sym = company?.currencySymbol ?: "₹"
    val code = company?.currencyCode ?: "INR"
    val compMap = compensations.associateBy { it.employeeId }

    item {
        SectionHeader("Employees & Portal Access", "Add Employee", onAddEmployee)
    }
    if (employees.isEmpty()) {
        item {
            EmptyModuleState(
                icon = Icons.Outlined.People,
                title = "No employees added",
                description = "Add staff profiles, set salaries, and grant isolated Employee Portal logins.",
                actionLabel = "Add First Employee",
                onAction = onAddEmployee
            )
        }
    } else {
        items(employees, key = { it.id }) { emp ->
            val comp = compMap[emp.id]
            CompanyCard(modifier = Modifier.fillMaxWidth(), onClick = { onEditEmployee(emp) }) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(emp.fullName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
                            Text("${emp.employeeCode} · ${emp.designation} (${emp.department})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(emp.email, style = MonoCodeSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusBadge(
                            emp.employmentStatus,
                            when (emp.employmentStatus) {
                                "ACTIVE" -> BadgeTone.EMERALD
                                "INACTIVE" -> BadgeTone.CRIMSON
                                else -> BadgeTone.AMBER
                            }
                        )
                    }
                    if (canSeeSalary) {
                        val net = comp?.let { (it.baseSalaryMinor + it.allowancesMinor - it.deductionsMinor).coerceAtLeast(0L) } ?: 0L
                        Text(
                            if (comp != null) "Net monthly: ${CompanyCalculators.formatMinor(net, sym, code)}" else "Salary not configured",
                            style = MonoCodeSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (canSeeSalary) {
                            OutlinedButton(onClick = { onEditSalary(emp, comp) }, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(8.dp)) {
                                Text("Salary", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        OutlinedButton(onClick = { onGrantPortalAccess(emp) }, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(8.dp)) {
                            Text("Grant Access", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

fun LazyListScope.financeContent(
    company: Company?,
    expenses: List<Expense>,
    transactions: List<FinancialTransaction>,
    invoices: List<Invoice>,
    onAddExpense: () -> Unit
) {
    val sym = company?.currencySymbol ?: "₹"
    val code = company?.currencyCode ?: "INR"
    val incomeTotal = invoices.filter { it.status != InvoiceStatus.VOID.name }.sumOf { it.amountPaidMinor }
    val expenseTotal = expenses.filter { it.status != "VOID" }.sumOf { it.amountMinor }

    item { SectionHeader("Finance & Cash Flow", "Add Expense", onAddExpense) }
    item {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            KpiMetricCard("Inflow", CompanyCalculators.formatMinor(incomeTotal, sym, code), accentColor = Emerald700, modifier = Modifier.weight(1f))
            KpiMetricCard("Outflow", CompanyCalculators.formatMinor(expenseTotal, sym, code), accentColor = Crimson700, modifier = Modifier.weight(1f))
        }
    }
    item { SectionHeader("Expenses") }
    if (expenses.isEmpty()) {
        item {
            EmptyModuleState(
                icon = Icons.Outlined.AccountBalanceWallet,
                title = "No expenses recorded",
                description = "Track rent, suppliers, utilities, and operating costs.",
                actionLabel = "Record Expense",
                onAction = onAddExpense
            )
        }
    } else {
        items(expenses, key = { it.id }) { e ->
            CompanyCard(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(14.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(e.vendor, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Text("${e.category} · ${e.expenseDate} · ${e.paymentMethod}", style = MonoCodeSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(CompanyCalculators.formatMinor(e.amountMinor, sym, code), style = MonoMetricMedium, color = Crimson700)
                }
            }
        }
    }
    item { SectionHeader("Unified Ledger") }
    items(transactions, key = { it.id }) { tx ->
        CompanyCard(modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(tx.summary, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = MaterialTheme.colorScheme.onSurface)
                    Text(tx.transactionType, style = MonoCodeSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                val inflow = tx.transactionType == "INCOME" || tx.transactionType == "PAYMENT_RECEIVED"
                Text(
                    "${if (inflow) "+" else "-"}${CompanyCalculators.formatMinor(tx.amountMinor, sym, code)}",
                    style = MonoCodeSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (inflow) Emerald700 else Crimson700
                )
            }
        }
    }
}

fun LazyListScope.payrollAndAttendanceContent(
    company: Company?,
    runs: List<PayrollRun>,
    attendance: List<AttendanceRecord>,
    leaves: List<LeaveRequest>,
    canManagePayroll: Boolean,
    onRunPayroll: (String) -> Unit,
    onAdvanceRun: (PayrollRun, PayrollStatus) -> Unit,
    onReviewLeave: (LeaveRequest, LeaveStatus) -> Unit
) {
    val sym = company?.currencySymbol ?: "₹"
    val code = company?.currencyCode ?: "INR"
    val currentPeriod = OperationsRepository.currentPeriodKey()

    item {
        SectionHeader(
            title = "Payroll & Attendance",
            actionLabel = if (canManagePayroll) "Run $currentPeriod" else null,
            onAction = if (canManagePayroll) ({ onRunPayroll(currentPeriod) }) else null
        )
    }

    if (canManagePayroll) {
        item { SectionHeader("Payroll History") }
        if (runs.isEmpty()) {
            item {
                EmptyModuleState(
                    icon = Icons.Outlined.Badge,
                    title = "No payroll runs yet",
                    description = "Configure employee salaries, then generate a period-locked payroll batch.",
                    actionLabel = "Generate $currentPeriod Draft",
                    onAction = { onRunPayroll(currentPeriod) }
                )
            }
        } else {
            items(runs, key = { it.id }) { run ->
                CompanyCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text("Period ${run.periodKey}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                Text("${run.employeeCount} staff · Net ${CompanyCalculators.formatMinor(run.totalNetMinor, sym, code)}", style = MonoCodeSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusBadge(
                                run.status,
                                when (run.status) {
                                    "PAID" -> BadgeTone.EMERALD
                                    "APPROVED" -> BadgeTone.INDIGO
                                    else -> BadgeTone.AMBER
                                }
                            )
                        }
                        if (run.status == "DRAFT") {
                            Button(onClick = { onAdvanceRun(run, PayrollStatus.APPROVED) }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary), modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(8.dp)) {
                                Text("Approve & Publish Payslips")
                            }
                        } else if (run.status == "APPROVED") {
                            Button(onClick = { onAdvanceRun(run, PayrollStatus.PAID) }, colors = ButtonDefaults.buttonColors(containerColor = Emerald700), modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(8.dp)) {
                                Text("Mark Paid & Post Ledger")
                            }
                        }
                    }
                }
            }
        }
    }

    item { SectionHeader("Leave Requests") }
    if (leaves.isEmpty()) {
        item {
            CompanyCard(modifier = Modifier.fillMaxWidth()) {
                Text("No leave requests submitted yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(14.dp))
            }
        }
    } else {
        items(leaves, key = { it.id }) { lv ->
            CompanyCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(lv.employeeName, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text("${lv.leaveType} · ${lv.startDate} to ${lv.endDate}", style = MonoCodeSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(lv.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusBadge(
                            lv.status,
                            when (lv.status) {
                                "APPROVED" -> BadgeTone.EMERALD
                                "REJECTED" -> BadgeTone.CRIMSON
                                "CANCELLED" -> BadgeTone.SLATE
                                else -> BadgeTone.AMBER
                            }
                        )
                    }
                    if (lv.status == LeaveStatus.PENDING.name) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onReviewLeave(lv, LeaveStatus.APPROVED) }, colors = ButtonDefaults.buttonColors(containerColor = Emerald700), modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(8.dp)) { Text("Approve") }
                            OutlinedButton(onClick = { onReviewLeave(lv, LeaveStatus.REJECTED) }, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(8.dp)) { Text("Reject", color = Crimson700) }
                        }
                    }
                }
            }
        }
    }

    item { SectionHeader("Recent Attendance") }
    items(attendance.take(20), key = { it.id }) { rec ->
        CompanyCard(modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(rec.employeeName, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    Text("${rec.dateKey} · In ${rec.checkInTime}${if (rec.checkOutTime.isNotBlank()) " · Out ${rec.checkOutTime}" else ""}", style = MonoCodeSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                StatusBadge(rec.status, BadgeTone.TEAL)
            }
        }
    }
}

fun LazyListScope.tasksAdminContent(
    tasks: List<BusinessTask>,
    onAddTask: () -> Unit,
    onToggleDone: (BusinessTask) -> Unit
) {
    item { SectionHeader("Team Tasks", "Assign Task", onAddTask) }
    if (tasks.isEmpty()) {
        item {
            EmptyModuleState(
                icon = Icons.Outlined.TaskAlt,
                title = "No tasks assigned",
                description = "Tasks you assign immediately appear inside that employee's isolated Employee Portal.",
                actionLabel = "Create First Task",
                onAction = onAddTask
            )
        }
    } else {
        items(tasks, key = { it.id }) { task ->
            CompanyCard(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(14.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(task.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Text("${task.assigneeName} · Due ${task.dueDate} · ${task.priority}", style = MonoCodeSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (task.employeeNote.isNotBlank()) Text("Note: ${task.employeeNote}", style = MaterialTheme.typography.bodySmall, color = Teal700)
                    }
                    if (task.status != TaskStatus.DONE.name) {
                        TextButton(onClick = { onToggleDone(task) }) { Text("Done") }
                    } else {
                        StatusBadge("Done", BadgeTone.EMERALD)
                    }
                }
            }
        }
    }
}

fun LazyListScope.reportsContent(
    company: Company?,
    invoices: List<Invoice>,
    expenses: List<Expense>,
    products: List<Product>,
    employees: List<Employee>,
    runs: List<PayrollRun>
) {
    val sym = company?.currencySymbol ?: "₹"
    val code = company?.currencyCode ?: "INR"
    val revenue = invoices.filter { it.status != InvoiceStatus.VOID.name }.sumOf { it.amountPaidMinor }
    val billed = invoices.filter { it.status != InvoiceStatus.VOID.name }.sumOf { it.grandTotalMinor }
    val outstanding = (billed - revenue).coerceAtLeast(0L)
    val expTotal = expenses.filter { it.status != "VOID" }.sumOf { it.amountMinor }
    val invValue = products.filter { it.status == "ACTIVE" }.sumOf { it.stockQuantity * it.sellingPriceMinor }
    val payrollPaid = runs.filter { it.status == "PAID" }.sumOf { it.totalNetMinor }

    item { SectionHeader("Reports & Live Analytics") }
    item {
        CompanyCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Financial Overview (Revenue vs Expense vs Outstanding)", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                val maxVal = maxOf(revenue, expTotal, outstanding, 1L).toFloat()
                Canvas(modifier = Modifier.fillMaxWidth().height(140.dp)) {
                    val barW = size.width / 6f
                    val itemsData = listOf(
                        revenue to Emerald700,
                        expTotal to Crimson700,
                        outstanding to Amber700
                    )
                    itemsData.forEachIndexed { i, (v, col) ->
                        val h = ((v / maxVal) * (size.height - 16f)).coerceAtLeast(if (v > 0L) 8f else 3f)
                        val x = barW * (i * 2 + 0.5f)
                        drawRoundRect(
                            color = col,
                            topLeft = Offset(x, size.height - h),
                            size = Size(barW, h),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    Text("Revenue", style = MaterialTheme.typography.labelSmall, color = Emerald700)
                    Text("Expenses", style = MaterialTheme.typography.labelSmall, color = Crimson700)
                    Text("Outstanding", style = MaterialTheme.typography.labelSmall, color = Amber700)
                }
            }
        }
    }
    item {
        CompanyCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ReportLine("Gross Billed Sales", CompanyCalculators.formatMinor(billed, sym, code))
                ReportLine("Revenue Collected", CompanyCalculators.formatMinor(revenue, sym, code))
                ReportLine("Outstanding Receivables", CompanyCalculators.formatMinor(outstanding, sym, code))
                ReportLine("Recorded Expenses", CompanyCalculators.formatMinor(expTotal, sym, code))
                ReportLine("Net P&L (Collected - Expenses)", CompanyCalculators.formatMinor(revenue - expTotal, sym, code))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ReportLine("Inventory Retail Valuation", CompanyCalculators.formatMinor(invValue, sym, code))
                ReportLine("Low-Stock SKUs", products.count { it.status == "ACTIVE" && it.stockQuantity <= it.lowStockThreshold }.toString())
                ReportLine("Active Employees", employees.count { it.employmentStatus == "ACTIVE" }.toString())
                ReportLine("Payroll Paid to Date", CompanyCalculators.formatMinor(payrollPaid, sym, code))
            }
        }
    }
}

@Composable
private fun ReportLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MonoCodeSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun EmployeeFormDialog(
    initial: Employee?,
    onSave: (code: String, name: String, email: String, phone: String, desig: String, dept: String, status: String, linkedUid: String) -> Unit,
    onDismiss: () -> Unit
) {
    var code by remember { mutableStateOf(initial?.employeeCode.orEmpty()) }
    var name by remember { mutableStateOf(initial?.fullName.orEmpty()) }
    var email by remember { mutableStateOf(initial?.email.orEmpty()) }
    var phone by remember { mutableStateOf(initial?.phone.orEmpty()) }
    var desig by remember { mutableStateOf(initial?.designation.orEmpty()) }
    var dept by remember { mutableStateOf(initial?.department.orEmpty()) }
    var status by remember { mutableStateOf(initial?.employmentStatus ?: "ACTIVE") }
    var linkedUid by remember { mutableStateOf(initial?.linkedUid.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(if (initial == null) "Add Employee" else "Edit Employee") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Code") }, singleLine = true, modifier = Modifier.weight(0.7f))
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = desig, onValueChange = { desig = it }, label = { Text("Designation") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = dept, onValueChange = { dept = it }, label = { Text("Department") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = linkedUid, onValueChange = { linkedUid = it }, label = { Text("Linked Google User UID (for Employee Portal)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("ACTIVE", "ON_LEAVE", "INACTIVE").forEach { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st, style = MaterialTheme.typography.labelSmall) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(code, name, email, phone, desig, dept, status, linkedUid) },
                enabled = name.isNotBlank() && email.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun GrantAccessDialog(
    employee: Employee,
    onGrant: (uid: String, role: CompanyRole) -> Unit,
    onDismiss: () -> Unit
) {
    var uid by remember { mutableStateOf(employee.linkedUid) }
    var role by remember { mutableStateOf(CompanyRole.EMPLOYEE) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Grant Workspace Access") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Assign a workspace role for ${employee.fullName}. Choosing Employee routes them strictly to the isolated Employee Portal.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(value = uid, onValueChange = { uid = it }, label = { Text("Google Account User UID *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(CompanyRole.EMPLOYEE, CompanyRole.MANAGER, CompanyRole.ADMINISTRATOR).forEach { r ->
                        FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r.label, style = MaterialTheme.typography.labelSmall) })
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onGrant(uid, role) }, enabled = uid.isNotBlank(), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)) { Text("Assign Role") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ExpenseFormDialog(
    onSave: (category: String, vendor: String, amountMinor: Long, taxMinor: Long, method: String, date: String, notes: String) -> Unit,
    onDismiss: () -> Unit
) {
    var category by remember { mutableStateOf("Operations") }
    var vendor by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var tax by remember { mutableStateOf("0") }
    var method by remember { mutableStateOf("Bank Transfer") }
    var notes by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Record Expense") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = vendor, onValueChange = { vendor = it }, label = { Text("Vendor / Payee *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = tax, onValueChange = { tax = it }, label = { Text("Tax") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = method, onValueChange = { method = it }, label = { Text("Payment Method") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(category, vendor, CompanyCalculators.parseMajorToMinor(amount), CompanyCalculators.parseMajorToMinor(tax), method, OperationsRepository.todayKey(), notes)
                },
                enabled = vendor.isNotBlank() && CompanyCalculators.parseMajorToMinor(amount) > 0L,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) { Text("Record") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun CreateTaskDialog(
    employees: List<Employee>,
    onCreate: (title: String, desc: String, empId: String, empUid: String, empName: String, priority: TaskPriority, due: String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(employees.firstOrNull()) }
    var priority by remember { mutableStateOf(TaskPriority.MEDIUM) }
    var due by remember { mutableStateOf(OperationsRepository.todayKey()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Assign Task") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Task Title *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Instructions") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                if (employees.isNotEmpty()) {
                    Text("Assignee", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        employees.take(3).forEach { e ->
                            FilterChip(selected = selected?.id == e.id, onClick = { selected = e }, label = { Text(e.fullName.take(12)) })
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(TaskPriority.LOW, TaskPriority.MEDIUM, TaskPriority.HIGH).forEach { p ->
                        FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p.label, style = MaterialTheme.typography.labelSmall) })
                    }
                }
                OutlinedTextField(value = due, onValueChange = { due = it }, label = { Text("Due Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val emp = selected
                    onCreate(title, desc, emp?.id.orEmpty(), emp?.linkedUid.orEmpty(), emp?.fullName ?: "Me", priority, due)
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) { Text("Assign") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
