package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.CompanyRepository
import com.example.data.firebase.OperationsRepository
import com.example.data.firebase.UiState
import com.example.data.firebase.asUiState
import com.example.data.firebase.friendlyMessage
import com.example.data.model.AppNotification
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.AuditLog
import com.example.data.model.BillingCycle
import com.example.data.model.BusinessTask
import com.example.data.model.Company
import com.example.data.model.CompanyLink
import com.example.data.model.CompanyRole
import com.example.data.model.CompanySubscription
import com.example.data.model.CustomPlanQuote
import com.example.data.model.Customer
import com.example.data.model.Employee
import com.example.data.model.EmployeeCompensation
import com.example.data.model.Expense
import com.example.data.model.FinancialTransaction
import com.example.data.model.InventoryMovement
import com.example.data.model.Invoice
import com.example.data.model.InvoiceItem
import com.example.data.model.LeaveRequest
import com.example.data.model.LeaveStatus
import com.example.data.model.LeaveType
import com.example.data.model.Membership
import com.example.data.model.MovementType
import com.example.data.model.OperatingMode
import com.example.data.model.PayrollRun
import com.example.data.model.PayrollStatus
import com.example.data.model.Payslip
import com.example.data.model.PlanTier
import com.example.data.model.Product
import com.example.data.model.RoleConfig
import com.example.data.model.TaskPriority
import com.example.data.model.TaskStatus
import com.example.data.model.TaxRegime
import com.example.data.model.UserProfile
import com.example.domain.CustomPlanInput
import com.example.domain.InvoiceLineDraft
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ActiveWorkspace(
    val companyId: String,
    val companyName: String,
    val role: CompanyRole,
    val operatingMode: OperatingMode
)

data class SessionUiState(
    val isLoading: Boolean = true,
    val profile: UserProfile? = null,
    val links: List<CompanyLink> = emptyList(),
    val activeWorkspace: ActiveWorkspace? = null,
    val showOnboarding: Boolean = false,
    val error: String? = null
)

class SessionViewModel(
    private val uid: String,
    private val companyRepo: CompanyRepository
) : ViewModel() {

    private val _selectedCompanyId = MutableStateFlow<String?>(null)
    private val _showOnboarding = MutableStateFlow(false)
    private val _isBusy = MutableStateFlow(false)
    private val _retryTick = MutableStateFlow(0)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            companyRepo.syncUserProfile()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val linksFlow = _retryTick.flatMapLatest {
        companyRepo.observeCompanyLinks(uid).asUiState("Unable to load workspaces")
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val profileFlow = _retryTick.flatMapLatest {
        companyRepo.observeUserProfile(uid).asUiState("Unable to load profile")
    }

    fun retrySync() {
        _retryTick.value += 1
        viewModelScope.launch {
            companyRepo.syncUserProfile()
        }
    }

    val uiState: StateFlow<SessionUiState> = combine(
        profileFlow,
        linksFlow,
        _selectedCompanyId,
        _showOnboarding
    ) { profState, linksState, manualId, forceOnboard ->
        if (linksState is UiState.Loading) {
            return@combine SessionUiState(isLoading = true)
        }
        val links = (linksState as? UiState.Success)?.data ?: emptyList()
        val profile = (profState as? UiState.Success)?.data
        val err = (linksState as? UiState.Error)?.message ?: (profState as? UiState.Error)?.message

        val pickedId = manualId ?: profile?.lastActiveCompanyId?.takeIf { id -> links.any { it.companyId == id } }
        val activeLink = links.firstOrNull { it.companyId == pickedId } ?: links.firstOrNull()
        val active = activeLink?.let {
            ActiveWorkspace(
                companyId = it.companyId,
                companyName = it.companyName,
                role = CompanyRole.fromRaw(it.role),
                operatingMode = OperatingMode.fromRaw(it.operatingMode)
            )
        }
        SessionUiState(
            isLoading = false,
            profile = profile,
            links = links,
            activeWorkspace = active,
            showOnboarding = forceOnboard || links.isEmpty(),
            error = err
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), SessionUiState(isLoading = true))

    fun switchCompany(companyId: String) {
        _selectedCompanyId.value = companyId
        _showOnboarding.value = false
        viewModelScope.launch {
            companyRepo.saveLastActiveCompany(companyId)
        }
    }

    fun openNewCompanyWizard() {
        _showOnboarding.value = true
    }

    fun closeOnboardingIfHasCompany() {
        if (uiState.value.links.isNotEmpty()) {
            _showOnboarding.value = false
        }
    }

    fun createCompany(
        name: String,
        legalName: String,
        category: String,
        operatingMode: OperatingMode,
        contactEmail: String,
        contactPhone: String,
        address: String,
        taxId: String,
        currencyCode: String,
        currencySymbol: String,
        taxRegime: TaxRegime,
        defaultTaxRateBps: Long,
        fiscalYearStartMonth: Long,
        invoicePrefix: String,
        onCreated: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = companyRepo.createCompanyWorkspace(
                name = name,
                legalName = legalName,
                category = category,
                operatingMode = operatingMode,
                contactEmail = contactEmail,
                contactPhone = contactPhone,
                address = address,
                taxId = taxId,
                currencyCode = currencyCode,
                currencySymbol = currencySymbol,
                taxRegime = taxRegime,
                defaultTaxRateBps = defaultTaxRateBps,
                fiscalYearStartMonth = fiscalYearStartMonth,
                invoicePrefix = invoicePrefix
            )
            _isBusy.value = false
            result.onSuccess { id ->
                _selectedCompanyId.value = id
                _showOnboarding.value = false
                _messages.tryEmit("Workspace created.")
                onCreated()
            }.onFailure { err ->
                _messages.tryEmit(friendlyMessage(err, "Unable to create workspace."))
            }
        }
    }
}

/**
 * Scoped Executive / Admin / Manager ViewModel strictly keyed to (uid, companyId).
 * Detached automatically on company switch or sign-out.
 */
class ExecutiveViewModel(
    private val uid: String,
    private val companyId: String,
    private val actorRole: CompanyRole,
    private val companyRepo: CompanyRepository,
    private val opsRepo: OperationsRepository
) : ViewModel() {

    private val _feedback = MutableSharedFlow<String>(extraBufferCapacity = 6)
    val feedback: SharedFlow<String> = _feedback.asSharedFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val isAdminOrOwner = actorRole == CompanyRole.OWNER || actorRole == CompanyRole.ADMINISTRATOR

    val companyState: StateFlow<UiState<Company?>> =
        companyRepo.observeCompany(companyId).asUiState("Unable to load company")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val rolesState: StateFlow<UiState<List<RoleConfig>>> =
        companyRepo.observeRoles(companyId).asUiState("Unable to load roles")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val productsState: StateFlow<List<Product>> =
        opsRepo.observeProducts(companyId).asUiState()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
            .let { state ->
                MutableStateFlow<List<Product>>(emptyList()).also { target ->
                    viewModelScope.launch {
                        state.collect { if (it is UiState.Success) target.value = it.data }
                    }
                }
            }

    val movementsState: StateFlow<List<InventoryMovement>> =
        opsRepo.observeInventoryMovements(companyId).asUiState()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
            .let { mapSuccessList(it) }

    val customersState: StateFlow<List<Customer>> =
        opsRepo.observeCustomers(companyId).asUiState()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
            .let { mapSuccessList(it) }

    val invoicesState: StateFlow<List<Invoice>> =
        opsRepo.observeInvoices(companyId).asUiState()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
            .let { mapSuccessList(it) }

    val expensesState: StateFlow<List<Expense>> =
        if (isAdminOrOwner) {
            opsRepo.observeExpenses(companyId).asUiState()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
                .let { mapSuccessList(it) }
        } else MutableStateFlow(emptyList())

    val transactionsState: StateFlow<List<FinancialTransaction>> =
        if (isAdminOrOwner) {
            opsRepo.observeTransactions(companyId).asUiState()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
                .let { mapSuccessList(it) }
        } else MutableStateFlow(emptyList())

    val employeesState: StateFlow<List<Employee>> =
        opsRepo.observeEmployees(companyId).asUiState()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
            .let { mapSuccessList(it) }

    val compensationsState: StateFlow<List<EmployeeCompensation>> =
        if (isAdminOrOwner) {
            opsRepo.observeCompensations(companyId).asUiState()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
                .let { mapSuccessList(it) }
        } else MutableStateFlow(emptyList())

    val attendanceState: StateFlow<List<AttendanceRecord>> =
        opsRepo.observeAttendanceAll(companyId).asUiState()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
            .let { mapSuccessList(it) }

    val leavesState: StateFlow<List<LeaveRequest>> =
        opsRepo.observeLeavesAll(companyId).asUiState()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
            .let { mapSuccessList(it) }

    val payrollRunsState: StateFlow<List<PayrollRun>> =
        if (isAdminOrOwner) {
            opsRepo.observePayrollRuns(companyId).asUiState()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
                .let { mapSuccessList(it) }
        } else MutableStateFlow(emptyList())

    val payslipsState: StateFlow<List<Payslip>> =
        if (isAdminOrOwner) {
            opsRepo.observePayslipsAll(companyId).asUiState()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
                .let { mapSuccessList(it) }
        } else MutableStateFlow(emptyList())

    val tasksState: StateFlow<List<BusinessTask>> =
        opsRepo.observeTasksAll(companyId).asUiState()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
            .let { mapSuccessList(it) }

    val notificationsState: StateFlow<List<AppNotification>> =
        opsRepo.observeNotifications(companyId, uid).asUiState()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
            .let { mapSuccessList(it) }

    val membershipsState: StateFlow<List<Membership>> =
        if (isAdminOrOwner) {
            companyRepo.observeMemberships(companyId).asUiState()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
                .let { mapSuccessList(it) }
        } else MutableStateFlow(emptyList())

    val auditLogsState: StateFlow<List<AuditLog>> =
        if (isAdminOrOwner) {
            companyRepo.observeAuditLogs(companyId).asUiState()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
                .let { mapSuccessList(it) }
        } else MutableStateFlow(emptyList())

    val subscriptionState: StateFlow<CompanySubscription?> =
        if (isAdminOrOwner) {
            MutableStateFlow<CompanySubscription?>(null).also { target ->
                viewModelScope.launch {
                    opsRepo.observeSubscription(companyId).asUiState().collect {
                        if (it is UiState.Success) target.value = it.data
                    }
                }
            }
        } else MutableStateFlow(null)

    val customQuotesState: StateFlow<List<CustomPlanQuote>> =
        if (actorRole == CompanyRole.OWNER) {
            opsRepo.observeCustomQuotes(companyId).asUiState()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
                .let { mapSuccessList(it) }
        } else MutableStateFlow(emptyList())

    private fun <T> mapSuccessList(src: StateFlow<UiState<List<T>>>): StateFlow<List<T>> =
        MutableStateFlow<List<T>>(emptyList()).also { target ->
            viewModelScope.launch {
                src.collect { if (it is UiState.Success) target.value = it.data }
            }
        }

    private fun runMutation(successMsg: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = block()
            _isSaving.value = false
            res.onSuccess { _feedback.tryEmit(successMsg) }
                .onFailure { _feedback.tryEmit(friendlyMessage(it, "Operation failed.")) }
        }
    }

    fun currentCompany(): Company? = (companyState.value as? UiState.Success)?.data

    private fun requireCompanyOrWarn(): Company? {
        val state = companyState.value
        if (state is UiState.Success && state.data != null) return state.data
        val msg = (state as? UiState.Error)?.message
            ?: "Workspace is still loading. Please wait a moment and try again."
        _feedback.tryEmit(msg)
        return null
    }

    // ---- Product & Inventory Actions ----
    fun saveProduct(
        existingId: String?,
        name: String,
        sku: String,
        category: String,
        purchasePriceMinor: Long,
        sellingPriceMinor: Long,
        stockQuantity: Long,
        lowStockThreshold: Long,
        taxRateBps: Long,
        unit: String,
        onDone: () -> Unit = {}
    ) = runMutation(if (existingId == null) "Product created." else "Product updated.") {
        opsRepo.saveProduct(companyId, existingId, name, sku, category, purchasePriceMinor, sellingPriceMinor, stockQuantity, lowStockThreshold, taxRateBps, unit, actorRole.name)
            .also { if (it.isSuccess) onDone() }
    }

    fun adjustStock(productId: String, type: MovementType, qty: Long, reason: String, onDone: () -> Unit = {}) =
        runMutation("Stock adjusted.") {
            opsRepo.adjustStockAtomic(companyId, productId, type, qty, reason, actorRole.name)
                .also { if (it.isSuccess) onDone() }
        }

    // ---- Customers & Invoices ----
    fun addCustomer(
        name: String, businessName: String, email: String, phone: String, address: String, taxId: String,
        onDone: () -> Unit = {}
    ) = runMutation("Customer added.") {
        opsRepo.saveCustomer(companyId, name, businessName, email, phone, address, taxId, actorRole.name)
            .map { Unit }
            .also { if (it.isSuccess) onDone() }
    }

    fun createInvoice(
        customer: Customer, lines: List<InvoiceLineDraft>, interStateGst: Boolean, dueDate: String, notes: String,
        idempotencyKey: String, onDone: (String) -> Unit = {}
    ) {
        val company = requireCompanyOrWarn() ?: return
        viewModelScope.launch {
            _isSaving.value = true
            val res = opsRepo.createInvoiceAtomic(company, customer, lines, interStateGst, dueDate, notes, idempotencyKey, actorRole.name)
            _isSaving.value = false
            res.onSuccess { invNo ->
                _feedback.tryEmit("Invoice $invNo issued.")
                onDone(invNo)
            }.onFailure { _feedback.tryEmit(friendlyMessage(it, "Could not issue invoice.")) }
        }
    }

    fun createQuickSale(
        lines: List<InvoiceLineDraft>,
        walkInLabel: String,
        paymentMethod: String,
        paidImmediately: Boolean,
        interStateGst: Boolean,
        deductStock: Boolean,
        notes: String,
        idempotencyKey: String,
        onDone: (String) -> Unit = {}
    ) {
        val company = requireCompanyOrWarn() ?: return
        viewModelScope.launch {
            _isSaving.value = true
            val res = opsRepo.createQuickSaleAtomic(
                company, lines, walkInLabel, paymentMethod, paidImmediately,
                interStateGst, deductStock, notes, idempotencyKey, actorRole.name
            )
            _isSaving.value = false
            res.onSuccess { invNo ->
                _feedback.tryEmit("Quick bill $invNo ${if (paidImmediately) "paid & saved" else "saved as due"}.")
                onDone(invNo)
            }.onFailure { _feedback.tryEmit(friendlyMessage(it, "Could not save quick bill.")) }
        }
    }

    suspend fun loadInvoiceItems(invoiceId: String): List<InvoiceItem> =
        opsRepo.getInvoiceItems(companyId, invoiceId).getOrDefault(emptyList())

    fun recordPayment(invoice: Invoice, amountMinor: Long, onDone: () -> Unit = {}) =
        runMutation("Payment recorded.") {
            opsRepo.recordInvoicePayment(companyId, invoice, amountMinor, actorRole.name)
                .also { if (it.isSuccess) onDone() }
        }

    fun voidInvoice(invoice: Invoice) = runMutation("Invoice voided.") {
        opsRepo.voidInvoice(companyId, invoice, actorRole.name)
    }

    // ---- Expenses ----
    fun recordExpense(category: String, vendor: String, amountMinor: Long, taxMinor: Long, method: String, date: String, notes: String, onDone: () -> Unit = {}) {
        val company = requireCompanyOrWarn() ?: return
        runMutation("Expense recorded.") {
            opsRepo.recordExpense(company, category, vendor, amountMinor, taxMinor, method, date, notes, actorRole.name)
                .also { if (it.isSuccess) onDone() }
        }
    }

    // ---- Employees & Access ----
    fun saveEmployee(
        existingId: String?, code: String, fullName: String, email: String, phone: String,
        designation: String, department: String, joiningDate: String, status: String, linkedUid: String,
        onDone: () -> Unit = {}
    ) {
        val company = requireCompanyOrWarn() ?: return
        runMutation(if (existingId == null) "Employee added." else "Employee updated.") {
            opsRepo.saveEmployee(company, existingId, code, fullName, email, phone, designation, department, joiningDate, status, linkedUid, actorRole.name)
                .map { Unit }
                .also { if (it.isSuccess) onDone() }
        }
    }

    fun saveCompensation(employeeId: String, baseMinor: Long, allowancesMinor: Long, deductionsMinor: Long, onDone: () -> Unit = {}) {
        val company = requireCompanyOrWarn() ?: return
        runMutation("Salary structure saved.") {
            opsRepo.saveCompensation(company, employeeId, baseMinor, allowancesMinor, deductionsMinor, actorRole.name)
                .also { if (it.isSuccess) onDone() }
        }
    }

    fun grantMemberAccess(targetUid: String, name: String, email: String, role: CompanyRole, employeeId: String, onDone: () -> Unit = {}) {
        val company = requireCompanyOrWarn() ?: return
        runMutation("Workspace role assigned.") {
            companyRepo.addOrUpdateMember(company, targetUid, name, email, role, employeeId, actorRole.name)
                .also { if (it.isSuccess) onDone() }
        }
    }

    fun updateRoleConfig(role: RoleConfig) = runMutation("Permissions updated.") {
        companyRepo.updateRoleConfig(companyId, role, actorRole.name)
    }

    // ---- Attendance, Leaves & Payroll ----
    fun reviewLeave(leaveId: String, decision: LeaveStatus, note: String) =
        runMutation("Leave ${decision.label.lowercase()}.") {
            opsRepo.reviewLeave(companyId, leaveId, decision, note, actorRole.name)
        }

    fun generatePayroll(periodKey: String) {
        val company = requireCompanyOrWarn() ?: return
        runMutation("Payroll draft generated for $periodKey.") {
            opsRepo.generatePayrollRun(company, periodKey, employeesState.value, compensationsState.value, actorRole.name)
        }
    }

    fun advancePayroll(run: PayrollRun, target: PayrollStatus) {
        val company = requireCompanyOrWarn() ?: return
        runMutation("Payroll marked as ${target.label}.") {
            opsRepo.advancePayrollStatus(company, run, target, payslipsState.value, actorRole.name)
        }
    }

    // ---- Tasks & Notifications ----
    fun createTask(title: String, desc: String, empId: String, empUid: String, empName: String, priority: TaskPriority, dueDate: String, onDone: () -> Unit = {}) =
        runMutation("Task assigned.") {
            opsRepo.createTask(companyId, title, desc, empId, empUid, empName, priority, dueDate, actorRole.name)
                .also { if (it.isSuccess) onDone() }
        }

    fun updateTaskStatus(taskId: String, status: TaskStatus, note: String) =
        runMutation("Task updated.") { opsRepo.updateTaskEmployeeStatus(companyId, taskId, status, note) }

    fun markNotificationRead(id: String) = runMutation("Alert cleared.") {
        opsRepo.markNotificationRead(companyId, id)
    }

    // ---- Company Settings & Subscriptions ----
    fun updateSettings(
        name: String, legalName: String, email: String, phone: String, address: String, taxId: String,
        currencyCode: String, currencySymbol: String, taxRegime: TaxRegime, defaultTaxRateBps: Long,
        invoicePrefix: String, mode: OperatingMode
    ) = runMutation("Settings saved.") {
        companyRepo.updateCompanySettings(
            companyId, name, legalName, email, phone, address, taxId,
            currencyCode, currencySymbol, taxRegime, defaultTaxRateBps, invoicePrefix, mode, actorRole.name
        )
    }

    fun selectFixedPlan(tier: PlanTier, cycle: BillingCycle) {
        val company = requireCompanyOrWarn() ?: return
        runMutation("${tier.label} plan selected (payment gateway deferred).") {
            opsRepo.selectFixedPlan(company, tier, cycle, actorRole.name)
        }
    }

    fun saveCustomQuote(input: CustomPlanInput, submitRequest: Boolean, notes: String) {
        val company = requireCompanyOrWarn() ?: return
        runMutation(if (submitRequest) "Custom quote saved & requested." else "Custom quote draft saved.") {
            opsRepo.saveCustomPlanQuote(company, input, submitRequest, notes, actorRole.name)
        }
    }
}

/**
 * Strictly isolated Employee Portal ViewModel.
 * Attaches ZERO listeners to finance, invoices, customers, inventory, payrollRuns, other staff, or auditLogs.
 */
class EmployeePortalViewModel(
    private val uid: String,
    private val companyId: String,
    private val companyRepo: CompanyRepository,
    private val opsRepo: OperationsRepository
) : ViewModel() {

    private val _feedback = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val feedback: SharedFlow<String> = _feedback.asSharedFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    val companyState: StateFlow<Company?> = MutableStateFlow<Company?>(null).also { target ->
        viewModelScope.launch {
            companyRepo.observeCompany(companyId).asUiState().collect {
                if (it is UiState.Success) target.value = it.data
            }
        }
    }

    val myEmployeeState: StateFlow<Employee?> = MutableStateFlow<Employee?>(null).also { target ->
        viewModelScope.launch {
            opsRepo.observeMyEmployeeProfile(companyId, uid).asUiState().collect {
                if (it is UiState.Success) target.value = it.data
            }
        }
    }

    val myTasksState: StateFlow<List<BusinessTask>> = mapList(opsRepo.observeTasksMine(companyId, uid))
    val myAttendanceState: StateFlow<List<AttendanceRecord>> = mapList(opsRepo.observeAttendanceMine(companyId, uid))
    val myLeavesState: StateFlow<List<LeaveRequest>> = mapList(opsRepo.observeLeavesMine(companyId, uid))
    val myPayslipsState: StateFlow<List<Payslip>> = mapList(opsRepo.observePayslipsMine(companyId, uid))
    val myNotificationsState: StateFlow<List<AppNotification>> = mapList(opsRepo.observeNotifications(companyId, uid))

    private fun <T> mapList(flow: kotlinx.coroutines.flow.Flow<List<T>>): StateFlow<List<T>> =
        MutableStateFlow<List<T>>(emptyList()).also { target ->
            viewModelScope.launch {
                flow.asUiState().collect { if (it is UiState.Success) target.value = it.data }
            }
        }

    private fun exec(okMsg: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = block()
            _isSaving.value = false
            res.onSuccess { _feedback.tryEmit(okMsg) }
                .onFailure { _feedback.tryEmit(friendlyMessage(it, "Request failed.")) }
        }
    }

    fun checkIn(status: AttendanceStatus = AttendanceStatus.PRESENT, notes: String = "") {
        val emp = myEmployeeState.value
        exec("Checked in for today.") {
            opsRepo.checkInAttendance(
                companyId,
                emp?.id.orEmpty().ifBlank { uid },
                emp?.fullName ?: companyRepo.currentDisplayName(),
                status,
                notes
            )
        }
    }

    fun checkOut(record: AttendanceRecord) {
        val elapsed = computeMinutes(record.checkInTime, OperationsRepository.nowTime())
        exec("Checked out.") { opsRepo.checkOutAttendance(companyId, record.id, elapsed) }
    }

    fun submitLeave(type: LeaveType, startDate: String, endDate: String, reason: String, onDone: () -> Unit = {}) {
        val emp = myEmployeeState.value
        exec("Leave request submitted.") {
            opsRepo.submitLeaveRequest(
                companyId,
                emp?.id.orEmpty().ifBlank { uid },
                emp?.fullName ?: companyRepo.currentDisplayName(),
                type, startDate, endDate, reason
            ).also { if (it.isSuccess) onDone() }
        }
    }

    fun cancelLeave(leaveId: String) = exec("Leave request cancelled.") {
        opsRepo.cancelOwnLeave(companyId, leaveId)
    }

    fun updateMyTask(taskId: String, status: TaskStatus, note: String) = exec("Task status saved.") {
        opsRepo.updateTaskEmployeeStatus(companyId, taskId, status, note)
    }

    fun markAlertRead(id: String) = exec("Marked as read.") {
        opsRepo.markNotificationRead(companyId, id)
    }

    private fun computeMinutes(start: String, end: String): Long = try {
        val sParts = start.split(":").map { it.toInt() }
        val eParts = end.split(":").map { it.toInt() }
        val sm = sParts[0] * 60 + sParts[1]
        val em = eParts[0] * 60 + eParts[1]
        (em - sm).coerceIn(0, 1440).toLong()
    } catch (_: Exception) {
        0L
    }
}
