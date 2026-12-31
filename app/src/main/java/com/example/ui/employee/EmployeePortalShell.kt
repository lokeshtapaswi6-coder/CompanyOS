package com.example.ui.employee

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.firebase.OperationsRepository
import com.example.data.model.AttendanceStatus
import com.example.data.model.BusinessTask
import com.example.data.model.CompanyLink
import com.example.data.model.CompanyRole
import com.example.data.model.LeaveStatus
import com.example.data.model.LeaveType
import com.example.data.model.Payslip
import com.example.data.model.TaskStatus
import com.example.domain.CompanyCalculators
import com.example.ui.components.BadgeTone
import com.example.ui.components.CompanyCard
import com.example.ui.components.CompanySwitcherSheet
import com.example.ui.components.EmptyModuleState
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.WorkspaceTopBar
import com.example.ui.theme.Crimson700
import com.example.ui.theme.Indigo900
import com.example.ui.theme.MonoCodeSmall
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Slate100
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate50
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate600
import com.example.ui.theme.Slate900
import com.example.ui.theme.Teal50
import com.example.ui.theme.Teal700
import com.example.ui.viewmodel.EmployeePortalViewModel

private enum class EmpTab(
    val label: String,
    val selectedIcon: ImageVector,
    val icon: ImageVector
) {
    HOME("Home", Icons.Filled.Home, Icons.Outlined.Home),
    TASKS("Tasks", Icons.Filled.CheckCircle, Icons.Outlined.CheckCircle),
    ATTENDANCE("Time", Icons.Filled.AccessTime, Icons.Outlined.AccessTime),
    PAYSLIPS("Payslips", Icons.Filled.Receipt, Icons.Outlined.Receipt),
    PROFILE("Profile", Icons.Filled.Person, Icons.Outlined.Person)
}

/**
 * Dedicated, strictly isolated Employee Portal workspace.
 * Contains zero Admin/Owner navigation routes or financial/inventory/other-staff views.
 */
@Composable
fun EmployeePortalShell(
    viewModel: EmployeePortalViewModel,
    companyId: String,
    companyName: String,
    userEmail: String,
    userDisplayName: String,
    companyLinks: List<CompanyLink>,
    onSwitchCompany: (String) -> Unit,
    onCreateNewCompany: () -> Unit,
    onSignOut: () -> Unit
) {
    val company by viewModel.companyState.collectAsState()
    val myEmployee by viewModel.myEmployeeState.collectAsState()
    val tasks by viewModel.myTasksState.collectAsState()
    val attendance by viewModel.myAttendanceState.collectAsState()
    val leaves by viewModel.myLeavesState.collectAsState()
    val payslips by viewModel.myPayslipsState.collectAsState()
    val notifications by viewModel.myNotificationsState.collectAsState()

    var currentTab by remember { mutableStateOf(EmpTab.HOME) }
    var showSwitcher by remember { mutableStateOf(false) }
    var showAlerts by remember { mutableStateOf(false) }
    var showLeaveDialog by remember { mutableStateOf(false) }
    var selectedTask by remember { mutableStateOf<BusinessTask?>(null) }
    var selectedPayslip by remember { mutableStateOf<Payslip?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.feedback.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }

    if (currentTab != EmpTab.HOME) {
        BackHandler { currentTab = EmpTab.HOME }
    }

    val unreadCount = notifications.count { it.status == "UNREAD" }
    val todayKey = OperationsRepository.todayKey()
    val todayRecord = attendance.firstOrNull { it.dateKey == todayKey }
    val currencySymbol = company?.currencySymbol ?: "₹"
    val currencyCode = company?.currencyCode ?: "INR"

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.navigationBars,
            topBar = {
                WorkspaceTopBar(
                    companyName = company?.name ?: companyName,
                    role = CompanyRole.EMPLOYEE,
                    unreadAlerts = unreadCount,
                    onOpenSwitcher = { showSwitcher = true },
                    onOpenAlerts = { showAlerts = true },
                    isEmployeePortal = true
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = com.example.ui.theme.Navy900) {
                        EmpTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = { Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = PureWhite,
                                    selectedTextColor = PureWhite,
                                    indicatorColor = Teal700,
                                    unselectedIconColor = androidx.compose.ui.graphics.Color(0xFF94B4E8),
                                    unselectedTextColor = androidx.compose.ui.graphics.Color(0xFF94B4E8)
                                ),
                                modifier = Modifier.testTag("emp_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { padding ->
            Row(modifier = Modifier.fillMaxSize().padding(padding)) {
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxHeight()) {
                        Spacer(Modifier.height(12.dp))
                        EmpTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab },
                                icon = { Icon(if (currentTab == tab) tab.selectedIcon else tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                    HorizontalDivider(modifier = Modifier.fillMaxHeight().width(1.dp), color = MaterialTheme.colorScheme.outlineVariant)
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    LazyColumn(
                        modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        when (currentTab) {
                            EmpTab.HOME -> {
                                item {
                                    com.example.ui.components.HeroBannerCard(
                                        title = "Welcome, ${myEmployee?.fullName ?: userDisplayName}",
                                        subtitle = "Employee Workspace · Private self-service view.",
                                        imageRes = com.example.R.drawable.img_dashboard_skyline_hero_1798711070020,
                                        badgeLabel = "EMPLOYEE PORTAL",
                                        leadingIcon = Icons.Outlined.Shield
                                    )
                                }

                                item {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        KpiMetricCard(
                                            title = "Open Tasks",
                                            value = tasks.count { it.status != TaskStatus.DONE.name }.toString(),
                                            subtitle = "${tasks.count { it.status == TaskStatus.DONE.name }} completed",
                                            accentColor = Teal700,
                                            modifier = Modifier.weight(1f),
                                            onClick = { currentTab = EmpTab.TASKS }
                                        )
                                        KpiMetricCard(
                                            title = "Today's Shift",
                                            value = when {
                                                todayRecord == null -> "Off"
                                                todayRecord.checkOutTime.isBlank() -> "Active"
                                                else -> "Done"
                                            },
                                            subtitle = todayRecord?.checkInTime?.let { "In at $it" } ?: "Tap to check in",
                                            accentColor = Teal700,
                                            modifier = Modifier.weight(1f),
                                            onClick = { currentTab = EmpTab.ATTENDANCE }
                                        )
                                    }
                                }

                                item {
                                    CompanyCard(modifier = Modifier.fillMaxWidth()) {
                                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Text("Daily Attendance", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                            if (todayRecord == null) {
                                                Text("You haven't checked in today ($todayKey).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Button(
                                                        onClick = { viewModel.checkIn(AttendanceStatus.PRESENT) },
                                                        colors = ButtonDefaults.buttonColors(containerColor = Teal700),
                                                        shape = RoundedCornerShape(8.dp),
                                                        modifier = Modifier.weight(1f).height(48.dp).testTag("emp_check_in_button")
                                                    ) { Text("Check In") }
                                                    OutlinedButton(
                                                        onClick = { viewModel.checkIn(AttendanceStatus.REMOTE) },
                                                        shape = RoundedCornerShape(8.dp),
                                                        modifier = Modifier.weight(1f).height(48.dp)
                                                    ) { Text("Remote") }
                                                }
                                            } else if (todayRecord.checkOutTime.isBlank()) {
                                                Text("Checked in at ${todayRecord.checkInTime} (${todayRecord.status}).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                Button(
                                                    onClick = { viewModel.checkOut(todayRecord) },
                                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                                    shape = RoundedCornerShape(8.dp),
                                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                                ) { Text("Check Out Now") }
                                            } else {
                                                Text("Shift completed: ${todayRecord.checkInTime} – ${todayRecord.checkOutTime} (${todayRecord.totalMinutes} min).", style = MaterialTheme.typography.bodySmall, color = Teal700)
                                            }
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                            OutlinedButton(
                                                onClick = { showLeaveDialog = true },
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier.fillMaxWidth().height(48.dp)
                                            ) {
                                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Request Leave")
                                            }
                                        }
                                    }
                                }

                                item { SectionHeader("Assigned Tasks", "View All", { currentTab = EmpTab.TASKS }) }
                                if (tasks.isEmpty()) {
                                    item {
                                        EmptyModuleState(
                                            icon = Icons.Outlined.CheckCircle,
                                            title = "No tasks assigned yet",
                                            description = "Tasks assigned to your account by your manager will appear here."
                                        )
                                    }
                                } else {
                                    items(tasks.take(5), key = { it.id }) { task ->
                                        EmployeeTaskCard(task = task, onClick = { selectedTask = task })
                                    }
                                }
                            }

                            EmpTab.TASKS -> {
                                item { SectionHeader("My Assigned Tasks") }
                                if (tasks.isEmpty()) {
                                    item {
                                        EmptyModuleState(
                                            icon = Icons.Outlined.CheckCircle,
                                            title = "All clear",
                                            description = "You have no assigned tasks in this workspace."
                                        )
                                    }
                                } else {
                                    items(tasks, key = { it.id }) { task ->
                                        EmployeeTaskCard(task = task, onClick = { selectedTask = task })
                                    }
                                }
                            }

                            EmpTab.ATTENDANCE -> {
                                item {
                                    SectionHeader("Attendance & Leave", "Request Leave", { showLeaveDialog = true })
                                }
                                item {
                                    CompanyCard(modifier = Modifier.fillMaxWidth()) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text("Today ($todayKey)", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                            if (todayRecord == null) {
                                                Button(
                                                    onClick = { viewModel.checkIn(AttendanceStatus.PRESENT) },
                                                    colors = ButtonDefaults.buttonColors(containerColor = Teal700),
                                                    shape = RoundedCornerShape(8.dp),
                                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                                ) { Text("Check In") }
                                            } else if (todayRecord.checkOutTime.isBlank()) {
                                                Button(
                                                    onClick = { viewModel.checkOut(todayRecord) },
                                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                                    shape = RoundedCornerShape(8.dp),
                                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                                ) { Text("Check Out (In since ${todayRecord.checkInTime})") }
                                            } else {
                                                Text("Completed ${todayRecord.checkInTime} – ${todayRecord.checkOutTime}", color = Teal700, style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    }
                                }
                                item { SectionHeader("My Leave Requests") }
                                if (leaves.isEmpty()) {
                                    item {
                                        EmptyModuleState(
                                            icon = Icons.Outlined.AccessTime,
                                            title = "No leave requests",
                                            description = "Submit casual, sick, or earned leave requests anytime.",
                                            actionLabel = "Request Leave",
                                            onAction = { showLeaveDialog = true }
                                        )
                                    }
                                } else {
                                    items(leaves, key = { it.id }) { leave ->
                                        CompanyCard(modifier = Modifier.fillMaxWidth()) {
                                            Row(
                                                modifier = Modifier.padding(14.dp).fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text("${LeaveType.fromRaw(leave.leaveType).label} Leave", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                                    Text("${leave.startDate} to ${leave.endDate}", style = MonoCodeSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    Text(leave.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    StatusBadge(
                                                        leave.status,
                                                        when (leave.status) {
                                                            LeaveStatus.APPROVED.name -> BadgeTone.EMERALD
                                                            LeaveStatus.REJECTED.name -> BadgeTone.CRIMSON
                                                            LeaveStatus.CANCELLED.name -> BadgeTone.SLATE
                                                            else -> BadgeTone.AMBER
                                                        }
                                                    )
                                                    if (leave.status == LeaveStatus.PENDING.name) {
                                                        TextButton(onClick = { viewModel.cancelLeave(leave.id) }) {
                                                            Text("Cancel", color = Crimson700, style = MaterialTheme.typography.labelSmall)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                item { SectionHeader("Attendance History") }
                                items(attendance, key = { it.id }) { rec ->
                                    CompanyCard(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier.padding(14.dp).fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text(rec.dateKey, style = MonoCodeSmall, color = MaterialTheme.colorScheme.onSurface)
                                                Text(
                                                    "In ${rec.checkInTime}${if (rec.checkOutTime.isNotBlank()) " · Out ${rec.checkOutTime}" else ""}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            StatusBadge(rec.status, BadgeTone.TEAL)
                                        }
                                    }
                                }
                            }

                            EmpTab.PAYSLIPS -> {
                                item { SectionHeader("My Payslips") }
                                item {
                                    Text(
                                        "Only your own approved or paid payslips appear here. Company payroll totals and coworkers' pay are strictly hidden.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (payslips.isEmpty()) {
                                    item {
                                        EmptyModuleState(
                                            icon = Icons.Outlined.Receipt,
                                            title = "No finalized payslips yet",
                                            description = "Once HR approves or pays a payroll cycle, your payslip will appear here."
                                        )
                                    }
                                } else {
                                    items(payslips, key = { it.id }) { slip ->
                                        CompanyCard(modifier = Modifier.fillMaxWidth(), onClick = { selectedPayslip = slip }) {
                                            Row(
                                                modifier = Modifier.padding(14.dp).fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column {
                                                    Text("Period ${slip.periodKey}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                                    Text("Net Pay: ${CompanyCalculators.formatMinor(slip.netPayMinor, currencySymbol, currencyCode)}", style = MonoMetricMedium, color = MaterialTheme.colorScheme.onSurface)
                                                }
                                                StatusBadge(
                                                    slip.status,
                                                    if (slip.status == "PAID") BadgeTone.EMERALD else BadgeTone.INDIGO
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            EmpTab.PROFILE -> {
                                item {
                                    CompanyCard(modifier = Modifier.fillMaxWidth()) {
                                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text("My Employment Profile", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                            ProfileRow("Name", myEmployee?.fullName ?: userDisplayName)
                                            ProfileRow("Email", userEmail)
                                            ProfileRow("Workspace", company?.name ?: companyName)
                                            ProfileRow("Role", "Employee (Isolated Portal)")
                                            if (myEmployee != null) {
                                                ProfileRow("Employee Code", myEmployee!!.employeeCode)
                                                ProfileRow("Designation", myEmployee!!.designation)
                                                ProfileRow("Department", myEmployee!!.department)
                                                ProfileRow("Joined", myEmployee!!.joiningDate)
                                                ProfileRow("Status", myEmployee!!.employmentStatus)
                                            }
                                        }
                                    }
                                }
                                item {
                                    CompanyCard(modifier = Modifier.fillMaxWidth()) {
                                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Text("Workspace & Account", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                            OutlinedButton(
                                                onClick = { showSwitcher = true },
                                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Icon(Icons.Outlined.Business, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(8.dp))
                                                Text("Switch or Create Company")
                                            }
                                            OutlinedButton(
                                                onClick = onSignOut,
                                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("emp_sign_out_button"),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, tint = Crimson700, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(8.dp))
                                                Text("Sign Out", color = Crimson700)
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
                if (notifications.isEmpty()) {
                    Text("You're all caught up.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        notifications.take(10).forEach { n ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (n.status == "UNREAD") Teal50 else Slate100,
                                modifier = Modifier.fillMaxWidth().clickable { viewModel.markAlertRead(n.id) }
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(n.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                    Text(n.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAlerts = false }) { Text("Close") } }
        )
    }

    if (showLeaveDialog) {
        var leaveType by remember { mutableStateOf(LeaveType.CASUAL) }
        var startDate by remember { mutableStateOf(OperationsRepository.todayKey()) }
        var endDate by remember { mutableStateOf(OperationsRepository.todayKey()) }
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showLeaveDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Request Leave") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LeaveType.entries.take(3).forEach { t ->
                            FilterChip(
                                selected = leaveType == t,
                                onClick = { leaveType = t },
                                label = { Text(t.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    OutlinedTextField(value = startDate, onValueChange = { startDate = it }, label = { Text("Start Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = endDate, onValueChange = { endDate = it }, label = { Text("End Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason *") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.submitLeave(leaveType, startDate, endDate, reason) { showLeaveDialog = false }
                    },
                    enabled = reason.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = Teal700)
                ) { Text("Submit") }
            },
            dismissButton = { TextButton(onClick = { showLeaveDialog = false }) { Text("Cancel") } }
        )
    }

    selectedTask?.let { task ->
        var status by remember(task.id) { mutableStateOf(TaskStatus.fromRaw(task.status)) }
        var note by remember(task.id) { mutableStateOf(task.employeeNote) }
        AlertDialog(
            onDismissRequest = { selectedTask = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(task.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (task.description.isNotBlank()) {
                        Text(task.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("Due: ${task.dueDate} · Priority: ${task.priority}", style = MonoCodeSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(TaskStatus.TODO, TaskStatus.IN_PROGRESS, TaskStatus.DONE).forEach { st ->
                            FilterChip(
                                selected = status == st,
                                onClick = { status = st },
                                label = { Text(st.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Progress Note") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateMyTask(task.id, status, note)
                        selectedTask = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Teal700)
                ) { Text("Save Update") }
            },
            dismissButton = { TextButton(onClick = { selectedTask = null }) { Text("Close") } }
        )
    }

    selectedPayslip?.let { slip ->
        AlertDialog(
            onDismissRequest = { selectedPayslip = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Payslip · ${slip.periodKey}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProfileRow("Base Salary", CompanyCalculators.formatMinor(slip.baseSalaryMinor, currencySymbol, currencyCode))
                    ProfileRow("Allowances", CompanyCalculators.formatMinor(slip.allowancesMinor, currencySymbol, currencyCode))
                    ProfileRow("Deductions", "-${CompanyCalculators.formatMinor(slip.deductionsMinor, currencySymbol, currencyCode)}")
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ProfileRow("Net Pay", CompanyCalculators.formatMinor(slip.netPayMinor, currencySymbol, currencyCode))
                    StatusBadge(slip.status, if (slip.status == "PAID") BadgeTone.EMERALD else BadgeTone.INDIGO)
                }
            },
            confirmButton = { TextButton(onClick = { selectedPayslip = null }) { Text("Done") } }
        )
    }
}

@Composable
private fun EmployeeTaskCard(task: BusinessTask, onClick: () -> Unit) {
    CompanyCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            modifier = Modifier.padding(14.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(task.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
                Text("Due ${task.dueDate} · ${task.priority}", style = MonoCodeSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            StatusBadge(
                text = TaskStatus.fromRaw(task.status).label,
                tone = when (task.status) {
                    TaskStatus.DONE.name -> BadgeTone.EMERALD
                    TaskStatus.BLOCKED.name -> BadgeTone.CRIMSON
                    TaskStatus.IN_PROGRESS.name -> BadgeTone.INDIGO
                    else -> BadgeTone.AMBER
                }
            )
        }
    }
}

@Composable
private fun ProfileRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = MaterialTheme.colorScheme.onSurface)
    }
}
