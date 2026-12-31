package com.example.ui.executive

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.firebase.UiState
import com.example.data.model.CompanyLink
import com.example.data.model.CompanyRole
import com.example.data.model.Employee
import com.example.data.model.EmployeeCompensation
import com.example.data.model.Invoice
import com.example.data.model.OperatingMode
import com.example.data.model.Product
import com.example.data.model.TaskStatus
import com.example.domain.CompanyCalculators
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.CompanySwitcherSheet
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.WorkspaceTopBar
import com.example.ui.theme.Crimson200
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.Navy800
import com.example.ui.theme.Navy850
import com.example.ui.theme.Navy900
import com.example.ui.theme.Navy950
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBlue500
import com.example.ui.theme.RoyalBlue600
import com.example.ui.theme.SkyBlue400
import com.example.ui.viewmodel.ExecutiveViewModel
import com.example.util.InvoicePdfExporter
import kotlinx.coroutines.launch

enum class ExecDestination(
    val label: String,
    val selectedIcon: ImageVector? = null,
    val icon: ImageVector? = null,
    val isPrimaryTab: Boolean = false
) {
    DASHBOARD("Home", Icons.Filled.Dashboard, Icons.Outlined.Dashboard, true),
    SALES("Sales", Icons.AutoMirrored.Filled.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong, true),
    INVENTORY("Stock", Icons.Filled.Inventory2, Icons.Outlined.Inventory2, true),
    STAFF("Staff", Icons.Filled.People, Icons.Outlined.People, true),
    MORE("More", Icons.Filled.Menu, Icons.Outlined.Menu, true),
    FINANCE("Finance"),
    PAYROLL("Payroll"),
    TASKS("Tasks"),
    REPORTS("Reports"),
    ROLES("Roles"),
    SUBSCRIPTION("Plans"),
    AUDIT("Audit"),
    SETTINGS("Settings")
}

private enum class BarcodeScanTarget { INVENTORY, PRODUCT_FORM, QUICK_SALE }

@Composable
fun ExecutiveShell(
    viewModel: ExecutiveViewModel,
    companyId: String,
    companyName: String,
    role: CompanyRole,
    companyLinks: List<CompanyLink>,
    isDarkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    onSwitchCompany: (String) -> Unit,
    onCreateNewCompany: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val companyState by viewModel.companyState.collectAsState()
    val company = (companyState as? UiState.Success)?.data
    val rolesState by viewModel.rolesState.collectAsState()
    val roles = (rolesState as? UiState.Success)?.data ?: emptyList()

    val products by viewModel.productsState.collectAsState()
    val movements by viewModel.movementsState.collectAsState()
    val customers by viewModel.customersState.collectAsState()
    val invoices by viewModel.invoicesState.collectAsState()
    val expenses by viewModel.expensesState.collectAsState()
    val transactions by viewModel.transactionsState.collectAsState()
    val employees by viewModel.employeesState.collectAsState()
    val compensations by viewModel.compensationsState.collectAsState()
    val attendance by viewModel.attendanceState.collectAsState()
    val leaves by viewModel.leavesState.collectAsState()
    val payrollRuns by viewModel.payrollRunsState.collectAsState()
    val tasks by viewModel.tasksState.collectAsState()
    val notifications by viewModel.notificationsState.collectAsState()
    val auditLogs by viewModel.auditLogsState.collectAsState()
    val subscription by viewModel.subscriptionState.collectAsState()
    val quotes by viewModel.customQuotesState.collectAsState()

    var destination by remember { mutableStateOf(ExecDestination.DASHBOARD) }
    var showSwitcher by remember { mutableStateOf(false) }
    var showAlerts by remember { mutableStateOf(false) }

    // Inventory & Barcode state
    var productQuery by remember { mutableStateOf("") }
    var showMovements by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var showProductDialog by remember { mutableStateOf(false) }
    var adjustingProduct by remember { mutableStateOf<Product?>(null) }
    var scannerTarget by remember { mutableStateOf<BarcodeScanTarget?>(null) }
    var skuScanEvent by remember { mutableStateOf<Pair<Long, String>?>(null) }
    var quickSaleScanEvent by remember { mutableStateOf<Pair<Long, String>?>(null) }

    val barcodeEnabled = remember(company?.category, company?.operatingMode) {
        company != null && CompanyCalculators.supportsBarcodeScanning(
            category = company.category,
            operatingMode = OperatingMode.fromRaw(company.operatingMode)
        )
    }

    // Billing & POS state
    var showCustomers by remember { mutableStateOf(false) }
    var showCustomerDialog by remember { mutableStateOf(false) }
    var showInvoiceDialog by remember { mutableStateOf(false) }
    var showQuickSaleDialog by remember { mutableStateOf(false) }
    var payingInvoice by remember { mutableStateOf<Invoice?>(null) }
    var voidingInvoice by remember { mutableStateOf<Invoice?>(null) }

    // Staff & Finance state
    var editingEmployee by remember { mutableStateOf<Employee?>(null) }
    var showEmployeeDialog by remember { mutableStateOf(false) }
    var salaryTarget by remember { mutableStateOf<Pair<Employee, EmployeeCompensation?>?>(null) }
    var accessTarget by remember { mutableStateOf<Employee?>(null) }
    var showExpenseDialog by remember { mutableStateOf(false) }
    var showTaskDialog by remember { mutableStateOf(false) }

    val companyLoadError = (companyState as? UiState.Error)?.message
    val openQuickSale: () -> Unit = {
        if (company != null) {
            showQuickSaleDialog = true
        } else {
            scope.launch {
                snackbarHostState.showSnackbar(
                    companyLoadError ?: "Workspace is still loading. Please wait a moment and try again."
                )
            }
        }
    }
    val openNewInvoice: () -> Unit = {
        if (company == null) {
            scope.launch {
                snackbarHostState.showSnackbar(
                    companyLoadError ?: "Workspace is still loading. Please wait a moment and try again."
                )
            }
        } else if (customers.isEmpty()) {
            showQuickSaleDialog = true
        } else {
            showInvoiceDialog = true
        }
    }

    LaunchedEffect(Unit) {
        viewModel.feedback.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }

    if (destination != ExecDestination.DASHBOARD) {
        BackHandler {
            destination = if (!destination.isPrimaryTab) ExecDestination.MORE else ExecDestination.DASHBOARD
        }
    }

    val isAdminOrOwner = role == CompanyRole.OWNER || role == CompanyRole.ADMINISTRATOR
    val primaryTabs = remember { ExecDestination.entries.filter { it.isPrimaryTab } }
    val unreadAlerts = notifications.count { it.status == "UNREAD" }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val useSidebar = maxWidth >= 700.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.navigationBars,
            topBar = {
                WorkspaceTopBar(
                    companyName = company?.name ?: companyName,
                    role = role,
                    unreadAlerts = unreadAlerts,
                    onOpenSwitcher = { showSwitcher = true },
                    onOpenAlerts = { showAlerts = true },
                    isEmployeePortal = false
                )
            },
            bottomBar = {
                if (!useSidebar) {
                    NavigationBar(containerColor = Navy900) {
                        primaryTabs.forEach { tab ->
                            val selected = destination == tab || (tab == ExecDestination.MORE && !destination.isPrimaryTab)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { destination = tab },
                                icon = {
                                    Icon(
                                        if (selected) tab.selectedIcon!! else tab.icon!!,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = PureWhite,
                                    selectedTextColor = PureWhite,
                                    indicatorColor = RoyalBlue500,
                                    unselectedIconColor = Color(0xFF94B4E8),
                                    unselectedTextColor = Color(0xFF94B4E8)
                                ),
                                modifier = Modifier.testTag("exec_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { padding ->
            Row(modifier = Modifier.fillMaxSize().padding(padding)) {
                // Deep Midnight Navy Enterprise Sidebar matching user reference screenshots
                if (useSidebar) {
                    NavySidebar(
                        companyName = company?.name ?: companyName,
                        active = destination,
                        isAdminOrOwner = isAdminOrOwner,
                        isDarkMode = isDarkMode,
                        onToggleDarkMode = onToggleDarkMode,
                        onNavigate = { destination = it },
                        onOpenSwitcher = { showSwitcher = true },
                        onSignOut = onSignOut
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    LazyColumn(
                        modifier = Modifier.widthIn(max = 920.dp).fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (companyLoadError != null) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = com.example.ui.theme.Crimson50,
                                    border = BorderStroke(1.dp, com.example.ui.theme.Crimson700.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth().testTag("workspace_error_banner")
                                ) {
                                    Text(
                                        text = companyLoadError,
                                        color = com.example.ui.theme.Crimson700,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                        }

                        when (destination) {
                            ExecDestination.DASHBOARD -> dashboardContent(
                                company = company, invoices = invoices, expenses = expenses,
                                products = products, employees = employees, tasks = tasks,
                                leaves = leaves, transactions = transactions,
                                onQuickSale = openQuickSale,
                                onNavigate = { destination = it }
                            )

                            ExecDestination.SALES -> salesAndBillingContent(
                                company = company, customers = customers, invoices = invoices,
                                showCustomers = showCustomers,
                                onToggleView = { showCustomers = it },
                                onAddCustomer = { showCustomerDialog = true },
                                onQuickSale = openQuickSale,
                                onNewInvoice = openNewInvoice,
                                onRecordPayment = { payingInvoice = it },
                                onVoidInvoice = { voidingInvoice = it },
                                onExportPdf = { inv ->
                                    val c = company ?: return@salesAndBillingContent
                                    scope.launch {
                                        val items = viewModel.loadInvoiceItems(inv.id)
                                        InvoicePdfExporter.exportAndShare(context, c, inv, items)
                                            .onFailure { snackbarHostState.showSnackbar("PDF export failed: ${it.localizedMessage}") }
                                    }
                                }
                            )

                            ExecDestination.INVENTORY -> inventoryContent(
                                company = company, products = products, movements = movements,
                                query = productQuery, showMovements = showMovements,
                                barcodeEnabled = barcodeEnabled,
                                onQueryChange = { productQuery = it },
                                onToggleView = { showMovements = it },
                                onAddProduct = {
                                    editingProduct = null
                                    skuScanEvent = null
                                    showProductDialog = true
                                },
                                onScanBarcode = { scannerTarget = BarcodeScanTarget.INVENTORY },
                                onEditProduct = {
                                    editingProduct = it
                                    skuScanEvent = null
                                    showProductDialog = true
                                },
                                onAdjustStock = { adjustingProduct = it }
                            )

                            ExecDestination.STAFF -> staffContent(
                                company = company, employees = employees, compensations = compensations,
                                canSeeSalary = isAdminOrOwner,
                                onAddEmployee = { editingEmployee = null; showEmployeeDialog = true },
                                onEditEmployee = { editingEmployee = it; showEmployeeDialog = true },
                                onEditSalary = { emp, comp -> salaryTarget = emp to comp },
                                onGrantPortalAccess = { accessTarget = it }
                            )

                            ExecDestination.MORE -> moreDirectoryContent(
                                role = role,
                                isDarkMode = isDarkMode,
                                onToggleDarkMode = onToggleDarkMode,
                                onNavigate = { destination = it },
                                onOpenSwitcher = { showSwitcher = true },
                                onSignOut = onSignOut
                            )

                            ExecDestination.FINANCE -> financeContent(
                                company = company, expenses = expenses, transactions = transactions,
                                invoices = invoices, onAddExpense = { showExpenseDialog = true }
                            )

                            ExecDestination.PAYROLL -> payrollAndAttendanceContent(
                                company = company, runs = payrollRuns, attendance = attendance,
                                leaves = leaves, canManagePayroll = isAdminOrOwner,
                                onRunPayroll = { viewModel.generatePayroll(it) },
                                onAdvanceRun = { run, target -> viewModel.advancePayroll(run, target) },
                                onReviewLeave = { lv, dec -> viewModel.reviewLeave(lv.id, dec, "") }
                            )

                            ExecDestination.TASKS -> tasksAdminContent(
                                tasks = tasks,
                                onAddTask = { showTaskDialog = true },
                                onToggleDone = { viewModel.updateTaskStatus(it.id, TaskStatus.DONE, it.employeeNote) }
                            )

                            ExecDestination.REPORTS -> reportsContent(
                                company = company, invoices = invoices, expenses = expenses,
                                products = products, employees = employees, runs = payrollRuns
                            )

                            ExecDestination.ROLES -> rolesRbacContent(
                                roles = roles,
                                canEdit = role == CompanyRole.OWNER,
                                onUpdateRole = { viewModel.updateRoleConfig(it) }
                            )

                            ExecDestination.SUBSCRIPTION -> subscriptionAndCustomPlanContent(
                                currentSub = subscription,
                                savedQuotes = quotes,
                                isOwner = role == CompanyRole.OWNER,
                                onSelectFixedPlan = { tier, cycle -> viewModel.selectFixedPlan(tier, cycle) },
                                onSaveCustomQuote = { input, submit, notes -> viewModel.saveCustomQuote(input, submit, notes) }
                            )

                            ExecDestination.AUDIT -> auditLogsContent(auditLogs)

                            ExecDestination.SETTINGS -> {
                                if (company != null) {
                                    item {
                                        CompanySettingsSection(company = company) { n, ln, e, p, a, t, cc, cs, tr, tb, pre, mode ->
                                            viewModel.updateSettings(n, ln, e, p, a, t, cc, cs, tr, tb, pre, mode)
                                        }
                                    }
                                } else {
                                    item {
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = companyLoadError ?: "Loading company settings…",
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                style = MaterialTheme.typography.bodyMedium,
                                                modifier = Modifier.padding(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSwitcher) {
        CompanySwitcherSheet(
            links = companyLinks,
            activeCompanyId = companyId,
            onSelect = onSwitchCompany,
            onCreateNew = onCreateNewCompany,
            onDismiss = { showSwitcher = false }
        )
    }

    if (showAlerts) {
        AlertDialog(
            onDismissRequest = { showAlerts = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Notifications") },
            text = {
                if (notifications.isEmpty()) Text("No alerts right now.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    notifications.take(10).forEach { n ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (n.status == "UNREAD") RoyalBlue500.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth().clickable { viewModel.markNotificationRead(n.id) }
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(n.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                Text(n.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAlerts = false }) { Text("Close") } }
        )
    }

    if (showQuickSaleDialog && company != null) {
        QuickSaleDialog(
            company = company,
            products = products,
            barcodeEnabled = barcodeEnabled,
            scannedBarcodeEvent = quickSaleScanEvent,
            onScanBarcode = { scannerTarget = BarcodeScanTarget.QUICK_SALE },
            onCompleteSale = { lines, label, method, paid, deduct, notes, idem ->
                viewModel.createQuickSale(lines, label, method, paid, false, deduct, notes, idem) {
                    showQuickSaleDialog = false
                }
            },
            onDismiss = { showQuickSaleDialog = false }
        )
    }

    if (showProductDialog) {
        ProductFormDialog(
            initial = editingProduct,
            barcodeEnabled = barcodeEnabled,
            skuScanEvent = skuScanEvent,
            onScanSku = { scannerTarget = BarcodeScanTarget.PRODUCT_FORM },
            onSave = { name, sku, cat, buy, sell, stock, low, tax, unit ->
                viewModel.saveProduct(editingProduct?.id, name, sku, cat, buy, sell, stock, low, tax, unit) {
                    showProductDialog = false
                    skuScanEvent = null
                }
            },
            onDismiss = {
                showProductDialog = false
                skuScanEvent = null
            }
        )
    }

    scannerTarget?.let { target ->
        BarcodeScannerDialog(
            title = when (target) {
                BarcodeScanTarget.INVENTORY -> "Scan Product Barcode"
                BarcodeScanTarget.PRODUCT_FORM -> "Scan SKU / Barcode"
                BarcodeScanTarget.QUICK_SALE -> "Scan Item to Bill"
            },
            subtitle = when (target) {
                BarcodeScanTarget.QUICK_SALE -> "Matches existing stock items by barcode"
                else -> "Works with EAN, UPC, Code 128, QR & medicine labels"
            },
            onBarcodeScanned = { code ->
                scannerTarget = null
                when (target) {
                    BarcodeScanTarget.INVENTORY -> {
                        val existing = products.firstOrNull { it.sku.equals(code, ignoreCase = true) }
                        if (existing != null) {
                            editingProduct = existing
                            skuScanEvent = null
                            showProductDialog = true
                            scope.launch {
                                snackbarHostState.showSnackbar("Found ${existing.name} ($code) — ready to edit.")
                            }
                        } else {
                            editingProduct = null
                            skuScanEvent = System.nanoTime() to code
                            showProductDialog = true
                            scope.launch {
                                snackbarHostState.showSnackbar("Barcode $code scanned — enter name & price.")
                            }
                        }
                    }

                    BarcodeScanTarget.PRODUCT_FORM -> {
                        skuScanEvent = System.nanoTime() to code
                    }

                    BarcodeScanTarget.QUICK_SALE -> {
                        quickSaleScanEvent = System.nanoTime() to code
                    }
                }
            },
            onDismiss = { scannerTarget = null }
        )
    }

    adjustingProduct?.let { prod ->
        StockAdjustDialog(
            product = prod,
            onConfirm = { type, qty, reason ->
                viewModel.adjustStock(prod.id, type, qty, reason) { adjustingProduct = null }
            },
            onDismiss = { adjustingProduct = null }
        )
    }

    if (showCustomerDialog) {
        CustomerFormDialog(
            onSave = { n, b, e, p, a, t ->
                viewModel.addCustomer(n, b, e, p, a, t) { showCustomerDialog = false }
            },
            onDismiss = { showCustomerDialog = false }
        )
    }

    if (showInvoiceDialog && company != null) {
        CreateInvoiceDialog(
            company = company,
            customers = customers,
            products = products,
            onIssue = { cust, lines, inter, due, notes, idem ->
                viewModel.createInvoice(cust, lines, inter, due, notes, idem) { showInvoiceDialog = false }
            },
            onDismiss = { showInvoiceDialog = false }
        )
    }

    payingInvoice?.let { inv ->
        val due = (inv.grandTotalMinor - inv.amountPaidMinor).coerceAtLeast(0L)
        var amountText by remember(inv.id) { mutableStateOf((due / 100.0).toString()) }
        AlertDialog(
            onDismissRequest = { payingInvoice = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Record Payment · ${inv.invoiceNumber}") },
            text = {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount Received (${company?.currencySymbol ?: "₹"})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.recordPayment(inv, CompanyCalculators.parseMajorToMinor(amountText)) { payingInvoice = null }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue600)
                ) { Text("Save Payment") }
            },
            dismissButton = { TextButton(onClick = { payingInvoice = null }) { Text("Cancel") } }
        )
    }

    voidingInvoice?.let { inv ->
        ConfirmActionDialog(
            title = "Void ${inv.invoiceNumber}?",
            message = "Voiding permanently locks this invoice and preserves audit history.",
            confirmLabel = "Void Invoice",
            destructive = true,
            onConfirm = { viewModel.voidInvoice(inv) },
            onDismiss = { voidingInvoice = null }
        )
    }

    if (showEmployeeDialog) {
        EmployeeFormDialog(
            initial = editingEmployee,
            onSave = { code, name, email, phone, desig, dept, status, linkedUid ->
                viewModel.saveEmployee(editingEmployee?.id, code, name, email, phone, desig, dept, "", status, linkedUid) {
                    showEmployeeDialog = false
                }
            },
            onDismiss = { showEmployeeDialog = false }
        )
    }

    salaryTarget?.let { (emp, comp) ->
        var base by remember(emp.id) { mutableStateOf(comp?.let { (it.baseSalaryMinor / 100.0).toString() } ?: "") }
        var allow by remember(emp.id) { mutableStateOf(comp?.let { (it.allowancesMinor / 100.0).toString() } ?: "0") }
        var ded by remember(emp.id) { mutableStateOf(comp?.let { (it.deductionsMinor / 100.0).toString() } ?: "0") }
        AlertDialog(
            onDismissRequest = { salaryTarget = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Salary · ${emp.fullName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = base, onValueChange = { base = it }, label = { Text("Base Monthly Salary") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = allow, onValueChange = { allow = it }, label = { Text("Allowances") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = ded, onValueChange = { ded = it }, label = { Text("Deductions") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveCompensation(
                            emp.id,
                            CompanyCalculators.parseMajorToMinor(base),
                            CompanyCalculators.parseMajorToMinor(allow),
                            CompanyCalculators.parseMajorToMinor(ded)
                        ) { salaryTarget = null }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue600)
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { salaryTarget = null }) { Text("Cancel") } }
        )
    }

    accessTarget?.let { emp ->
        GrantAccessDialog(
            employee = emp,
            onGrant = { targetUid, targetRole ->
                viewModel.grantMemberAccess(targetUid, emp.fullName, emp.email, targetRole, emp.id) {
                    accessTarget = null
                }
            },
            onDismiss = { accessTarget = null }
        )
    }

    if (showExpenseDialog) {
        ExpenseFormDialog(
            onSave = { cat, vendor, amt, tax, method, date, notes ->
                viewModel.recordExpense(cat, vendor, amt, tax, method, date, notes) { showExpenseDialog = false }
            },
            onDismiss = { showExpenseDialog = false }
        )
    }

    if (showTaskDialog) {
        CreateTaskDialog(
            employees = employees,
            onCreate = { title, desc, empId, empUid, empName, prio, due ->
                viewModel.createTask(title, desc, empId, empUid, empName, prio, due) { showTaskDialog = false }
            },
            onDismiss = { showTaskDialog = false }
        )
    }
}

@Composable
private fun NavySidebar(
    companyName: String,
    active: ExecDestination,
    isAdminOrOwner: Boolean,
    isDarkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    onNavigate: (ExecDestination) -> Unit,
    onOpenSwitcher: () -> Unit,
    onSignOut: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(236.dp)
            .fillMaxHeight()
            .background(Brush.verticalGradient(listOf(Navy900, Navy950)))
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_companyos_logo_1798709198631),
                contentDescription = "CompanyOS Logo",
                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp))
            )
            Column {
                Text("CompanyOS", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = PureWhite)
                Text("One Control Centre", style = MaterialTheme.typography.labelSmall, color = SkyBlue400.copy(alpha = 0.85f))
            }
        }
        Spacer(Modifier.height(6.dp))

        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            SidebarNavItem(ExecDestination.DASHBOARD, Icons.Outlined.Dashboard, "Dashboard", active == ExecDestination.DASHBOARD) { onNavigate(ExecDestination.DASHBOARD) }
            SidebarNavItem(ExecDestination.INVENTORY, Icons.Outlined.Inventory2, "Inventory", active == ExecDestination.INVENTORY) { onNavigate(ExecDestination.INVENTORY) }
            SidebarNavItem(ExecDestination.SALES, Icons.AutoMirrored.Outlined.ReceiptLong, "Billing & POS", active == ExecDestination.SALES) { onNavigate(ExecDestination.SALES) }
            SidebarNavItem(ExecDestination.FINANCE, Icons.Outlined.AccountBalanceWallet, "Finance", active == ExecDestination.FINANCE) { onNavigate(ExecDestination.FINANCE) }
            SidebarNavItem(ExecDestination.PAYROLL, Icons.Outlined.Badge, "Payroll", active == ExecDestination.PAYROLL) { onNavigate(ExecDestination.PAYROLL) }
            SidebarNavItem(ExecDestination.STAFF, Icons.Outlined.People, "Employees", active == ExecDestination.STAFF) { onNavigate(ExecDestination.STAFF) }
            SidebarNavItem(ExecDestination.TASKS, Icons.Outlined.TaskAlt, "Tasks", active == ExecDestination.TASKS) { onNavigate(ExecDestination.TASKS) }
            SidebarNavItem(ExecDestination.REPORTS, Icons.Outlined.Analytics, "Reports", active == ExecDestination.REPORTS) { onNavigate(ExecDestination.REPORTS) }
            SidebarNavItem(ExecDestination.SETTINGS, Icons.Outlined.Settings, "Settings", active == ExecDestination.SETTINGS) { onNavigate(ExecDestination.SETTINGS) }
        }

        // Company Switcher Card
        Surface(
            onClick = onOpenSwitcher,
            shape = RoundedCornerShape(12.dp),
            color = Navy850,
            border = BorderStroke(1.dp, Navy800),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.Business, contentDescription = null, tint = SkyBlue400, modifier = Modifier.size(18.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Current Company", style = MaterialTheme.typography.labelSmall, color = Color(0xFF94B4E8))
                    Text(companyName, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = PureWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        if (isAdminOrOwner) {
            Surface(
                onClick = { onNavigate(ExecDestination.SUBSCRIPTION) },
                shape = RoundedCornerShape(12.dp),
                color = GoldAccent.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.WorkspacePremium, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(18.dp))
                    Text("Plans & Custom", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = GoldAccent)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.DarkMode, contentDescription = null, tint = Color(0xFF94B4E8), modifier = Modifier.size(16.dp))
                Text("Dark Mode", style = MaterialTheme.typography.labelSmall, color = Color(0xFFC5D8FA))
            }
            Switch(checked = isDarkMode, onCheckedChange = onToggleDarkMode)
        }

        Surface(
            onClick = onSignOut,
            shape = RoundedCornerShape(10.dp),
            color = Color.Transparent,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = "Sign Out", tint = Crimson200, modifier = Modifier.size(18.dp))
                Text("Logout", style = MaterialTheme.typography.labelMedium, color = Crimson200)
            }
        }
    }
}

@Composable
private fun SidebarNavItem(
    dest: ExecDestination,
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bgModifier = if (selected) {
        Modifier.background(Brush.horizontalGradient(listOf(RoyalBlue600, RoyalBlue500)), RoundedCornerShape(12.dp))
    } else {
        Modifier
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .then(bgModifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp)
            .testTag("sidebar_${dest.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, contentDescription = label, tint = if (selected) PureWhite else Color(0xFF9CB8E8), modifier = Modifier.size(19.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
            color = if (selected) PureWhite else Color(0xFFD1E0FA),
            maxLines = 1
        )
    }
}
